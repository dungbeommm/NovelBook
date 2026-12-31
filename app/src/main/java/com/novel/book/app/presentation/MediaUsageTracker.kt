package com.novel.book.app.presentation

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.media3.common.Player
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONArray

internal enum class MediaStats(val file: String) {
    FILM("film_time_v1"), MUSIC("music_time_v1");

    val revision = MutableStateFlow(0L)

    fun read(context: Context): List<MediaUsage> {
        val titles = mutableMapOf<String, PlayedItem>()
        return ListeningTimeTracker(context, file).read().mapNotNull { bucket ->
            val item = titles.getOrPut(bucket.storyId) {
                val fields = runCatching { JSONArray(bucket.storyId) }.getOrNull() ?: return@mapNotNull null
                if (fields.length() != 4) return@mapNotNull null
                PlayedItem(fields.optString(0), fields.optString(1), fields.optString(2), fields.optString(3))
            }
            MediaUsage(item, bucket.hourStartMs, bucket.durationMs)
        }
    }
}

internal data class PlayedItem(val id: String, val group: String, val title: String, val subtitle: String)
internal data class MediaUsage(val item: PlayedItem, val start: Long, val duration: Long)

// Position jumps and playback speed never change elapsed listening time.
internal class PlaybackClock(private val write: (MediaUsage) -> Unit) {
    private var active: PlayedItem? = null
    private var since = 0L
    private var wallStart = 0L

    fun update(next: PlayedItem?, elapsed: Long, wall: Long, checkpoint: Boolean = false) {
        if (!checkpoint && active == next) return
        active?.let { if (elapsed > since) write(MediaUsage(it, wallStart, elapsed - since)) }
        active = next
        since = elapsed
        wallStart = wall
    }
}

/** One listener on the actual player, independent of screens, controllers and PiP. */
internal class MediaUsageTracker(
    context: Context, private val type: MediaStats, private val player: Player,
    private val film: PlayedItem? = null,
) : Player.Listener, Runnable {
    private val handler = Handler(Looper.getMainLooper())
    private var scheduled = false
    private val store = ListeningTimeTracker(context, type.file)
    private val clock = PlaybackClock { usage ->
        val item = usage.item
        val key = JSONArray(listOf(item.id, item.group, item.title, item.subtitle)).toString()
        store.record(key, usage.start, usage.duration)
        type.revision.value++
    }

    init {
        player.addListener(this)
        sync(false)
    }

    private fun sync(checkpoint: Boolean) {
        val media = player.currentMediaItem
        val item = when {
            !player.isPlaying || media == null || media.mediaId.isBlank() -> null
            film != null -> film.takeIf { it.id == media.mediaId }
            else -> PlayedItem(media.mediaId, media.mediaId, media.mediaMetadata.title?.toString().orEmpty(),
                media.mediaMetadata.artist?.toString().orEmpty())
        }
        clock.update(item, SystemClock.elapsedRealtime(), System.currentTimeMillis(), checkpoint)
        if (item == null) {
            handler.removeCallbacks(this)
            scheduled = false
        } else if (!scheduled) scheduled = handler.postDelayed(this, 5000L)
    }

    override fun onEvents(player: Player, events: Player.Events) = sync(false)
    override fun run() {
        scheduled = false
        sync(true)
    }

    fun close() {
        player.removeListener(this)
        handler.removeCallbacks(this)
        clock.update(null, SystemClock.elapsedRealtime(), System.currentTimeMillis())
    }
}
