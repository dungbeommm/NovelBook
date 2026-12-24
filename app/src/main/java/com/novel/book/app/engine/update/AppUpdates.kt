package com.novel.book.app.engine.update

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import androidx.compose.runtime.Immutable
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import com.novel.book.app.UpdateCacheCleanup
import java.io.BufferedOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request

@Immutable
@Serializable
internal data class AppUpdate(
    val tag: String,
    val notes: String,
    val versionCode: Long,
    val url: String,
    val sha256: String,
    val size: Long? = null,
    val publishedAt: String? = null,
    val releaseUrl: String? = null,
)

internal sealed interface UpdateCheck {
    data object UpToDate : UpdateCheck
    data object NotModified : UpdateCheck
    data object MissingMetadata : UpdateCheck
    data object UnsupportedBuild : UpdateCheck
    data class Available(val update: AppUpdate) : UpdateCheck
}

private const val REPOSITORY = "dungbeommm/NovelBook"
private const val REPOSITORY_URL = "https://github.com/$REPOSITORY"
private const val GITHUB_PREVIEW_TAG = "v0.0-ota-github-6"
private const val GITHUB_DEBUG_PACKAGE = "com.novel.book.app.debug"
internal const val GITHUB_DEBUG_TAG = "debug-latest"
private val DEBUG_APK_NAME = Regex("""NovelBook-debug-([0-9]+)\.apk""")
private val RELEASE_TAG_PATTERN = Regex("v[0-9][A-Za-z0-9._-]*")
private val SHA256_HEX_PATTERN = Regex("[a-f0-9]{64}")
private const val GITHUB_PREVIEW_PACKAGE = "com.novel.book.app.otapreview"
private const val TEST_ORIGIN = "http://127.0.0.1:8765"
private const val APK_MIME = "application/vnd.android.package-archive"
private const val DOWNLOAD_BUFFER_BYTES = 128 * 1024
private const val OUTPUT_BUFFER_BYTES = 256 * 1024
private const val PROGRESS_INTERVAL_MS = 500L
private const val MAX_APK_BYTES = 256 * 1024 * 1024L

internal class UpdateFailure(message: String) : IOException(message)

@Serializable
private data class PendingUpdateDownload(val id: Long, val update: AppUpdate)

