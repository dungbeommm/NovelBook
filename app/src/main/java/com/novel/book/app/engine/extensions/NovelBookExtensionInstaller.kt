package com.novel.book.app.engine.extensions

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import okhttp3.Request
import com.novel.book.app.engine.HttpClient
import com.novel.book.app.engine.network.AppDns
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.SocketTimeoutException
import java.net.URI
import java.net.UnknownHostException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream
import kotlin.coroutines.coroutineContext

/**
 * Downloads, validates, and installs NovelBook extension repositories (`plugin.json`) and
 * open-source extension packages (`plugin.zip`) for text novels.
 */
object NovelBookExtensionInstaller {

    private const val MAX_REPO_JSON_BYTES = 4L * 1024 * 1024
    private const val MAX_ZIP_BYTES = 16L * 1024 * 1024
    private const val MAX_EXTRACTED_BYTES = 32L * 1024 * 1024
    private const val MAX_ZIP_ENTRIES = 256

    private val jsonParser = Json { ignoreUnknownKeys = true; isLenient = true }
    private val installMutex = Mutex()

    private val httpClient by lazy {
        AppDns.clientBuilder()
            .dns(NovelBookUrlNormalizer.externalDns(HttpClient.sharedClient.dns))
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .callTimeout(45, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    sealed class InstallOutcome {
        data class RepoSynced(
            val repo: NovelBookRepo,
            val items: List<NovelBookRepoItem>,
            val skippedNonNovelCount: Int,
        ) : InstallOutcome()

        data class ExtensionInstalled(val extension: NovelBookExtension) : InstallOutcome()
    }

    /**
     * Accepts a repository URL (e.g. `plugin.json` / repo root / GitHub repo)
     * OR a direct `plugin.zip` URL (including GitHub `/blob/` links), downloads it safely, and updates store.
     */
    suspend fun addOrInstallFromUrl(
        context: Context,
        rawUrl: String,
        onProgress: (Int) -> Unit = {},
    ): InstallOutcome {
        NovelBookExtensionStore.init(context)
        return installMutex.withLock {
            val normalized = NovelBookUrlNormalizer.assertSafeExternalUrl(rawUrl, allowHttp = true)
            val isLikelyZip = normalized.substringBefore('?').endsWith(".zip", ignoreCase = true)
            if (isLikelyZip) {
                val bytes = downloadBytes(normalized, MAX_ZIP_BYTES, onProgress)
                val ext = installZipBytesInternal(
                    bytes = bytes,
                    sourceZipUrl = normalized,
                    iconUrl = "",
                )
                return@withLock InstallOutcome.ExtensionInstalled(ext)
            }

            var effectiveUrl = normalized
            var bytes = runCatching { downloadBytes(effectiveUrl, MAX_REPO_JSON_BYTES, onProgress) }
                .getOrNull()
            if (bytes == null &&
                effectiveUrl.startsWith("https://raw.githubusercontent.com/") &&
                effectiveUrl.endsWith("/master/plugin.json")
            ) {
                val mainBranchUrl = effectiveUrl.removeSuffix("/master/plugin.json") + "/main/plugin.json"
                val mainBytes = runCatching { downloadBytes(mainBranchUrl, MAX_REPO_JSON_BYTES, onProgress) }
                    .getOrNull()
                if (mainBytes != null) {
                    effectiveUrl = mainBranchUrl
                    bytes = mainBytes
                }
            }
            if (bytes != null && looksLikeZip(bytes)) {
                val ext = installZipBytesInternal(
                    bytes = bytes,
                    sourceZipUrl = effectiveUrl,
                    iconUrl = "",
                )
                return@withLock InstallOutcome.ExtensionInstalled(ext)
            }

            if (bytes != null && looksLikeRepoJson(bytes)) {
                return@withLock syncRepoFromBytes(effectiveUrl, bytes)
            }

            // If user entered a bare directory/repo URL (without `/plugin.json`), try appending `/plugin.json`.
            val baseNoQuery = normalized.substringBefore('?').trimEnd('/')
            if (!baseNoQuery.endsWith(".json", ignoreCase = true)) {
                val probeUrl = "$baseNoQuery/plugin.json"
                val safeProbe = NovelBookUrlNormalizer.assertSafeExternalUrl(probeUrl, allowHttp = true)
                val probeBytes = downloadBytes(safeProbe, MAX_REPO_JSON_BYTES, onProgress)
                check(looksLikeRepoJson(probeBytes)) {
                    "URL không phải kho plugin.json hoặc tệp plugin.zip hợp lệ."
                }
                return@withLock syncRepoFromBytes(safeProbe, probeBytes)
            }

            val msg = if (bytes == null) "Không tải được dữ liệu từ $normalized"
            else "Nội dung trả về không phải danh sách plugin.json hợp lệ."
            throw IllegalStateException(msg)
        }
    }

    /** Seeds the default registry if not previously seeded (no-op when repos or flag exist). */

    /**
     * Đồng bộ các kho mặc định của NovelBook (`Truyện Chữ`, `Truyện Tranh`, `Giọng Đọc`, `Mở Rộng`)
     * và tự động gỡ kho `ext.json` cũ nếu còn lưu từ phiên bản trước.
     */
    suspend fun syncBuiltInRepos(context: Context): List<InstallOutcome.RepoSynced> {
        NovelBookExtensionStore.init(context)
        return installMutex.withLock {
            val fetched = coroutineScope {
                NovelBookMahoaCodec.ALL_CATALOG_REPOS.map { spec ->
                    async(Dispatchers.IO) {
                        runCatching {
                            val bytes = catalogBytes(context, spec.url, MAX_REPO_JSON_BYTES) {}
                            check(looksLikeRepoJson(bytes))
                            spec.url to bytes
                        }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it }
                            .getOrNull()
                    }
                }.awaitAll().filterNotNull()
            }
            val synced = fetched.map { (url, bytes) -> syncRepoFromBytes(url, bytes) }
            check(synced.isNotEmpty()) { "Không tải được danh sách kho tiện ích mặc định." }
            if (synced.size == NovelBookMahoaCodec.ALL_CATALOG_REPOS.size) {
                NovelBookExtensionStore.removeRepo(NovelBookMahoaCodec.LEGACY_EXT_CATALOG_URL)
                NovelBookExtensionStore.removeRepo(NovelBookMahoaCodec.LEGACY_VIDEO_CATALOG)
            }
            synced
        }
    }

    /**
     * Refreshes all subscribed repositories in parallel (and ensures all built-in NovelBook
     * catalogs are present when missing or still pointing to legacy `ext.json`).
     */
    suspend fun refreshAllRepos(context: Context): List<InstallOutcome.RepoSynced> {
        NovelBookExtensionStore.init(context)
        return installMutex.withLock {
            val existingUrls = NovelBookExtensionStore.snapshot().repos
                .map { it.url }
                .filterNot {
                    it.equals(NovelBookMahoaCodec.LEGACY_EXT_CATALOG_URL, ignoreCase = true) ||
                        it.equals(NovelBookMahoaCodec.LEGACY_VIDEO_CATALOG, ignoreCase = true)
                }
            val builtInUrls = NovelBookMahoaCodec.ALL_CATALOG_REPOS.map { it.url }
            val targetUrls = linkedSetOf<String>().apply {
                addAll(builtInUrls)
                addAll(existingUrls)
            }.toList()
            val fetched = coroutineScope {
                targetUrls.map { rawUrl ->
                    async(Dispatchers.IO) {
                        runCatching {
                            val normalized = NovelBookUrlNormalizer.assertSafeExternalUrl(rawUrl, allowHttp = true)
                            val bytes = catalogBytes(context, normalized, MAX_REPO_JSON_BYTES) {}
                            check(looksLikeRepoJson(bytes))
                            normalized to bytes
                        }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it }
                            .getOrNull()
                    }
                }.awaitAll().filterNotNull()
            }
            val synced = fetched.map { (url, bytes) -> syncRepoFromBytes(url, bytes) }
            if (builtInUrls.all { b -> synced.any { it.repo.url.equals(b, ignoreCase = true) } }) {
                NovelBookExtensionStore.removeRepo(NovelBookMahoaCodec.LEGACY_EXT_CATALOG_URL)
                NovelBookExtensionStore.removeRepo(NovelBookMahoaCodec.LEGACY_VIDEO_CATALOG)
            }
            synced
        }
    }

