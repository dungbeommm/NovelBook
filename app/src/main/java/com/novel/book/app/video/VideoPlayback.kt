package com.novel.book.app.video

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.*
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.*
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import okhttp3.OkHttpClient

internal data class TrackOption(val label: String, val group: Int, val track: Int, val selected: Boolean)

@OptIn(UnstableApi::class)
internal object VideoPlayback {
    fun create(context: Context): ExoPlayer {
        val load = DefaultLoadControl.Builder()
            .setBufferDurationsMs(10_000, 35_000, 1_500, 3_000)
            .build()
        return ExoPlayer.Builder(context)
            .setLoadControl(load)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(), true)
            .setHandleAudioBecomingNoisy(true)
            .build()
    }

    fun prepare(player: ExoPlayer, media: Media, index: Int, key: String, startMs: Long, client: OkHttpClient) {
        val stream = media.streams[index]
        val inline = mutableMapOf<Uri, ByteArray>()
        val subtitles = media.captions.mapIndexed { i, item ->
            val uri = if (item.url != null) Uri.parse(item.url) else {
                Uri.parse("novelbook-caption://inline/$i").also {
                    inline[it] = requireNotNull(item.vtt).toByteArray()
                }
            }
            MediaItem.SubtitleConfiguration.Builder(uri)
                .setMimeType(MimeTypes.TEXT_VTT).setLanguage(item.language).setLabel(item.label).build()
        }
        val http = OkHttpDataSource.Factory(client)
        val factory = DataSource.Factory { VideoDataSource(http.createDataSource(), inline) }
        val mediaSourceFactory = DefaultMediaSourceFactory(factory)
            .setLoadErrorHandlingPolicy(DefaultLoadErrorHandlingPolicy(1))
        val item = MediaItem.Builder().setMediaId(key).setUri(stream.url)
            .setMimeType(if (stream.format == "hls") MimeTypes.APPLICATION_M3U8 else MimeTypes.VIDEO_MP4)
            .setSubtitleConfigurations(subtitles)
        if (stream.live) {
            // Stay near the live edge with a small safety margin instead
            // of drifting to the start of the DVR window.
            item.setLiveConfiguration(MediaItem.LiveConfiguration.Builder()
                .setTargetOffsetMs(12_000).setMinOffsetMs(6_000).setMaxOffsetMs(30_000)
                .build())
        }
        val videoSource = mediaSourceFactory.createMediaSource(item.build())
        // Adaptive video-only + separate audio (YouTube): merge both
        // sources so playback has sound, like NewPipe/GreenTube/PureTuber.
        // Live audio may itself be an HLS playlist (demuxed variant).
        val source: MediaSource = if (stream.audioUrl != null) {
            val audioHls = stream.audioUrl.substringBefore('?').endsWith(".m3u8") ||
                "/hls_playlist/" in stream.audioUrl || "/hls_variant/" in stream.audioUrl
            val audioSource = mediaSourceFactory.createMediaSource(
                MediaItem.Builder().setMediaId("$key/audio").setUri(stream.audioUrl)
                    .setMimeType(if (audioHls) MimeTypes.APPLICATION_M3U8 else MimeTypes.AUDIO_MP4).build()
            )
            MergingMediaSource(videoSource, audioSource)
        } else videoSource
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon().clearOverrides().build()
        // Live starts at the default (live-edge) position; a stored
        // resume position would seek into the DVR window.
        if (stream.live) player.setMediaSource(source)
        else player.setMediaSource(source, startMs.coerceAtLeast(0))
        player.prepare()
    }

    fun tracks(player: Player, type: Int): List<TrackOption> = buildList {
        player.currentTracks.groups.forEachIndexed { g, group ->
            if (group.type != type) return@forEachIndexed
            for (i in 0 until group.length) {
                if (!group.isTrackSupported(i)) continue
                val format = group.getTrackFormat(i)
                val label = if (type == C.TRACK_TYPE_VIDEO && format.height > 0) {
                    "${format.height}p"
                } else {
                    val fallback = when (type) {
                        C.TRACK_TYPE_AUDIO -> "Rãnh âm thanh"
                        C.TRACK_TYPE_TEXT -> "Phụ đề"
                        else -> "Luồng phát"
                    }
                    filmTrackLabel(format.label, format.language, "$fallback ${size + 1}")
                }
                add(TrackOption(label, g, i, group.isTrackSelected(i)))
            }
        }
    }

    fun choose(player: Player, type: Int, option: TrackOption?) {
        val builder = player.trackSelectionParameters.buildUpon()
            .clearOverridesOfType(type)
            .setTrackTypeDisabled(type, type == C.TRACK_TYPE_TEXT && option == null)
        if (option != null) {
            val group = player.currentTracks.groups.getOrNull(option.group) ?: return
            if (group.type != type || option.track !in 0 until group.length) return
            builder.setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, option.track))
        }
        player.trackSelectionParameters = builder.build()
    }

    fun httpStatus(error: PlaybackException) =
        generateSequence<Throwable>(error) { it.cause }
            .filterIsInstance<HttpDataSource.InvalidResponseCodeException>().firstOrNull()?.responseCode

    fun policyFailure(error: PlaybackException): VideoFailure? =
        generateSequence<Throwable>(error) { it.cause }.filterIsInstance<VideoFailure>().firstOrNull()
}

// Never fall back to DefaultDataSource's file/content/asset handlers on an untrusted HLS URI.
@OptIn(UnstableApi::class)
private class VideoDataSource(
    private val http: DataSource,
    private val inline: Map<Uri, ByteArray>,
) : DataSource by http {
    private var source = http
    override fun open(dataSpec: DataSpec): Long {
        source = inline[dataSpec.uri]?.let { ByteArrayDataSource(it) } ?: http
        if (source === http && dataSpec.uri.scheme != "https") throw VideoFailure(VideoFailureKind.ADDRESS)
        return source.open(dataSpec)
    }
    override fun read(buffer: ByteArray, offset: Int, length: Int) = source.read(buffer, offset, length)
    override fun getUri(): Uri? = source.uri
    override fun close() = source.close()
}
