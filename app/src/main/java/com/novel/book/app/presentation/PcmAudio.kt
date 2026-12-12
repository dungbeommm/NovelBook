package com.novel.book.app.presentation

import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

/**
 * PCM 16-bit little-endian, interleaved - dinh dang duy nhat ma
 * [GaplessAudioEngine] nhan.
 */
class DecodedPcm(
    val pcm: ByteArray,
    val sampleRate: Int,
    val channels: Int,
) {
    val bytesPerFrame: Int get() = 2 * channels.coerceAtLeast(1)
    val frames: Int get() = if (channels > 0) pcm.size / bytesPerFrame else 0
    val durationMs: Long
        get() = if (sampleRate > 0) frames.toLong() * 1000L / sampleRate else 0L
}

/**
 * Giai ma MP3 (hoac bat ky dinh dang audio nao MediaCodec ho tro) tu bo nho ra
 * PCM tho.
 *
 * Ly do ton tai: moi doan TTS la mot file MP3 rieng. Bo giai ma MP3 luon chen
 * mot khoang lang o dau file (encoder delay, ~1105 mau) va dem thanh khoang lang
 * o cuoi (padding cho du block cuoi). Khi phat lien tiep hai file MP3 thi hai
 * khoang lang nay cong lai thanh ~26-50ms im lang - dung thu ma nguoi nghe cam
 * nhan la "khong lien mach". MediaPlayer khong the khu duoc vi no lam viec o
 * muc file.
 *
 * O muc PCM thi khu duoc: [decode] cat sach phan lang o hai dau roi noi cac doan
 * lai thanh mot dong song am lien tuc.
 */
object PcmDecoder {

    /** Nguong bien do coi la "im lang" (tren thang 16-bit, ~-40dBFS) de khong cat phu am cuoi nhe. */
    private const val SILENCE_THRESHOLD = 320

    /** Cat sach khoang lang dem dai (400-600ms) cua TTS nhung van co tran an toan. */
    private const val MAX_TRIM_MS = 650

    /** Giu lai khoang tho tu nhien o dau/cuoi cau de chuyen cau khong bi don dap/cut chu. */
    private const val TRIM_MARGIN_MS = 35

    /** Ramp muot chong tieng "tach/pop" tai diem noi giua hai cau. */
    private const val FADE_MS = 6

