package com.novel.book.app.engine.speech

import com.novel.book.app.presentation.PcmDecoder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.FormBody
import okhttp3.Request
import java.io.ByteArrayOutputStream

/** Zalo AI Vietnamese TTS implemented from the public extension protocol. */
class ZaloTtsProvider(private val apiKey: String) : TtsProvider {
    private val cleanKey = apiKey.trim()
    private val voices = linkedMapOf(
        "1" to Pair("Zalo — Nữ miền Nam", "FEMALE"),
        "2" to Pair("Zalo — Nữ miền Bắc", "FEMALE"),
        "3" to Pair("Zalo — Nam miền Nam", "MALE"),
        "4" to Pair("Zalo — Nam miền Bắc", "MALE"),
    )
    private val json = Json { ignoreUnknownKeys = true }
    @Volatile var lastError: String? = null
        private set

    override val voiceList: List<JsonObject> = voices.map { (id, info) ->
        TtsUtil.voice("zalo:$id", info.first, info.second, "Zalo AI", "vi-VN", "Zalo AI TTS", "zalo", true)
    }
    override fun isConfigured(): Boolean = cleanKey.isNotBlank()

    override suspend fun synthesize(text: String, voiceId: String, speed: Double, pitch: Double): ByteArray? =
        withContext(Dispatchers.IO) {
            lastError = null
            if (!isConfigured()) {
                lastError = "Chưa cấu hình API key Zalo AI"
                return@withContext null
            }
            val id = voiceId.removePrefix("zalo:")
            if (id !in voices) {
                lastError = "Giọng Zalo không hỗ trợ: $voiceId"
                return@withContext null
            }
            val clean = text.trim()
            if (clean.isEmpty()) {
                lastError = "Đoạn văn bản rỗng"
                return@withContext null
            }
            val chunks = splitText(clean, 500)
            val parts = ArrayList<ByteArray>(chunks.size)
            for (chunk in chunks) {
                currentCoroutineContext().ensureActive()
                val audio = synthesizeChunk(chunk, id, speed) ?: return@withContext null
                parts.add(audio)
            }
            if (parts.size == 1) return@withContext parts[0]

            val pcmOut = ByteArrayOutputStream()
            var sampleRate = 0
            var channels = 0
            for (part in parts) {
                val decoded = PcmDecoder.decode(part, tailSilenceMs = 0)
                if (decoded == null) {
                    lastError = "Không giải mã được âm thanh Zalo AI"
                    return@withContext null
                }
                if (sampleRate == 0) {
                    sampleRate = decoded.sampleRate
                    channels = decoded.channels
                } else if (decoded.sampleRate != sampleRate || decoded.channels != channels) {
                    lastError = "Định dạng âm thanh Zalo AI không đồng nhất"
                    return@withContext null
                }
                pcmOut.write(decoded.pcm)
            }
            val pcm = pcmOut.toByteArray()
            if (pcm.isEmpty() || sampleRate <= 0 || channels <= 0) {
                lastError = "Zalo AI trả về âm thanh rỗng"
                null
            } else {
                pcmBytesToWav(pcm, sampleRate, channels)
            }
        }

    private suspend fun synthesizeChunk(clean: String, id: String, speed: Double): ByteArray? {
        try {
            val apiSpeed = (((TtsUtil.clampSpeed(speed) - 1.0) * 2.0).toInt()).coerceIn(-3, 3)
            val body = FormBody.Builder()
                .add("input", clean).add("encode_type", "mp3")
                .add("speed", apiSpeed.toString()).add("speaker_id", id).build()
            val req = Request.Builder().url("https://api.zalo.ai/v1/tts/synthesize")
                .post(body).header("apikey", cleanKey).build()
            val audioUrl = TtsUtil.http.newCall(req).execute().use { r ->
                val raw = r.body?.string().orEmpty()
                if (!r.isSuccessful) {
                    lastError = when (r.code) {
                        401, 403 -> "API key Zalo AI không hợp lệ hoặc bị từ chối"
                        429 -> "Zalo AI đang giới hạn tần suất"
                        else -> "Zalo AI lỗi HTTP ${r.code}"
                    }
                    return null
                }
                val obj = json.parseToJsonElement(raw).jsonObject
                val code = obj["error_code"]?.jsonPrimitive?.intOrNull ?: -1
                if (code != 0) {
                    val msg = obj["error_message"]?.jsonPrimitive?.contentOrNull
                    lastError = msg?.takeIf { it.isNotBlank() } ?: "Zalo AI từ chối (mã $code)"
                    return null
                }
                obj["data"]?.jsonObject?.get("url")?.jsonPrimitive?.contentOrNull
            }
            if (audioUrl.isNullOrBlank()) {
                if (lastError == null) lastError = "Zalo AI không trả URL âm thanh"
                return null
            }
            repeat(5) { attempt ->
                currentCoroutineContext().ensureActive()
                if (attempt > 0) delay(700L * attempt)
                val get = Request.Builder().url(audioUrl).build()
                TtsUtil.http.newCall(get).execute().use { r ->
                    if (r.isSuccessful) {
                        val contentType = r.header("Content-Type").orEmpty().lowercase()
                        if (!contentType.contains("text/html") && !contentType.contains("application/json")) {
                            r.body?.bytes()?.takeIf { it.isNotEmpty() }?.let { return it }
                        }
                    }
                }
            }
            lastError = "Không tải được tệp âm thanh Zalo AI"
            return null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            lastError = e.message?.takeIf { it.isNotBlank() } ?: "Lỗi kết nối Zalo AI"
            return null
        }
    }

    private fun splitText(text: String, maxLen: Int): List<String> {
        if (text.length <= maxLen) return listOf(text)
        val result = ArrayList<String>()
        var remaining = text
        val seps = listOf(". ", ".\n", "! ", "? ", "; ", ", ", " ")
        while (remaining.isNotEmpty()) {
            if (remaining.length <= maxLen) {
                result.add(remaining.trim())
                break
            }
            var splitAt = -1
            for (sep in seps) {
                val idx = remaining.lastIndexOf(sep, maxLen)
                if (idx > maxLen / 3) {
                    splitAt = idx + sep.length
                    break
                }
            }
            if (splitAt < 0) splitAt = maxLen
            result.add(remaining.substring(0, splitAt).trim())
            remaining = remaining.substring(splitAt).trimStart()
        }
        return result.filter { it.isNotEmpty() }
    }

    private fun pcmBytesToWav(pcm: ByteArray, sampleRate: Int, channels: Int): ByteArray {
        val safeChannels = channels.coerceIn(1, 2)
        val blockAlign = safeChannels * 2
        val byteRate = sampleRate * blockAlign
        val dataLength = pcm.size
        val output = ByteArrayOutputStream(dataLength + 44)
        fun writeAscii(value: String) = output.write(value.toByteArray(Charsets.US_ASCII))
        fun writeInt(value: Int) {
            output.write(value and 0xff)
            output.write((value ushr 8) and 0xff)
            output.write((value ushr 16) and 0xff)
            output.write((value ushr 24) and 0xff)
        }
        fun writeShort(value: Int) {
            output.write(value and 0xff)
            output.write((value ushr 8) and 0xff)
        }
        writeAscii("RIFF"); writeInt(36 + dataLength); writeAscii("WAVE")
        writeAscii("fmt "); writeInt(16); writeShort(1); writeShort(safeChannels)
        writeInt(sampleRate); writeInt(byteRate); writeShort(blockAlign); writeShort(16)
        writeAscii("data"); writeInt(dataLength); output.write(pcm)
        return output.toByteArray()
    }
}
