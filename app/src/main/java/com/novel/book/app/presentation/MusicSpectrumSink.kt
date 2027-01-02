package com.novel.book.app.presentation

import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.ForwardingAudioSink
import com.novel.book.app.presentation.melox.Spectrum
import com.novel.book.app.presentation.melox.SpectrumClock
import java.nio.ByteBuffer

/** Feed Melox only the PCM bytes consumed by the existing sink, including partial writes. */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal class MusicSpectrumSink(sink: AudioSink) : ForwardingAudioSink(sink) {
    private val clock = SpectrumClock { true }
    private var format: Format? = null

    override fun configure(inputFormat: Format, specifiedBufferSize: Int, outputChannels: IntArray?) {
        super.configure(inputFormat, specifiedBufferSize, outputChannels)
        format = inputFormat.takeIf {
            it.sampleRate > 0 && it.channelCount > 0 &&
                (it.pcmEncoding == C.ENCODING_PCM_16BIT || it.pcmEncoding == C.ENCODING_PCM_FLOAT)
        }
    }

    override fun getCurrentPositionUs(sourceEnded: Boolean): Long =
        super.getCurrentPositionUs(sourceEnded).also { clock.positionUs = it }

    override fun flush() {
        Spectrum.active?.reset(clock)
        super.flush()
    }

    override fun handleBuffer(buffer: ByteBuffer, presentationTimeUs: Long, encodedAccessUnitCount: Int): Boolean {
        val analyzer = Spectrum.active
        val pcm = format
        val before = buffer.position()
        val done = super.handleBuffer(buffer, presentationTimeUs, encodedAccessUnitCount)
        if (analyzer != null && pcm != null && buffer.position() > before) {
            val floating = pcm.pcmEncoding == C.ENCODING_PCM_FLOAT
            val stride = pcm.channelCount * if (floating) 4 else 2
            clock.beginBuffer(presentationTimeUs)
            clock.advance(buffer.position() / stride, pcm.sampleRate)
            val consumed = buffer.duplicate().order(buffer.order())
            consumed.limit(buffer.position()).position(before)
            analyzer.capture(clock, consumed, pcm.channelCount, floating, pcm.sampleRate)
        }
        return done
    }
}
