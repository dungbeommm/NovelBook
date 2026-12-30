package com.novel.book.app.presentation

import android.Manifest
import android.app.Application
import android.content.ComponentName
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.compose.runtime.*
import androidx.core.content.ContextCompat
import androidx.media3.common.*
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaController
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionToken
import kotlinx.coroutines.*
import java.io.File

class LocalMusicService : MediaSessionService() {
    private lateinit var session: MediaSession
    override fun onCreate() {
        super.onCreate()
        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(AudioAttributes.DEFAULT, true)
            .setHandleAudioBecomingNoisy(true).build()
        session = MediaSession.Builder(this, player).build()
    }
    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo) = session
    override fun onDestroy() {
        session.player.release()
        session.release()
        super.onDestroy()
    }
}

internal data class Song(val id: String, val title: String, val artist: String, val album: String,
    val folder: String, val artwork: String, val duration: Long, val sizeBytes: Long = 0L) {
    fun media() = MediaItem.Builder().setMediaId(id).setUri(id).setMediaMetadata(
        MediaMetadata.Builder().setTitle(title).setArtist(artist).setAlbumTitle(album)
            .setArtworkUri(Uri.parse(artwork)).build()).build()
}

internal val audioPermission get() = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO
    else Manifest.permission.READ_EXTERNAL_STORAGE

internal val localAudioExtensions = setOf("mp3", "flac", "wav", "aac", "m4a", "mp4", "ogg", "oga",
    "opus", "mka", "webm", "amr", "3gp", "ac3", "ec3")

private fun readImportedSong(context: Context, uri: Uri): Song? {
    val (name, size) = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
        ?.use { if (it.moveToFirst()) (it.getString(0) ?: return null) to it.getLong(1).coerceAtLeast(0L) else null }
        ?: return null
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
            value(MediaMetadataRetriever.METADATA_KEY_ALBUM) ?: "Không rõ album", "Tệp đã thêm", "", duration, size)
    } finally {
        retriever.release()
    }
}

private fun readSongs(context: Context): List<Song> {
    val uri = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
    val folder = if (Build.VERSION.SDK_INT >= 29) MediaStore.MediaColumns.RELATIVE_PATH else MediaStore.MediaColumns.DATA
    val columns = arrayOf("_id", "title", "artist", "album", "album_id", folder, "duration", "_size")
    return buildList {
        context.contentResolver.query(uri, columns, "is_music != 0 AND duration > 0", null, "title COLLATE NOCASE")?.use { c ->
            while (c.moveToNext()) {
                val path = c.getString(5).orEmpty().trimEnd('/')
                add(Song(ContentUris.withAppendedId(uri, c.getLong(0)).toString(),
                    c.getString(1) ?: "Không tên", c.getString(2)?.takeUnless { it == "<unknown>" } ?: "Chưa rõ nghệ sĩ",
                    c.getString(3) ?: "Không rõ album",
                    (if (Build.VERSION.SDK_INT >= 29) path else path.substringBeforeLast('/')).ifEmpty { "Bộ nhớ" },
                    "content://media/external/audio/albumart/" + c.getLong(4), c.getLong(6), c.getLong(7).coerceAtLeast(0L)))
            }
        }
    }
}