internal class AppUpdateFeed(
    private val releaseUrl: String,
    private val assetBaseUrl: String,
    private val client: OkHttpClient,
    private val prereleaseTag: String? = null,
) {
    @Volatile
    var lastEtag: String? = null
        private set

    fun check(installedCode: Long, cachedEtag: String? = null): UpdateCheck {
        val fetched = readJson(releaseUrl, etag = cachedEtag) ?: return UpdateCheck.NotModified
        val release = fetched as? JsonObject ?: throw UpdateFailure("Thông tin cập nhật không hợp lệ.")
        val isPrerelease = release.text("prerelease") == "true"
        if (release.text("draft") == "true" || isPrerelease != (prereleaseTag != null)) {
            return UpdateCheck.UpToDate
        }
        val debugChannel = prereleaseTag == GITHUB_DEBUG_TAG
        val tag = release.text("tag_name")?.takeIf { it == GITHUB_DEBUG_TAG || RELEASE_TAG_PATTERN.matches(it) }
            ?: throw UpdateFailure("Phiên bản phát hành không hợp lệ.")
        if (prereleaseTag != null && tag != prereleaseTag) return UpdateCheck.UpToDate
        if (!debugChannel && tag == GITHUB_DEBUG_TAG) return UpdateCheck.UpToDate

        val assets = releaseAssets(release)
        val debugCode = if (debugChannel) {
            assets.keys.mapNotNull { name ->
                val code = DEBUG_APK_NAME.matchEntire(name)?.groupValues?.get(1)?.toLongOrNull()
                code?.takeIf { it > 0 && "update-$it.json" in assets }
            }.maxOrNull() ?: return UpdateCheck.MissingMetadata
        } else null
        if (debugCode != null && debugCode <= installedCode) return UpdateCheck.UpToDate
        val metadataName = if (debugCode != null) "update-$debugCode.json" else "update.json"
        if (metadataName !in assets) return UpdateCheck.MissingMetadata
        val metadata = readJson("$assetBaseUrl/$tag/$metadataName") as? JsonObject
            ?: throw UpdateFailure("Thông tin cập nhật không hợp lệ.")
        val versionCode = (metadata["versionCode"] as? JsonPrimitive)?.longOrNull
            ?.takeIf { it > 0 } ?: throw UpdateFailure("Mã phiên bản không hợp lệ.")
        if (debugCode != null && versionCode != debugCode) throw UpdateFailure("Mã phiên bản debug không khớp.")
        if (versionCode <= installedCode) return UpdateCheck.UpToDate

        val apk = if (debugCode != null) "NovelBook-debug-$debugCode.apk" else "NovelBook-$tag.apk"
        val sha256 = metadata.text("sha256")?.lowercase()
            ?.takeIf { SHA256_HEX_PATTERN.matches(it) }
        if (metadata.text("apk") != apk || apk !in assets || sha256 == null) {
            throw UpdateFailure("Thông tin APK cập nhật không hợp lệ.")
        }
        return UpdateCheck.Available(
            AppUpdate(
                tag = if (debugCode != null) "Debug #${debugCode - 1_000_000}" else tag,
                notes = release.text("body").orEmpty(),
                versionCode = versionCode,
                url = "$assetBaseUrl/$tag/$apk",
                sha256 = sha256,
                size = (assets[apk]?.get("size") as? JsonPrimitive)?.longOrNull?.takeIf { it > 0 },
                publishedAt = if (debugChannel) assets[apk]?.text("created_at") else release.text("published_at"),
                releaseUrl = if (assetBaseUrl.startsWith("$REPOSITORY_URL/")) {
                    if (debugChannel) "$REPOSITORY_URL/releases/tag/$tag" else REPOSITORY_URL
                } else null,
            ),
        )
    }

    private fun releaseAssets(release: JsonObject): Map<String, JsonObject> =
        (release["assets"] as? JsonArray).orEmpty()
            .mapNotNull { asset ->
                val item = asset as? JsonObject ?: return@mapNotNull null
                val name = item.text("name") ?: return@mapNotNull null
                if (item.text("state")?.let { it != "uploaded" } == true) null else name to item
            }.toMap()

    private fun readJson(url: String, etag: String? = null): JsonElement? {
        val builder = Request.Builder().url(url).header("Accept", "application/json")
        if (!etag.isNullOrBlank()) {
            builder.header("If-None-Match", etag)
        }
        client.newCall(builder.build()).execute().use { response ->
            if (response.code == 304) {
                response.header("ETag")?.takeIf { it.isNotBlank() }?.let { lastEtag = it }
                return null
            }
            if (!response.isSuccessful) throw UpdateFailure("Máy chủ cập nhật trả về lỗi HTTP ${response.code}.")
            if (url == releaseUrl) {
                lastEtag = response.header("ETag")?.takeIf { it.isNotBlank() }
            }
            val source = response.body.source()
            val maxBytes = 256 * 1024L
            if (source.request(maxBytes + 1)) throw UpdateFailure("Thông tin cập nhật quá lớn.")
            return Json.parseToJsonElement(source.readUtf8())
        }
    }

    private fun JsonObject.text(key: String): String? = (get(key) as? JsonPrimitive)?.contentOrNull
}

internal class AppUpdates(private val context: Context) {
    private val packageManager = context.packageManager
    private val basicPackageInfo: PackageInfo = packageManager.getPackageInfo(context.packageName, 0)
    private val installedWithSignatures: PackageInfo by lazy {
        packageManager.getPackageInfo(context.packageName, signingFlags)
    }
    val versionName: String = basicPackageInfo.versionName.orEmpty()
    val versionCode: Long = PackageInfoCompat.getLongVersionCode(basicPackageInfo)
    val revision: String = context.getString(com.novel.book.app.R.string.update_build_revision)
    val debugPackage = context.packageName == GITHUB_DEBUG_PACKAGE
    val githubDebug = debugPackage && context.resources.getBoolean(com.novel.book.app.R.bool.debug_ota_enabled)
    val canInstallUpdates = !debugPackage || githubDebug
    val releasePage: String = if (githubDebug) "$REPOSITORY_URL/releases/tag/$GITHUB_DEBUG_TAG" else "$REPOSITORY_URL/releases"
    val githubPreview = context.packageName == GITHUB_PREVIEW_PACKAGE
    val testBuild: Boolean = context.packageName == "com.novel.book.app.ota.ui"
    private val directory = File(context.cacheDir, "app-updates")
    private val downloadManager by lazy { context.getSystemService(DownloadManager::class.java) }
    private val downloadPreferences by lazy {
        context.getSharedPreferences("app_update_download", Context.MODE_PRIVATE)
    }

    private fun pendingDownload(): PendingUpdateDownload? =
        downloadPreferences.getString("pending", null)?.let { json ->
            runCatching { Json.decodeFromString<PendingUpdateDownload>(json) }.getOrNull()
        }