    /**
     * @param tailSilenceMs khoang nghi CHU DONG chen vao cuoi moi doan. Sau khi
     *   cat sach lang cua encoder, cac cau se dinh sat nhau den muc nghe gap gap;
     *   mot khoang nghi ngan va DEU NHAU tra lai nhip noi tu nhien. Day la khoang
     *   nghi co chu dich, khac han khoang tre ngau nhien do encoder + hand-off.
     */
    fun decode(bytes: ByteArray, tailSilenceMs: Int = 24): DecodedPcm? {
        if (bytes.isEmpty()) return null
        tryDecodeWavPcm16(bytes, tailSilenceMs)?.let { return it }

        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(ByteArrayMediaDataSource(bytes))
            var trackIndex = -1
            var inputFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                val mime = f.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    trackIndex = i
                    inputFormat = f
                    break
                }
            }
            val format = inputFormat ?: return null
            if (trackIndex < 0) return null
            extractor.selectTrack(trackIndex)

            val mime = format.getString(MediaFormat.KEY_MIME) ?: return null
            var sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            // Yeu cau ro 16-bit. Mot so decoder tra ve float neu khong noi gi.
            format.setInteger(MediaFormat.KEY_PCM_ENCODING, AudioFormat.ENCODING_PCM_16BIT)

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(format, null, null, 0)
            codec.start()

            var pcmEncoding = AudioFormat.ENCODING_PCM_16BIT
            val out = ByteArrayOutputStream(minOf(bytes.size * 4, 2 * 1024 * 1024))
            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            val timeoutUs = 10_000L
            // Bao ve vong lap vo han: neu codec khong bao gio phat co
            // END_OF_STREAM, vong lap phai tu dung sau mot so vong khong tien trien
            // va tra ve phan PCM da giai ma duoc thay vi quay mai mai.
            var stallRounds = 0

            while (!outputDone) {
                var progressed = false
                if (!inputDone) {
                    val inIndex = codec.dequeueInputBuffer(timeoutUs)
                    if (inIndex >= 0) {
                        val buf = codec.getInputBuffer(inIndex) ?: return null
                        val size = extractor.readSampleData(buf, 0)
                        if (size < 0) {
                            codec.queueInputBuffer(
                                inIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM
                            )
                            inputDone = true
                            progressed = true
                        } else {
                            codec.queueInputBuffer(inIndex, 0, size, extractor.sampleTime, 0)
                            extractor.advance()
                            progressed = true
                        }
                    }
                }
                when (val outIndex = codec.dequeueOutputBuffer(info, timeoutUs)) {
                    in 0..Int.MAX_VALUE -> {
                        progressed = true
                        if (info.size > 0) {
                            val buf = codec.getOutputBuffer(outIndex)
                            if (buf != null) {
                                val slice = ByteArray(info.size)
                                buf.position(info.offset)
                                buf.limit(info.offset + info.size)
                                buf.get(slice)
                                buf.clear()
                                out.write(slice)
                            }
                        }
                        codec.releaseOutputBuffer(outIndex, false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) outputDone = true
                    }
                    MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        progressed = true
                        val nf = codec.outputFormat
                        if (nf.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            sampleRate = nf.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        }
                        if (nf.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            channels = nf.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        }
                        if (nf.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                            pcmEncoding = nf.getInteger(MediaFormat.KEY_PCM_ENCODING)
                        }
                    }
                    else -> { /* TRY_AGAIN_LATER / DEPRECATED_BUFFERS_CHANGED */ }
                }
                if (progressed) {
                    stallRounds = 0
                } else if (++stallRounds >= 300) {
                    break
                }
            }

            var pcm = out.toByteArray()
            if (pcm.isEmpty() || sampleRate <= 0 || channels <= 0) return null
            if (pcmEncoding == AudioFormat.ENCODING_PCM_FLOAT) pcm = floatToPcm16(pcm)

            pcm = trimSilence(pcm, sampleRate, channels)
            applyFades(pcm, sampleRate, channels)
            if (tailSilenceMs > 0) pcm = appendSilence(pcm, sampleRate, channels, tailSilenceMs)

            return DecodedPcm(pcm, sampleRate, channels)
        } catch (_: Exception) {
            return null
        } finally {
            try { codec?.stop() } catch (_: Exception) {}
            try { codec?.release() } catch (_: Exception) {}
            try { extractor.release() } catch (_: Exception) {}
        }
    }

    /** Fast-path doc truc tiep WAV PCM 16-bit (RIFF/WAVE, format tag 1, 16-bit) khong qua MediaCodec. */
    private fun tryDecodeWavPcm16(bytes: ByteArray, tailSilenceMs: Int): DecodedPcm? {
        if (bytes.size < 44) return null
        if (bytes[0] != 'R'.code.toByte() || bytes[1] != 'I'.code.toByte() ||
            bytes[2] != 'F'.code.toByte() || bytes[3] != 'F'.code.toByte() ||
            bytes[8] != 'W'.code.toByte() || bytes[9] != 'A'.code.toByte() ||
            bytes[10] != 'V'.code.toByte() || bytes[11] != 'E'.code.toByte()
        ) {
            return null
        }

        fun u16le(pos: Int): Int =
            (bytes[pos].toInt() and 0xFF) or ((bytes[pos + 1].toInt() and 0xFF) shl 8)

        fun u32le(pos: Int): Long =
            (bytes[pos].toLong() and 0xFFL) or
                ((bytes[pos + 1].toLong() and 0xFFL) shl 8) or
                ((bytes[pos + 2].toLong() and 0xFFL) shl 16) or
                ((bytes[pos + 3].toLong() and 0xFFL) shl 24)

        var audioFormat = -1
        var channels = 0
        var sampleRate = 0
        var bitsPerSample = 0
        var pcmStart = -1
        var pcmLen = 0
        var offset = 12

        while (offset + 8 <= bytes.size) {
            val c0 = bytes[offset].toInt().toChar()
            val c1 = bytes[offset + 1].toInt().toChar()
            val c2 = bytes[offset + 2].toInt().toChar()
            val c3 = bytes[offset + 3].toInt().toChar()
            val chunkSize = u32le(offset + 4)
            val dataStart = offset + 8
            val available = (bytes.size - dataStart).toLong()
            if (chunkSize < 0L) return null

            if (c0 == 'f' && c1 == 'm' && c2 == 't' && c3 == ' ') {
                if (chunkSize < 16L || dataStart + 16 > bytes.size) return null
                audioFormat = u16le(dataStart)
                channels = u16le(dataStart + 2)
                sampleRate = u32le(dataStart + 4).toInt()
                bitsPerSample = u16le(dataStart + 14)
            } else if (c0 == 'd' && c1 == 'a' && c2 == 't' && c3 == 'a') {
                pcmStart = dataStart
                pcmLen = minOf(chunkSize, available).toInt()
                if (audioFormat != -1) break
            }

            if (chunkSize > available) break
            val pad = (chunkSize and 1L).toInt()
            val next = dataStart.toLong() + chunkSize + pad
            if (next > bytes.size.toLong() || next <= offset.toLong()) break
            offset = next.toInt()
        }

        if (audioFormat != 1 || bitsPerSample != 16 || sampleRate <= 0 || channels !in 1..2 || pcmStart < 0 || pcmLen <= 0) {
            return null
        }

        val bytesPerFrame = 2 * channels
        val alignedLen = pcmLen - (pcmLen % bytesPerFrame)
        if (alignedLen <= 0) return null

        var pcm = bytes.copyOfRange(pcmStart, pcmStart + alignedLen)
        pcm = trimSilence(pcm, sampleRate, channels)
        applyFades(pcm, sampleRate, channels)
        if (tailSilenceMs > 0) pcm = appendSilence(pcm, sampleRate, channels, tailSilenceMs)
        return DecodedPcm(pcm, sampleRate, channels)
    }

    private fun floatToPcm16(src: ByteArray): ByteArray {
        val fb = ByteBuffer.wrap(src).order(ByteOrder.nativeOrder()).asFloatBuffer()
        val out = ByteArray(fb.remaining() * 2)
        var o = 0
        while (fb.hasRemaining()) {
            val v = (fb.get().coerceIn(-1f, 1f) * 32767f).toInt()
            out[o++] = (v and 0xFF).toByte()
            out[o++] = ((v shr 8) and 0xFF).toByte()
        }
        return out
    }

    private fun sampleAt(pcm: ByteArray, i: Int): Int {
        val lo = pcm[i].toInt() and 0xFF
        val hi = pcm[i + 1].toInt()
        return (hi shl 8) or lo
    }

    private fun frameAmplitude(pcm: ByteArray, frame: Int, bytesPerFrame: Int, channels: Int): Int {
        var peak = 0
        val base = frame * bytesPerFrame
        for (c in 0 until channels) {
            val a = abs(sampleAt(pcm, base + c * 2))
            if (a > peak) peak = a
        }
        return peak
    }

    /** Cat khoang lang do encoder MP3 sinh ra o dau va cuoi. */
    private fun trimSilence(pcm: ByteArray, sampleRate: Int, channels: Int): ByteArray {
        val bytesPerFrame = 2 * channels
        val totalFrames = pcm.size / bytesPerFrame
        if (totalFrames < 8) return pcm

        val maxTrim = (sampleRate.toLong() * MAX_TRIM_MS / 1000L).toInt()
        val margin = (sampleRate.toLong() * TRIM_MARGIN_MS / 1000L).toInt()

        var start = 0
        val startLimit = minOf(maxTrim, totalFrames)
        while (start < startLimit &&
            frameAmplitude(pcm, start, bytesPerFrame, channels) < SILENCE_THRESHOLD
        ) start++

        var end = totalFrames
        val endLimit = maxOf(start, totalFrames - maxTrim)
        while (end > endLimit &&
            frameAmplitude(pcm, end - 1, bytesPerFrame, channels) < SILENCE_THRESHOLD
        ) end--

        start = maxOf(0, start - margin)
        end = minOf(totalFrames, end + margin)

        // Neu chi con lai qua it thi coi nhu phat hien sai (doan gan nhu im lang) -
        // tra ve nguyen ban cho an toan.
        if (end - start < sampleRate / 50) return pcm
        if (start == 0 && end == totalFrames) return pcm
        return pcm.copyOfRange(start * bytesPerFrame, end * bytesPerFrame)
    }

    /**
     * Sau khi cat lang, song am co the bat dau/ket thuc o bien do lon -> tieng
     * "tach" tai diem noi. Ramp 3ms o hai dau khu tieng nay.
     */
    private fun applyFades(pcm: ByteArray, sampleRate: Int, channels: Int) {
        val bytesPerFrame = 2 * channels
        val totalFrames = pcm.size / bytesPerFrame
        val fade = (sampleRate.toLong() * FADE_MS / 1000L).toInt()
        if (fade <= 1 || totalFrames < fade * 2) return

        for (f in 0 until fade) {
            val gain = f.toFloat() / fade
            scaleFrame(pcm, f, bytesPerFrame, channels, gain)
        }
        for (f in 0 until fade) {
            val gain = f.toFloat() / fade
            scaleFrame(pcm, totalFrames - 1 - f, bytesPerFrame, channels, gain)
        }
    }

    private fun scaleFrame(
        pcm: ByteArray,
        frame: Int,
        bytesPerFrame: Int,
        channels: Int,
        gain: Float,
    ) {
        val base = frame * bytesPerFrame
        for (c in 0 until channels) {
            val i = base + c * 2
            val v = (sampleAt(pcm, i) * gain).toInt().coerceIn(-32768, 32767)
            pcm[i] = (v and 0xFF).toByte()
            pcm[i + 1] = ((v shr 8) and 0xFF).toByte()
        }
    }

    private fun appendSilence(
        pcm: ByteArray,
        sampleRate: Int,
        channels: Int,
        millis: Int,
    ): ByteArray {
        val bytesPerFrame = 2 * channels
        val frames = (sampleRate.toLong() * millis / 1000L).toInt()
        if (frames <= 0) return pcm
        val out = ByteArray(pcm.size + frames * bytesPerFrame)
        System.arraycopy(pcm, 0, out, 0, pcm.size)
        return out
    }
}
