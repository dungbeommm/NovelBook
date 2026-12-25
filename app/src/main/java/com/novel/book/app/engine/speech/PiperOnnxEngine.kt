package com.novel.book.app.engine.speech

import com.k2fsa.sherpa.onnx.GenerationConfig
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsVitsModelConfig
import java.io.File
import kotlin.math.abs

/**
 * In-app Piper ONNX synthesis (Halazy voices) via sherpa-onnx.
 *
 * Reading style fixed with Young on 2026-12-25: one long phoneme sequence
 * per chunk (sherpa concatenates the sentence token ids of a chunk into a
 * single model run when maxNumSentences is large), punctuation kept, the
 * model itself carries the sentence-pause and space/pad-cap graph edits,
 * and length_scale 1.12 at app speed 1.0 for leisurely, unhurried reading.
 */
object PiperOnnxEngine {
    const val SAMPLE_RATE = 22050
    private const val LENGTH_SCALE = 1.12f
    private const val MAX_CHUNK_CHARS = 900
    private const val PARAGRAPH_PAUSE_MS = 300

    private var tts: OfflineTts? = null
    private var loadedModelId: String? = null

    @Synchronized
    fun synthesize(modelDir: File, modelId: String, text: String, speed: Double): ShortArray {
        val engine = ensureLoaded(modelDir, modelId)
        // sherpa maps generation speed to length_scale = 1 / speed, so fold
        // the leisurely 1.12 baseline into it: app speed 1.0 -> length 1.12.
        val generationSpeed = (speed.coerceIn(0.5, 2.5) / LENGTH_SCALE).toFloat()
        val chunks = chunkText(text)
        val samples = ArrayList<Float>()
        chunks.forEachIndexed { index, chunk ->
            if (index > 0) {
                repeat(SAMPLE_RATE * PARAGRAPH_PAUSE_MS / 1000) { samples.add(0f) }
            }
            val audio = engine.generateWithConfig(
                chunk,
                GenerationConfig(silenceScale = 1.0f, speed = generationSpeed, sid = 0),
            )
            check(audio.samples.isNotEmpty()) { "Piper ONNX không tạo được âm thanh cho đoạn này" }
            for (sample in audio.samples) samples.add(sample)
        }
        var peak = 0f
        for (sample in samples) peak = maxOf(peak, abs(sample))
        val gain = if (peak > 0f) 0.89f / peak else 1f
        return ShortArray(samples.size) { index ->
            (samples[index] * gain).coerceIn(-1f, 1f).times(32767f).toInt().toShort()
        }
    }

    @Synchronized
    fun release(modelId: String? = null) {
        if (modelId != null && loadedModelId != modelId) return
        runCatching { tts?.free() }
        tts = null
        loadedModelId = null
    }

    private fun ensureLoaded(modelDir: File, modelId: String): OfflineTts {
        tts?.takeIf { loadedModelId == modelId }?.let { return it }
        release()
        val config = OfflineTtsConfig(
            model = OfflineTtsModelConfig(
                vits = OfflineTtsVitsModelConfig(
                    model = File(modelDir, "model.onnx").absolutePath,
                    tokens = File(modelDir, "tokens.txt").absolutePath,
                    dataDir = File(modelDir, "espeak-ng-data").absolutePath,
                    noiseScale = 0.667f,
                    noiseScaleW = 0.8f,
                    lengthScale = LENGTH_SCALE,
                ),
                numThreads = 2,
                debug = false,
                provider = "cpu",
            ),
            // Keep a whole chunk in one model run: no per-sentence reset.
            maxNumSentences = 100,
            silenceScale = 1.0f,
        )
        return OfflineTts(config = config).also {
            tts = it
            loadedModelId = modelId
        }
    }

    /**
     * Split into paragraph-sized chunks, then pack whole sentences up to
     * [MAX_CHUNK_CHARS] so a chunk is read as one continuous sequence
     * without risking a huge single inference on a long chapter.
     */
    internal fun chunkText(text: String): List<String> {
        val chunks = ArrayList<String>()
        for (paragraph in text.split(Regex("\\n\\s*\\n"))) {
            val cleaned = paragraph.replace(Regex("\\s+"), " ").trim()
            if (cleaned.isEmpty()) continue
            var current = StringBuilder()
            for (sentence in cleaned.split(Regex("(?<=[.!?…])\\s+"))) {
                if (sentence.isBlank()) continue
                if (current.isNotEmpty() && current.length + 1 + sentence.length > MAX_CHUNK_CHARS) {
                    chunks.add(current.toString())
                    current = StringBuilder()
                }
                if (current.isNotEmpty()) current.append(' ')
                current.append(sentence.trim())
            }
            if (current.isNotEmpty()) chunks.add(current.toString())
        }
        return chunks.ifEmpty { listOf(text.trim()) }
    }
}
