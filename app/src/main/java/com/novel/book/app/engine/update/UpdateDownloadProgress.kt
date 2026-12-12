package com.novel.book.app.engine.update

internal data class UpdateDownloadProgress(
    val bytes: Long = 0,
    val totalBytes: Long? = null,
    val bytesPerSecond: Long? = null,
    val phase: String? = null,
) {
    val fraction: Float? get() = totalBytes?.let { (bytes.toDouble() / it).coerceIn(0.0, 1.0).toFloat() }
}

internal class DownloadSpeed {
    private val samples = ArrayDeque<Pair<Long, Long>>()

    fun reset() = samples.clear()

    fun sample(bytes: Long, timeMs: Long): Long? {
        if (samples.lastOrNull()?.second?.let { bytes < it } == true) reset()
        samples.addLast(timeMs to bytes)
        while (samples.size > 1 && timeMs - samples.first().first > 2_000) samples.removeFirst()
        val (start, baseline) = samples.first()
        val elapsed = timeMs - start
        return if (elapsed < 750) null else ((bytes - baseline) * 1_000.0 / elapsed).toLong()
    }
}
