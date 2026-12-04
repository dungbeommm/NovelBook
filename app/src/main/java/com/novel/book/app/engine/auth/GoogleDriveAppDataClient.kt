package com.novel.book.app.engine.auth

import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import com.novel.book.app.engine.network.AppDns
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
    ) : DriveDownloadResult()
}

/**
 * Client gọn nhẹ gọi Google Drive REST API v3 (scope `drive.appdata`) bằng OkHttp.
 * Lưu bản sao lưu trong thư mục ẩn `appDataFolder` của ứng dụng trên Drive của người dùng.
 */
object GoogleDriveAppDataClient {
    const val DEFAULT_BACKUP_FILE_NAME = "novelbook_backup.json"
    private const val DRIVE_FILES_URL = "https://www.googleapis.com/drive/v3/files"
    private const val DRIVE_UPLOAD_URL = "https://www.googleapis.com/upload/drive/v3/files"
    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

    private val httpClient: OkHttpClient by lazy {
        AppDns.clientBuilder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    internal fun buildListAppDataUrl(fileName: String): String {
        val escapedName = fileName.replace("'", "\\'")
        val q = URLEncoder.encode("name='$escapedName' and trashed=false", "UTF-8")
        val fields = URLEncoder.encode("files(id,name,modifiedTime,size)", "UTF-8")
        return "$DRIVE_FILES_URL?spaces=appDataFolder&q=$q&fields=$fields&orderBy=modifiedTime%20desc&pageSize=5"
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

    suspend fun listBackups(
        accessToken: String,
        fileName: String = DEFAULT_BACKUP_FILE_NAME,
    ): Result<List<DriveRemoteFile>> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url(buildListAppDataUrl(fileName))
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    error("Drive HTTP ${resp.code}: ${body.take(200)}")
                }
                parseFilesList(body)
            }
        }.onFailure { err ->
            if (err is CancellationException) throw err
        }
    }

    suspend fun uploadOrUpdateBackup(
        accessToken: String,
        jsonPayload: String,
        fileName: String = DEFAULT_BACKUP_FILE_NAME,
    ): DriveUploadResult = withContext(Dispatchers.IO) {
        val existing = listBackups(accessToken, fileName).getOrElse { err ->
            if (err is CancellationException) throw err
            return@withContext DriveUploadResult.Error(
                err.message ?: "Không kiểm tra được thư mục appDataFolder trên Google Drive.",
            )
        }
        val bytes = jsonPayload.toByteArray(Charsets.UTF_8).size.toLong()
        val targetId = existing.firstOrNull()?.id

        return@withContext runCatching {
            val request = if (targetId != null) {
                Request.Builder()
                    .url("$DRIVE_UPLOAD_URL/$targetId?uploadType=media")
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
                    .url("$DRIVE_UPLOAD_URL?uploadType=multipart")
                    .header("Authorization", "Bearer $accessToken")
                    .post(multipart)
                    .build()
            }

            httpClient.newCall(request).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    DriveUploadResult.Error("Tải lên Drive thất bại (HTTP ${resp.code}).")
                } else {
                    val fileId = runCatching { JSONObject(body).optString("id") }
                        .getOrDefault("")
                        .ifBlank { targetId.orEmpty() }
                    DriveUploadResult.Success(
                        fileId = fileId,
                        fileName = fileName,
                        sizeBytes = bytes,
                    )
                }
            }
        }.getOrElse { err ->
            if (err is CancellationException) throw err
            DriveUploadResult.Error("Lỗi tải lên Google Drive: ${err.message ?: "không xác định"}")
        }
    }

    suspend fun downloadLatestBackup(
        accessToken: String,
        fileName: String = DEFAULT_BACKUP_FILE_NAME,
    ): DriveDownloadResult = withContext(Dispatchers.IO) {
        val existing = listBackups(accessToken, fileName).getOrElse { err ->
            if (err is CancellationException) throw err
            return@withContext DriveDownloadResult.Error(
                err.message ?: "Không tìm được bản sao lưu trên Google Drive.",
            )
        }
        val latest = existing.firstOrNull() ?: return@withContext DriveDownloadResult.NotFound

        return@withContext runCatching {
            val req = Request.Builder()
                .url("$DRIVE_FILES_URL/${latest.id}?alt=media")
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    DriveDownloadResult.Error("Tải xuống Drive thất bại (HTTP ${resp.code}).")
                } else {
                    DriveDownloadResult.Success(
                        fileId = latest.id,
                        fileName = latest.name,
                        jsonPayload = body,
                    )
                }
            }
        }.getOrElse { err ->
            if (err is CancellationException) throw err
            DriveDownloadResult.Error("Lỗi tải từ Google Drive: ${err.message ?: "không xác định"}")
        }
    }
}