    /** Refreshes an existing subscribed repository URL. */
    suspend fun refreshRepo(context: Context, repoUrl: String): InstallOutcome.RepoSynced {
        NovelBookExtensionStore.init(context)
        return installMutex.withLock {
            val normalized = NovelBookUrlNormalizer.assertSafeExternalUrl(repoUrl, allowHttp = true)
            val bytes = catalogBytes(context, normalized, MAX_REPO_JSON_BYTES) {}
            check(looksLikeRepoJson(bytes)) { "Kho không trả về plugin.json hợp lệ." }
            syncRepoFromBytes(normalized, bytes)
        }
    }

    /** Downloads and installs a specific supported extension from a repo catalog item. */
    suspend fun installRepoItem(
        context: Context,
        item: NovelBookRepoItem,
        onProgress: (Int) -> Unit = {},
    ): NovelBookExtension = installRepoItemInternal(context, item, onProgress)

    internal suspend fun installBulkRepoItem(
        context: Context,
        confirmation: NovelBookBulkConfirmation,
    ): NovelBookExtension? = try {
        installRepoItemInternal(context, confirmation.item, {}, confirmation)
    } catch (_: NovelBookBulkItemSkipped) {
        null
    }

    private suspend fun installRepoItemInternal(
        context: Context,
        item: NovelBookRepoItem,
        onProgress: (Int) -> Unit,
        bulk: NovelBookBulkConfirmation? = null,
    ): NovelBookExtension {
        NovelBookExtensionStore.init(context)
        if (bulk != null) installMutex.withLock { bulk.currentMatches() }
        check(NovelBookExtensionPolicy.isSupportedType(item.type)) {
            "Extension \"${item.name}\" (${item.type}) chưa được NovelBook hỗ trợ."
        }
        val builtInRepo = NovelBookMahoaCodec.builtInCatalogForUrl(item.repoUrl)
        val officialRepoUrl = builtInRepo?.url ?: item.repoUrl.takeIf {
            it.equals(NovelBookMahoaCodec.LEGACY_EXT_CATALOG_URL, ignoreCase = true)
        }
        if (bulk != null && officialRepoUrl != null) {
            check(officialRepoUrl == bulk.repoUrl) { "Kho tiện ích không khớp với kho đã chọn." }
        }
        val installItem = if (officialRepoUrl != null && item.isMahoaArchive()) {
            // The official catalogs replace ZIPs in place. Keep metadata and archive in sync.
            val latest = refreshRepo(context, officialRepoUrl)
            currentMahoaCatalogItem(item.path, latest.items)
        } else item
        if (bulk != null) {
            check(installItem.sameBatchArchive(bulk.item)) {
                "Gói tiện ích đã thay đổi. Hãy làm mới kho và chọn lại gói."
            }
            installMutex.withLock { bulk.currentMatches() }
        }
        val zipUrl = NovelBookUrlNormalizer.assertSafeExternalUrl(installItem.path, allowHttp = true)
        val isMahoa = installItem.isMahoaArchive()
        val maxBytes = if (isMahoa) MAX_ZIP_BYTES * 4L else MAX_ZIP_BYTES
        val rawBytes = catalogBytes(context, zipUrl, maxBytes, onProgress)
        val bytes = if (isMahoa) {
            withContext(Dispatchers.Default) {
                NovelBookMahoaCodec.decodeBytes(
                    encodedBytes = rawBytes,
                    padBits = installItem.mahoaPadBits,
                    expectedSha256 = installItem.mahoaSha256.takeIf { it.isNotBlank() },
                    maxDecodedBytes = MAX_ZIP_BYTES,
                )
            }
        } else {
            rawBytes
        }
        return installMutex.withLock {
            installZipBytesInternal(
                bytes = bytes,
                sourceZipUrl = zipUrl,
                iconUrl = installItem.icon,
                repoItemFallback = installItem,
                bulk = bulk,
            )
        }
    }

    private fun NovelBookRepoItem.isMahoaArchive(): Boolean =
        mahoaMethod.equals("bytes", ignoreCase = true) ||
            path.substringBefore('?').endsWith(".mahoa.txt", ignoreCase = true)

