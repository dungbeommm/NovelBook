package com.novel.book.app

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioManager
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.novel.book.app.model.PlaybackMetadata
import com.novel.book.app.engine.Covers
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Foreground playback owner with a real MediaSession for Android media controls.
 *
 * This is the SINGLE authoritative writer of both the MediaSession and the
 * playback notification (ReadingMediaNotifier no longer posts a competing one). It
 * also separates cheap, frequent position updates from expensive notification
 * rebuilds so the notification/cover art is not repeatedly overwritten or
 * dropped, and so playback ticking stays smooth.
 */
class ReadingPlaybackService : Service() {
    companion object {
        private val running = AtomicBoolean(false)
        @Volatile private var activeInstance: ReadingPlaybackService? = null
        private const val ACTION_UPDATE = "com.novel.book.app.service.UPDATE"
        private const val X_TITLE = "title"
        private const val X_AUTHOR = "author"
        private const val X_CHAPTER = "chapter"
        private const val X_PLAYING = "playing"
        private const val X_BUFFERING = "buffering"
        private const val X_POSITION = "position"
        private const val X_DURATION = "duration"
        private const val X_HAS_PREVIOUS = "hasPrevious"
        private const val X_HAS_NEXT = "hasNext"
        private const val X_STORY_ID = "storyId"
        private const val X_COVER_URL = "coverUrl"
        private const val COVER_MAX_SIZE = 512
        private const val WAKELOCK_TIMEOUT_MS = 30L * 60L * 1000L
        private const val WAKELOCK_RENEW_INTERVAL_MS = 20L * 60L * 1000L
        private const val FOREGROUND_DEMOTE_GRACE_MS = 15_000L

        /**
         * Cập nhật nhanh tiến độ phát trực tiếp trong cùng tiến trình, tránh gọi
         * startService() mỗi 2 giây (gây BackgroundServiceStartNotAllowedException trên Android 12+).
         */
        fun updatePositionIfRunning(
            positionMs: Long,
            durationMs: Long,
            isPlaying: Boolean,
            isBuffering: Boolean,
        ): Boolean {
            val svc = activeInstance ?: return false
            if (svc.destroyed) return false
            svc.mainHandler.post {
                if (!svc.destroyed) {
                    svc.applyPositionTick(positionMs, durationMs, isPlaying, isBuffering)
                }
            }
            return true
        }

        fun update(context: Context, meta: PlaybackMetadata) {
            val svc = activeInstance
            if (svc != null && !svc.destroyed) {
                svc.mainHandler.post {
                    if (!svc.destroyed) {
                        svc.applyMetadataUpdate(
                            newTitle = meta.storyTitle,
                            newAuthor = meta.author,
                            newChapter = meta.chapterTitle.ifBlank { "Ch\u01b0\u01a1ng ${meta.chapterIndex}" },
                            newPlaying = meta.isPlaying,
                            newBuffering = meta.isBuffering,
                            newPosition = meta.positionMs,
                            newDuration = meta.durationMs,
                            newHasPrevious = meta.hasPrevious,
                            newHasNext = meta.hasNext,
                            newStoryId = meta.storyId,
                            newCoverUrl = meta.coverUrl,
                            fromStartCommand = false,
                        )
                    }
                }
                return
            }
            // Không cold-start ForegroundService khi chỉ ở trạng thái tạm dừng ở nền.
            val intent = Intent(context, ReadingPlaybackService::class.java)
                .setAction(ACTION_UPDATE)
                .putExtra(X_TITLE, meta.storyTitle)
                .putExtra(X_AUTHOR, meta.author)
                .putExtra(X_CHAPTER, meta.chapterTitle.ifBlank { "Ch\u01b0\u01a1ng ${meta.chapterIndex}" })
                .putExtra(X_PLAYING, meta.isPlaying)
                .putExtra(X_BUFFERING, meta.isBuffering)
                .putExtra(X_POSITION, meta.positionMs)
                .putExtra(X_DURATION, meta.durationMs)
                .putExtra(X_HAS_PREVIOUS, meta.hasPrevious)
                .putExtra(X_HAS_NEXT, meta.hasNext)
                .putExtra(X_STORY_ID, meta.storyId)
                .putExtra(X_COVER_URL, meta.coverUrl)
            runCatching {
                if (running.get()) {
                    context.startService(intent)
                } else if (meta.isPlaying || meta.isBuffering) {
                    ContextCompat.startForegroundService(context, intent)
                } else {
                    context.startService(intent)
                }
            }.onFailure {
                // Android 12+ can reject a foreground/background service launch after the app
                // has moved to background. Do not let a notification update crash it.
                if (activeInstance == null) running.set(false)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, ReadingPlaybackService::class.java))
        }
    }

    private lateinit var session: MediaSessionCompat
    private val mainHandler = Handler(Looper.getMainLooper())
    private val coverExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "playback-cover").apply { isDaemon = true }
    }
    private var coverTask: Future<*>? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null
    @Volatile private var destroyed = false
    private var isForeground = false

    private var title = "NovelBook"
    private var author = ""
    private var chapter = "\u0110ang \u0111\u1ecdc"
    private var playing = false
    private var buffering = false
    private val keepAlive: Boolean get() = playing || buffering
    private var position = 0L
    private var duration = 1L
    private var hasPrevious = false
    private var hasNext = false
    private var storyId = ""
    private var coverUrl = ""
    private var cover: Bitmap? = null
    private var lastNotificationSig = ""
    private var lastMetadataSig = ""

    // Rut tai nghe / mat ket noi bluetooth KHONG con tu dong tam dung nua.
    // Giu receiver de sau nay con cho moc vao, nhung than ham la no-op.
    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            // No-op co chu y: chi nguoi dung moi duoc tam dung.
        }
    }

    /** Nhan nut Play/Pause/Stop/Next/Prev tu notification action (broadcast noi bo). */
    private val controlReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                ReadingMediaNotifier.ACTION_PLAY -> ReadingMediaBridge.play()
                ReadingMediaNotifier.ACTION_PAUSE -> ReadingMediaBridge.pause()
                ReadingMediaNotifier.ACTION_STOP -> ReadingMediaBridge.stop()
                ReadingMediaNotifier.ACTION_NEXT -> ReadingMediaBridge.next()
                ReadingMediaNotifier.ACTION_PREV -> ReadingMediaBridge.prev()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        destroyed = false
        activeInstance = this
        running.set(true)
        createChannel()
        wakeLock = runCatching {
            val pm = getSystemService(POWER_SERVICE) as? PowerManager
            pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "NovelBook:ReadingPlayback")?.apply {
                setReferenceCounted(false)
            }
        }.getOrNull()
        wifiLock = runCatching {
            val wm = applicationContext.getSystemService(WIFI_SERVICE) as? WifiManager
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                WifiManager.WIFI_MODE_FULL_LOW_LATENCY
            } else {
                @Suppress("DEPRECATION")
                WifiManager.WIFI_MODE_FULL_HIGH_PERF
            }
            wm?.createWifiLock(mode, "NovelBook:ReadingWifi")?.apply {
                setReferenceCounted(false)
            }
        }.getOrNull()
        session = MediaSessionCompat(this, "ReaderPlaybackService").apply {
            setCallback(object : MediaSessionCompat.Callback() {
                // Goi THANG vao ViewModel qua ReadingMediaBridge. Khong mo Activity:
                // mo Activity tu day bi Android 10+ chan khi app o nen, nut tam dung
                // tren thanh media se "khong an".
                override fun onPlay() = ReadingMediaBridge.play()
                override fun onPause() = ReadingMediaBridge.pause()
                override fun onStop() = ReadingMediaBridge.stop()
                override fun onSkipToNext() = ReadingMediaBridge.next()
                override fun onSkipToPrevious() = ReadingMediaBridge.prev()
                override fun onSeekTo(pos: Long) {
                    ReadingMediaBridge.seekTo(pos.coerceIn(0L, duration.coerceAtLeast(1L)))
                }
            })
            setFlags(
                MediaSessionCompat.FLAG_HANDLES_MEDIA_BUTTONS or
                    MediaSessionCompat.FLAG_HANDLES_TRANSPORT_CONTROLS
            )
            isActive = true
        }
        ContextCompat.registerReceiver(
            this,
            noisyReceiver,
            IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        // Nut tren notification (va mot so OEM van goi action PI thay vi session)
        // di qua broadcast NOI BO -> bridge, cung khong mo Activity.
        val filter = IntentFilter().apply {
            addAction(ReadingMediaNotifier.ACTION_PLAY)
            addAction(ReadingMediaNotifier.ACTION_PAUSE)
            addAction(ReadingMediaNotifier.ACTION_STOP)
            addAction(ReadingMediaNotifier.ACTION_NEXT)
            addAction(ReadingMediaNotifier.ACTION_PREV)
        }
        ContextCompat.registerReceiver(
            this,
            controlReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Never resurrect a playback FGS from a sticky/null restart. If the service
        // was launched via startForegroundService(), satisfy the FGS contract before stopping.
        if (intent?.action != ACTION_UPDATE) {
            if (!isForeground) {
                promoteToForeground()
            }
            if (isForeground) {
                runCatching { ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE) }
                isForeground = false
            }
            releaseWakeLock()
            stopSelf(startId)
            return START_NOT_STICKY
        }

        applyMetadataUpdate(
            newTitle = intent.getStringExtra(X_TITLE) ?: title,
            newAuthor = intent.getStringExtra(X_AUTHOR) ?: author,
            newChapter = intent.getStringExtra(X_CHAPTER) ?: chapter,
            newPlaying = intent.getBooleanExtra(X_PLAYING, playing),
            newBuffering = intent.getBooleanExtra(X_BUFFERING, false),
            newPosition = intent.getLongExtra(X_POSITION, position),
            newDuration = intent.getLongExtra(X_DURATION, duration),
            newHasPrevious = intent.getBooleanExtra(X_HAS_PREVIOUS, hasPrevious),
            newHasNext = intent.getBooleanExtra(X_HAS_NEXT, hasNext),
            newStoryId = intent.getStringExtra(X_STORY_ID) ?: storyId,
            newCoverUrl = intent.getStringExtra(X_COVER_URL) ?: coverUrl,
            fromStartCommand = true,
            startId = startId,
        )
        return START_NOT_STICKY
    }

    private val demoteForegroundTask = Runnable {
        if (destroyed || keepAlive || !isForeground) return@Runnable
        runCatching { ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_DETACH) }
        isForeground = false
        releaseWakeLock()
        postNotification()
    }

    private fun applyPositionTick(
        newPosition: Long,
        newDuration: Long,
        newPlaying: Boolean,
        newBuffering: Boolean,
    ) {
        if (destroyed) return
        val durChanged = newDuration.coerceAtLeast(1L) != duration.coerceAtLeast(1L)
        val stateChanged = newPlaying != playing || newBuffering != buffering
        position = newPosition
        duration = newDuration
        playing = newPlaying
        buffering = newBuffering
        if (keepAlive) {
            mainHandler.removeCallbacks(demoteForegroundTask)
            if (!isForeground) {
                promoteToForeground()
            }
        } else if (isForeground && stateChanged) {
            mainHandler.removeCallbacks(demoteForegroundTask)
            mainHandler.postDelayed(demoteForegroundTask, FOREGROUND_DEMOTE_GRACE_MS)
        }
        updatePlaybackState()
        if (durChanged) {
            lastMetadataSig = "$title|$author|$chapter|${duration.coerceAtLeast(1L)}|$coverUrl"
            updateMetadata()
        }
        if (stateChanged) {
            updateWakeLock()
            postNotification()
        }
    }

    private fun applyMetadataUpdate(
        newTitle: String,
        newAuthor: String,
        newChapter: String,
        newPlaying: Boolean,
        newBuffering: Boolean,
        newPosition: Long,
        newDuration: Long,
        newHasPrevious: Boolean,
        newHasNext: Boolean,
        newStoryId: String,
        newCoverUrl: String,
        fromStartCommand: Boolean,
        startId: Int = -1,
    ) {
        if (destroyed) return
        title = newTitle
        author = newAuthor
        chapter = newChapter
        playing = newPlaying
        buffering = newBuffering
        position = newPosition
        duration = newDuration
        hasPrevious = newHasPrevious
        hasNext = newHasNext
        val coverTargetChanged = newStoryId != storyId || newCoverUrl != coverUrl
        storyId = newStoryId
        coverUrl = newCoverUrl

        // Position/duration change frequently while playing. Only rebuild the
        // notification + session metadata (which can carry a Bitmap over Binder IPC)
        // when the VISIBLE content actually changes; otherwise just push the cheap
        // playback-state position so lock-screen/Bluetooth controls stay in sync.
        val notificationSig =
            "$title|$author|$chapter|$playing|$buffering|$hasPrevious|$hasNext|$coverUrl"
        val metadataSig = "$title|$author|$chapter|${duration.coerceAtLeast(1L)}|$coverUrl"
        val firstStart = lastNotificationSig.isEmpty()
        val notificationChanged = notificationSig != lastNotificationSig
        val metadataChanged = metadataSig != lastMetadataSig
        lastNotificationSig = notificationSig
        lastMetadataSig = metadataSig

        if (coverTargetChanged) {
            // Xoa bia cu NGAY: neu tai bia moi loi thi thong bao khong duoc
            // giu bia cua truyen truoc duoi tieu de truyen moi.
            cover = null
            loadCover(newStoryId, newCoverUrl)
        }

        if (keepAlive) {
            mainHandler.removeCallbacks(demoteForegroundTask)
            updateWakeLock()
        }
        updatePlaybackState()
        // Duration is MediaSession metadata, not playback state. Keep it fresh
        // even when the notification's visible text did not change; otherwise
        // Android keeps a 1 ms/stale seek range and refuses drag-to-seek.
        if (firstStart || metadataChanged || coverTargetChanged) {
            updateMetadata()
        }

        if (!isForeground) {
            if (keepAlive) {
                if (!promoteToForeground()) {
                    // Tren Android 12+, neu he thong chan promoteToForeground tu nen,
                    // KHONG tu huy service khi van dang phat; giu MediaSession + thong bao
                    // va se tu promote lai khi nguoi dung quay lai app.
                    postNotification()
                    if (fromStartCommand && firstStart && startId >= 0) {
                        // Chi bat buoc stopSelf neu lan khoi dong dau tien qua startForegroundService that bai.
                        releaseWakeLock()
                        stopSelf(startId)
                    }
                }
            } else if (firstStart) {
                if (promoteToForeground()) {
                    runCatching { ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_DETACH) }
                    isForeground = false
                }
                releaseWakeLock()
                postNotification()
            } else {
                releaseWakeLock()
                if (notificationChanged || coverTargetChanged) {
                    postNotification()
                }
            }
        } else {
            if (!keepAlive) {
                // Cho tre 15s truoc khi ha Foreground Service: tranh mat quyen FGS
                // trong khe chuyen chuong / retry mang hoac tam dung ngan o nen.
                mainHandler.removeCallbacks(demoteForegroundTask)
                mainHandler.postDelayed(demoteForegroundTask, FOREGROUND_DEMOTE_GRACE_MS)
                postNotification()
            } else if (notificationChanged || coverTargetChanged) {
                postNotification()
            }
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Neu nguoi dung vuot app khoi Da nhiem khi KHONG phat -> don dep.
        // Neu dang phat/tai chuong -> giu Foreground Service tiep tuc chay nen.
        if (!keepAlive) {
            runCatching { ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE) }
            isForeground = false
            releaseWakeLock()
            stopSelf()
        }
        super.onTaskRemoved(rootIntent)
    }

    private fun promoteToForeground(): Boolean {
        return try {
            ServiceCompat.startForeground(
                this,
                ReadingMediaNotifier.NOTIF_ID,
                buildNotification(),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
            )
            isForeground = true
            true
        } catch (_: RuntimeException) {
            // Includes ForegroundServiceStartNotAllowedException on API 31+.
            isForeground = false
            false
        }
    }

    private fun postNotification() {
        if (destroyed) return
        val canNotify = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        if (canNotify) {
            try {
                NotificationManagerCompat.from(this)
                    .notify(ReadingMediaNotifier.NOTIF_ID, buildNotification())
            } catch (_: SecurityException) {
                // Permission can be revoked between the check and notify.
            }
        }
    }

    private val wakeLockRenewTask = object : Runnable {
        override fun run() {
            if (destroyed || !keepAlive) return
            runCatching { wakeLock?.acquire(WAKELOCK_TIMEOUT_MS) }
            mainHandler.postDelayed(this, WAKELOCK_RENEW_INTERVAL_MS)
        }
    }

    private fun updateWakeLock() {
        mainHandler.removeCallbacks(wakeLockRenewTask)
        val wl = wakeLock
        val wifi = wifiLock
        if (keepAlive && !destroyed) {
            runCatching {
                wl?.acquire(WAKELOCK_TIMEOUT_MS)
                mainHandler.postDelayed(wakeLockRenewTask, WAKELOCK_RENEW_INTERVAL_MS)
            }
            runCatching {
                if (wifi != null && !wifi.isHeld) wifi.acquire()
            }
        } else {
            runCatching { if (wl != null && wl.isHeld) wl.release() }
            runCatching { if (wifi != null && wifi.isHeld) wifi.release() }
        }
    }

    private fun releaseWakeLock() {
        mainHandler.removeCallbacks(wakeLockRenewTask)
        runCatching { wakeLock?.let { if (it.isHeld) it.release() } }
        runCatching { wifiLock?.let { if (it.isHeld) it.release() } }
    }

    private fun loadCover(sid: String, url: String) {
        coverTask?.cancel(true)
        if (destroyed) return
        coverTask = runCatching {
            coverExecutor.submit {
                if (destroyed || Thread.currentThread().isInterrupted) return@submit
                val bmp = when {
                    url.startsWith("data:image/", ignoreCase = true) -> {
                        runCatching {
                            val comma = url.indexOf(',')
                            if (comma in 1 until url.length - 1 && url.substring(0, comma).contains(";base64", ignoreCase = true)) {
                                val data = android.util.Base64.decode(url.substring(comma + 1), android.util.Base64.DEFAULT)
                                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                                BitmapFactory.decodeByteArray(data, 0, data.size, bounds)
                                var sample = 1
                                while (bounds.outWidth / sample > COVER_MAX_SIZE * 2 || bounds.outHeight / sample > COVER_MAX_SIZE * 2) sample *= 2
                                BitmapFactory.decodeByteArray(data, 0, data.size, BitmapFactory.Options().apply { inSampleSize = sample })
                            } else null
                        }.getOrNull()
                    }
                    url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true) -> {
                        runCatching {
                            val reqBuilder = okhttp3.Request.Builder()
                                .url(url)
                                .header(
                                    "User-Agent",
                                    "Mozilla/5.0 (Linux; Android 13; SM-G991B) " +
                                        "AppleWebKit/537.36 (KHTML, like Gecko) " +
                                        "Chrome/122.0.0.0 Mobile Safari/537.36",
                                )
                                .header("Accept", "image/avif,image/webp,image/apng,image/*,*/*;q=0.8")
                            Covers.coverReferer(url, null)?.let { reqBuilder.header("Referer", it) }
                            val webCookie = runCatching {
                                android.webkit.CookieManager.getInstance().getCookie(url)
                            }.getOrNull()?.trim().orEmpty()
                            if (webCookie.isNotBlank()) {
                                reqBuilder.header("Cookie", webCookie)
                            }
                            com.novel.book.app.engine.HttpClient.sharedClient.newCall(reqBuilder.build()).execute().use { resp ->
                                if (!resp.isSuccessful || destroyed || Thread.currentThread().isInterrupted) return@use null
                                val body = resp.body ?: return@use null
                                val maxCoverBytes = 12 * 1024 * 1024
                                if (body.contentLength() > maxCoverBytes.toLong()) return@use null
                                val data = body.byteStream().use { input ->
                                    val out = java.io.ByteArrayOutputStream()
                                    val buf = ByteArray(16 * 1024)
                                    var total = 0
                                    while (true) {
                                        if (destroyed || Thread.currentThread().isInterrupted) return@use null
                                        val read = input.read(buf)
                                        if (read < 0) break
                                        total += read
                                        if (total > maxCoverBytes) return@use null
                                        out.write(buf, 0, read)
                                    }
                                    out.toByteArray()
                                } ?: return@use null
                                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                                BitmapFactory.decodeByteArray(data, 0, data.size, bounds)
                                var sample = 1
                                while (bounds.outWidth / sample > COVER_MAX_SIZE * 2 || bounds.outHeight / sample > COVER_MAX_SIZE * 2) sample *= 2
                                BitmapFactory.decodeByteArray(data, 0, data.size, BitmapFactory.Options().apply { inSampleSize = sample })
                            }
                        }.getOrNull()
                    }
                    url.isNotBlank() -> {
                        runCatching {
                            val file = if (url.startsWith("file:", ignoreCase = true)) {
                                java.io.File(java.net.URI(url))
                            } else {
                                java.io.File(url)
                            }
                            if (!file.isFile) return@runCatching null
                            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                            BitmapFactory.decodeFile(file.absolutePath, bounds)
                            var sample = 1
                            while (bounds.outWidth / sample > COVER_MAX_SIZE * 2 || bounds.outHeight / sample > COVER_MAX_SIZE * 2) sample *= 2
                            BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
                        }.getOrNull()
                    }
                    else -> null
                }
                if (bmp == null || destroyed || Thread.currentThread().isInterrupted) return@submit
                val w = bmp.width
                val h = bmp.height
                val scaled = if (w > COVER_MAX_SIZE || h > COVER_MAX_SIZE) {
                    val scale = COVER_MAX_SIZE.toFloat() / maxOf(w, h)
                    runCatching {
                        Bitmap.createScaledBitmap(bmp, (w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1), true)
                    }.getOrDefault(bmp).also { result ->
                        if (result !== bmp) runCatching { bmp.recycle() }
                    }
                } else bmp
                // Apply on Main thread only if service is alive and this is still the active story.
                mainHandler.post {
                    if (destroyed) return@post
                    if (sid == storyId && url == coverUrl) {
                        cover = scaled
                        updateMetadata()
                        postNotification()
                    }
                }
            }
        }.getOrNull()
    }

    /** Cheap: only pushes position/state — safe to call every ~500ms while playing. */
    private fun updatePlaybackState() {
        var actions = PlaybackStateCompat.ACTION_PLAY or
            PlaybackStateCompat.ACTION_PAUSE or
            PlaybackStateCompat.ACTION_PLAY_PAUSE or
            PlaybackStateCompat.ACTION_STOP or
            PlaybackStateCompat.ACTION_SEEK_TO
        if (hasPrevious) actions = actions or PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS
        if (hasNext) actions = actions or PlaybackStateCompat.ACTION_SKIP_TO_NEXT
        session.setPlaybackState(
            PlaybackStateCompat.Builder()
                .setActions(actions)
                .setState(
                    when {
                        playing -> PlaybackStateCompat.STATE_PLAYING
                        buffering -> PlaybackStateCompat.STATE_BUFFERING
                        else -> PlaybackStateCompat.STATE_PAUSED
                    },
                    position.coerceAtLeast(0L),
                    if (playing) 1f else 0f,
                )
                .build()
        )
    }

    /** Heavier: rebuilds full metadata (incl. cover bitmap) — only call on real content changes. */
    private fun updateMetadata() {
        val metaBuilder = MediaMetadataCompat.Builder()
            .putString(MediaMetadataCompat.METADATA_KEY_TITLE, title)
            .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, author)
            .putString(MediaMetadataCompat.METADATA_KEY_ALBUM, chapter)
            .putLong(MediaMetadataCompat.METADATA_KEY_DURATION, duration.coerceAtLeast(1L))
        cover?.let {
            metaBuilder.putBitmap(MediaMetadataCompat.METADATA_KEY_ALBUM_ART, it)
            metaBuilder.putBitmap(MediaMetadataCompat.METADATA_KEY_DISPLAY_ICON, it)
        }
        session.setMetadata(metaBuilder.build())
    }

    /** Mo app (bam vao than notification) — van dung getActivity. */
    private fun openAppPendingIntent(): PendingIntent {
        val intent = Intent(this, ReaderActivity::class.java)
            .setAction(Intent.ACTION_MAIN)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return PendingIntent.getActivity(
            this,
            90,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /**
     * Nut dieu khien tren notification: broadcast NOI BO toi controlReceiver,
     * roi di thang vao ReadingMediaBridge. Khong mo Activity (tranh bi chan nen).
     */
    private fun controlPendingIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(action).setPackage(packageName)
        return PendingIntent.getBroadcast(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /**
     * Mau nhan cua thong bao. Tren Android 12+ lay accent Monet cua he thong
     * (dong bo voi hinh nen), cac ban cu hon dung mau thuong hieu.
     */
    private fun monetAccentColor(): Int = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.getColor(this, android.R.color.system_accent1_300)
        } else {
            ContextCompat.getColor(this, R.color.nr_accent)
        }
    }.getOrElse { ContextCompat.getColor(this, R.color.nr_accent) }

    private fun buildNotification(): android.app.Notification {
        val previous = NotificationCompat.Action(
            android.R.drawable.ic_media_previous,
            "Ch\u01b0\u01a1ng tr\u01b0\u1edbc",
            controlPendingIntent(ReadingMediaNotifier.ACTION_PREV, 91),
        )
        val toggle = if (keepAlive) {
            NotificationCompat.Action(
                android.R.drawable.ic_media_pause,
                "T\u1ea1m d\u1eebng",
                controlPendingIntent(ReadingMediaNotifier.ACTION_PAUSE, 92),
            )
        } else {
            NotificationCompat.Action(
                android.R.drawable.ic_media_play,
                "Ph\u00e1t",
                controlPendingIntent(ReadingMediaNotifier.ACTION_PLAY, 92),
            )
        }
        val next = NotificationCompat.Action(
            android.R.drawable.ic_media_next,
            "Ch\u01b0\u01a1ng sau",
            controlPendingIntent(ReadingMediaNotifier.ACTION_NEXT, 93),
        )
        val stop = NotificationCompat.Action(
            android.R.drawable.ic_menu_close_clear_cancel,
            "D\u1eebng",
            controlPendingIntent(ReadingMediaNotifier.ACTION_STOP, 94),
        )
        val builder = NotificationCompat.Builder(this, ReadingMediaNotifier.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_novelreader)
            .setColor(monetAccentColor())
            .setColorized(true)
            .setContentTitle(title)
            .setContentText(chapter)
            .setSubText(author)
            .setLargeIcon(cover)
            .setContentIntent(openAppPendingIntent())
            .setOnlyAlertOnce(true)
            .setOngoing(keepAlive)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)

        val compactIndices = ArrayList<Int>(3)
        var actionIndex = 0
        if (hasPrevious) {
            builder.addAction(previous)
            compactIndices.add(actionIndex++)
        }
        builder.addAction(toggle)
        compactIndices.add(actionIndex++)
        if (hasNext) {
            builder.addAction(next)
            compactIndices.add(actionIndex++)
        }
        builder.addAction(stop)
        if (compactIndices.size < 3) {
            compactIndices.add(actionIndex)
        }

        return builder
            .setStyle(
                androidx.media.app.NotificationCompat.MediaStyle()
                    .setMediaSession(session.sessionToken)
                    .setShowActionsInCompactView(*compactIndices.toIntArray())
            )
            .build()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(
                NotificationChannel(
                    ReadingMediaNotifier.CHANNEL_ID,
                    "NovelBook \u2014 Ph\u00e1t \u00e2m thanh",
                    NotificationManager.IMPORTANCE_LOW,
                ).apply { setShowBadge(false) }
            )
        }
    }

    override fun onDestroy() {
        destroyed = true
        if (activeInstance === this) activeInstance = null
        running.set(false)
        isForeground = false
        coverTask?.cancel(true)
        coverTask = null
        coverExecutor.shutdownNow()
        mainHandler.removeCallbacksAndMessages(null)
        cover = null
        releaseWakeLock()
        wakeLock = null
        wifiLock = null
        runCatching { unregisterReceiver(noisyReceiver) }
        runCatching { unregisterReceiver(controlReceiver) }
        runCatching { session.isActive = false; session.release() }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
