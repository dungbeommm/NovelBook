package com.novel.book.app.presentation

import android.media.MediaDataSource
import java.util.LinkedHashMap

/** In-memory compressed-audio source used by MediaExtractor (API 23+). */
class ByteArrayMediaDataSource(private val data: ByteArray) : MediaDataSource() {
    override fun readAt(position: Long, buffer: ByteArray, offset: Int, size: Int): Int {
        if (position < 0L) return -1
        if (size <= 0) return 0
        if (position >= data.size) return -1
        val end = minOf(data.size.toLong(), position + size).toInt()
        val count = end - position.toInt()
        if (count <= 0) return -1
        System.arraycopy(data, position.toInt(), buffer, offset, count)
        return count
    }

    override fun getSize(): Long = data.size.toLong()
    override fun close() {}
}

/** LRU cache bounded by total bytes, not entry count. */
class LruByteCache(private val maxBytes: Long = 10L * 1024L * 1024L) {
    private val map = LinkedHashMap<String, ByteArray>(16, 0.75f, true)
    private var bytes = 0L

    @Synchronized fun get(key: String): ByteArray? = map[key]
    @Synchronized fun remove(key: String) {
        bytes -= map.remove(key)?.size ?: 0
    }
    @Synchronized fun put(key: String, value: ByteArray) {
        bytes -= map.put(key, value)?.size ?: 0
        bytes += value.size
        evictToLocked(maxBytes)
    }
    @Synchronized fun trimTo(targetBytes: Long) {
        if (targetBytes <= 0L) {
            clear()
            return
        }
        evictToLocked(targetBytes)
    }
    private fun evictToLocked(limit: Long) {
        val iterator = map.entries.iterator()
        while (bytes > limit && map.size > 1 && iterator.hasNext()) {
            val entry = iterator.next()
            bytes -= entry.value.size
            iterator.remove()
        }
    }
    @Synchronized fun clear() { map.clear(); bytes = 0L }
}

/** PCM cache dùng lại kết quả MediaCodec khi seek, đổi tốc độ hoặc quay lại câu. */
class LruPcmCache(private val maxBytes: Long = 16L * 1024L * 1024L) {
    private val map = LinkedHashMap<String, DecodedPcm>(16, 0.75f, true)
    private var bytes = 0L

    @Synchronized fun get(key: String): DecodedPcm? = map[key]
    @Synchronized fun remove(key: String) {
        bytes -= map.remove(key)?.pcm?.size ?: 0
    }
    @Synchronized fun put(key: String, value: DecodedPcm) {
        bytes -= map.put(key, value)?.pcm?.size ?: 0
        bytes += value.pcm.size
        evictToLocked(maxBytes)
    }
    @Synchronized fun trimTo(targetBytes: Long) {
        if (targetBytes <= 0L) {
            clear()
            return
        }
        evictToLocked(targetBytes)
    }
    private fun evictToLocked(limit: Long) {
        val iterator = map.entries.iterator()
        while (bytes > limit && map.size > 1 && iterator.hasNext()) {
            val entry = iterator.next()
            bytes -= entry.value.pcm.size
            iterator.remove()
        }
    }
    @Synchronized fun clear() { map.clear(); bytes = 0L }
}

/** Pauses applied after a synthesized sentence or a long sentence fragment. */
internal object SpeechAudioPolicy {
    const val MAX_CHUNK = 280

    private val CLOSING_CHARS = charArrayOf('"', '\'', '”', '’', '»', ')', ']', '}', '」', '』', '】')

    const val PAUSE_COMMA_MS = 250        // 0.25s: dau phay (,)
    const val PAUSE_OTHER_MS = 450        // 0.45s: dau cham (.) va toan bo dau khac
    const val PAUSE_PARAGRAPH_MS = 600    // 0.60s: xuong dong (ngat doan)

    // Voice1 (Halazy): doc lien mach doan dai, model da tu nghi o dau cau
    // (dau cham doc nhu cham phay) nen nghi duoi phai ngan, tranh nghi hai lan.
    // Tong chuyen cau muc tieu ~0.35-0.45s nhu ban tool HF da duyet.
    const val VOICE1_MAX_CHUNK = 600 // vua phai: chuoi phoneme qua dai lam giong mo
    const val VOICE1_FIRST_CHUNK = 300
    const val VOICE1_PAUSE_COMMA_MS = 120
    const val VOICE1_PAUSE_OTHER_MS = 200
    const val VOICE1_PAUSE_PARAGRAPH_MS = 300

    fun isVoice1(voiceId: String?): Boolean {
        if (voiceId.isNullOrBlank()) return false
        val parts = voiceId.split(':')
        return parts.any { it.equals("voice1", ignoreCase = true) }
    }