    internal fun currentMahoaCatalogItem(path: String, items: List<NovelBookRepoItem>): NovelBookRepoItem {
        val current = items.singleOrNull { it.path == path && NovelBookExtensionPolicy.isSupportedType(it.type) }
        checkNotNull(current) { "Gói tiện ích đã thay đổi. Hãy làm mới kho và chọn lại gói." }
        check(current.mahoaMethod.equals("bytes", ignoreCase = true) && current.mahoaSha256.matches(Regex("[a-fA-F0-9]{64}"))) {
            "Kho tiện ích chưa cung cấp thông tin kiểm chứng cho gói này."
        }
        return current
    }

    /** Installs an extension from a locally picked `.zip` stream. */
    suspend fun installFromZipStream(
        context: Context,
        inputStream: InputStream,
        sourceLabel: String = "",
    ): NovelBookExtension {
        NovelBookExtensionStore.init(context)
        val bytes = withContext(Dispatchers.IO) { readBoundedBytes(inputStream, MAX_ZIP_BYTES) }
        return installMutex.withLock {
            installZipBytesInternal(
                bytes = bytes,
                sourceZipUrl = sourceLabel,
                iconUrl = "",
            )
        }
    }

    internal fun syncRepoFromBytes(repoUrl: String, bytes: ByteArray): InstallOutcome.RepoSynced {
        val text = bytes.toString(Charsets.UTF_8).removePrefix("\uFEFF").trim()
        val parsed = parseRepoJson(repoUrl, text)
        NovelBookExtensionStore.upsertRepo(parsed.repo, parsed.items)
        return parsed
    }

    internal fun parseRepoJson(repoUrl: String, jsonText: String): InstallOutcome.RepoSynced {
        val obj = jsonParser.parseToJsonElement(jsonText).jsonObject
        // Hỗ trợ trực tiếp danh mục mã hoá `ext.json` của bucket NovelBook_Extend_MaHoa
        if (obj.optArr("items") != null && (obj.optBoolVal("encoded", false) || obj.optStr("type").equals("extensions", ignoreCase = true))) {
            return parseMahoaExtCatalogJson(repoUrl, obj)
        }
        val metaObj = obj.optObj("metadata")
        val dataArr = obj.optArr("data")
            ?: throw IllegalArgumentException("Thiếu mảng \"data\" trong plugin.json")

        val allItems = mutableListOf<NovelBookRepoItem>()
        var skipped = 0
        for (idx in dataArr.indices) {
            val entry = dataArr[idx] as? JsonObject ?: continue
            val type = entry.optStr("type").trim()
            if (!NovelBookExtensionPolicy.isSupportedType(type)) {
                skipped++
                continue
            }
            val rawPath = entry.optStr("path").trim()
            if (rawPath.isBlank()) continue
            val resolvedPath = resolveRelativeOrRawUrl(rawPath, repoUrl) ?: continue
            val rawIcon = entry.optStr("icon").trim()
            val resolvedIcon = if (rawIcon.isBlank()) "" else resolveRelativeOrRawUrl(rawIcon, repoUrl).orEmpty()
            val rawSource = entry.optStr("source").trim()
            allItems += NovelBookRepoItem(
                name = entry.optStr("name").ifBlank { "Extension ${idx + 1}" },
                author = entry.optStr("author"),
                path = resolvedPath,
                version = entry.optIntVal("version", 1),
                source = rawSource,
                icon = resolvedIcon,
                description = entry.optStr("description"),
                locale = entry.optStr("locale"),
                type = type.ifBlank { "novel" },
                repoUrl = repoUrl,
                updatedAt = parseOptionalTimestamp(entry),
            )
        }

        val repoName = metaObj?.optStr("name")?.takeIf { it.isNotBlank() }
            ?: deriveRepoName(repoUrl, metaObj?.optStr("author").orEmpty())
        val repo = NovelBookRepo(
            url = repoUrl,
            name = repoName,
            author = metaObj?.optStr("author").orEmpty(),
            description = metaObj?.optStr("description").orEmpty(),
            lastSyncedAt = System.currentTimeMillis(),
            itemCount = allItems.size,
            totalCatalogCount = dataArr.size,
        )
        return InstallOutcome.RepoSynced(repo, allItems, skipped)
    }

