package com.novel.book.app.video

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import com.novel.book.app.ReaderActivity
import java.util.UUID

internal data class VideoEntryRequest(
    val source: String?, val shelf: VideoShelf, val title: String? = null, val episode: String? = null,
)

/** A same-process, single-use ticket keeps the exported ReaderActivity from
 * treating an arbitrary external intent as permission to launch playback. */
internal object VideoEntryRoute {
    private const val ACTION = "com.novel.book.app.OPEN_INTERNAL_VIDEO"
    private const val EXTRA = "video_route_ticket"
    private var pending: Pair<String, VideoEntryRequest>? = null

    fun open(context: Context, request: VideoEntryRequest) {
        val ticket = UUID.randomUUID().toString()
        synchronized(this) { pending = ticket to request }
        context.startActivity(Intent(context, ReaderActivity::class.java)
            .setAction(ACTION)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(EXTRA, ticket))
    }

    fun consume(intent: Intent?): VideoEntryRequest? {
        if (intent?.action != ACTION) return null
        val ticket = intent.getStringExtra(EXTRA)
        intent.removeExtra(EXTRA)
        intent.action = null
        return synchronized(this) {
            val current = pending
            if (current != null && current.first == ticket) {
                pending = null
                current.second
            } else null
        }
    }
}

/** Existing internal entry points now route to the one ReaderActivity player.
 * The non-exported legacy Activity forwards old requests without creating an
 * additional VideoViewModel or Media3 session. */
class VideoActivity : ComponentActivity() {
    companion object {
        internal fun open(context: Context, source: String? = null, shelf: String = "home") {
            val destination = when (shelf) {
                "history" -> VideoShelf.HISTORY
                "saved" -> VideoShelf.SAVED
                else -> VideoShelf.HOME
            }
            VideoEntryRoute.open(context, VideoEntryRequest(source, destination))
        }

        internal fun openEpisode(context: Context, source: String, titleId: String, episodeId: String) {
            VideoEntryRoute.open(context, VideoEntryRequest(source, VideoShelf.HISTORY, titleId, episodeId))
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val source = intent.getStringExtra("source")
        val title = intent.getStringExtra("title")
        val episode = intent.getStringExtra("episode")
        if (source != null && title != null && episode != null) openEpisode(this, source, title, episode)
        else open(this, source, intent.getStringExtra("shelf") ?: "home")
        finish()
    }
}
