package com.novel.book.app.presentation

import com.novel.book.app.engine.extensions.NovelBookTtsPolicy
import com.novel.book.app.engine.speech.TtsManager

internal object PlaybackPrefetchPolicy {

    // Give the sentence being played the first opportunity to use a provider lane.
    const val PREFETCH_STAGGER_MS = 150L

    fun isParallelPrefetch(policy: NovelBookTtsPolicy?): Boolean = policy?.preloadParallel != false

    fun isParallelPrefetch(voiceId: String): Boolean = isParallelPrefetch(TtsManager.ttsPolicyForVoice(voiceId))

    fun parallelPrefetchCount(
        voiceId: String,
        policy: NovelBookTtsPolicy? = TtsManager.ttsPolicyForVoice(voiceId),
    ): Int = policy?.preloadSize?.takeIf { it > 0 }?.coerceIn(1, 10)
        ?: if (isCapcut(voiceId)) 3 else 4

    // CapCut retains its three parallel lanes for this chapter, but delays next-chapter audio.
    fun defersNeighborAudio(
        voiceId: String,
        policy: NovelBookTtsPolicy? = TtsManager.ttsPolicyForVoice(voiceId),
    ): Boolean = isCapcut(voiceId) || !isParallelPrefetch(policy)

    fun shouldWarmSerializedNext(
        voiceId: String,
        queued: Int,
        queueDepth: Int,
        hasNext: Boolean,
        alreadyStarted: Boolean,
    ): Boolean = defersNeighborAudio(voiceId) &&
        hasNext && !alreadyStarted && queueDepth > 0 && queued >= queueDepth

    private fun isCapcut(voiceId: String) = voiceId.startsWith("capcut:", ignoreCase = true)
}