    suspend fun pendingUpdate(): AppUpdate? = withContext(Dispatchers.IO) {
        val pending = pendingDownload() ?: return@withContext null
        if (pending.update.versionCode > versionCode) pending.update
        else {
            finishDownload(pending)
            null
        }
    }

    private fun finishDownload(pending: PendingUpdateDownload) {
        downloadManager?.remove(pending.id)
        downloadPreferences.edit().remove("pending").commit()
    }

    private val metaClient: OkHttpClient by lazy {
        com.novel.book.app.engine.HttpClient.baseClientBuilder()
            .followSslRedirects(false)
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .callTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    private val downloadClient: OkHttpClient by lazy {
        com.novel.book.app.engine.HttpClient.baseClientBuilder()
            .followSslRedirects(false)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .callTimeout(5, TimeUnit.MINUTES)
            .build()
    }

    private val feed: AppUpdateFeed? by lazy {
        when {
            githubDebug -> AppUpdateFeed(
                "https://api.github.com/repos/$REPOSITORY/releases/tags/$GITHUB_DEBUG_TAG",
                "$REPOSITORY_URL/releases/download",
                metaClient,
                prereleaseTag = GITHUB_DEBUG_TAG,
            )
            testBuild -> AppUpdateFeed("$TEST_ORIGIN/latest.json", TEST_ORIGIN, metaClient)
            githubPreview -> AppUpdateFeed(
                "https://api.github.com/repos/$REPOSITORY/releases/tags/$GITHUB_PREVIEW_TAG",
                "$REPOSITORY_URL/releases/download",
                metaClient,
                prereleaseTag = GITHUB_PREVIEW_TAG,
            )
            context.packageName == "com.novel.book.app" || debugPackage -> AppUpdateFeed(
                "https://api.github.com/repos/$REPOSITORY/releases/latest",
                "$REPOSITORY_URL/releases/download",
                metaClient,
            )
            else -> null
        }
    }

    val lastEtag: String? get() = feed?.lastEtag

    suspend fun check(cachedEtag: String? = null): UpdateCheck = withContext(Dispatchers.IO) {
        feed?.check(versionCode, cachedEtag = cachedEtag) ?: UpdateCheck.UnsupportedBuild
    }

    suspend fun removeInstalledApks() {
        UpdateCacheCleanup.awaitCompletion()
        downloadLock.withLock {
            // Startup already staged obsolete APKs on upgrade. Retain this small retry
            // for leftover files even on a same-version restart.
            withContext(Dispatchers.IO) { deleteInstalledUpdateApks(directory, versionCode) }
        }
    }

    suspend fun storageSize(): Long = withContext(Dispatchers.IO) {
        directory.listFiles().orEmpty().filter { it.isFile && it.extension == "apk" }.sumOf { it.length() }
    }

    suspend fun clearStorage() = withContext(Dispatchers.IO) {
        val remainingApks = directory.listFiles().orEmpty()
            .filter { it.isFile && it.extension == "apk" }
            .filterNot { it.delete() }
        if (remainingApks.isNotEmpty()) {
            throw UpdateFailure("Không thể xóa hết các tệp cập nhật.")
        }
    }

    fun cachedApk(update: AppUpdate): File? = apkFor(update).takeIf { it.isFile }

    private fun apkFor(update: AppUpdate) = File(directory, "${update.versionCode}-${update.sha256}.apk")

    suspend fun download(update: AppUpdate, onProgress: suspend (UpdateDownloadProgress) -> Unit): File =
        downloadLock.withLock { downloadApk(update, onProgress) }

    private suspend fun downloadApk(
        update: AppUpdate,
        onProgress: suspend (UpdateDownloadProgress) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        directory.mkdirs()
        val target = apkFor(update)
        if (target.isFile) {
            onProgress(UpdateDownloadProgress(phase = "Đang kiểm tra APK…"))
            val digest = MessageDigest.getInstance("SHA-256")
            target.inputStream().use { input ->
                val buffer = ByteArray(DOWNLOAD_BUFFER_BYTES)
                while (true) {
                    ensureActive()
                    val count = input.read(buffer)
                    if (count < 0) break
                    digest.update(buffer, 0, count)
                }
            }
            if (digest.hex() == update.sha256) {
                verifyApk(target, update.versionCode)
                pendingDownload()?.takeIf { it.update.versionCode == update.versionCode }?.let(::finishDownload)
                return@withContext target
            }
            target.delete()
        }

        if (testBuild) {
            val request = Request.Builder().url(update.url).build()
            return@withContext downloadClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw UpdateFailure("Không tải được APK (HTTP ${response.code}).")
                response.body.byteStream().use { input -> saveApk(input, update, onProgress) }
            }
        }

        val manager = downloadManager ?: throw UpdateFailure("Thiết bị chưa có trình tải xuống.")
        val pending = pendingDownload()?.takeIf {
            it.update.versionCode == update.versionCode && it.update.sha256 == update.sha256
        } ?: run {
            pendingDownload()?.let(::finishDownload)
            if ((update.size ?: 0L) > MAX_APK_BYTES) throw UpdateFailure("APK vượt kích thước cho phép.")
            val request = DownloadManager.Request(Uri.parse(update.url))
                .setTitle("Tải bản cập nhật NovelBook")
                .setDescription("Phiên bản ${update.tag}")
                .setMimeType("application/octet-stream")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE)
                .setDestinationInExternalFilesDir(
                    context, null, "app-update-${update.versionCode}-${SystemClock.elapsedRealtime()}.part",
                )
            val download = PendingUpdateDownload(manager.enqueue(request), update)
            if (!downloadPreferences.edit().putString("pending", Json.encodeToString(download)).commit()) {
                manager.remove(download.id)
                throw UpdateFailure("Không thể lưu trạng thái tải bản cập nhật.")
            }
            download
        }

