package com.novel.book.app.video

import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Only these controlled messages may reach the video UI. No script text,
 * request URL, header, credential, exception cause or stack is displayed. */
internal enum class VideoFailureKind(val notice: String) {
    SOURCE_DISABLED("Nguồn phim chưa được cài hoặc đã tắt. Kiểm tra Tiện ích mở rộng."),
    SCRIPT_CONFIGURATION("Kiểm tra Cấu hình tiện ích: mã phim có quyền phát, CDN đã được xác nhận và quyền phát. Chỉ sử dụng nguồn có quyền phát."),
    NO_VERIFIED_STREAM("Nguồn không trả luồng HTTPS MP4/HLS tương thích từ máy chủ đã xác nhận. Hãy chọn phim hoặc nguồn hợp lệ khác."),
    NO_EPISODES("Nguồn chưa có danh sách tập cho phim này."),
    SCRIPT_REJECTED("Tiện ích báo không tải được phim hoặc tập này. Kiểm tra cấu hình nguồn hoặc chọn phim hợp lệ khác."),
    SCRIPT_RUNTIME("Tiện ích không thực thi được script video. Kiểm tra phiên bản và cấu hình tiện ích."),
    MALFORMED("Nguồn trả dữ liệu sai định dạng phim, tập hoặc luồng phát. Hãy cập nhật tiện ích hoặc báo tác giả."),
    ADDRESS("Địa chỉ video bị chặn: chỉ chấp nhận HTTPS cổng 443 và máy chủ đã được khai báo trong tiện ích."),
    HEADERS("Nguồn yêu cầu header video không được hỗ trợ. Kiểm tra cấu hình nguồn."),
    REQUEST("Yêu cầu của tiện ích vượt giới hạn hoặc dùng phương thức không được hỗ trợ."),
    REDIRECT("Máy chủ video chuyển hướng không hợp lệ hoặc sang máy chủ không được phép."),
    RESPONSE_TOO_LARGE("Dữ liệu trả về từ nguồn vượt giới hạn cho phép."),
}

internal class VideoFailure(val kind: VideoFailureKind) : IOException("Video failure: ${kind.name}")

/** The JS engine retains a structured Response.error envelope. Classify a
 * small bounded declared string only; never show arbitrary script content. */
internal fun declaredVideoFailure(rawText: String?): VideoFailureKind {
    val text = rawText?.takeIf { it.length <= 4096 }?.let { raw ->
        runCatching {
            val objectValue = Json.parseToJsonElement(raw) as? JsonObject
            val data = objectValue?.get("data") as? JsonPrimitive
            data?.takeIf { it.isString }?.content?.take(512)
        }.getOrNull()
    }?.lowercase(Locale.ROOT).orEmpty()
    return when {
        ("cấu hình" in text && ("quyền phát" in text || "chưa cấu hình" in text ||
            "thiếu cấu hình" in text)) ||
            "missing configuration" in text || "configuration required" in text ->
            VideoFailureKind.SCRIPT_CONFIGURATION
        "api không trả luồng https trực tiếp" in text ||
            "không có luồng được xác nhận" in text || "no verified stream" in text ->
            VideoFailureKind.NO_VERIFIED_STREAM
        "id phim hoặc tập không hợp lệ" in text -> VideoFailureKind.MALFORMED
        "phim chưa có danh sách tập" in text -> VideoFailureKind.NO_EPISODES
        else -> VideoFailureKind.SCRIPT_REJECTED
    }
}

/** Normalize parse failures at the video metadata boundary without changing
 * any of VideoContract's schema or media-policy checks. */
internal inline fun <T> checkedVideoMetadata(block: () -> T): T = try {
    block()
} catch (e: VideoFailure) {
    throw e
} catch (e: UnsupportedVideo) {
    throw e
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    throw VideoFailure(VideoFailureKind.MALFORMED)
}

internal inline fun <T> checkedVideoPolicy(kind: VideoFailureKind, block: () -> T): T = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    // Do not chain raw URL/URI/header exceptions into user-visible errors.
    throw VideoFailure(kind)
}

internal fun videoLoadFailureNotice(error: Exception): String = when (error) {
    is SourceHttp -> "Nguồn trả HTTP ${error.code}."
    is VideoFailure -> error.kind.notice
    is UnsupportedVideo -> "Không có luồng MP4/HLS được hỗ trợ. NovelBook không hỗ trợ DRM."
    is UnknownHostException -> "Không phân giải được tên miền của nguồn (DNS). Kiểm tra kết nối hoặc nguồn."
    is SocketTimeoutException, is TimeoutCancellationException -> "Nguồn chưa phản hồi trong thời gian cho phép. Kiểm tra kết nối hoặc thử lại."
    is IOException -> "Không kết nối được nguồn. Kiểm tra mạng hoặc thử lại."
    else -> "Không xử lý được nguồn video. Kiểm tra phiên bản tiện ích."
}
