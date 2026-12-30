package com.novel.book.app.presentation

import android.content.Context
import android.os.SystemClock
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal data class ListeningTimeBucket(
    val storyId: String,
    val hourStartMs: Long,
    val durationMs: Long,
)

/** Receives samples on the player's main-thread ticker, including background playback. */
internal class ListeningTimeTracker(context: Context, file: String = "listening_time") {
    private val preferences = context.getSharedPreferences(file, Context.MODE_PRIVATE)
    private val pending = mutableMapOf<String, Long>()
    private val updates = MutableStateFlow(0L)
    val revision = updates.asStateFlow()

    private data class Sample(
        val storyId: String,
        val playbackToken: Int,
        val frame: Long,
        val elapsedMs: Long,
        val wallTimeMs: Long,
    )

    private var previous: Sample? = null
    private var lastSaveMs = SystemClock.elapsedRealtime()

    fun sample(storyId: String, playbackToken: Int, frame: Long) {
        val now = SystemClock.elapsedRealtime()
        val wallTime = System.currentTimeMillis()
        val last = previous
        previous = Sample(storyId, playbackToken, frame, now, wallTime)
        if (last != null && last.storyId == storyId && last.playbackToken == playbackToken && frame > last.frame) {
            val elapsed = now - last.elapsedMs
            if (elapsed in 1L..1_000L) {
                addDuration(storyId, last.wallTimeMs, elapsed)
            }
        }
        if (now - lastSaveMs >= 5_000L) save()
    }

    fun pause() {
        previous = null
        if (pending.isNotEmpty()) save()
    }

    fun record(id: String, startMs: Long, durationMs: Long) {
        addDuration(id, startMs, durationMs)
        save()
    }

    private fun addDuration(storyId: String, startMs: Long, durationMs: Long) {
        val zone = ZoneId.systemDefault()
        val endMs = startMs + durationMs
        var timeMs = startMs
        while (timeMs < endMs) {
            val hour = Instant.ofEpochMilli(timeMs).atZone(zone).toOffsetDateTime().truncatedTo(ChronoUnit.HOURS)
            val nextHourMs = hour.plusHours(1).toInstant().toEpochMilli()
            val partEnd = minOf(endMs, nextHourMs)
            val key = "${hour.toInstant().toEpochMilli()}:$storyId"
            pending[key] = (pending[key] ?: 0L) + partEnd - timeMs
            timeMs = partEnd
        }
    }

    private fun save() {
        lastSaveMs = SystemClock.elapsedRealtime()
        if (pending.isEmpty()) return
        val editor = preferences.edit()
        for ((key, elapsedMs) in pending) {
            editor.putLong(key, preferences.getLong(key, 0L) + elapsedMs)
        }
        editor.apply()
        pending.clear()
        updates.value++
    }

    fun read(): List<ListeningTimeBucket> = preferences.all.mapNotNull { (key, value) ->
        val separator = key.indexOf(':')
        if (separator < 0) return@mapNotNull null
        val start = key.substring(0, separator).toLongOrNull() ?: return@mapNotNull null
        val duration = (value as? Long)?.takeIf { it > 0 } ?: return@mapNotNull null
        ListeningTimeBucket(key.substring(separator + 1), start, duration)
    }
}
