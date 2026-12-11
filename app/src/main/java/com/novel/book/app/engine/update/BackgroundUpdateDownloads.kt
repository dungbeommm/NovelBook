package com.novel.book.app.engine.update

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.os.SystemClock
import java.io.IOException
import java.io.InputStream
import java.util.UUID
import kotlinx.coroutines.delay
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

internal const val MAX_UPDATE_BYTES = 256 * 1024 * 1024L

internal class UpdateFailure(message: String) : IOException(message)

internal data class UpdateDownloadProgress(
    val bytes: Long = 0,
    val totalBytes: Long? = null,
    val bytesPerSecond: Long? = null,
    val phase: String? = null,
) {
    val fraction: Float? get() = totalBytes?.let { (bytes.toDouble() / it).coerceIn(0.0, 1.0).toFloat() }
}

@Serializable
internal data class PendingUpdateDownload(val id: Long, val update: AppUpdate)

internal class BackgroundUpdateDownloads(private val context: Context) {
    private val prefs = context.getSharedPreferences("app_updates", Context.MODE_PRIVATE)

    private fun manager() = context.getSystemService(DownloadManager::class.java)
        ?: throw UpdateFailure("Thiết bị không có trình quản lý tải xuống.")

    fun pending(): PendingUpdateDownload? = prefs.getString("pending_download", null)?.let { json ->
        runCatching { Json.decodeFromString<PendingUpdateDownload>(json) }.getOrNull()
    }

    fun enqueue(update: AppUpdate): PendingUpdateDownload {
        if ((update.size ?: 0) > MAX_UPDATE_BYTES) throw UpdateFailure("APK vượt kích thước cho phép.")
        val service = manager()
        val request = DownloadManager.Request(Uri.parse(update.url))
            .setTitle("Tải bản cập nhật NovelBook")
            .setDescription(update.tag)
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE)
            .setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, "update-${UUID.randomUUID()}.part")
        val id = service.enqueue(request)
        if (id < 0) throw UpdateFailure("Không thể bắt đầu tải bản cập nhật.")
        val pending = PendingUpdateDownload(id, update)
        if (!prefs.edit().putString("pending_download", Json.encodeToString(PendingUpdateDownload.serializer(), pending)).commit()) {
            service.remove(id)
            throw UpdateFailure("Không thể lưu lượt tải. Hãy thử lại.")
        }
        return pending
    }

    fun remove(download: PendingUpdateDownload) {
        manager().remove(download.id)
        prefs.edit().remove("pending_download").commit()
    }

    fun open(download: PendingUpdateDownload): InputStream =
        android.os.ParcelFileDescriptor.AutoCloseInputStream(manager().openDownloadedFile(download.id))

    suspend fun await(download: PendingUpdateDownload, report: suspend (UpdateDownloadProgress) -> Unit) {
        val service = manager()
        val query = DownloadManager.Query().setFilterById(download.id)
        val speed = DownloadSpeed()
        while (true) {
            val state = service.query(query)?.use { cursor ->
                if (!cursor.moveToFirst()) return@use null
                val status = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                val reason = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON))
                val bytes = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                    .coerceAtLeast(0)
                val total = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
                    .takeIf { it > 0 } ?: download.update.size
                DownloadSnapshot(status, reason, bytes, total)
            } ?: throw UpdateFailure("Android đã xóa hoặc hủy lượt tải. Hãy bấm tải lại.")
            if (state.bytes > MAX_UPDATE_BYTES || (state.total ?: 0) > MAX_UPDATE_BYTES) {
                throw UpdateFailure("APK vượt kích thước cho phép.")
            }

            when (state.status) {
                DownloadManager.STATUS_SUCCESSFUL -> {
                    report(UpdateDownloadProgress(state.bytes, state.total, phase = "Đang kiểm tra APK…"))
                    return
                }
                DownloadManager.STATUS_FAILED -> throw UpdateFailure(downloadError(state.reason))
                DownloadManager.STATUS_RUNNING -> report(
                    UpdateDownloadProgress(state.bytes, state.total, speed.sample(state.bytes, SystemClock.elapsedRealtime())),
                )
                else -> {
                    speed.reset()
                    val message = when (state.reason) {
                        DownloadManager.PAUSED_WAITING_FOR_NETWORK -> "Đang chờ kết nối mạng…"
                        DownloadManager.PAUSED_QUEUED_FOR_WIFI -> "Đang chờ Wi-Fi…"
                        DownloadManager.PAUSED_WAITING_TO_RETRY -> "Kết nối bị gián đoạn, Android sẽ thử lại…"
                        else -> "Đang chờ Android bắt đầu tải…"
                    }
                    report(UpdateDownloadProgress(state.bytes, state.total, phase = message))
                }
            }
            delay(500)
        }
    }
}

private data class DownloadSnapshot(val status: Int, val reason: Int, val bytes: Long, val total: Long?)

private fun downloadError(reason: Int): String = when (reason) {
    DownloadManager.ERROR_INSUFFICIENT_SPACE -> "Không đủ bộ nhớ để tải APK. Hãy giải phóng dung lượng rồi thử lại."
    DownloadManager.ERROR_DEVICE_NOT_FOUND -> "Thiết bị lưu trữ không khả dụng. Hãy thử lại."
    DownloadManager.ERROR_FILE_ERROR, DownloadManager.ERROR_FILE_ALREADY_EXISTS ->
        "Không thể ghi tệp APK vào bộ nhớ. Hãy thử lại."
    DownloadManager.ERROR_CANNOT_RESUME -> "Không thể tiếp tục lượt tải bị gián đoạn. Hãy bấm tải lại."
    DownloadManager.ERROR_TOO_MANY_REDIRECTS -> "Máy chủ chuyển hướng tải xuống quá nhiều lần. Hãy thử lại."
    DownloadManager.ERROR_HTTP_DATA_ERROR -> "Mất kết nối khi tải APK. Hãy kiểm tra mạng rồi thử lại."
    DownloadManager.ERROR_UNHANDLED_HTTP_CODE -> "Máy chủ trả về phản hồi tải xuống không hợp lệ."
    401, 403 -> "Máy chủ từ chối tải APK (HTTP $reason)."
    404, 410 -> "Không tìm thấy APK trên máy chủ (HTTP $reason)."
    429 -> "Máy chủ giới hạn số lượt tải (HTTP 429). Hãy thử lại sau."
    in 500..599 -> "Máy chủ tải xuống gặp lỗi (HTTP $reason). Hãy thử lại sau."
    in 400..499 -> "Không thể tải APK (HTTP $reason)."
    else -> "Android không thể tải APK. Hãy kiểm tra kết nối và thử lại."
}

internal class DownloadSpeed {
    private val samples = ArrayDeque<Pair<Long, Long>>()

    fun reset() = samples.clear()

    fun sample(bytes: Long, timeMs: Long): Long? {
        if (samples.lastOrNull()?.second?.let { bytes < it } == true) reset()
        samples.addLast(timeMs to bytes)
        while (samples.size > 1 && timeMs - samples.first().first > 2_000) samples.removeFirst()
        val (start, baseline) = samples.first()
        val elapsed = timeMs - start
        return if (elapsed < 750) null else ((bytes - baseline) * 1_000.0 / elapsed).toLong()
    }
}
