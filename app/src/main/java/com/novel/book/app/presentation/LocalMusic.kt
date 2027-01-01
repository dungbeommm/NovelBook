package com.novel.book.app.presentation

import com.novel.book.app.model.PlayerBackdropStyle
import com.novel.book.app.model.DynamicFlowColorMode
import com.novel.book.app.presentation.melox.*
import kotlinx.coroutines.flow.MutableStateFlow
import android.Manifest
import com.novel.book.app.presentation.melox.LyricsOrder
import com.novel.book.app.presentation.melox.LyricsPriority
import com.novel.book.app.presentation.melox.LyricReadings
import android.app.Application
import android.content.ComponentName
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaMetadataRetriever
import androidx.media3.exoplayer.DefaultRenderersFactory
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.compose.runtime.*
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.media3.common.*
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaController
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionToken
import kotlinx.coroutines.*
import java.io.File

private const val MUSIC_PREFS = "local_music_v1"
private const val MUSIC_BACKDROP = "musicBackdropStyle"


internal fun musicBackground(saved: String?, inherited: PlayerBackdropStyle): PlayerBackdropStyle =
    PlayerBackdropStyle.entries.firstOrNull { it.id == saved } ?: inherited

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class LocalMusicService : MediaSessionService(), Player.Listener {
    companion object {
        internal val countdown = SleepCountdown(MainScope())
        private var playback: Player? = null

        internal fun schedulePause(seconds: Int): Boolean {
            val player = playback ?: return false
            countdown.set(seconds) { if (it == 0) player.pause() }
            return true
        }

        internal var activeAudioSession by mutableIntStateOf(0)
            private set
    }

    override fun onAudioSessionIdChanged(audioSessionId: Int) {
        activeAudioSession = audioSessionId
    }

    private lateinit var usage: MediaUsageTracker
    private lateinit var session: MediaSession
    override fun onCreate() {
        super.onCreate()
        val renderers = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(context: Context, enableFloatOutput: Boolean, enableAudioTrackPlaybackParams: Boolean) =
                super.buildAudioSink(context, enableFloatOutput, enableAudioTrackPlaybackParams)?.let(::MusicSpectrumSink)
        }
            .setEnableDecoderFallback(true)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
        val player = ExoPlayer.Builder(this, renderers)
            .setAudioAttributes(AudioAttributes.DEFAULT, true)
            .setHandleAudioBecomingNoisy(true).build()
        usage = MediaUsageTracker(this, MediaStats.MUSIC, player)
        playback = player
        player.addListener(this)
        onAudioSessionIdChanged(player.audioSessionId)
        session = MediaSession.Builder(this, player).build()
    }
    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo) = session
    override fun onDestroy() {
        countdown.cancel()
        usage.close()
        playback = null
        session.player.removeListener(this)
        onAudioSessionIdChanged(0)
        session.player.release()
        session.release()
        super.onDestroy()
    }
}

internal fun nextQueueIndex(from: Int, current: Int, size: Int): Int? {
    if (from !in 0 until size || current !in 0 until size || from == current || from == current + 1) return null
    return if (from < current) current else current + 1
}

internal inline fun queueMediaIndex(index: Int, id: String, count: Int, mediaId: (Int) -> String): Int {
    if (index in 0 until count && mediaId(index) == id) return index
    return (0 until count).firstOrNull { mediaId(it) == id } ?: -1
}

internal data class Song(val id: String, val title: String, val artist: String, val album: String,
    val folder: String, val artwork: String, val duration: Long, val sizeBytes: Long = 0L,
    val filename: String = title, val bitrate: Int = 0, val added: Long = 0L, val mime: String = "", val volume: String = "",
    val albumArtist: String? = null, val year: Int? = null, val trackNumber: Int? = null, val discNumber: Int? = null,
    val metadataRevision: Long = 0) {
    fun media() = MediaItem.Builder().setMediaId(id).setUri(id).setMediaMetadata(
        MediaMetadata.Builder().setTitle(title).setArtist(artist).setAlbumTitle(album)
            .setArtworkUri(Uri.parse(artwork)).build()).build()
}

internal fun needsMusicResume(playWhenReady: Boolean, state: Int): Boolean =
    !playWhenReady || state == Player.STATE_ENDED || state == Player.STATE_IDLE

internal val audioPermission get() = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO
    else Manifest.permission.READ_EXTERNAL_STORAGE

internal val localAudioExtensions = setOf("mp3", "flac", "wav", "aac", "m4a", "mp4", "ogg", "oga",
    "opus", "mka", "webm", "amr", "3gp", "ac3", "ec3", "eac3", "alac", "m4b", "weba")

