package com.novel.book.app.engine.auth

import com.novel.book.app.engine.network.AppDns
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

data class DriveRemoteFile(
    val id: String,
    val name: String,
    val modifiedTime: String,
    val sizeBytes: Long,
)

sealed class DriveUploadResult {
    data class Success(
        val fileId: String,
        val fileName: String,
        val sizeBytes: Long,
    ) : DriveUploadResult()

    data class Error(
        val message: String,
        val isAuthError: Boolean = false,
    ) : DriveUploadResult()
}

sealed class DriveDownloadResult {
    data class Success(
        val fileId: String,
        val fileName: String,
        val jsonPayload: String,
    ) : DriveDownloadResult()

    data object NotFound : DriveDownloadResult()

    data class Error(
        val message: String,
        val isAuthError: Boolean = false,
    ) : DriveDownloadResult()
}

private class DriveHttpException(
    val code: Int,
    override val message: String,
    val insufficientScope: Boolean,
) : IOException(message) {
    val isAuthError: Boolean get() = code == 401 || insufficientScope
    val isRetryable: Boolean get() = code == 429 || code in 500..599
}

/**
 * Client gọi Google Drive REST API v3 (scope `drive.appdata`) bằng OkHttp.
 * - Lưu bản sao lưu trong thư mục ẩn `appDataFolder` của ứng dụng.
 * - Tự thử lại 1 lần khi gặp lỗi mạng tạm thời / HTTP 429 / 5xx.
 * - Tự dọn các bản sao lưu trùng tên cũ hơn nếu từng phát sinh trùng lặp.
 */
object GoogleDriveAppDataClient {
    const val DEFAULT_BACKUP_FILE_NAME = "novelbook_backup.json"
    private const val DRIVE_FILES_URL = "https://www.googleapis.com/drive/v3/files"
    private const val DRIVE_UPLOAD_URL = "https://www.googleapis.com/upload/drive/v3/files"
    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    private const val RETRY_DELAY_MS = 650L

    private val httpClient: OkHttpClient by lazy {
        AppDns.clientBuilder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    internal fun buildListAppDataUrl(fileName: String): String {
        val escapedName = fileName.replace("\\", "\\\\").replace("'", "\\'")
        val q = URLEncoder.encode("name='$escapedName' and trashed=false", "UTF-8")
        val fields = URLEncoder.encode("files(id,name,modifiedTime,size)", "UTF-8")
        return "$DRIVE_FILES_URL?spaces=appDataFolder&q=$q&fields=$fields&orderBy=modifiedTime%20desc&pageSize=10"
    }

    internal fun parseFilesList(jsonText: String): List<DriveRemoteFile> {
        val root = runCatching { JSONObject(jsonText) }.getOrNull() ?: return emptyList()
        val arr = root.optJSONArray("files") ?: JSONArray()
        val out = ArrayList<DriveRemoteFile>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("id").trim()
            if (id.isBlank()) continue
            out += DriveRemoteFile(
                id = id,
                name = o.optString("name", DEFAULT_BACKUP_FILE_NAME),
                modifiedTime = o.optString("modifiedTime", ""),
                sizeBytes = o.optString("size", "0").toLongOrNull() ?: 0L,
            )
        }
        return out
    }

    private fun driveHttpError(code: Int, body: String, action: String): DriveHttpException {
        val missingScope = code == 403 && (
            body.contains("ACCESS_TOKEN_SCOPE_INSUFFICIENT") ||
                body.contains("insufficientPermissions")
            )
        return DriveHttpException(code, friendlyHttpMessage(code, action), missingScope)
    }

    private fun friendlyHttpMessage(code: Int, action: String): String = when (code) {
        401 -> "Phiên Google Drive đã hết hạn. Vui lòng đồng bộ hoặc đăng nhập lại."
        403 -> "Chưa có quyền truy cập Google Drive hoặc Google Drive API chưa được bật."
        404 -> "Không tìm thấy bản sao lưu trên Google Drive."
        429 -> "Google Drive đang giới hạn tần suất. Hãy thử lại sau ít phút."
        in 500..599 -> "Máy chủ Google Drive đang tạm bận (HTTP $code). Hãy thử lại sau."
        else -> "$action thất bại (HTTP $code)."
    }

    private suspend fun <T> executeWithRetry(block: () -> T): T {
        var lastErr: Throwable? = null
        for (attempt in 0..1) {
            try {
                return block()
            } catch (c: CancellationException) {
                throw c
            } catch (e: DriveHttpException) {
                lastErr = e
                if (!e.isRetryable || attempt == 1) throw e
                delay(RETRY_DELAY_MS)
            } catch (e: IOException) {
                lastErr = e
                if (attempt == 1) throw e
                delay(RETRY_DELAY_MS)
            }
        }
        throw lastErr ?: IOException("Lỗi kết nối Google Drive.")
    }

