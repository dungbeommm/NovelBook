package com.novel.book.app.presentation

/**
 * Quyết định prefetch thuần Kotlin, tách khỏi Android để kiểm thử hồi quy.
 *
 * Trước đây CapCut bị tuần tự hóa hoàn toàn vì provider chỉ cho một task tại
 * một thời điểm. Provider giờ cho phép MAX_CONCURRENT_TASKS=3 task song song
 * (semaphore) kèm throttle submit toàn cục, nên mọi provider đều được prefetch
 * song song; CapCut chỉ khác ở độ sâu cửa sổ và vẫn warm câu đầu chương kế.
 */
internal object PlaybackPrefetchPolicy {

    /**
     * Stagger giữa các prefetch: câu đang phát (feeder gọi synth trực tiếp)
     * giành lane trước, prefetch không tạo backlog chắn đầu như lỗi trước đây.
     */
    const val PREFETCH_STAGGER_MS = 150L

    fun isSerializedProvider(voiceId: String): Boolean {
        val policy = com.novel.book.app.engine.speech.TtsManager.ttsPolicyForVoice(voiceId)
        return policy != null && !policy.preloadParallel
    }

    fun isParallelPrefetch(voiceId: String): Boolean = !isSerializedProvider(voiceId)

    fun parallelPrefetchCount(voiceId: String): Int {
        val policy = com.novel.book.app.engine.speech.TtsManager.ttsPolicyForVoice(voiceId)
        return policy?.preloadSize?.takeIf { it > 0 }?.coerceIn(1, 10) ?: 4
    }

    /** Warm câu đầu chương kế vẫn chỉ áp dụng cho CapCut (provider cloud chậm nhất). */
    fun shouldWarmSerializedNext(
        voiceId: String,
        queued: Int,
        queueDepth: Int,
        hasNext: Boolean,
        alreadyStarted: Boolean,
    ): Boolean = isSerializedProvider(voiceId) &&
        hasNext && !alreadyStarted && queueDepth > 0 && queued >= queueDepth
}