internal class LocalMusic(private val app: Application, private val scope: CoroutineScope,
    private val sessions: MiniSessionStore) : Player.Listener, MediaController.Listener {
    private val prefs = app.getSharedPreferences("local_music_v1", Context.MODE_PRIVATE)
    private fun ids(key: String) = prefs.getString(key, "").orEmpty().lines().filter(String::isNotBlank)
    private fun save(key: String, list: List<String>) = prefs.edit().putString(key, list.joinToString("\n")).apply()
    private fun lyricFile(song: Song): File {
        val key = android.util.Base64.encodeToString(song.id.toByteArray(), android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP)
        return File(File(app.filesDir, "local_music_lyrics"), key.chunked(100).joinToString("/") + ".txt")
    }

    suspend fun lyrics(song: Song): String? = withContext(Dispatchers.IO) {
        runCatching { lyricFile(song).readText() }.getOrNull()
    }

    suspend fun importLyrics(song: Song, uri: Uri): String = withContext(Dispatchers.IO) {
        val raw = app.contentResolver.openInputStream(uri)?.bufferedReader()?.use { reader ->
            val buffer = CharArray(4096)
            buildString {
                while (true) {
                    val count = reader.read(buffer)
                    if (count < 0) break
                    require(length + count <= 256_000)
                    append(buffer, 0, count)
                }
            }
        }?.trimStart('\uFEFF')?.takeIf(String::isNotBlank) ?: error("Empty lyrics")
        val file = lyricFile(song)
        file.parentFile?.mkdirs()
        file.writeText(raw)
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
    var granted by mutableStateOf(false)
    var loading by mutableStateOf(false)
    var songs by mutableStateOf(emptyList<Song>())
    private var byId = emptyMap<String,Song>()
    var recent by mutableStateOf(emptyList<Song>())
    var favorites by mutableStateOf(ids("favorites").toSet())
    var playlist by mutableStateOf(ids("playlist"))
    var queue by mutableStateOf(emptyList<Song>())
    var current by mutableStateOf<Song?>(null)
    var playing by mutableStateOf(false)
    var expanded by mutableStateOf(false)
    var openingDrag by mutableFloatStateOf(0f)
    var draggingOpen by mutableStateOf(false)
    var searching by mutableStateOf(false)
    var pane by mutableStateOf("")
    var repeat by mutableIntStateOf(Player.REPEAT_MODE_OFF)
    var shuffle by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    var timerMinutes by mutableIntStateOf(0)
    private var timer: Job? = null
    private var scan: Job? = null
    private var controller: MediaController? = null
    private var connecting = false
    private var released = false
    private var pending: (() -> Unit)? = null
    var beforePlay: (() -> Unit)? = null
    val position get() = controller?.currentPosition ?: 0L
    val duration get() = controller?.duration?.takeIf { it > 0 } ?: current?.duration ?: 0L

    fun refresh() {
        scan?.cancel()
        granted = ContextCompat.checkSelfPermission(app, audioPermission) == PackageManager.PERMISSION_GRANTED
        val canScan = granted
        val imported = ids("imported")
        scan = scope.launch {
            loading = true
            try {
                val (rows, index) = withContext(Dispatchers.IO) {
                    val indexed = if (canScan) readSongs(app) else emptyList()
                    val documents = imported.mapNotNull { runCatching { readImportedSong(app, Uri.parse(it)) }.getOrNull() }
                    val result = (indexed + documents).distinctBy(Song::id)
                    result to result.associateBy { it.id }
                }
                songs = rows
                byId = index
                recent = ids("recent").mapNotNull(index::get)
                if (current?.id !in index) {
                    pause()
                    current = recent.firstOrNull()
                    queue = emptyList()
                    controller?.clearMediaItems()
                }
                if (current != null) connect()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                error = "Không đọc được thư viện nhạc"
            } finally { loading = false }
        }
    }

    fun toggleSaved(song: Song, favorite: Boolean) {
        if (favorite) {
            favorites = if (song.id in favorites) favorites - song.id else favorites + song.id
            save("favorites", favorites.toList())
        } else {
            playlist = if (song.id in playlist) playlist - song.id else playlist + song.id
            save("playlist", playlist)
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

    private fun sync(player: Player) {
        playing = player.isPlaying
        repeat = player.repeatMode
        shuffle = player.shuffleModeEnabled
        val song = byId[player.currentMediaItem?.mediaId] ?: return
        current = song
        if (playing) {
            sessions.select(MiniSession(MiniKind.MUSIC, song.id))
            if (recent.firstOrNull() != song) {
                recent = (listOf(song) + recent.filterNot { it.id == song.id }).take(20)
                save("recent", recent.map { it.id })
            }
        }
    }
    override fun onEvents(player: Player, events: Player.Events) = sync(player)
    override fun onPlayerError(error: PlaybackException) { this.error = "Không phát được bài này. Thử quét lại thư viện." }
    override fun onDisconnected(controller: MediaController) {
        if (this.controller !== controller) return
        this.controller = null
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
        current = song
        sessions.select(MiniSession(MiniKind.MUSIC, song.id))
        queue = rows.takeIf { song in it } ?: listOf(song)
        player.setMediaItems(queue.map { it.media() }, queue.indexOf(song), 0L)
        player.prepare()
        player.play()
        if (open) { pane = ""; expanded = true }
    }

    fun toggle() {
        val player = controller
        if (player == null || player.currentMediaItem?.mediaId != current?.id || player.currentMediaItem == null) {
            current?.let { play(it, songs, false) }
        } else if (player.playWhenReady && player.playbackState != Player.STATE_ENDED) pause()
        else {
            beforePlay?.invoke()
            if (player.playbackState == Player.STATE_ENDED) player.seekTo(0L)
            if (player.playbackState == Player.STATE_IDLE) player.prepare()
            player.play()
        }
    }
    fun pause() { pending = null; controller?.pause() }
    fun next() { controller?.seekToNextMediaItem() }
    fun previous() { controller?.seekToPrevious() }
    fun seek(ms: Long) { controller?.seekTo(ms) }
    fun shuffleQueue() { controller?.shuffleModeEnabled = !shuffle }
    fun cycle() { controller?.repeatMode = (repeat + 1) % 3 }
    fun sleep(minutes: Int) {
        timer?.cancel()
        timerMinutes = minutes
        if (minutes > 0) timer = scope.launch {
            delay(minutes * 60_000L)
            pause()
            timerMinutes = 0
        }
    }
    fun release() {
        released = true
        controller?.removeListener(this)
        controller?.release()
    }
}