        try {
            awaitDownload(manager, pending, onProgress)
            onProgress(UpdateDownloadProgress(update.size ?: 0L, update.size, phase = "Đang kiểm tra APK…"))
            val verified = android.os.ParcelFileDescriptor.AutoCloseInputStream(manager.openDownloadedFile(pending.id))
                .use { input -> saveApk(input, update, onProgress) }
            finishDownload(pending)
            verified
        } catch (cancelled: CancellationException) {
            // The system owns this download. Another UI instance can reattach to it.
            throw cancelled
        } catch (error: Exception) {
            finishDownload(pending)
            throw error
        }
    }

    private suspend fun awaitDownload(
        manager: DownloadManager,
        pending: PendingUpdateDownload,
        onProgress: suspend (UpdateDownloadProgress) -> Unit,
    ) {
        val query = DownloadManager.Query().setFilterById(pending.id)
        val speed = DownloadSpeed()
        while (true) {
            val cursor = manager.query(query) ?: throw UpdateFailure("Không đọc được tiến độ tải bản cập nhật.")
            val progress = cursor.use { row ->
                if (!row.moveToFirst()) throw UpdateFailure("Tác vụ tải đã bị xóa. Hãy tải lại bản cập nhật.")
                val status = row.getInt(row.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                val reason = row.getInt(row.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON))
                val bytes = row.getLong(row.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                val total = row.getLong(row.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
                    .takeIf { it > 0 } ?: pending.update.size
                if (bytes > MAX_APK_BYTES || (total ?: 0L) > MAX_APK_BYTES) {
                    throw UpdateFailure("APK vượt kích thước cho phép.")
                }
                when (status) {
                    DownloadManager.STATUS_SUCCESSFUL -> null
                    DownloadManager.STATUS_FAILED -> throw UpdateFailure(when (reason) {
                        DownloadManager.ERROR_INSUFFICIENT_SPACE -> "Thiết bị không đủ dung lượng để tải APK."
                        DownloadManager.ERROR_DEVICE_NOT_FOUND, DownloadManager.ERROR_FILE_ERROR ->
                            "Không thể ghi APK vào bộ nhớ thiết bị."
                        DownloadManager.ERROR_CANNOT_RESUME -> "Không thể tải tiếp APK. Hãy tải lại bản cập nhật."
                        in 400..599 -> "Không tải được APK (HTTP $reason)."
                        else -> "Tải bản cập nhật thất bại. Hãy thử lại."
                    })
                    DownloadManager.STATUS_RUNNING ->
                        UpdateDownloadProgress(bytes, total, speed.sample(bytes, SystemClock.elapsedRealtime()))
                    else -> UpdateDownloadProgress(bytes, total, phase = when (reason) {
                        DownloadManager.PAUSED_WAITING_FOR_NETWORK -> "Đang chờ kết nối mạng…"
                        DownloadManager.PAUSED_QUEUED_FOR_WIFI -> "Đang chờ Wi-Fi…"
                        DownloadManager.PAUSED_WAITING_TO_RETRY -> "Đang chờ thử tải lại…"
                        else -> "Đang chờ hệ thống bắt đầu tải…"
                    })
                }
            } ?: return
            onProgress(progress)
            delay(PROGRESS_INTERVAL_MS)
        }
    }

    private suspend fun saveApk(
        input: InputStream,
        update: AppUpdate,
        onProgress: suspend (UpdateDownloadProgress) -> Unit,
    ): File = kotlinx.coroutines.coroutineScope {
        val partial = File.createTempFile("novelbook-", ".part.apk", directory)
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            var total = 0L
            var lastReportAt = SystemClock.elapsedRealtime()
            val buffer = ByteArray(DOWNLOAD_BUFFER_BYTES)
            BufferedOutputStream(partial.outputStream(), OUTPUT_BUFFER_BYTES).use { output ->
                while (true) {
                    ensureActive()
                    val count = input.read(buffer)
                    if (count < 0) break
                    total += count
                    if (total > MAX_APK_BYTES) throw UpdateFailure("APK vượt kích thước cho phép.")
                    digest.update(buffer, 0, count)
                    output.write(buffer, 0, count)
                    val now = SystemClock.elapsedRealtime()
                    if (testBuild && now - lastReportAt >= PROGRESS_INTERVAL_MS) {
                        lastReportAt = now
                        onProgress(UpdateDownloadProgress(total, update.size))
                    }
                }
            }
            onProgress(UpdateDownloadProgress(total, update.size, phase = "Đang kiểm tra APK…"))
            if (digest.hex() != update.sha256) throw UpdateFailure("Tệp APK tải về không khớp mã SHA-256.")
            verifyApk(partial, update.versionCode)
            val target = apkFor(update)
            if (!partial.renameTo(target)) throw UpdateFailure("Không thể lưu APK cập nhật.")
            target
        } finally {
            partial.delete()
        }
    }

    private fun MessageDigest.hex(): String = digest().joinToString("") { "%02x".format(it) }

    private fun verifyApk(apk: File, expectedCode: Long) {
        val candidate = packageManager.getPackageArchiveInfo(apk.absolutePath, signingFlags)
            ?: throw UpdateFailure("Tệp tải về không phải APK hợp lệ.")
        if (candidate.packageName != context.packageName ||
            PackageInfoCompat.getLongVersionCode(candidate) != expectedCode ||
            expectedCode <= versionCode
        ) throw UpdateFailure("APK không khớp ứng dụng hoặc phiên bản cập nhật.")

        val releaseSigners = signers(installedWithSignatures)
        if (releaseSigners.isEmpty() || releaseSigners != signers(candidate)) {
            throw UpdateFailure("Chữ ký APK không khớp ứng dụng đang cài.")
        }
        if ((candidate.applicationInfo?.minSdkVersion ?: Int.MAX_VALUE) > Build.VERSION.SDK_INT) {
            throw UpdateFailure("Bản cập nhật yêu cầu Android mới hơn.")
        }
    }

    fun canInstall(): Boolean = packageManager.canRequestPackageInstalls()

    fun allowInstall() {
        context.startActivity(Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.fromParts("package", context.packageName, null),
        ))
    }

    fun install(apk: File) {
        if (!apk.isFile) throw UpdateFailure("APK đã bị xóa. Hãy tải lại bản cập nhật.")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", apk)
        context.startActivity(Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, APK_MIME)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
    }

    @Suppress("DEPRECATION")
    private fun signers(info: PackageInfo): Set<String> {
        val signatures = if (Build.VERSION.SDK_INT >= 28) info.signingInfo?.apkContentsSigners else info.signatures
        return signatures.orEmpty().map { it.toCharsString() }.toSet()
    }

    private companion object {
        val downloadLock = Mutex()

        @Suppress("DEPRECATION")
        val signingFlags = if (Build.VERSION.SDK_INT >= 28) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            PackageManager.GET_SIGNATURES
        }
    }
}

private val cachedApkName = Regex("""([0-9]+)-[a-f0-9]{64}\.apk""")

internal fun isObsoleteUpdateApk(name: String, installedCode: Long): Boolean {
    // The downloaded future APK is a verified <version>-<sha256>.apk. .part.apk
    // files are abandoned process-owned verification copies, NOT resumable
    // DownloadManager downloads (which live in externalFilesDir).
    if (name.endsWith(".part.apk")) return true
    val downloadedCode = cachedApkName.matchEntire(name)?.groupValues?.get(1)?.toLongOrNull()
    return downloadedCode != null && downloadedCode <= installedCode
}

internal fun deleteInstalledUpdateApks(directory: File, installedCode: Long) {
    directory.listFiles().orEmpty().forEach { apk ->
        if (apk.isFile && isObsoleteUpdateApk(apk.name, installedCode)) apk.delete()
    }
}
