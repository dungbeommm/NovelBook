package com.novel.book.app.presentation.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.Lifecycle
import com.novel.book.app.engine.update.AppUpdate
import com.novel.book.app.engine.update.AppUpdates
import com.novel.book.app.engine.update.UpdateCheck
import com.novel.book.app.engine.update.UpdateDownloadProgress
import com.novel.book.app.engine.update.UpdateFailure
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal val LocalAppUpdateState = staticCompositionLocalOf<AppUpdateState> {
    error("App update state is unavailable")
}

internal enum class UpdateFrequency(val label: String, val intervalMs: Long?) {
    OFF("Tắt", null),
    ON_OPEN("Mỗi lần mở ứng dụng", 0L),
    DAILY("Hằng ngày", 24 * 60 * 60 * 1000L),
    WEEKLY("Hằng tuần", 7 * 24 * 60 * 60 * 1000L);

    fun shouldCheck(elapsedMs: Long): Boolean = intervalMs?.let { elapsedMs !in 0 until it } == true
}

private const val CHECK_COOLDOWN_MS = 60_000L

@Stable
internal class AppUpdateState(
    private val context: Context,
    private val scope: CoroutineScope,
    private val lifecycle: Lifecycle,
) {
    private val updater = AppUpdates(context)
    private val prefs by lazy { context.getSharedPreferences("app_updates", Context.MODE_PRIVATE) }
    val versionName = updater.versionName
    val versionCode = updater.versionCode
    private val lastCheckKey = if (updater.githubPreview || updater.githubDebug) "last_check_$versionCode" else "last_check"
    private val etagKey = "etag_$versionCode"
    val revision = updater.revision
    val channelName = when {
        updater.githubDebug -> "Debug OTA"
        updater.debugPackage -> "Debug"
        updater.testBuild -> "Thử nghiệm OTA nội bộ"
        updater.githubPreview -> "Thử nghiệm OTA trên GitHub"
        else -> "Ổn định"
    }
    val releasePage = updater.releasePage
    val canInstallUpdates = updater.canInstallUpdates
    val versionSummary = listOfNotNull(
        "$versionName ($versionCode)",
        channelName,
        revision.take(8).takeIf { it.isNotBlank() }?.let { "Commit $it" },
    ).joinToString(" · ")

    private val defaultFrequency = if (updater.debugPackage) UpdateFrequency.ON_OPEN else UpdateFrequency.DAILY
    private val savedFrequency = scope.async(Dispatchers.IO) {
        val name = prefs.getString("frequency", null)
        UpdateFrequency.entries.firstOrNull { it.name == name } ?: defaultFrequency
    }
    private var frequencyLoaded = false
    var frequency by mutableStateOf(defaultFrequency)
        private set
    var update by mutableStateOf<AppUpdate?>(null)
        private set
    var notice by mutableStateOf<AppUpdate?>(null)
        private set
    var checking by mutableStateOf(false)
        private set
    var downloading by mutableStateOf(false)
        private set
    var progress by mutableStateOf<UpdateDownloadProgress?>(null)
        private set
    var status by mutableStateOf("")
        private set
    var resultSummary by mutableStateOf("Kiểm tra phiên bản mới")
        private set
    var ready by mutableStateOf(false)
        private set
    var storageStatus by mutableStateOf("")
        private set
    var storedBytes by mutableStateOf(0L)
        private set
    private var clearing by mutableStateOf(false)
    private var dismissedCode: Long? = null
    private var lastSuccessCheckElapsedMs: Long = -CHECK_COOLDOWN_MS
    private var inMemoryEtag: String? = null

    private var restoring by mutableStateOf(true)
    val busy: Boolean get() = restoring || checking || downloading || clearing

    init {
        scope.launch {
            val pending = try {
                loadFrequency()
                updater.removeInstalledApks()
                storedBytes = updater.storageSize()
                updater.pendingUpdate()
            } finally {
                restoring = false
            }
            if (pending != null) {
                update = pending
                resultSummary = "Có phiên bản ${pending.tag}"
                transfer(pending, installWhenReady = false)
            } else if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                check(automatic = true)
            }
        }
    }

    private suspend fun loadFrequency() {
        if (frequencyLoaded) return
        val saved = savedFrequency.await()
        if (!frequencyLoaded) {
            frequency = saved
            frequencyLoaded = true
        }
    }

    fun changeFrequency(value: UpdateFrequency) {
        frequencyLoaded = true
        frequency = value
        prefs.edit().putString("frequency", value.name).apply()
        if (value == UpdateFrequency.OFF) notice = null
        else check(automatic = true)
    }

    fun check(automatic: Boolean = false, force: Boolean = false) {
        if (busy) return
        checking = true
        scope.launch {
            try {
                if (automatic) {
                    loadFrequency()
                    val elapsed = withContext(Dispatchers.IO) {
                        System.currentTimeMillis() - prefs.getLong(lastCheckKey, 0)
                    }
                    if (!frequency.shouldCheck(elapsed)) return@launch
                }
                if (!force &&
                    SystemClock.elapsedRealtime() - lastSuccessCheckElapsedMs < CHECK_COOLDOWN_MS
                ) return@launch
                if (!automatic) status = ""
                val cachedEtag = if (force) {
                    null
                } else {
                    inMemoryEtag ?: withContext(Dispatchers.IO) { prefs.getString(etagKey, null) }
                }
                val result = updater.check(cachedEtag = cachedEtag)
                val now = System.currentTimeMillis()
                lastSuccessCheckElapsedMs = SystemClock.elapsedRealtime()
                val newEtag = updater.lastEtag

                val skippedVersion = withContext(Dispatchers.IO) {
                    val editor = prefs.edit().putLong(lastCheckKey, now)
                    when (result) {
                        UpdateCheck.UpToDate -> if (newEtag != null) editor.putString(etagKey, newEtag)
                        is UpdateCheck.Available -> editor.remove(etagKey)
                        else -> Unit
                    }
                    editor.apply()
                    prefs.getLong("skipped_version", 0)
                }

                if (result == UpdateCheck.NotModified) {
                    if (update == null) {
                        resultSummary = "Bạn đang dùng phiên bản mới nhất"
                    }
                } else {
                    inMemoryEtag = newEtag
                    update = (result as? UpdateCheck.Available)?.update
                    ready = update?.let { withContext(Dispatchers.IO) { updater.cachedApk(it) != null } } == true
                    resultSummary = when (result) {
                        UpdateCheck.UpToDate -> "Bạn đang dùng phiên bản mới nhất"
                        UpdateCheck.NotModified -> "Bạn đang dùng phiên bản mới nhất"
                        UpdateCheck.MissingMetadata -> "Chưa có bản phát hành hỗ trợ OTA"
                        UpdateCheck.UnsupportedBuild -> "Bản này chưa hỗ trợ kiểm tra cập nhật"
                        is UpdateCheck.Available -> "Có phiên bản ${result.update.tag}"
                    }
                }
                val available = update
                if (notice?.versionCode != available?.versionCode) notice = null
                if (automatic && available != null && frequency != UpdateFrequency.OFF &&
                    dismissedCode != available.versionCode && skippedVersion != available.versionCode
                ) {
                    notice = available
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                if (!automatic) resultSummary = message(error)
            } finally {
                checking = false
            }
        }
    }

    fun dismissNotice() {
        dismissedCode = notice?.versionCode
        notice = null
    }

    fun skip(available: AppUpdate) {
        scope.launch(Dispatchers.IO) {
            prefs.edit().putLong("skipped_version", available.versionCode).apply()
        }
        notice = null
        status = "Đã tắt nhắc cho phiên bản ${available.tag}."
    }

    fun downloadAndInstall(available: AppUpdate) {
        if (busy || !canInstallUpdates) return
        transfer(available, installWhenReady = true)
    }

    private fun transfer(available: AppUpdate, installWhenReady: Boolean) {
        status = ""
        progress = UpdateDownloadProgress(totalBytes = available.size, phase = "Đang chuẩn bị tải…")
        downloading = true
        scope.launch {
            try {
                val apk = updater.download(available) { value ->
                    withContext(Dispatchers.Main.immediate) { progress = value }
                }
                ready = true
                if (!installWhenReady || !lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                    status = "Đã tải xong bản cập nhật. Bấm Cài đặt để tiếp tục."
                } else if (updater.canInstall()) {
                    updater.install(apk)
                    dismissNotice()
                } else {
                    status = "Cho phép NovelBook cài ứng dụng từ nguồn này, rồi quay lại bấm Cài đặt."
                    updater.allowInstall()
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                status = message(error)
            } finally {
                progress = null
                ready = withContext(Dispatchers.IO) { updater.cachedApk(available) != null }
                storedBytes = updater.storageSize()
                downloading = false
            }
        }
    }

    fun clearStorage() {
        if (busy) return
        clearing = true
        scope.launch {
            try {
                updater.clearStorage()
                storageStatus = "Đã xóa các gói cập nhật đã tải."
            } catch (error: IOException) {
                storageStatus = message(error)
            } finally {
                storedBytes = updater.storageSize()
                ready = update?.let { withContext(Dispatchers.IO) { updater.cachedApk(it) != null } } == true
                clearing = false
            }
        }
    }

    fun copyApkLink(available: AppUpdate) {
        val copied = context.getSystemService(ClipboardManager::class.java)
            ?.let {
                it.setPrimaryClip(ClipData.newPlainText("NovelBook APK", available.url))
                true
            } == true
        status = if (copied) "Đã sao chép liên kết APK." else "Không thể sao chép liên kết APK."
    }

    fun openGitHub(url: String) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: android.content.ActivityNotFoundException) {
            status = "Thiết bị chưa có trình duyệt để mở GitHub."
        }
    }

    private fun message(error: Exception): String = when (error) {
        is UpdateFailure -> error.message.orEmpty()
        is UnknownHostException -> "Không kết nối được máy chủ cập nhật. Hãy kiểm tra mạng."
        is SocketTimeoutException -> "Kết nối cập nhật quá thời gian chờ. Hãy thử lại."
        is SSLException -> "Không thiết lập được kết nối an toàn đến máy chủ cập nhật."
        is IOException -> "Không thể tải hoặc đọc dữ liệu cập nhật. Hãy thử lại."
        else -> "Không thể cập nhật ứng dụng. Hãy thử lại."
    }
}
