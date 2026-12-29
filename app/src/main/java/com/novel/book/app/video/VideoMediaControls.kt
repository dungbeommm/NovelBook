package com.novel.book.app.video

import android.annotation.SuppressLint
import android.app.Application
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.drawable.Icon
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import androidx.core.content.ContextCompat
import androidx.media3.common.Player
import com.novel.book.app.R
import com.novel.book.app.ReaderActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** One system session for the existing foreground / PiP player. Never owns a second engine. */
internal class VideoMediaControls(
    private val app: Application,
    private val vm: VideoViewModel,
    private val scope: CoroutineScope,
    private val openAction: String,
) : Player.Listener {
    private companion object {
        const val CHANNEL = "novelbook_films"
        const val ID = 43
    }

    private val manager = app.getSystemService(NotificationManager::class.java)
    private var session: MediaSession? = null
    private var engine: Player? = null
    private var coverJob: Job? = null
    private var cover: Bitmap? = null
    private var registered = false
    private var last: Display? = null
    private data class Display(
        val name: String, val episode: String, val duration: Long, val art: Bitmap?,
        val previous: Boolean, val next: Boolean, val playing: Boolean,
    )

    private val open by lazy {
        PendingIntent.getActivity(app, ID, Intent(app, ReaderActivity::class.java)
            .setAction(openAction).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    private fun active() = engine != null && engine === vm.state.value.player && !vm.miniHidden.value
    private val callback = object : MediaSession.Callback() {
        override fun onPlay() { if (active()) vm.playFromSystem() }
        override fun onPause() { if (active()) vm.pauseFromSystem() }
        override fun onSkipToPrevious() { if (active()) vm.play(vm.state.value.index - 1) }
        override fun onSkipToNext() { if (active()) vm.play(vm.state.value.index + 1) }
        override fun onSeekTo(pos: Long) {
            if (active() && engine?.isCurrentMediaItemSeekable == true) vm.seek(pos)
        }
        override fun onStop() { if (active()) vm.stopFromSystem() }
    }
    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                "$openAction.PREV" -> callback.onSkipToPrevious()
                "$openAction.NEXT" -> callback.onSkipToNext()
                "$openAction.PLAY" -> callback.onPlay()
                "$openAction.PAUSE" -> callback.onPause()
                "$openAction.STOP" -> callback.onStop()
            }
        }
    }

    fun bind(state: VideoState?) {
        val player = state?.player ?: return close()
        val title = state.film?.title ?: return close()
        if (player === engine) {
            publish()
            return
        }
        close()
        try {
            manager?.createNotificationChannel(NotificationChannel(CHANNEL, "Phát phim",
                NotificationManager.IMPORTANCE_LOW).apply { setShowBadge(false) })
            val filter = IntentFilter()
            for (command in listOf("PREV", "NEXT", "PLAY", "PAUSE", "STOP")) filter.addAction("$openAction.$command")
            ContextCompat.registerReceiver(app, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
            registered = true
            val media = MediaSession(app, "NovelBookFilm")
            session = media
            media.setCallback(callback)
            media.setSessionActivity(open)
            engine = player
            player.addListener(this)
            media.isActive = true
            publish()
            if (title.coverUrl.isNotBlank()) coverJob = scope.launch {
                val image = withContext(Dispatchers.IO) {
                    val raw = VideoCoverImages.load(title.coverSource, title.coverUrl) ?: return@withContext null
                    val scale = 256f / maxOf(raw.width, raw.height)
                    if (scale >= 1f) raw else Bitmap.createScaledBitmap(raw,
                        (raw.width * scale).toInt().coerceAtLeast(1), (raw.height * scale).toInt().coerceAtLeast(1), true)
                }
                if (image != null && player === engine) {
                    cover = image
                    publish()
                }
            }
        } catch (_: RuntimeException) {
            close()
        }
    }

    override fun onEvents(player: Player, events: Player.Events) {
        if (player === engine) publish()
    }

    private fun publish() {
        val player = engine ?: return
        val media = session ?: return
        val state = vm.state.value
        if (!active()) return
        val film = state.film ?: return
        val episode = state.episode ?: return
        val previous = state.index > 0
        val next = state.index < film.episodes.lastIndex
        val playing = player.playWhenReady && player.playbackState != Player.STATE_ENDED
        val duration = player.duration.coerceAtLeast(0)
        val display = Display(film.title.name, videoHeaderEpisodeLabel(film.title.name, episode.name, state.index),
            duration, cover, previous, next, playing)
        var actions = PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or
            PlaybackState.ACTION_PLAY_PAUSE or PlaybackState.ACTION_STOP
        if (previous) actions = actions or PlaybackState.ACTION_SKIP_TO_PREVIOUS
        if (next) actions = actions or PlaybackState.ACTION_SKIP_TO_NEXT
        if (duration > 0 && player.isCurrentMediaItemSeekable) actions = actions or PlaybackState.ACTION_SEEK_TO
        val status = when {
            playing && player.playbackState == Player.STATE_BUFFERING -> PlaybackState.STATE_BUFFERING
            playing -> PlaybackState.STATE_PLAYING
            else -> PlaybackState.STATE_PAUSED
        }
        try {
            // Android extrapolates position from this timestamp and speed between player events.
            media.setPlaybackState(PlaybackState.Builder().setActions(actions)
                .setState(status, player.currentPosition.coerceAtLeast(0),
                    if (player.isPlaying) player.playbackParameters.speed else 0f)
                .setBufferedPosition(player.bufferedPosition.coerceAtLeast(0)).build())
            if (display == last) return
            media.setMetadata(MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, display.name)
                .putString(MediaMetadata.METADATA_KEY_ARTIST, display.episode)
                .putLong(MediaMetadata.METADATA_KEY_DURATION, duration)
                .apply { display.art?.let { putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, it) } }
                .build())
            post(media, display)
            last = display
        } catch (_: RuntimeException) {
            // A blocked channel or unavailable media service must not interrupt playback.
        }
    }

    private fun action(icon: Int, label: String, command: String): Notification.Action {
        val intent = Intent("$openAction.$command").setPackage(app.packageName)
        return Notification.Action.Builder(Icon.createWithResource(app, icon), label,
            PendingIntent.getBroadcast(app, ID, intent, PendingIntent.FLAG_IMMUTABLE)).build()
    }

    // Only a MediaStyle notification associated with a live MediaSession is sent here.
    @SuppressLint("MissingPermission")
    private fun post(media: MediaSession, display: Display) {
        val notification = Notification.Builder(app, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_novelreader)
            .setContentTitle(display.name).setContentText(display.episode)
            .setContentIntent(open).setOnlyAlertOnce(true).setShowWhen(false)
            .setOngoing(display.playing).setCategory(Notification.CATEGORY_TRANSPORT)
        display.art?.let { notification.setLargeIcon(it) }
        if (display.previous) notification.addAction(action(android.R.drawable.ic_media_previous, "Tập trước", "PREV"))
        notification.addAction(if (display.playing) action(android.R.drawable.ic_media_pause, "Tạm dừng", "PAUSE")
            else action(android.R.drawable.ic_media_play, "Phát", "PLAY"))
        if (display.next) notification.addAction(action(android.R.drawable.ic_media_next, "Tập sau", "NEXT"))
        val compact = IntArray(1 + listOf(display.previous, display.next).count { it }) { it }
        notification.addAction(action(android.R.drawable.ic_menu_close_clear_cancel, "Dừng phát", "STOP"))
        notification.setStyle(Notification.MediaStyle().setMediaSession(media.sessionToken)
            .setShowActionsInCompactView(*compact))
        manager?.notify(ID, notification.build())
    }

    fun close() {
        coverJob?.cancel()
        coverJob = null
        cover = null
        last = null
        engine?.removeListener(this)
        engine = null
        if (registered) {
            runCatching { app.unregisterReceiver(receiver) }
            registered = false
        }
        session?.let { media ->
            runCatching { media.isActive = false }
            runCatching { media.release() }
            runCatching { manager?.cancel(ID) }
        }
        session = null
    }
}