    suspend fun listBackups(
        accessToken: String,
        fileName: String = DEFAULT_BACKUP_FILE_NAME,
    ): Result<List<DriveRemoteFile>> = withContext(Dispatchers.IO) {
        runCatching {
            executeWithRetry {
                val req = Request.Builder()
                    .url(buildListAppDataUrl(fileName))
                    .header("Authorization", "Bearer $accessToken")
                    .get()
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        throw driveHttpError(resp.code, body, "Kiểm tra Google Drive")
                    }
                    parseFilesList(body)
                }
            }
        }.onFailure { err ->
            if (err is CancellationException) throw err
        }
    }

    private fun deleteDuplicateFileQuietly(accessToken: String, fileId: String) {
        runCatching {
            val req = Request.Builder()
                .url("$DRIVE_FILES_URL/$fileId")
                .header("Authorization", "Bearer $accessToken")
                .delete()
                .build()
            httpClient.newCall(req).execute().close()
        }
    }

    suspend fun uploadOrUpdateBackup(
        accessToken: String,
        jsonPayload: String,
        fileName: String = DEFAULT_BACKUP_FILE_NAME,
    ): DriveUploadResult = withContext(Dispatchers.IO) {
        if (jsonPayload.isBlank()) {
            return@withContext DriveUploadResult.Error("Dữ liệu sao lưu trống, không thể tải lên Drive.")
        }

        val existing = listBackups(accessToken, fileName).getOrElse { err ->
            if (err is CancellationException) throw err
            val authErr = err is DriveHttpException && err.isAuthError
            return@withContext DriveUploadResult.Error(
                message = err.message ?: "Không kiểm tra được thư mục appDataFolder trên Google Drive.",
                isAuthError = authErr,
            )
        }

        val bytes = jsonPayload.toByteArray(Charsets.UTF_8).size.toLong()
        val targetId = existing.firstOrNull()?.id

        return@withContext try {
            val uploadedId = executeWithRetry {
                val request = if (targetId != null) {
                    Request.Builder()
                        .url("$DRIVE_UPLOAD_URL/$targetId?uploadType=media&fields=id")
                        .header("Authorization", "Bearer $accessToken")
                        .patch(jsonPayload.toRequestBody(JSON_MEDIA_TYPE))
                        .build()
                } else {
                    val metadataJson = JSONObject()
                        .put("name", fileName)
                        .put("parents", JSONArray().put("appDataFolder"))
                        .toString()
                    val multipart = MultipartBody.Builder()
                        .setType("multipart/related".toMediaType())
                        .addPart(metadataJson.toRequestBody(JSON_MEDIA_TYPE))
                        .addPart(jsonPayload.toRequestBody(JSON_MEDIA_TYPE))
                        .build()
                    Request.Builder()
                        .url("$DRIVE_UPLOAD_URL?uploadType=multipart&fields=id")
                        .header("Authorization", "Bearer $accessToken")
                        .post(multipart)
                        .build()
                }

                httpClient.newCall(request).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        throw driveHttpError(resp.code, body, "Tải lên Drive")
                    }
                    runCatching { JSONObject(body).optString("id") }
                        .getOrDefault("")
                        .ifBlank { targetId.orEmpty() }
                }
            }

            // Clean up any stale duplicate backups beyond the canonical newest file.
            if (existing.size > 1) {
                existing.drop(1).forEach { dup ->
                    if (dup.id != uploadedId) deleteDuplicateFileQuietly(accessToken, dup.id)
                }
            }

            DriveUploadResult.Success(
                fileId = uploadedId,
                fileName = fileName,
                sizeBytes = bytes,
            )
        } catch (c: CancellationException) {
            throw c
        } catch (e: DriveHttpException) {
            DriveUploadResult.Error(message = e.message, isAuthError = e.isAuthError)
        } catch (e: Throwable) {
            DriveUploadResult.Error("Không kết nối được Google Drive: ${e.message ?: "lỗi mạng"}")
        }
    }

    suspend fun downloadLatestBackup(
        accessToken: String,
        fileName: String = DEFAULT_BACKUP_FILE_NAME,
    ): DriveDownloadResult = withContext(Dispatchers.IO) {
        val existing = listBackups(accessToken, fileName).getOrElse { err ->
            if (err is CancellationException) throw err
            val authErr = err is DriveHttpException && err.isAuthError
            return@withContext DriveDownloadResult.Error(
                message = err.message ?: "Không tìm được bản sao lưu trên Google Drive.",
                isAuthError = authErr,
            )
        }
        val latest = existing.firstOrNull() ?: return@withContext DriveDownloadResult.NotFound

        return@withContext try {
            val payload = executeWithRetry {
                val req = Request.Builder()
                    .url("$DRIVE_FILES_URL/${latest.id}?alt=media")
                    .header("Authorization", "Bearer $accessToken")
                    .get()
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        throw driveHttpError(resp.code, body, "Tải xuống Drive")
                    }
                    body
                }
            }
            DriveDownloadResult.Success(
                fileId = latest.id,
                fileName = latest.name,
                jsonPayload = payload,
            )
        } catch (c: CancellationException) {
            throw c
        } catch (e: DriveHttpException) {
            DriveDownloadResult.Error(message = e.message, isAuthError = e.isAuthError)
        } catch (e: Throwable) {
            DriveDownloadResult.Error("Không tải được từ Google Drive: ${e.message ?: "lỗi mạng"}")
        }
    }
}