    fun tailSilenceMs(
        text: String,
        isParagraphEnd: Boolean = false,
        voiceId: String? = null,
    ): Int {
        val voice1 = isVoice1(voiceId)
        if (isParagraphEnd) {
            return if (voice1) VOICE1_PAUSE_PARAGRAPH_MS else PAUSE_PARAGRAPH_MS
        }
        val trimmed = text.trimEnd().trimEnd(*CLOSING_CHARS).trimEnd()
        if (trimmed.isEmpty()) {
            return if (voice1) VOICE1_PAUSE_OTHER_MS else PAUSE_OTHER_MS
        }
        return when (trimmed.last()) {
            ',', '，' -> if (voice1) VOICE1_PAUSE_COMMA_MS else PAUSE_COMMA_MS
            else -> if (voice1) VOICE1_PAUSE_OTHER_MS else PAUSE_OTHER_MS
        }
    }

    /**
     * Xac dinh cac chi so cau ket thuc doan (theo sau boi ky tu xuong dong trong
     * noi dung goc) de chen khoang nghi het doan (2 - 3 giay).
     */
    fun paragraphEndIndices(content: String, chunks: List<String>): Set<Int> {
        if (content.isEmpty() || chunks.isEmpty()) return emptySet()
        val result = HashSet<Int>()
        var cursor = 0
        val len = content.length
        for (i in chunks.indices) {
            val chunk = chunks[i]
            if (chunk.isEmpty()) continue
            val pos = content.indexOf(chunk, cursor)
            if (pos < 0) continue
            var after = pos + chunk.length
            cursor = after
            while (after < len && (content[after] == ' ' || content[after] == '\t')) after++
            if (after < len && (content[after] == '\n' || content[after] == '\r')) {
                result.add(i)
            }
        }
        return result
    }

    fun isFirstChunkParagraphEnd(content: String, firstChunk: String): Boolean {
        if (content.isEmpty() || firstChunk.isEmpty()) return false
        return 0 in paragraphEndIndices(content, listOf(firstChunk))
    }
}

fun splitIntoChunks(
    text: String,
    firstOnly: Boolean = false,
    voiceId: String? = null,
    onStart: ((Int) -> Unit)? = null,
): List<String> {
    val policy = com.novel.book.app.engine.speech.TtsManager.ttsPolicyForVoice(voiceId)
    val voice1 = SpeechAudioPolicy.isVoice1(voiceId)
    val maxChunk = if (voice1) {
        SpeechAudioPolicy.VOICE1_MAX_CHUNK
    } else {
        policy?.maxLength?.takeIf { it > 0 } ?: SpeechAudioPolicy.MAX_CHUNK
    }
    // Voice1: gop nhieu cau thanh mot doan dai doc lien mach, khong reset giong
    // tung cau. Chunk dau ngan hon de phat nhanh.
    val batchSize = if (voice1) 50 else policy?.sentencesPerRequest?.coerceIn(1, 10) ?: 1
    var cursor = 0
    fun locate(sentence: String, newChunk: Boolean) {
        if (onStart == null) return
        // SentenceSegments returns trimmed substrings. Search forward to disambiguate repeats.
        val start = text.indexOf(sentence, cursor).takeIf { it >= 0 } ?: cursor
        if (newChunk) onStart(start)
        cursor = start + sentence.length
    }
    if (batchSize <= 1) {
        val parts = SentenceSegments.split(text, maxChunk, firstOnly)
        if (onStart != null) parts.forEach { locate(it, true) }
        return parts
    }
    val separator = policy?.sentenceSeparator?.ifEmpty { " " } ?: " "
    val rawSentences = SentenceSegments.split(text, maxChunk, false)
    if (rawSentences.isEmpty()) return emptyList()
    val merged = ArrayList<String>(rawSentences.size)
    val buf = StringBuilder()
    var countInBuf = 0
    for (sentence in rawSentences) {
        val addLen = if (buf.isEmpty()) sentence.length else separator.length + sentence.length
        val limit = if (voice1 && firstOnly) SpeechAudioPolicy.VOICE1_FIRST_CHUNK else maxChunk
        if (countInBuf > 0 && (countInBuf >= batchSize || buf.length + addLen > limit)) {
            merged.add(buf.toString())
            if (firstOnly) return merged
            buf.setLength(0)
            countInBuf = 0
        }
        locate(sentence, buf.isEmpty())
        if (buf.isNotEmpty()) buf.append(separator)
        buf.append(sentence)
        countInBuf++
    }
    if (buf.isNotEmpty()) merged.add(buf.toString())
    return merged
}

/** Estimate speech duration from character count (ms). */
fun estimateDurationMs(text: String, speed: Float): Long {
    val chars = text.length.coerceAtLeast(1)
    // ~14 chars/sec at 1.0x for Vietnamese TTS average
    val sec = chars / (14.0 * speed.coerceAtLeast(0.5f))
    return (sec * 1000).toLong().coerceAtLeast(400L)
}
