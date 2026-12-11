package com.novel.book.app.presentation

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** Keep the chapter's playback indices while inserting pauses inside a provider-sized chunk. */
internal suspend fun synthesizeWithNaturalPauses(
    text: String,
    enabled: Boolean,
    synthesize: suspend (String) -> ByteArray,
): ByteArray {
    if (!enabled) return synthesize(text)
    val parts = SentenceSegments.splitAtPauses(text)
    if (parts.size < 2) return synthesize(text)

    val output = ByteArrayOutputStream()
    var sampleRate = 0
    var channels = 0
    for ((index, part) in parts.withIndex()) {
        currentCoroutineContext().ensureActive()
        // The playback decoder adds the final pause as it does for unsplit audio.
        val pause = if (index == parts.lastIndex) 0 else SpeechAudioPolicy.tailSilenceMs(part, true)
        val decoded = PcmDecoder.decode(synthesize(part), tailSilenceMs = pause)
            ?: throw IOException("Không giải mã được đoạn giọng đọc.")
        if (sampleRate == 0) {
            sampleRate = decoded.sampleRate
            channels = decoded.channels
        } else if (sampleRate != decoded.sampleRate || channels != decoded.channels) {
            throw IOException("Định dạng âm thanh không đồng nhất giữa các nhịp đọc.")
        }
        output.write(decoded.pcm)
    }
    return encodeSpeechWav(output.toByteArray(), sampleRate, channels)
}

internal fun encodeSpeechWav(pcm: ByteArray, sampleRate: Int, channels: Int): ByteArray {
    val blockAlign = channels * 2
    return ByteBuffer.allocate(44 + pcm.size).order(ByteOrder.LITTLE_ENDIAN)
        .put("RIFF".toByteArray()).putInt(36 + pcm.size)
        .put("WAVEfmt ".toByteArray()).putInt(16)
        .putShort(1).putShort(channels.toShort()).putInt(sampleRate)
        .putInt(sampleRate * blockAlign).putShort(blockAlign.toShort()).putShort(16)
        .put("data".toByteArray()).putInt(pcm.size).put(pcm)
        .array()
}