    internal fun installZipBytesInternal(
        bytes: ByteArray,
        sourceZipUrl: String = "",
        iconUrl: String = "",
        repoItemFallback: NovelBookRepoItem? = null,
        bulk: NovelBookBulkConfirmation? = null,
    ): NovelBookExtension {
        check(looksLikeZip(bytes)) { "Tệp không phải định dạng ZIP extension hợp lệ." }
        val installedRoot = checkNotNull(NovelBookExtensionStore.extensionsRootDir()) {
            "NovelBookExtensionStore chưa được khởi tạo."
        }
        installedRoot.mkdirs()

        val stagingDir = File(installedRoot.parentFile, "staging-${System.nanoTime()}")
        stagingDir.mkdirs()
        try {
            extractZipSafely(ByteArrayInputStream(bytes), stagingDir)
            val contentRoot = locatePluginRoot(stagingDir)
            val manifestFile = File(contentRoot, "plugin.json")
            check(manifestFile.isFile) { "Gói extension thiếu tệp plugin.json." }

            val manifestText = manifestFile.readText(Charsets.UTF_8).removePrefix("\uFEFF")
            val manifestJson = jsonParser.parseToJsonElement(manifestText).jsonObject
            val manifestMeta = parseMetadata(manifestJson, repoItemFallback)
            check(NovelBookExtensionPolicy.isSupportedType(manifestMeta.type)) {
                "Extension loại \"${manifestMeta.type}\" chưa được NovelBook hỗ trợ."
            }
            val meta = decryptScriptsIfNeeded(contentRoot, manifestMeta)
            if (repoItemFallback != null) {
                check(NovelBookExtensionPolicy.isVideoType(repoItemFallback.type) == NovelBookExtensionPolicy.isVideoType(meta.type)) {
                    "Loại video trong gói không khớp danh mục."
                }
            }

            val parsedScripts = parseScripts(manifestJson.optObj("script"))
            val scripts = validateAndSanitizeScripts(contentRoot, meta, parsedScripts)
            val configFields = NovelBookConfigDiscovery.normalize(
                manifestJson["config"]
                    ?: manifestJson["setting"]
                    ?: manifestJson["settings"],
            )
            val ttsPolicy = if (NovelBookExtensionPolicy.isTtsType(meta.type)) {
                parseTtsPolicy(manifestJson.optObj("config"))
            } else NovelBookTtsPolicy()

            val derivedId = deriveExtensionId(meta, sourceZipUrl)
            // Recheck the confirmed catalog and real archive immediately before replacing any
            // directory. The existing ID keeps enabled state, config and private storage intact.
            val extId = if (bulk != null) {
                val item = bulk.item
                val target = bulk.currentMatches().singleOrNull()
                val rawMetadata = manifestJson.optObj("metadata")
                val actualVersion = rawMetadata?.optIntVal("version", -1) ?: -1
                val verifiedCatalogHash = item.isMahoaArchive() &&
                    item.mahoaSha256.matches(Regex("[a-fA-F0-9]{64}")) &&
                    NovelBookMahoaCodec.builtInCatalogForUrl(item.repoUrl) != null
                // Missing raw versions are supported by the normal installer. An update
                // needs an explicit version or the exact SHA-verified official archive.
                check(bulkArchiveVersionMatches(
                    catalogVersion = item.version,
                    effectiveVersion = meta.version,
                    declaredVersion = if (rawMetadata?.containsKey("version") == true) actualVersion else null,
                    updating = target != null,
                    verifiedCatalogHash = verifiedCatalogHash,
                )) {
                    "Phiên bản trong gói không khớp với danh mục đã xác nhận."
                }
                val itemHost = NovelBookExtensionPolicy.normalizeHost(item.source)
                val actualHost = NovelBookExtensionPolicy.normalizeHost(meta.source)
                check(meta.name.trim().equals(item.name.trim(), ignoreCase = true) &&
                    (itemHost.isBlank() || itemHost == actualHost) &&
                    (item.author.isBlank() || meta.author.trim().equals(item.author.trim(), ignoreCase = true)) &&
                    NovelBookExtensionPolicy.isComicType(item.type) == NovelBookExtensionPolicy.isComicType(meta.type) &&
                    NovelBookExtensionPolicy.isTtsType(item.type) == NovelBookExtensionPolicy.isTtsType(meta.type)) {
                    "Thông tin trong gói không khớp với tiện ích đã xác nhận."
                }
                if (target != null && target.sourceZipUrl != sourceZipUrl && !verifiedCatalogHash) {
                    check(rawMetadata?.optStr("name")?.isNotBlank() == true &&
                        (itemHost.isBlank() || rawMetadata?.optStr("source")?.isNotBlank() == true) &&
                        (item.author.isBlank() || rawMetadata?.optStr("author")?.isNotBlank() == true)) {
                        "Không xác minh được gói mới thuộc tiện ích đã cài."
                    }
                }
                val derivedExisting = NovelBookExtensionStore.findById(derivedId)
                check(derivedExisting == null || derivedExisting.id == target?.id) {
                    "Gói trùng ID với tiện ích khác. Không thay thế dữ liệu."
                }
                target?.id ?: derivedId
            } else derivedId
            val finalDir = File(installedRoot, extId)
            val backupDir = File(installedRoot, "$extId.bak")
            backupDir.deleteRecursively()

            if (finalDir.exists()) {
                moveDirectorySafely(finalDir, backupDir)
            }
            try {
                val sourceDir = if (contentRoot == stagingDir) stagingDir else contentRoot
                moveDirectorySafely(sourceDir, finalDir)
                backupDir.deleteRecursively()
            } catch (err: Exception) {
                if (!finalDir.exists() && backupDir.exists()) {
                    runCatching { moveDirectorySafely(backupDir, finalDir) }
                }
                throw err
            }

            val existing = NovelBookExtensionStore.findById(extId)
            val now = System.currentTimeMillis()
            val ext = NovelBookExtension(
                id = extId,
                metadata = meta,
                scripts = scripts,
                configFields = configFields,
                ttsPolicy = ttsPolicy,
                installDirPath = finalDir.absolutePath,
                sourceZipUrl = sourceZipUrl.ifBlank { existing?.sourceZipUrl.orEmpty() },
                iconUrl = iconUrl.ifBlank { repoItemFallback?.icon.orEmpty().ifBlank { existing?.iconUrl.orEmpty() } },
                hasLocalIcon = File(finalDir, "icon.png").isFile,
                enabled = existing?.enabled ?: true,
                installedAt = existing?.installedAt ?: now,
                updatedAt = now,
            )
            NovelBookExtensionStore.upsertExtension(ext)
            return ext
        } finally {
            stagingDir.deleteRecursively()
        }
    }