private fun readImportedSong(context: Context, uri: Uri): Song? {
    val (name, size) = context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
        if (!cursor.moveToFirst()) return null
        val nameColumn = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        val sizeColumn = cursor.getColumnIndex(OpenableColumns.SIZE)
        val name = if (nameColumn >= 0) cursor.getString(nameColumn) else null
        val size = if (sizeColumn >= 0 && !cursor.isNull(sizeColumn)) cursor.getLong(sizeColumn) else 0L
        (name ?: uri.lastPathSegment ?: return null) to size.coerceAtLeast(0L)
    } ?: return null
    val mime = context.contentResolver.getType(uri)
    if (mime?.startsWith("audio/") != true && name.substringAfterLast('.', "").lowercase() !in localAudioExtensions) return null
    val retriever = MediaMetadataRetriever()
    try {
        val metadataAvailable = runCatching { retriever.setDataSource(context, uri) }.isSuccess
        fun value(key: Int) = if (metadataAvailable) {
            runCatching { retriever.extractMetadata(key) }.getOrNull()?.takeIf { it.isNotBlank() }
        } else null
        val duration = value(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        return Song(uri.toString(), value(MediaMetadataRetriever.METADATA_KEY_TITLE) ?: name.substringBeforeLast('.'),
            value(MediaMetadataRetriever.METADATA_KEY_ARTIST) ?: "Chưa rõ nghệ sĩ",
            value(MediaMetadataRetriever.METADATA_KEY_ALBUM) ?: "Không rõ album", "Tệp đã thêm", "", duration, size,
            name, value(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toIntOrNull() ?: 0, mime = mime.orEmpty(),
            albumArtist = musicMetadataName(value(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST)),
            year = musicMetadataYear(value(MediaMetadataRetriever.METADATA_KEY_YEAR))
                ?: musicMetadataYear(value(MediaMetadataRetriever.METADATA_KEY_DATE)),
            trackNumber = musicMetadataNumber(value(MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER)),
            discNumber = musicMetadataNumber(value(MediaMetadataRetriever.METADATA_KEY_DISC_NUMBER)))
    } finally {
        retriever.release()
    }
}

private fun readSongs(context: Context, onlyIds: List<Long>? = null): List<Song> {
    // Query indexed tags rather than opening each MediaStore track. Some OEM providers
    // reject optional columns (notably album_artist and bitrate); retry a smaller projection.
    val canQueryBitrate = Build.VERSION.SDK_INT >= 30
    return try {
        querySongs(context, canQueryBitrate, true, onlyIds)
    } catch (_: IllegalArgumentException) {
        try {
            querySongs(context, canQueryBitrate, false, onlyIds)
        } catch (failure: IllegalArgumentException) {
            if (!canQueryBitrate) throw failure
            try {
                querySongs(context, false, true, onlyIds)
            } catch (_: IllegalArgumentException) {
                querySongs(context, false, false, onlyIds)
            }
        }
    }
}

private fun querySongs(context: Context, withBitrate: Boolean, withAlbumArtist: Boolean, onlyIds: List<Long>?): List<Song> {
    if (onlyIds != null && onlyIds.isEmpty()) return emptyList()
    // VOLUME_EXTERNAL is the merged view of all currently mounted shared volumes.
    val uri = if (Build.VERSION.SDK_INT >= 29) MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        else MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
    val folder = if (Build.VERSION.SDK_INT >= 29) MediaStore.MediaColumns.RELATIVE_PATH else MediaStore.MediaColumns.DATA
    val columns = arrayOf("_id", "title", "artist", "album", "album_id", folder, "duration", "_size", "_display_name", "date_added", "mime_type", "year", "track") +
        (if (withBitrate) arrayOf("bitrate") else emptyArray<String>()) +
        (if (withAlbumArtist) arrayOf("album_artist") else emptyArray<String>()) +
        (if (Build.VERSION.SDK_INT >= 29) arrayOf(MediaStore.MediaColumns.VOLUME_NAME) else emptyArray<String>())
    val selection = onlyIds?.joinToString(prefix = "_id IN (", postfix = ")") { "?" }
    val args = onlyIds?.map { it.toString() }?.toTypedArray()
    return buildList {
        checkNotNull(context.contentResolver.query(uri, columns, selection, args, "title COLLATE NOCASE")).use { c ->
            val bitrateColumn = c.getColumnIndex("bitrate")
            val albumArtistColumn = c.getColumnIndex("album_artist")
            val volumeColumn = if (Build.VERSION.SDK_INT >= 29) c.getColumnIndex(MediaStore.MediaColumns.VOLUME_NAME) else -1
            while (c.moveToNext()) {
                val path = c.getString(5).orEmpty().trimEnd('/')
                val trackIndex = c.getInt(12).takeIf { it > 0 }
                add(Song(ContentUris.withAppendedId(uri, c.getLong(0)).toString(),
                    c.getString(1) ?: "Không tên", c.getString(2)?.takeUnless { it == "<unknown>" } ?: "Chưa rõ nghệ sĩ",
                    c.getString(3)?.takeUnless { it == "<unknown>" } ?: "Không rõ album",
                    (if (Build.VERSION.SDK_INT >= 29) path else path.substringBeforeLast('/')).ifEmpty { "Bộ nhớ" },
                    "content://media/external/audio/albumart/" + c.getLong(4), c.getLong(6), if (c.isNull(7)) 0L else c.getLong(7).coerceAtLeast(0L),
                    c.getString(8).orEmpty(), if (bitrateColumn >= 0) c.getInt(bitrateColumn) else 0, c.getLong(9), c.getString(10).orEmpty(),
                    if (volumeColumn >= 0) c.getString(volumeColumn).orEmpty() else "",
                    albumArtist = musicMetadataName(if (albumArtistColumn >= 0) c.getString(albumArtistColumn) else null),
                    year = c.getInt(11).takeIf { it in 1..9999 },
                    trackNumber = trackIndex?.rem(1000)?.takeIf { it > 0 },
                    discNumber = trackIndex?.div(1000)?.takeIf { it > 0 }))
            }
        }
    }
}

internal fun musicQueueDirection(from: Int, to: Int) = if (to >= 0 && to < from) -1 else 1

internal enum class MusicCover(val label: String) { NORMAL("Thường"), CIRCLE("Tròn"), IMMERSIVE("Toàn màn hình") }

internal data class MusicAppearance(
    val cover: MusicCover = MusicCover.NORMAL,
    val rectangular: Boolean = true,
    val immersiveRectangular: Boolean = false,
    val flip: Boolean = true,
    val flow: DynamicFlowColorMode = DynamicFlowColorMode.SYSTEM,
    val immersive: DynamicFlowColorMode = DynamicFlowColorMode.ADAPTIVE,
) {
    val colorMode get() = if (cover == MusicCover.IMMERSIVE) immersive else flow
}

internal fun musicScanMessage(before: Map<String, Song>, after: Map<String, Song>): String {
    val added = after.keys.count { it !in before }
    val removed = before.keys.count { it !in after }
    val updated = after.count { (id, song) -> id in before && before[id] != song }
    return buildList {
        if (added > 0) add("Quét được $added bài hát mới")
        if (removed > 0) add("Đã xóa $removed bài hát")
        if (updated > 0) add("Đã cập nhật $updated bài hát")
    }.joinToString(" · ").ifEmpty { "Không có gì thay đổi" }
}

internal class LocalMusic(private val app: Application, private val scope: CoroutineScope,
    private val sessions: MiniSessionStore) : Player.Listener, MediaController.Listener {
    private val prefs = app.getSharedPreferences(MUSIC_PREFS, Context.MODE_PRIVATE)
    private val display = androidx.compose.runtime.mutableStateMapOf<String, Int>()
    fun option(name: String, default: Int = 0) = display[name] ?: prefs.getInt("display_$name", default)
    fun optionEnabled(name: String, default: Boolean = false) = option(name, if (default) 1 else 0) == 1
    fun setOption(name: String, value: Int) {
        display[name] = value
        prefs.edit().putInt("display_$name", value).apply()
    }
    val advanceLyrics get() = wordMode != 3 && optionEnabled("early")
    val translations get() = optionEnabled("translation", true)

    private fun ids(key: String) = prefs.getString(key, "").orEmpty().lines().filter(String::isNotBlank)
    private fun save(key: String, list: List<String>) = prefs.edit().putString(key, list.joinToString("\n")).apply()
    var hiddenIds by mutableStateOf(ids("hidden_tracks").toSet())
        private set
    var playlistNames by mutableStateOf(ids("playlist_names"))
        private set
    var playlistFilter by mutableStateOf<String?>(null)
    var playlistRevision by mutableIntStateOf(0)
        private set

    fun playlist(name: String) = ids("playlist:$name")
    fun addToPlaylist(name: String, song: Song) {
        if (name.isBlank()) return
        val updated = (playlist(name) + song.id).distinct()
        playlistNames = (playlistNames + name).distinct()
        prefs.edit().putString("playlist_names", playlistNames.joinToString("\n"))
            .putString("playlist:$name", updated.joinToString("\n")).apply()
        playlistRevision++
    }

    fun hideSong(song: Song) {
        hiddenIds = hiddenIds + song.id
        save("hidden_tracks", hiddenIds.toList())
    }

    fun restoreHidden() {
        hiddenIds = emptySet()
        save("hidden_tracks", emptyList())
    }

    fun fileDeleted(song: Song) {
        save("imported", ids("imported") - song.id)
        save("recent", ids("recent") - song.id)
        recent = recent.filterNot { it.id == song.id }
        playlistNames.forEach { name -> save("playlist:$name", playlist(name) - song.id) }
        playlistRevision++
        refresh()
    }

    private fun lyricFile(song: Song): File {
        val key = android.util.Base64.encodeToString(song.id.toByteArray(), android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP)
        return File(File(app.filesDir, "local_music_lyrics"), key.chunked(100).joinToString("/") + ".txt")
    }

    var lyricsFolder by mutableStateOf(prefs.getString("lyrics_folder", null))
        private set
    var lyricDelay by mutableIntStateOf(0)
    fun lyricDelayFor(song: Song): Int =
        if (current?.id == song.id) lyricDelay else prefs.getInt("offset:" + song.id, 0)

    fun setTrackLyricDelay(song: Song, delay: Int, persist: Boolean = true) {
        val resolved = delay.coerceIn(-5000, 5000)
        if (current?.id == song.id) lyricDelay = resolved
        if (persist) prefs.edit().putInt("offset:" + song.id, resolved).apply()
    }
    var hideControlsOnLyrics by mutableStateOf(prefs.getBoolean("hide_controls_on_lyrics", false))
        private set
    var showArtworkLyrics by mutableStateOf(prefs.getBoolean("show_artwork_lyrics", false))
        private set

    fun hideLyricControls(hide: Boolean) {
        hideControlsOnLyrics = hide
        prefs.edit().putBoolean("hide_controls_on_lyrics", hide).apply()
    }

    fun showLyricsUnderCover(show: Boolean) {
        showArtworkLyrics = show
        prefs.edit().putBoolean("show_artwork_lyrics", show).apply()
    }

    var lyricSize by mutableIntStateOf(prefs.getInt("lyrics_size", 24))
        private set
    fun resizeLyrics(size: Int) {
        lyricSize = size.coerceIn(16, 48)
        prefs.edit().putInt("lyrics_size", lyricSize).apply()
    }

    fun selectLyricsFolder(uri: Uri) {
        try {
            app.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            lyricsFolder = uri.toString()
            prefs.edit().putString("lyrics_folder", lyricsFolder).apply()
        } catch (_: SecurityException) {
            error = "Không có quyền đọc thư mục lời bài hát"
        }
    }

    suspend fun restoreLyrics(song: Song) = withContext(Dispatchers.IO) {
        lyricFile(song).delete()
        lyricRevision++
        lyrics(song)
    }

    suspend fun lyrics(song: Song): String? = withContext(Dispatchers.IO) {
        runCatching { lyricFile(song).readText() }.getOrNull()?.let { return@withContext it }
        val order = lyricOrder
        val files by lazy { companionFiles(app, song, lyricsFolder) }
        fun read(ext: String) = files[ext]?.let { runCatching { readLyricText(app, it) }.getOrNull() }
            ?.takeIf { it.isNotBlank() }
        order.items.firstNotNullOfOrNull { item ->
            when (item) {
                LyricsPriority.EMBEDDED -> embeddedLyrics(app, song,
                    order.items.indexOf(LyricsPriority.TTML) < order.items.indexOf(LyricsPriority.LRC))
                LyricsPriority.LRC -> read("lrc") ?: read("spl")
                LyricsPriority.TTML -> read("ttml")
                LyricsPriority.OTHER -> order.otherFormats.firstNotNullOfOrNull { read(it.name.lowercase()) }
                    ?: read("srt") ?: read("vtt") ?: read("txt")
            }
        }
    }

    suspend fun importLyrics(song: Song, uri: Uri): String = withContext(Dispatchers.IO) {
        val raw = readLyricText(app, uri) ?: error("Empty lyrics")
        val file = lyricFile(song)
        file.parentFile?.mkdirs()
        file.writeText(raw)
        lyricRevision++
        raw
    }

    fun importAudio(uris: List<Uri>) {
        if (uris.isEmpty()) return
        scope.launch {
            val accepted = withContext(Dispatchers.IO) {
                uris.filter { uri ->
                    runCatching {
                        if (readImportedSong(app, uri) == null) false
                        else {
                            app.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            true
                        }
                    }.getOrDefault(false)
                }
            }
            save("imported", (ids("imported") + accepted.map(Uri::toString)).distinct())
            if (accepted.size != uris.size) error = "Một số tệp không thể thêm vào thư viện"
            refresh()
        }
    }
    var granted by mutableStateOf(ContextCompat.checkSelfPermission(app, audioPermission) == PackageManager.PERMISSION_GRANTED)
    var deviceStorage by mutableStateOf<DeviceMusicStorage?>(null)
        private set
    var loading by mutableStateOf(false)
    var songs by mutableStateOf(emptyList<Song>())
    val directories by derivedStateOf { musicDirectories(songs.filterNot { it.id in hiddenIds }) }
    private var byId = emptyMap<String,Song>()
    var recent by mutableStateOf(emptyList<Song>())
    var recentLoaded by mutableStateOf(false)
        private set
    var queue by mutableStateOf(emptyList<Song>())
    var current by mutableStateOf<Song?>(null)
        private set
    private var sessionTrackId by mutableStateOf<String?>(null)
    val hasMusicSession get() = sessionTrackId != null && current?.id == sessionTrackId
    var playing by mutableStateOf(false)
    var expanded by mutableStateOf(false)
    private fun selectTrack(song: Song?) {
        if (current?.id != song?.id) lyricDelay = prefs.getInt("offset:" + song?.id, 0)
        current = song
    }
    val reveal = PlayerRevealState()
    var category by mutableIntStateOf(0)
    var detailRoutes by mutableStateOf<List<MusicDetailRoute>>(emptyList())
    var query by mutableStateOf("")
    val browsingGroups get() = category != 0
    var songSort by mutableStateOf(MusicSort.TITLE)
    var groupSort by mutableStateOf(MusicSort.TITLE)
    var descending by mutableStateOf(false)
    private var storedAlbumSortConfig by mutableStateOf(MusicAlbumSortConfig(
        MusicAlbumSortField.entries.firstOrNull { it.name == prefs.getString("album_sort", null) } ?: MusicAlbumSortField.ALBUM,
        prefs.getBoolean("album_sort_descending", false),
        MusicAlbumGridStyle.entries.firstOrNull { it.name == prefs.getString("album_grid_style", null) } ?: MusicAlbumGridStyle.THREE,
    ))
    val albumSortConfig get() = storedAlbumSortConfig
    private var storedArtistSortConfig by mutableStateOf(MusicArtistSortConfig(
        MusicArtistSortField.entries.firstOrNull { it.name == prefs.getString("artist_sort", null) } ?: MusicArtistSortField.NAME,
        prefs.getBoolean("artist_sort_descending", false),
    ))
    val artistSortConfig get() = storedArtistSortConfig

    fun setAlbumSortConfig(config: MusicAlbumSortConfig) {
        storedAlbumSortConfig = config
        prefs.edit().putString("album_sort", config.field.name)
            .putBoolean("album_sort_descending", config.descending)
            .putString("album_grid_style", config.gridStyle.name).apply()
    }

    fun setArtistSortConfig(config: MusicArtistSortConfig) {
        storedArtistSortConfig = config
        prefs.edit().putString("artist_sort", config.field.name)
            .putBoolean("artist_sort_descending", config.descending).apply()
    }

    var queueVisible by mutableStateOf(false)
    var shuffleRequest by mutableIntStateOf(0)
    var actionSong by mutableStateOf<Song?>(null)
    var appearance by mutableStateOf(MusicAppearance(
        MusicCover.entries.firstOrNull { it.name == prefs.getString("coverShape", null) } ?: MusicCover.NORMAL,
        prefs.getBoolean("rectangularArt", true), prefs.getBoolean("immersiveRect", false),
        prefs.getBoolean("flipArt", true),
        DynamicFlowColorMode.entries.firstOrNull { it.id == prefs.getString("flowColor", null) } ?: DynamicFlowColorMode.SYSTEM,
        DynamicFlowColorMode.entries.firstOrNull { it.id == prefs.getString("immersiveColor", null) } ?: DynamicFlowColorMode.ADAPTIVE,
    ))
        private set

    fun updateAppearance(next: MusicAppearance) {
        appearance = next
        prefs.edit().putString("coverShape", next.cover.name).putBoolean("rectangularArt", next.rectangular)
            .putBoolean("immersiveRect", next.immersiveRectangular).putBoolean("flipArt", next.flip)
            .putString("flowColor", next.flow.id).putString("immersiveColor", next.immersive.id).apply()
    }

    var fallbackLyrics by mutableStateOf(emptyList<Pair<Long, String>>())
    var lyricState by mutableStateOf<LyricsUiState>(LyricsUiState.Loading)
    val lyricClock = MutableStateFlow(PlaybackUiState("", 0, 0, false, 1f, 0))
    var discontinuity by mutableLongStateOf(0L)
        private set
    var transitionDirection by mutableIntStateOf(1)
        private set

    var musicBackdropStyle by mutableStateOf(musicBackground(prefs.getString(MUSIC_BACKDROP, null), PlayerBackdropStyle.BLURRED))
        private set

    fun inheritBackdrop(previous: PlayerBackdropStyle) {
        if (!prefs.contains(MUSIC_BACKDROP)) changeBackdrop(previous)
    }

    fun changeBackdrop(style: PlayerBackdropStyle) {
        musicBackdropStyle = style
        prefs.edit().putString(MUSIC_BACKDROP, style.id).apply()
    }


    var speed by mutableFloatStateOf(prefs.getFloat("music_speed", 1f).coerceIn(.5f, 2f))
        private set
    var lyricBlur by mutableStateOf(prefs.getBoolean("lyric_blur", false))
        private set
    var wordMode by mutableIntStateOf(prefs.getInt("word_mode", 0))
        private set
    var lyricWeight by mutableIntStateOf(prefs.getInt("lyrics_weight", 400))
        private set
    var showReadings by mutableStateOf(prefs.getBoolean("lyric_readings", true))
        private set
    var previewSize by mutableIntStateOf(prefs.getInt("preview_size", 16))
        private set
    var miniLyrics by mutableStateOf(prefs.getBoolean("mini_lyrics", true))
        private set
    val readings by lazy { LyricReadings { app.assets.open("readings/$it") } }
    var lyricOrder by mutableStateOf(LyricsOrder.restore(prefs.getString("lyrics_order", null),
        if (prefs.getBoolean("lyrics_external", false)) "SIDECAR" else "EMBEDDED",
        prefs.getString("lyrics_other", null) ?: if (prefs.getBoolean("lyrics_ttml", false)) "TTML" else "LRC"))
        private set

    fun prioritize(order: LyricsOrder) {
        lyricOrder = order
        prefs.edit().putString("lyrics_order", order.items.joinToString(",") { it.name })
            .putString("lyrics_other", order.otherFirst.name).apply()
    }

    var lyricRevision by mutableIntStateOf(0)
        private set

    fun lyricOptions(weight: Int = lyricWeight, mini: Boolean = miniLyrics,
                     readings: Boolean = showReadings, preview: Int = previewSize) {
        showReadings = readings
        previewSize = preview
        lyricWeight = weight
        miniLyrics = mini
        prefs.edit().putBoolean("lyric_readings", readings).putInt("preview_size", preview)
            .putInt("lyrics_weight", weight).putBoolean("mini_lyrics", mini)
            .apply()
    }

    var lyricAlign by mutableIntStateOf(prefs.getInt("lyric_align", 0))
        private set

    fun changeLyricStyle(blur: Boolean = lyricBlur, motion: Int = wordMode, align: Int = lyricAlign) {
        lyricBlur = blur
        wordMode = motion
        lyricAlign = align
        prefs.edit().putBoolean("lyric_blur", blur).putInt("word_mode", motion)
            .putInt("lyric_align", align).apply()
    }

    fun changeSpeed(value: Float) {
        speed = value.coerceIn(.5f, 2f)
        controller?.setPlaybackSpeed(speed)
        prefs.edit().putFloat("music_speed", speed).apply()
    }

    var pane by mutableStateOf("")
    var repeat by mutableIntStateOf(Player.REPEAT_MODE_OFF)
    var shuffle by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    val countdown get() = LocalMusicService.countdown
    private var scan: Job? = null
    private var controller: MediaController? = null
    private var connecting = false
    private var released = false
    private var pending: (() -> Unit)? = null
    var beforePlay: (() -> Unit)? = null
    val position get() = controller?.currentPosition ?: 0L
    val duration get() = controller?.duration?.takeIf { it > 0 } ?: current?.duration ?: 0L

    // Resolve only the persisted recent IDs for Home. The full scan may finish first.
    init {
        val canScan = granted
        scope.launch {
            val preview = withContext(Dispatchers.IO) {
                val saved = ids("recent").take(20)
                if (saved.isEmpty()) return@withContext emptyList<Song>()
                val imported = ids("imported").toSet()
                val mediaIds = if (canScan) saved.filterNot { it in imported }
                    .mapNotNull { it.toUri().lastPathSegment?.toLongOrNull() } else emptyList()
                val media = runCatching { readSongs(app, mediaIds) }.getOrDefault(emptyList()).associateBy { it.id }
                saved.mapNotNull { id ->
                    if (id in imported) runCatching { readImportedSong(app, id.toUri()) }.getOrNull()
                    else media[id]
                }
            }
            if (!recentLoaded) {
                recent = preview
                byId = preview.associateBy { it.id }
                recentLoaded = true
            }
        }
    }

    // A tag edit can change embedded lyrics/cover without changing the MediaStore URI.
    private val externalEditRevisions = mutableMapOf<String, Long>()
    fun onExternalMetadataReturned(songId: String) {
        externalEditRevisions[songId] = (externalEditRevisions[songId] ?: 0L) + 1L
        if (current?.id == songId) lyricRevision++
        refreshLibrary(false)
    }

    fun refresh() = refreshLibrary(false)
    fun pullRefresh() = refreshLibrary(true)

    private fun refreshLibrary(manual: Boolean) {
        val before = byId
        scan?.cancel()
        granted = ContextCompat.checkSelfPermission(app, audioPermission) == PackageManager.PERMISSION_GRANTED
        val canScan = granted
        val imported = ids("imported")
        scan = scope.launch {
            loading = true
            try {
                val revisions = externalEditRevisions.toMap()
                val (rows, index, storage) = withContext(Dispatchers.IO) {
                    val indexed = if (canScan) readSongs(app) else emptyList()
                    // MediaStore uses seconds. For SAF documents the persisted grant records the import time.
                    val addedAt = if (imported.isEmpty()) emptyMap() else
                        app.contentResolver.persistedUriPermissions.associate { it.uri to it.persistedTime.coerceAtLeast(0L) / 1000 }
                    val documents = imported.mapNotNull { id ->
                        val uri = id.toUri()
                        runCatching { readImportedSong(app, uri) }.getOrNull()?.copy(added = addedAt[uri] ?: 0L)
                    }
                    if (manual) check(canScan && documents.size == imported.size)
                    val result = (indexed + documents).distinctBy(Song::id).map { song ->
                        revisions[song.id]?.let { song.copy(metadataRevision = it) } ?: song
                    }
                    Triple(result, result.associateBy { it.id }, measureMusicFiles(app, indexed, documents,
                        canScan, documents.size != imported.size))
                }
                deviceStorage = storage
                songs = rows
                byId = index
                recent = ids("recent").mapNotNull(index::get)
                recentLoaded = true
                if (current?.id !in index) {
                    pause()
                    selectTrack(recent.firstOrNull())
                    queue = emptyList()
                    controller?.clearMediaItems()
                }
                // Replace only presentation metadata for existing media IDs. Do not
                // reset the active controller, queue order, position, or playback.
                current?.id?.let(index::get)?.let(::selectTrack)
                queue = queue.map { index[it.id] ?: it }
                actionSong?.id?.let(index::get)?.let { actionSong = it }
                if (current != null) connect()
                if (manual && isActive) android.widget.Toast.makeText(app, musicScanMessage(before, index),
                    android.widget.Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                deviceStorage = DeviceMusicStorage(0, canScan, incomplete = true)
                error = "Không đọc được thư viện nhạc"
            } finally { if (isActive) loading = false }
        }
    }

    private fun connect() {
        if (controller != null || connecting || released) return
        connecting = true
        val future = MediaController.Builder(app, SessionToken(app, ComponentName(app, LocalMusicService::class.java)))
            .setListener(this).buildAsync()
        future.addListener({
            connecting = false
            if (released) MediaController.releaseFuture(future)
            else try {
                val player = future.get()
                controller = player
                player.setPlaybackSpeed(speed)
                player.addListener(this)
                queue = (0 until player.mediaItemCount).mapNotNull { byId[player.getMediaItemAt(it).mediaId] }
                sync(player)
                val action = pending
                pending = null
                action?.invoke()
            } catch (_: Exception) {
                pending = null
                error = "Không kết nối được trình phát nhạc"
            }
        }, ContextCompat.getMainExecutor(app))
    }

    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
        // Automatic transitions always turn forward, including shuffle and queue wrap.
        if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) transitionDirection = 1
    }

    private fun sync(player: Player) {
        playing = player.isPlaying
        repeat = player.repeatMode
        shuffle = player.shuffleModeEnabled
        sessionTrackId = player.currentMediaItem?.mediaId?.takeIf {
            player.playbackState == Player.STATE_READY || player.playbackState == Player.STATE_BUFFERING
        }
        val song = byId[player.currentMediaItem?.mediaId] ?: return
        selectTrack(song)
        if (playing) {
            sessions.select(MiniSession(MiniKind.MUSIC, song.id))
            if (recent.firstOrNull() != song) {
                recent = (listOf(song) + recent.filterNot { it.id == song.id }).take(20)
                save("recent", recent.map { it.id })
            }
        }
    }
    override fun onEvents(player: Player, events: Player.Events) {
        if (events.contains(Player.EVENT_POSITION_DISCONTINUITY)) discontinuity++
        sync(player)
    }
    override fun onPlayerError(error: PlaybackException) { this.error = "Không phát được bài này. Thử quét lại thư viện." }
    override fun onDisconnected(controller: MediaController) {
        if (this.controller !== controller) return
        this.controller = null
        sessionTrackId = null
        playing = false
    }

    fun play(song: Song, rows: List<Song>, open: Boolean = true) {
        if (song.id !in byId) return
        val player = controller
        if (player == null) {
            pending = { play(song, rows, open) }
            connect()
            return
        }
        beforePlay?.invoke()
        transitionDirection = musicQueueDirection(rows.indexOfFirst { it.id == current?.id }, rows.indexOf(song))
        selectTrack(song)
        sessions.select(MiniSession(MiniKind.MUSIC, song.id))
        queue = rows.takeIf { song in it } ?: listOf(song)
        player.setMediaItems(queue.map { it.media() }, queue.indexOf(song), 0L)
        player.prepare()
        player.play()
        if (open) { pane = ""; expanded = true }
    }

    fun playRecent(song: Song) {
        val player = controller
        if (player == null || player.currentMediaItem?.mediaId != song.id) {
            if (player != null && queue.any { it.id == song.id }) jumpTo(song)
            else play(song, recent, open = false)
        } else if (needsMusicResume(player.playWhenReady, player.playbackState)) {
            resumeTrack(player)
        }
    }

    fun toggle() {
        val player = controller
        if (player == null || player.currentMediaItem?.mediaId != current?.id || player.currentMediaItem == null) {
            current?.let { play(it, songs, false) }
        } else if (needsMusicResume(player.playWhenReady, player.playbackState)) resumeTrack(player)
        else pause()
    }

    private fun resumeTrack(player: Player) {
        beforePlay?.invoke()
        if (player.playbackState == Player.STATE_ENDED) player.seekTo(0L)
        if (player.playbackState == Player.STATE_IDLE) player.prepare()
        player.play()
    }

    fun pause() { pending = null; controller?.pause() }
    fun next() { transitionDirection = 1; controller?.seekToNextMediaItem() }
    fun previous() { transitionDirection = -1; controller?.seekToPrevious() }
    fun seek(ms: Long) { controller?.seekTo(ms) }
    fun cycle() {
        val player = controller ?: return
        val mode = nextMusicMode(shuffle, repeat)
        player.shuffleModeEnabled = mode.first
        player.repeatMode = mode.second
    }

    fun jumpTo(song: Song) {
        val player = controller
        if (player == null || player.mediaItemCount == 0) {
            play(song, queue, open = false)
            return
        }
        val index = queueMediaIndex(queue.indexOf(song), song.id, player.mediaItemCount) { player.getMediaItemAt(it).mediaId }
        if (index < 0) return
        beforePlay?.invoke()
        if (player.currentMediaItemIndex != index) {
            transitionDirection = musicQueueDirection(player.currentMediaItemIndex, index)
            player.seekToDefaultPosition(index)
        }
        if (player.playbackState == Player.STATE_IDLE) player.prepare()
        player.play()
    }

    fun enqueue(song: Song, next: Boolean) {
        if (song.id !in byId) return
        val player = controller
        if (player == null) {
            pending = { enqueue(song, next) }
            connect()
            return
        }
        if (player.mediaItemCount == 0) {
            val initial = listOfNotNull(current, song).distinctBy { it.id }
            queue = initial
            selectTrack(initial.first())
            player.setMediaItems(initial.map { it.media() })
            player.prepare()
            sessions.select(MiniSession(MiniKind.MUSIC, initial.first().id))
            return
        }
        val from = queue.indexOfFirst { it.id == song.id }
        val active = queue.indexOfFirst { it.id == current?.id }
        if (from >= 0) {
            if (next) nextQueueIndex(from, active, queue.size)?.let { moveInQueue(from, it) }
            else error = "Bài hát đã có trong hàng đợi"
            return
        }
        val at = if (next && active >= 0) active + 1 else queue.size
        if (next) player.addMediaItem(player.currentMediaItemIndex + 1, song.media()) else player.addMediaItem(song.media())
        queue = queue.toMutableList().apply { add(at, song) }
    }

    fun clearQueue() {
        pending = null
        controller?.pause()
        controller?.clearMediaItems()
        countdown.cancel()
        queue = emptyList()
        selectTrack(null)
        sessionTrackId = null
        playing = false
        expanded = false
        queueVisible = false
        pane = ""
        if (sessions.session.value?.kind == MiniKind.MUSIC) sessions.select(MiniSession.Empty)
    }

    fun removeQueued(song: Song) {
        val player = controller ?: return
        val index = queue.indexOfFirst { it.id == song.id }
        if (index < 0) return
        if (queue.size == 1) return clearQueue()
        val mediaIndex = queueMediaIndex(index, song.id, player.mediaItemCount) { player.getMediaItemAt(it).mediaId }
        if (mediaIndex < 0) return
        queue = queue.filterNot { it.id == song.id }
        player.removeMediaItem(mediaIndex)
        sync(player)
    }

    fun moveInQueue(from: Int, to: Int) {
        val player = controller ?: return
        if (from == to || from !in queue.indices || to !in queue.indices) return
        // The controller can retain tracks that are no longer in the library.
        fun mediaIndex(index: Int) = queueMediaIndex(index, queue[index].id, player.mediaItemCount) {
            player.getMediaItemAt(it).mediaId
        }
        val source = mediaIndex(from)
        val target = mediaIndex(to)
        if (source < 0 || target < 0 || !player.isCommandAvailable(Player.COMMAND_CHANGE_MEDIA_ITEMS)) {
            error = "Không thể đổi thứ tự hàng đợi hiện tại"
            return
        }
        player.moveMediaItem(source, target)
        queue = queue.toMutableList().apply { add(to, removeAt(from)) }
    }
    fun sleep(seconds: Int) {
        if (!LocalMusicService.schedulePause(seconds)) error = "Hãy mở một bài hát trước khi hẹn giờ"
    }
    fun release() {
        released = true
        controller?.removeListener(this)
        controller?.release()
    }
}
