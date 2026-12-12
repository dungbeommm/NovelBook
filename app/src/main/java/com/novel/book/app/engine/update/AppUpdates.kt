package com.novel.book.app.engine.update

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
import java.io.BufferedOutputStream
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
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
private val DEBUG_RELEASE_TAG = Regex("""v0\.0-debug-([0-9]+)""")
private val RELEASE_TAG_PATTERN = Regex("v[0-9][A-Za-z0-9._-]*")
private val SHA256_HEX_PATTERN = Regex("[a-f0-9]{64}")
private const val GITHUB_PREVIEW_PACKAGE = "com.novel.book.app.otapreview"
private const val TEST_ORIGIN = "http://127.0.0.1:8765"
private const val APK_MIME = "application/vnd.android.package-archive"
private const val DOWNLOAD_BUFFER_BYTES = 128 * 1024
private const val OUTPUT_BUFFER_BYTES = 256 * 1024
private const val PROGRESS_INTERVAL_MS = 500L

internal class AppUpdateFeed(
    private val releaseUrl: String,
    private val assetBaseUrl: String,
    private val client: OkHttpClient,
    private val prereleaseTag: String? = null,
    private val debugChannel: Boolean = false,
) {
    @Volatile
    var lastEtag: String? = null
        private set

    fun check(installedCode: Long, cachedEtag: String? = null): UpdateCheck {
        val fetched = readJson(releaseUrl, etag = cachedEtag) ?: return UpdateCheck.NotModified
        val release = if (debugChannel) {
            val candidates = fetched as? JsonArray
                ?: throw IOException("Danh sách bản debug không hợp lệ.")
            candidates.mapNotNull { candidate ->
                val item = candidate as? JsonObject ?: return@mapNotNull null
                val tag = item.text("tag_name") ?: return@mapNotNull null
                val code = debugVersionCode(tag) ?: return@mapNotNull null
                val assets = releaseAssets(item)
                if (item.text("draft") == "true" || item.text("prerelease") != "true" ||
                    "update.json" !in assets || "NovelBook-$tag.apk" !in assets
                ) null else code to item
            }.maxByOrNull { it.first }?.second ?: return UpdateCheck.MissingMetadata
        } else {
            fetched as? JsonObject ?: throw IOException("Thông tin cập nhật không hợp lệ.")
        }
        val isPrerelease = release.text("prerelease") == "true"
        if (release.text("draft") == "true" || isPrerelease != (prereleaseTag != null || debugChannel)) {
            return UpdateCheck.UpToDate
        }
        val tag = release.text("tag_name")?.takeIf { RELEASE_TAG_PATTERN.matches(it) }
            ?: throw IOException("Phiên bản phát hành không hợp lệ.")
        if (prereleaseTag != null && tag != prereleaseTag) return UpdateCheck.UpToDate
        val assets = releaseAssets(release)
        if ("update.json" !in assets) return UpdateCheck.MissingMetadata

        val debugCode = if (debugChannel) debugVersionCode(tag) else null
        if (debugCode != null && debugCode <= installedCode) return UpdateCheck.UpToDate
        val metadata = readJson("$assetBaseUrl/$tag/update.json") as? JsonObject
            ?: throw IOException("Thông tin cập nhật không hợp lệ.")
        val versionCode = (metadata["versionCode"] as? JsonPrimitive)?.longOrNull
            ?.takeIf { it > 0 } ?: throw IOException("Mã phiên bản không hợp lệ.")
        if (debugCode != null && versionCode != debugCode) throw IOException("Mã phiên bản debug không khớp.")
        if (versionCode <= installedCode) return UpdateCheck.UpToDate

        val apk = "NovelBook-$tag.apk"
        val sha256 = metadata.text("sha256")?.lowercase()
            ?.takeIf { SHA256_HEX_PATTERN.matches(it) }
        if (metadata.text("apk") != apk || apk !in assets || sha256 == null) {
            throw IOException("Thông tin APK cập nhật không hợp lệ.")
        }
        return UpdateCheck.Available(
            AppUpdate(
                tag = tag,
                notes = release.text("body").orEmpty(),
                versionCode = versionCode,
                url = "$assetBaseUrl/$tag/$apk",
                sha256 = sha256,
                size = (assets[apk]?.get("size") as? JsonPrimitive)?.longOrNull?.takeIf { it > 0 },
                publishedAt = release.text("published_at"),
                releaseUrl = if (assetBaseUrl.startsWith("$REPOSITORY_URL/")) REPOSITORY_URL else null,
            ),
        )
    }

    private fun debugVersionCode(tag: String): Long? =
        DEBUG_RELEASE_TAG.matchEntire(tag)?.groupValues?.get(1)?.toLongOrNull()

    private fun releaseAssets(release: JsonObject): Map<String?, JsonObject> =
        (release["assets"] as? JsonArray).orEmpty()
            .mapNotNull { it as? JsonObject }
            .associateBy { it.text("name") }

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
            if (!response.isSuccessful) throw IOException("Máy chủ cập nhật trả về lỗi HTTP ${response.code}.")
            if (url == releaseUrl) {
                lastEtag = response.header("ETag")?.takeIf { it.isNotBlank() }
            }
            val source = response.body.source()
            val maxBytes = if (debugChannel && url == releaseUrl) 512 * 1024L else 256 * 1024L
            if (source.request(maxBytes + 1)) throw IOException("Thông tin cập nhật quá lớn.")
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
    val releasePage: String = "$REPOSITORY_URL/releases"
    val githubPreview = context.packageName == GITHUB_PREVIEW_PACKAGE
    val testBuild: Boolean = context.packageName == "com.novel.book.app.ota.ui"
    private val directory = File(context.cacheDir, "app-updates")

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
                "https://api.github.com/repos/$REPOSITORY/releases?per_page=30",
                "$REPOSITORY_URL/releases/download",
                metaClient,
                debugChannel = true,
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

    suspend fun removeInstalledApks() = withContext(Dispatchers.IO) {
        deleteInstalledUpdateApks(directory, versionCode)
    }

    suspend fun storageSize(): Long = withContext(Dispatchers.IO) {
        directory.listFiles().orEmpty().filter { it.isFile && it.extension == "apk" }.sumOf { it.length() }
    }

    suspend fun clearStorage() = withContext(Dispatchers.IO) {
        val remainingApks = directory.listFiles().orEmpty()
            .filter { it.isFile && it.extension == "apk" }
            .filterNot { it.delete() }
        if (remainingApks.isNotEmpty()) {
            throw IOException("Không thể xóa hết các tệp cập nhật.")
        }
    }

    fun cachedApk(update: AppUpdate): File? = apkFor(update).takeIf { it.isFile }

    private fun apkFor(update: AppUpdate) = File(directory, "${update.versionCode}-${update.sha256}.apk")

    suspend fun download(update: AppUpdate, onProgress: suspend (UpdateDownloadProgress) -> Unit): File = withContext(Dispatchers.IO) {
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
                return@withContext target
            }
            target.delete()
        }

        val partial = File.createTempFile("novelbook-", ".part.apk", directory)
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            val request = Request.Builder().url(update.url).build()
            downloadClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw IOException("Không tải được APK (HTTP ${response.code}).")
                val length = response.body.contentLength().takeIf { it > 0 } ?: update.size
                var total = 0L
                var lastReportAt = SystemClock.elapsedRealtime()
                val speed = DownloadSpeed()
                speed.sample(0L, lastReportAt)
                BufferedOutputStream(partial.outputStream(), OUTPUT_BUFFER_BYTES).use { output ->
                    response.body.byteStream().use { input ->
                        val buffer = ByteArray(DOWNLOAD_BUFFER_BYTES)
                        while (true) {
                            ensureActive()
                            val count = input.read(buffer)
                            if (count < 0) break
                            total += count
                            if (total > 256 * 1024 * 1024L) throw IOException("APK vượt kích thước cho phép.")
                            digest.update(buffer, 0, count)
                            output.write(buffer, 0, count)
                            val now = SystemClock.elapsedRealtime()
                            if (now - lastReportAt >= PROGRESS_INTERVAL_MS) {
                                lastReportAt = now
                                onProgress(UpdateDownloadProgress(total, length, speed.sample(total, now)))
                            }
                        }
                    }
                    output.flush()
                }
                onProgress(UpdateDownloadProgress(total, length, phase = "Đang kiểm tra APK…"))
            }
            if (digest.hex() != update.sha256) {
                throw IOException("Tệp APK tải về không khớp mã SHA-256.")
            }
            verifyApk(partial, update.versionCode)
            if (!partial.renameTo(target)) throw IOException("Không thể lưu APK cập nhật.")
            target
        } finally {
            partial.delete()
        }
    }

    private fun MessageDigest.hex(): String = digest().joinToString("") { "%02x".format(it) }

    private fun verifyApk(apk: File, expectedCode: Long) {
        val candidate = packageManager.getPackageArchiveInfo(apk.absolutePath, signingFlags)
            ?: throw IOException("Tệp tải về không phải APK hợp lệ.")
        if (candidate.packageName != context.packageName ||
            PackageInfoCompat.getLongVersionCode(candidate) != expectedCode ||
            expectedCode <= versionCode
        ) throw IOException("APK không khớp ứng dụng hoặc phiên bản cập nhật.")

        val releaseSigners = signers(installedWithSignatures)
        if (releaseSigners.isEmpty() || releaseSigners != signers(candidate)) {
            throw IOException("Chữ ký APK không khớp ứng dụng đang cài.")
        }
        if ((candidate.applicationInfo?.minSdkVersion ?: Int.MAX_VALUE) > Build.VERSION.SDK_INT) {
            throw IOException("Bản cập nhật yêu cầu Android mới hơn.")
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
        if (!apk.isFile) throw IOException("APK đã bị xóa. Hãy tải lại bản cập nhật.")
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
        @Suppress("DEPRECATION")
        val signingFlags = if (Build.VERSION.SDK_INT >= 28) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            PackageManager.GET_SIGNATURES
        }
    }
}

private val cachedApkName = Regex("""([0-9]+)-[a-f0-9]{64}\.apk""")

internal fun deleteInstalledUpdateApks(directory: File, installedCode: Long) {
    directory.listFiles().orEmpty().forEach { apk ->
        if (!apk.isFile) return@forEach
        if (apk.name.endsWith(".part.apk")) {
            apk.delete()
            return@forEach
        }
        val downloadedCode = cachedApkName.matchEntire(apk.name)?.groupValues?.get(1)?.toLongOrNull()
        if (downloadedCode != null && downloadedCode <= installedCode) apk.delete()
    }
}