    private fun moveDirectorySafely(source: File, target: File) {
        try {
            Files.move(source.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
        } catch (_: IOException) {
            if (target.exists()) {
                target.deleteRecursively()
            }
            check(source.copyRecursively(target, overwrite = true)) {
                "Không thể sao chép thư mục extension tới ${target.name}."
            }
            source.deleteRecursively()
        }
    }

    internal fun extractZipSafely(inputStream: InputStream, destDir: File) {
        val destCanonical = destDir.canonicalFile
        val destPath = destCanonical.toPath()
        var entryCount = 0
        var totalBytes = 0L
        val buffer = ByteArray(16 * 1024)

        ZipInputStream(inputStream).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                entryCount++
                check(entryCount <= MAX_ZIP_ENTRIES) {
                    "Gói ZIP chứa quá nhiều tệp (tối đa $MAX_ZIP_ENTRIES)."
                }
                val rawName = entry.name.replace('\\', '/').trimStart('/')
                if (rawName.isBlank() || rawName.startsWith("__MACOSX/") || rawName.substringAfterLast('/').startsWith("._")) {
                    zis.closeEntry()
                    continue
                }
                check(!rawName.contains("..") && !rawName.startsWith("/") && !rawName.contains(':')) {
                    "Đường dẫn trong tệp ZIP không an toàn: ${entry.name}"
                }

                val target = File(destCanonical, rawName).canonicalFile
                check(target.toPath().startsWith(destPath)) {
                    "Phát hiện Zip Slip trong tệp ZIP: ${entry.name}"
                }

                if (entry.isDirectory) {
                    target.mkdirs()
                } else {
                    target.parentFile?.mkdirs()
                    target.outputStream().buffered().use { out ->
                        while (true) {
                            val read = zis.read(buffer)
                            if (read < 0) break
                            totalBytes += read
                            check(totalBytes <= MAX_EXTRACTED_BYTES) {
                                "Dung lượng giải nén vượt giới hạn 32 MB."
                            }
                            out.write(buffer, 0, read)
                        }
                    }
                }
                zis.closeEntry()
            }
        }
    }

    private fun locatePluginRoot(stagingDir: File): File {
        if (File(stagingDir, "plugin.json").isFile) return stagingDir
        val subDirs = stagingDir.listFiles()?.filter { it.isDirectory && it.name != "__MACOSX" }.orEmpty()
        if (subDirs.size == 1 && File(subDirs.first(), "plugin.json").isFile) {
            return subDirs.first()
        }
        return stagingDir
    }

    private fun parseMetadata(manifest: JsonObject, fallback: NovelBookRepoItem?): NovelBookManifestMetadata {
        val m = manifest.optObj("metadata") ?: JsonObject(emptyMap())
        val name = m.optStr("name").ifBlank { fallback?.name.orEmpty() }.ifBlank { "NovelBook Extension" }
        val encryptPrim = m["encrypt"] as? JsonPrimitive
        val encryptFlag = when {
            encryptPrim == null || encryptPrim is JsonNull -> false
            else -> encryptPrim.booleanOrNull
                ?: encryptPrim.content.toIntOrNull()?.let { it != 0 }
                ?: false
        }
        val encryptVersion = m.optIntVal("encryptVersion", 0).takeIf { it > 0 }
            ?: m.optIntVal("encrypt_version", 0).takeIf { it > 0 }
            ?: encryptPrim?.takeIf { it !is JsonNull }?.content?.toIntOrNull()
            ?: 0
        return NovelBookManifestMetadata(
            name = name,
            author = m.optStr("author").ifBlank { fallback?.author.orEmpty() },
            version = m.optIntVal("version", fallback?.version ?: 1),
            source = m.optStr("source").ifBlank { fallback?.source.orEmpty() },
            regexp = m.optStr("regexp"),
            description = m.optStr("description").ifBlank { fallback?.description.orEmpty() },
            locale = m.optStr("locale").ifBlank { fallback?.locale.orEmpty() },
            tag = m.optStr("tag"),
            type = m.optStr("type").ifBlank { fallback?.type.orEmpty() }.ifBlank { "novel" },
            nsfw = m.optBoolVal("nsfw", false),
            encrypt = encryptFlag,
            encryptVersion = encryptVersion,
            mediaHosts = if (m.optStr("type").equals("video", true)) {
                m.optArr("mediaHosts").orEmpty().map { (it as JsonPrimitive).content.lowercase() }
                    .also { com.novel.book.app.video.MediaPolicy(it) }
            } else emptyList(),
        )
    }

    /**
     * Rejects encrypted extensions because NovelBook only runs open-source JavaScript extensions.
     */
    private fun decryptScriptsIfNeeded(root: File, meta: NovelBookManifestMetadata): NovelBookManifestMetadata {
        if (meta.encrypt) {
            throw IllegalStateException(
                "Extension \"${meta.name}\" đang bị mã hoá (encrypt=true). NovelBook chỉ hỗ trợ extension mã nguồn mở."
            )
        }
        val scriptFiles = root.walkTopDown()
            .onEnter { it.name != "__MACOSX" }
            .filter { it.isFile && it.extension.equals("js", ignoreCase = true) }
            .toList()
        val hasEncryptedScript = scriptFiles.any { file ->
            runCatching {
                val txt = file.readText(Charsets.UTF_8)
                txt.contains("x0P1Xx") || txt.contains("x0P2Xx") || txt.contains("x0P3Xx")
            }.getOrDefault(false)
        }
        if (hasEncryptedScript) {
            throw IllegalStateException(
                "Extension \"${meta.name}\" chứa script đã mã hoá. NovelBook chỉ hỗ trợ extension mã nguồn mở."
            )
        }
        return meta
    }

    private fun parseScripts(scriptObj: JsonObject?): NovelBookScriptMap {
        if (scriptObj == null) return NovelBookScriptMap()
        fun opt(key: String) = scriptObj.optStr(key).trim().takeIf { it.isNotBlank() }
        return NovelBookScriptMap(
            home = opt("home"),
            genre = opt("genre"),
            detail = opt("detail"),
            search = opt("search"),
            page = opt("page"),
            toc = opt("toc"),
            chap = opt("chap"),
            suggest = opt("suggest") ?: opt("suggests"),
            config = opt("config") ?: opt("setting"),
            action = opt("action"),
            open = opt("open"),
            voice = opt("voice") ?: opt("voices"),
            tts = opt("tts") ?: opt("speak"),
        )
    }

    internal fun parseConfigFields(configObj: JsonObject?): List<NovelBookConfigField> {
        if (configObj == null) return emptyList()
        val list = mutableListOf<NovelBookConfigField>()
        for ((key, value) in configObj) {
            if (value is JsonObject) {
                val mode = value.optStr("mode").ifBlank { value.optStr("type") }.ifBlank { "input" }
                val format = value.optStr("format").ifBlank {
                    if (mode.equals("password", ignoreCase = true) || value.optBoolVal("secret", false)) "password" else "text"
                }
                val defaultVal = value.optStr("default").ifBlank { value.optStr("defaultValue") }
                val desc = value.optStr("subtitle").ifBlank { value.optStr("description") }.ifBlank { value.optStr("desc") }.ifBlank { value.optStr("hint") }
                list += NovelBookConfigField(
                    key = key,
                    title = value.optStr("title").ifBlank { value.optStr("label") }.ifBlank { key },
                    defaultValue = defaultVal,
                    mode = mode,
                    format = format,
                    description = desc,
                    options = parseConfigOptions(value["options"] ?: value["values"]),
                )
            } else if (
                value is JsonPrimitive &&
                value !is JsonNull &&
                key !in setOf(
                    "thread_num", "delay", "request_delay_ms", "preload_size", "preload_parallel",
                    "max_length", "sentences_per_request", "batch_sentences", "merge_sentences",
                    "sentence_separator", "join_separator", "required_api_key", "support_url",
                )
            ) {
                list += NovelBookConfigField(key = key, title = key, defaultValue = value.content)
            }
        }
        return list
    }

    internal fun parseTtsPolicy(configObj: JsonObject?): NovelBookTtsPolicy {
        if (configObj == null) return NovelBookTtsPolicy()
        val maxLen = configObj.optIntVal("max_length", 0).let { if (it > 0) it.coerceIn(60, 6000) else 0 }
        val preloadSize = configObj.optIntVal("preload_size", 0).let { if (it > 0) it.coerceIn(1, 10) else 0 }
        val preloadParallel = configObj.optBoolVal("preload_parallel", true)
        val batchRaw = configObj.optIntVal("sentences_per_request", 0)
            .takeIf { it > 0 }
            ?: configObj.optIntVal("batch_sentences", 0).takeIf { it > 0 }
            ?: configObj.optIntVal("merge_sentences", 1)
        val sentencesPerRequest = batchRaw.coerceIn(1, 10)
        val delayRaw = configObj.optIntVal("request_delay_ms", -1)
            .takeIf { it >= 0 }
            ?: configObj.optIntVal("delay", 0)
        val requestDelayMs = delayRaw.toLong().coerceIn(0L, 15_000L)
        val sep = configObj.optStr("sentence_separator")
            .ifEmpty { configObj.optStr("join_separator") }
            .ifEmpty { " " }
        return NovelBookTtsPolicy(
            maxLength = maxLen,
            preloadSize = preloadSize,
            preloadParallel = preloadParallel,
            sentencesPerRequest = sentencesPerRequest,
            requestDelayMs = requestDelayMs,
            sentenceSeparator = sep,
        )
    }

    internal fun parseConfigOptions(el: kotlinx.serialization.json.JsonElement?): List<NovelBookConfigOption> = when (el) {
        is JsonArray -> el.mapNotNull { item ->
            when (item) {
                is JsonObject -> {
                    val v = item.optStr("value").ifBlank { item.optStr("key") }.ifBlank { item.optStr("id") }
                    val t = item.optStr("title").ifBlank { item.optStr("label") }.ifBlank { item.optStr("name") }.ifBlank { v }
                    if (v.isBlank() && t.isBlank()) null else NovelBookConfigOption(title = t, value = v.ifBlank { t })
                }
                is JsonPrimitive -> item.takeUnless { it is JsonNull }?.content?.takeIf { it.isNotBlank() }?.let {
                    NovelBookConfigOption(title = it, value = it)
                }
                else -> null
            }
        }
        is JsonObject -> el.entries.mapNotNull { (k, v) ->
            val label = (v as? JsonPrimitive)?.takeUnless { it is JsonNull }?.content?.takeIf { it.isNotBlank() } ?: k
            if (k.isBlank()) null else NovelBookConfigOption(title = label, value = k)
        }
        else -> emptyList()
    }

    private fun validateAndSanitizeScripts(
        root: File,
        meta: NovelBookManifestMetadata,
        scripts: NovelBookScriptMap,
    ): NovelBookScriptMap {
        fun cleanOrNull(name: String?): String? {
            val raw = name?.trim()?.removePrefix("./")?.removePrefix("/") ?: return null
            if (raw.isBlank()) return null
            check(!raw.contains("..")) { "Tên script không hợp lệ: $name" }
            val hasFile = File(root, "src/$raw").isFile || File(root, raw).isFile
            return raw.takeIf { hasFile }
        }

        fun requireScript(name: String?, missingMsg: String): String {
            val raw = name?.trim()?.removePrefix("./")?.removePrefix("/")
            check(!raw.isNullOrBlank()) { missingMsg }
            check(!raw.contains("..")) { "Tên script không hợp lệ: $name" }
            check(File(root, "src/$raw").isFile || File(root, raw).isFile) {
                "Thiếu tệp script trong gói extension: $raw"
            }
            return raw
        }

        if (NovelBookExtensionPolicy.isVideoType(meta.type)) {
            check(meta.mediaHosts.isNotEmpty()) { "Thiếu mediaHosts" }
            return NovelBookScriptMap(
                home = requireScript(scripts.home, "Thiếu home.js cho video"),
                genre = cleanOrNull(scripts.genre),
                search = requireScript(scripts.search, "Thiếu search.js cho video"),
                detail = requireScript(scripts.detail, "Thiếu detail.js cho video"),
                toc = requireScript(scripts.toc, "Thiếu toc.js cho video"),
                chap = requireScript(scripts.chap, "Thiếu chap.js cho video"),
                config = cleanOrNull(scripts.config),
            )
        }

        if (NovelBookExtensionPolicy.isTtsType(meta.type)) {
            val voice = requireScript(
                scripts.voice,
                "Extension TTS thiếu script danh sách giọng (voice.js).",
            )
            val tts = requireScript(
                scripts.tts,
                "Extension TTS thiếu script đọc văn bản (tts.js).",
            )
            return scripts.copy(
                home = cleanOrNull(scripts.home),
                genre = cleanOrNull(scripts.genre),
                detail = cleanOrNull(scripts.detail),
                search = cleanOrNull(scripts.search),
                page = cleanOrNull(scripts.page),
                toc = cleanOrNull(scripts.toc),
                chap = cleanOrNull(scripts.chap),
                suggest = cleanOrNull(scripts.suggest),
                config = cleanOrNull(scripts.config),
                action = cleanOrNull(scripts.action),
                open = cleanOrNull(scripts.open),
                voice = voice,
                tts = tts,
            )
        }

        val chap = requireScript(
            scripts.chap,
            "Gói extension này chỉ là bản demo/hướng dẫn, thiếu script đọc chương (chap.js).",
        )
        val detail = cleanOrNull(scripts.detail)
        val toc = cleanOrNull(scripts.toc)
        if (detail == null && toc == null) {
            check(!scripts.detail.isNullOrBlank() || !scripts.toc.isNullOrBlank()) {
                "Extension thiếu script detail.js hoặc toc.js."
            }
            val probe = scripts.detail ?: scripts.toc
            requireScript(probe, "Extension thiếu script detail.js hoặc toc.js.")
        }
        return scripts.copy(
            home = cleanOrNull(scripts.home),
            genre = cleanOrNull(scripts.genre),
            detail = detail,
            search = cleanOrNull(scripts.search),
            page = cleanOrNull(scripts.page),
            toc = toc,
            chap = chap,
            suggest = cleanOrNull(scripts.suggest),
            config = cleanOrNull(scripts.config),
            action = cleanOrNull(scripts.action),
            open = cleanOrNull(scripts.open),
            voice = cleanOrNull(scripts.voice),
            tts = cleanOrNull(scripts.tts),
        )
    }

    private fun deriveExtensionId(meta: NovelBookManifestMetadata, sourceZipUrl: String): String {
        if (sourceZipUrl.isNotBlank()) {
            NovelBookExtensionStore.allExtensions()
                .firstOrNull { it.sourceZipUrl == sourceZipUrl }
                ?.let { return it.id }
        }
        val hostSlug = NovelBookExtensionPolicy.normalizeHost(meta.source)
            .ifBlank { meta.name.lowercase() }
        val sanitized = NovelBookExtensionStore.sanitizeId(hostSlug)
        val seed = listOfNotNull(
            hostSlug.takeIf { it.isNotBlank() },
            meta.name.trim().lowercase().takeIf { it.isNotBlank() },
            sourceZipUrl.trim().lowercase().takeIf { it.isNotBlank() }
                ?: meta.author.trim().lowercase().takeIf { it.isNotBlank() },
        ).joinToString("|").ifBlank { meta.name }
        val shortHash = MessageDigest.getInstance("SHA-1")
            .digest(seed.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
            .take(8)
        return "${sanitized}_$shortHash"
    }

    private fun resolveRelativeOrRawUrl(raw: String, repoUrl: String): String? {
        NovelBookUrlNormalizer.normalizeInputUrl(raw)?.let { return it }
        val resolved = runCatching { URI(repoUrl).resolve(raw).toASCIIString() }.getOrNull() ?: return null
        return NovelBookUrlNormalizer.normalizeInputUrl(resolved)
    }

    private fun deriveRepoName(repoUrl: String, author: String): String {
        NovelBookMahoaCodec.builtInCatalogForUrl(repoUrl)?.let { return it.label }
        if (repoUrl.equals(NovelBookMahoaCodec.LEGACY_EXT_CATALOG_URL, ignoreCase = true) ||
            repoUrl.contains("uri410/", ignoreCase = true)
        ) {
            return "Kho NovelBook"
        }
        val uri = runCatching { URI(repoUrl) }.getOrNull()
        val host = uri?.host.orEmpty()
        val pathParts = uri?.path?.split('/')?.filter { it.isNotBlank() }.orEmpty()
        return when {
            host == "raw.githubusercontent.com" && pathParts.size >= 2 ->
                "${pathParts[0]}/${pathParts[1]}"
            author.isNotBlank() -> author
            host.isNotBlank() -> host
            else -> "Kho Extension"
        }
    }

    private fun looksLikeZip(bytes: ByteArray): Boolean =
        bytes.size >= 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()

    private fun parseMahoaExtCatalogJson(repoUrl: String, obj: JsonObject): InstallOutcome.RepoSynced {
        val itemsArr = obj.optArr("items")
            ?: throw IllegalArgumentException("Thiếu mảng \"items\" trong ext.json")
        val allItems = mutableListOf<NovelBookRepoItem>()
        val catalogMeta = NovelBookMahoaCodec.builtInCatalogForUrl(repoUrl)
        val catalogCategory = obj.optStr("category").trim()
        for (idx in itemsArr.indices) {
            val entry = itemsArr[idx] as? JsonObject ?: continue
            val rawType = entry.optStr("type").trim()
            // engineTTS.json chứa cả model TTS nặng (tts-model, quản lý ở Trình quản lý giọng) và extension TTS (type = tts).
            if (rawType.equals("tts-model", ignoreCase = true)) continue
            val downloadLink = entry.optStr("download_link").trim()
                .ifBlank { entry.optStr("file").trim() }
            if (downloadLink.isBlank()) continue
            val resolvedPath = resolveRelativeOrRawUrl(downloadLink, repoUrl) ?: continue
            val websiteUrl = entry.optStr("website_url").trim()
                .ifBlank {
                    val host = entry.optStr("website").trim()
                    if (host.isNotBlank() && !host.startsWith("http", ignoreCase = true)) "https://$host" else host
                }
            val method = entry.optStr("method").trim().ifBlank { "bytes" }
            val padBits = entry.optIntVal("pad_bits", 0).coerceIn(0, 4)
            val sha256 = entry.optStr("sha256").trim()
            val originalFile = entry.optStr("original_file").trim()
            val name = entry.optStr("extension_name").trim()
                .ifBlank { entry.optStr("name").trim() }
                .ifBlank { originalFile.substringAfterLast('/').removeSuffix(".zip") }
                .removeSuffix(".zip")
                .ifBlank { "Extension" }
            val resolvedType = rawType
                .ifBlank { entry.optStr("category").trim() }
                .ifBlank { catalogCategory }
                .ifBlank { entry.optStr("tag").trim() }
                .ifBlank { "novel" }
            val desc = entry.optStr("description").trim()
                .ifBlank { entry.optStr("website").trim() }
                .ifBlank { entry.optStr("engine").trim() }
            val rawIcon = entry.optStr("icon").trim()
            val resolvedIcon = if (rawIcon.isBlank()) "" else resolveRelativeOrRawUrl(rawIcon, repoUrl).orEmpty()
            allItems += NovelBookRepoItem(
                name = name,
                author = entry.optStr("author").trim(),
                path = resolvedPath,
                version = entry.optIntVal("version", 1).coerceAtLeast(1),
                source = websiteUrl,
                icon = resolvedIcon,
                description = desc,
                locale = entry.optStr("locale").trim().ifBlank { "vi_VN" },
                type = resolvedType,
                repoUrl = repoUrl,
                mahoaMethod = method,
                mahoaPadBits = padBits,
                mahoaSha256 = sha256,
                updatedAt = parseOptionalTimestamp(entry),
            )
        }
        val repo = NovelBookRepo(
            url = repoUrl,
            name = catalogMeta?.label ?: deriveRepoName(repoUrl, "NovelBook"),
            author = "NovelBook",
            description = catalogMeta?.description ?: "Kho tiện ích NovelBook",
            itemCount = allItems.size,
            totalCatalogCount = allItems.size,
            lastSyncedAt = System.currentTimeMillis(),
        )
        return InstallOutcome.RepoSynced(repo = repo, items = allItems, skippedNonNovelCount = 0)
    }

    private fun looksLikeRepoJson(bytes: ByteArray): Boolean {
        val text = runCatching { bytes.toString(Charsets.UTF_8).removePrefix("\uFEFF").trimStart() }.getOrNull() ?: return false
        if (!text.startsWith("{")) return false
        return runCatching {
            val obj = jsonParser.parseToJsonElement(text).jsonObject
            obj.containsKey("data") || (obj.containsKey("items") && (obj.containsKey("encoded") || obj.containsKey("bucket")))
        }.getOrDefault(false)
    }

    private suspend fun catalogBytes(
        context: Context, url: String, limit: Long, progress: (Int) -> Unit,
    ): ByteArray {
        // The video catalog is a real bucket catalog now; only the retired
        // placeholder identities are refused instead of fetched.
        if (url.equals(NovelBookMahoaCodec.LEGACY_VIDEO_CATALOG, ignoreCase = true) ||
            url.equals(NovelBookMahoaCodec.VIDEO_PACKAGE, ignoreCase = true)
        ) {
            throw IllegalStateException("Gói phim mẫu không còn được cung cấp trong kho mặc định.")
        }
        return downloadBytes(url, limit, progress)
    }

    private suspend fun downloadBytes(
        url: String,
        maxBytes: Long,
        onProgress: (Int) -> Unit,
    ): ByteArray = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "*/*")
            .header("User-Agent", "NovelBook-ExtensionInstaller/1.0")
            .build()
        var lastIo: IOException? = null
        for (attempt in 0..1) {
            coroutineContext.ensureActive()
            try {
                return@withContext httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        val httpMsg = when (response.code) {
                            404 -> "Tệp nguồn trên kho không còn tồn tại (HTTP 404)."
                            403, 429 -> "Máy chủ từ chối hoặc giới hạn tải (HTTP ${response.code})."
                            else -> "Tải thất bại (HTTP ${response.code}) tại $url"
                        }
                        error(httpMsg)
                    }
                    val body = checkNotNull(response.body) { "Máy chủ trả về dữ liệu rỗng." }
                    val length = body.contentLength()
                    check(length <= maxBytes) { "Dung lượng tệp vượt quá giới hạn cho phép (${maxBytes / (1024 * 1024)} MB)." }
                    val out = ByteArrayOutputStream()
                    val buf = ByteArray(16 * 1024)
                    var downloaded = 0L
                    var lastPct = -1
                    body.byteStream().use { input ->
                        while (true) {
                            coroutineContext.ensureActive()
                            val count = input.read(buf)
                            if (count < 0) break
                            downloaded += count
                            check(downloaded <= maxBytes) {
                                "Dung lượng tải xuống vượt quá giới hạn (${maxBytes / (1024 * 1024)} MB)."
                            }
                            out.write(buf, 0, count)
                            if (length > 0) {
                                val pct = (downloaded * 100 / length).toInt().coerceIn(0, 100)
                                if (pct != lastPct) {
                                    lastPct = pct
                                    onProgress(pct)
                                }
                            }
                        }
                    }
                    onProgress(100)
                    out.toByteArray()
                }
            } catch (io: IOException) {
                lastIo = io
            }
        }
        val err = lastIo ?: IOException("Mất kết nối")
        val readable = when (err) {
            is UnknownHostException -> "Không phân giải được tên miền tải về (${err.message ?: "kiểm tra mạng/DNS"})."
            is SocketTimeoutException -> "Kết nối tải về bị quá thời gian chờ."
            else -> "Lỗi mạng khi tải extension (${err.message ?: err.javaClass.simpleName})."
        }
        throw IOException(readable, err)
    }

    private fun readBoundedBytes(input: InputStream, maxBytes: Long): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        var total = 0L
        while (true) {
            val read = input.read(buf)
            if (read < 0) break
            total += read
            check(total <= maxBytes) { "Tệp ZIP vượt quá giới hạn ${maxBytes / (1024 * 1024)} MB." }
            out.write(buf, 0, read)
        }
        return out.toByteArray()
    }
}

