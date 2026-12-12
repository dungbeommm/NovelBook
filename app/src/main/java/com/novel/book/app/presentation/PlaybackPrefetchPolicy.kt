package com.novel.book.app.presentation

import com.novel.book.app.engine.speech.ExtensionTtsProvider
import com.novel.book.app.engine.speech.TtsManager

/**
 * Chính sách prefetch thuần Kotlin, tối ưu cho tiện ích TTS (`exttts:*`)
 * dựa trên `NovelBookTtsPolicy` của từng tiện ích.
 */
internal object PlaybackPrefetchPolicy {

    /**
     * Stagger giữa các prefetch: câu đang phát (feeder gọi synth trực tiếp)
     * giành lane trước, prefetch không tạo backlog chắn đầu.
     */
    const val PREFETCH_STAGGER_MS = 120L

    fun isExtensionVoice(voiceId: String): Boolean =
        voiceId.startsWith(ExtensionTtsProvider.PREFIX, ignoreCase = true)

    fun isSerializedProvider(voiceId: String): Boolean =
        isExtensionVoice(voiceId) &&
            TtsManager.ttsPolicyForVoice(voiceId)?.preloadParallel == false

    /**
     * Độ sâu cửa sổ prefetch lúc vào chương: tôn trọng `preloadSize` của tiện ích,
     * mặc định 4 cho tiện ích TTS và 3 cho giọng ngoại tuyến.
     */
    fun parallelPrefetchCount(voiceId: String): Int =
        TtsManager.ttsPolicyForVoice(voiceId)?.preloadSize?.takeIf { it > 0 }
            ?: if (isExtensionVoice(voiceId)) 4 else 3

    /** Warm sẵn câu đầu chương kế cho tiện ích chạy tuần tự khi hàng đệm PCM đã ổn định. */
    fun shouldWarmSerializedNext(
        voiceId: String,
        queued: Int,
        queueDepth: Int,
        hasNext: Boolean,
        alreadyStarted: Boolean,
    ): Boolean = isSerializedProvider(voiceId) &&
        hasNext && !alreadyStarted && queueDepth > 0 && queued >= queueDepth
}
