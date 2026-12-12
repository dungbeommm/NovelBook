package com.novel.book.app.engine.speech

import com.novel.book.app.presentation.PcmDecoder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.net.URLEncoder

/**
 * Google Translate TTS (gTTS) — mien phi, khong can API key.
 * Dung endpoint translate_tts voi client=tw-ob (khong can token).
 * voice_id: "vi" (tld com) hoac "vi-tld-com.vn" (tld com.vn).
 */
class GttsProvider : TtsProvider {

    private val tldMap = mapOf("vi" to "com", "vi-tld-com.vn" to "com.vn")
    private val ua = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0 Safari/537.36"
    @Volatile var lastError: String? = null
        private set

    override val voiceList: List<JsonObject> = listOf(
        TtsUtil.voice("gtts:vi", "Google Translate \u2014 Ti\u1ebfng Vi\u1ec7t", "FEMALE", "Standard", "vi-VN", "Google TTS (Free)", "gtts", false),
        TtsUtil.voice("gtts:vi-tld-com.vn", "Google TTS \u2014 Ti\u1ebfng Vi\u1ec7t (VN)", "FEMALE", "Standard", "vi-VN", "Google TTS (Free)", "gtts", false),
    )

    override fun isConfigured(): Boolean = true

    override suspend fun synthesize(text: String, voiceId: String, speed: Double, pitch: Double): ByteArray? {
        lastError = null
        val clean = text.trim()
        if (clean.isEmpty()) {
            lastError = "Đoạn văn bản rỗng"
            return null
        }
        val id = voiceId.removePrefix("gtts:")
        val tld = tldMap[id] ?: "com"
        val slow = TtsUtil.clampSpeed(speed) < 0.8
        val ttsSpeed = if (slow) "0.24" else "1"
        val chunks = splitText(clean, 100)
        val total = chunks.size

        return withContext(Dispatchers.IO) {
            val parts = ArrayList<ByteArray>(total)
            for ((idx, chunk) in chunks.withIndex()) {
                currentCoroutineContext().ensureActive()
                val q = URLEncoder.encode(chunk, "UTF-8")
                val url = "https://translate.google.$tld/translate_tts?ie=UTF-8&q=$q&tl=vi&total=$total&idx=$idx" +
                    "&textlen=${chunk.length}&client=tw-ob&ttsspeed=$ttsSpeed&tld=$tld"
                val req = Request.Builder().url(url)
                    .header("User-Agent", ua)
                    .header("Referer", "https://translate.google.$tld/")
                    .build()
                var chunkAudio: ByteArray? = null
                for (attempt in 0..1) {
                    currentCoroutineContext().ensureActive()
                    var retryable = false
                    try {
                        TtsUtil.http.newCall(req).execute().use { resp ->
                            if (!resp.isSuccessful) {
                                lastError = when (resp.code) {
                                    429 -> "Google TTS đang giới hạn tần suất (429)"
                                    else -> "Google TTS lỗi HTTP ${resp.code}"
                                }
                                retryable = resp.code == 429 || resp.code >= 500
                                return@use
                            }
                            val contentType = resp.header("Content-Type").orEmpty().lowercase()
                            if (contentType.contains("text/html")) {
                                lastError = "Google TTS bị chặn captcha"
                                return@withContext null
                            }
                            val body = resp.body?.bytes()
                            if (body != null && body.isNotEmpty()) {
                                chunkAudio = body
                            } else {
                                lastError = "Google TTS trả về âm thanh rỗng"
                            }
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        lastError = e.message?.takeIf { it.isNotBlank() } ?: "Lỗi mạng Google TTS"
                        retryable = true
                    }
                    if (chunkAudio != null) break
                    if (retryable && attempt == 0) delay(500L)
                }
                val resolved = chunkAudio ?: return@withContext null
                parts.add(resolved)
            }
            if (parts.isEmpty()) return@withContext null
            if (parts.size == 1) return@withContext parts[0]

            val pcmOut = ByteArrayOutputStream()
            var sampleRate = 0
            var channels = 0
            for (part in parts) {
                val decoded = PcmDecoder.decode(part, tailSilenceMs = 0)
                if (decoded == null) {
                    lastError = "Không giải mã được âm thanh Google TTS"
                    return@withContext null
                }
                if (sampleRate == 0) {
                    sampleRate = decoded.sampleRate
                    channels = decoded.channels
                } else if (decoded.sampleRate != sampleRate || decoded.channels != channels) {
                    lastError = "Định dạng âm thanh Google TTS không đồng nhất"
                    return@withContext null
                }
                pcmOut.write(decoded.pcm)
            }
            val pcm = pcmOut.toByteArray()
            if (pcm.isEmpty() || sampleRate <= 0 || channels <= 0) {
                lastError = "Google TTS trả về âm thanh rỗng"
                null
            } else {
                pcmBytesToWav(pcm, sampleRate, channels)
            }
        }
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
        writeAscii("RIFF")
        writeInt(36 + dataLength)
        writeAscii("WAVE")
        writeAscii("fmt ")
        writeInt(16)
        writeShort(1)
        writeShort(safeChannels)
        writeInt(sampleRate)
        writeInt(byteRate)
        writeShort(blockAlign)
        writeShort(16)
        writeAscii("data")
        writeInt(dataLength)
        output.write(pcm)
        return output.toByteArray()
    }

    /** Tokenizer don gian: tach theo dau cau, moi doan <= maxLen ky tu. */
    private fun splitText(text: String, maxLen: Int): List<String> {
        if (text.length <= maxLen) return listOf(text)
        val result = ArrayList<String>()
        var remaining = text
        val seps = listOf(". ", ".\n", "! ", "? ", "; ", ", ", " ")
        while (remaining.isNotEmpty()) {
            if (remaining.length <= maxLen) { result.add(remaining.trim()); break }
            var splitAt = -1
            for (sep in seps) {
                val idx = remaining.lastIndexOf(sep, maxLen)
                if (idx > maxLen / 3) { splitAt = idx + sep.length; break }
            }
            if (splitAt < 0) splitAt = maxLen
            result.add(remaining.substring(0, splitAt).trim())
            remaining = remaining.substring(splitAt).trimStart()
        }
        return result.filter { it.isNotEmpty() }
    }
}