internal fun JsonObject.optStr(key: String): String {
    val el = this[key] ?: return ""
    if (el is JsonNull) return ""
    val prim = el as? JsonPrimitive ?: return el.toString()
    return prim.content
}

internal fun JsonObject.optIntVal(key: String, fallback: Int): Int {
    val prim = this[key] as? JsonPrimitive ?: return fallback
    if (prim is JsonNull) return fallback
    return prim.intOrNull ?: prim.content.toIntOrNull() ?: fallback
}

internal fun JsonObject.optLongVal(key: String, fallback: Long): Long {
    val prim = this[key] as? JsonPrimitive ?: return fallback
    if (prim is JsonNull) return fallback
    return prim.content.toLongOrNull() ?: fallback
}

internal fun JsonObject.optBoolVal(key: String, fallback: Boolean): Boolean {
    val prim = this[key] as? JsonPrimitive ?: return fallback
    if (prim is JsonNull) return fallback
    return prim.booleanOrNull ?: when (prim.content.lowercase()) {
        "true" -> true
        "false" -> false
        else -> fallback
    }
}

internal fun JsonObject.optObj(key: String): JsonObject? = this[key] as? JsonObject

internal fun JsonObject.optArr(key: String): JsonArray? = this[key] as? JsonArray

private fun parseOptionalTimestamp(entry: JsonObject): Long {
    val keys = arrayOf("updated_at", "updatedAt", "modified_at", "modifiedAt", "timestamp", "created_at", "createdAt")
    for (key in keys) {
        val raw = entry.optStr(key).trim()
        if (raw.isBlank()) continue
        raw.toLongOrNull()?.let { numeric ->
            if (numeric > 0L) return if (numeric < 10_000_000_000L) numeric * 1000L else numeric
        }
        runCatching { java.time.Instant.parse(raw).toEpochMilli() }.getOrNull()?.let { epoch ->
            if (epoch > 0L) return epoch
        }
    }
    return 0L
}
