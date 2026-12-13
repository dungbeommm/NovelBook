package com.novel.book.app.presentation

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.PlaybackParams
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.SystemClock
import java.util.concurrent.LinkedBlockingQueue

/**
 * MOT AudioTrack duy nhat, khong bao gio dung giua cac doan.
 *
 * Vi sao phai thay MediaPlayer:
 * - MediaPlayer lam viec o muc FILE. Moi doan TTS la mot MP3 rieng, nen giua hai
 *   doan luon co encoder delay + padding cua MP3 (~26-50ms im lang) cong voi thoi
 *   gian ban giao. Khong the khu o muc file.
 * - Muon lien mach that thi phai lam viec o muc SONG AM: giai ma tung doan ra PCM,
 *   cat sach lang hai dau (xem [PcmDecoder]), roi GHI NOI TIEP vao cung mot
 *   AudioTrack. Voi AudioTrack thi "chuyen doan" khong con la mot su kien - no chi
 *   la byte tiep theo trong buffer. Khong the co khoang tre.
 * - Them mot loi the quyet dinh: doi toc do bang [AudioTrack.setPlaybackParams]
 *   lam duoc NGAY GIUA DONG PHAT, khong gian doan. Day la thu MediaPlayer khong
 *   lam duoc (setPlaybackParams tren player da prepare nhung chua start co the tu
 *   kich hoat phat), va cung la ly do truoc day chi 1.0x moi lien mach duoc.
 *
 * Luong du lieu: VM giai ma o IO roi goi [submit]. Mot writer thread rieng (uu
 * tien THREAD_PRIORITY_AUDIO) rut tu hang doi va ghi vao track bang write khong
 * chan, nen pause/flush luon phan hoi tuc thi.
 */
class GaplessAudioEngine(
    private val onChunkStarted: (Int) -> Unit,
    private val onDrained: (Int) -> Unit,
    private val onFatal: (String) -> Unit,
) {

    private class Item(
        val index: Int,
        val pcm: ByteArray,
        val sampleRate: Int,
        val channels: Int,
        val tailSilenceMs: Int,
    )

    private companion object {
        /** Buffer track. Lon = chong underrun tot o toc do cao; highlight van bam sat nho pendingMs(). */
        const val BUFFER_MS = 600
        /** Khoang im lang moi dau phien (AudioTrack cold-start / sau flush) tranh nuot cau dau chuong. */
        const val LEADING_WARMUP_MS = 120
        const val MIN_SPEED = 0.5f
        const val MAX_SPEED = 3.0f
    }

    private val main = Handler(Looper.getMainLooper())
    private val deferredCallbacks = ArrayList<Runnable>()
    private val queue = LinkedBlockingQueue<Item>()
    private val trackLock = Any()
    private val pauseLock = Object()
    private val silenceBuf = ByteArray(4096)

    @Volatile private var track: AudioTrack? = null
    private var trackSampleRate = 0
    private var trackChannels = 0

    @Volatile private var running = true
    @Volatile private var paused = true
    @Volatile private var released = false

    /**
     * Tang moi lan reset. Writer thread va cac callback tre deu kiem tra gia tri
     * nay de tu huy khi phien phat da bi thay the.
     */
    @Volatile private var generation = 0

    @Volatile private var speed = 1.0f
    @Volatile private var volume = 1.0f

    // ---- vi tri phat (bao ve bang trackLock) ----
    private var framesWritten = 0L
    private var headAccum = 0L
    private var lastHeadRaw = 0

    // ---- bookkeeping cho withinChunkMs(), do bang dong ho treo tuong ----
    @Volatile private var curIndex = -1
    @Volatile private var curStartedAt = 0L
    @Volatile private var curPausedAccum = 0L
    @Volatile private var pausedAt = 0L
    @Volatile private var writingIndex = -1
    @Volatile private var lastWrittenIndex = -1

    private val writer = Thread({ writeLoop() }, "nr-pcm-writer").apply {
        isDaemon = true
        start()
    }

    // ---------------- API cho ViewModel ----------------

    fun submit(index: Int, decoded: DecodedPcm, tailSilenceMs: Int = 0) {
        if (released) return
        if (decoded.pcm.isEmpty()) return
        val safeChannels = decoded.channels.coerceIn(1, 2)
        queue.offer(
            Item(
                index = index,
                pcm = decoded.pcm,
                sampleRate = decoded.sampleRate,
                channels = safeChannels,
                tailSilenceMs = tailSilenceMs.coerceAtLeast(0),
            )
        )
    }

    fun queued(): Int = queue.size

    fun hasAudio(): Boolean = curIndex >= 0

    fun currentIndex(): Int = curIndex

    fun isRendering(): Boolean = !paused && curIndex >= 0 && track != null

    fun renderedFramePosition(): Long? = synchronized(trackLock) {
        if (!isRendering()) return@synchronized null
        runCatching { track?.playbackHeadPosition?.toLong()?.and(0xFFFF_FFFFL) }.getOrNull()
    }

    /** Thoi gian da phat trong doan hien tai (ms, da tinh ca toc do). */
    fun withinChunkMs(): Long {
        val started = curStartedAt
        if (started == 0L) return 0L
        val now = if (pausedAt != 0L) pausedAt else SystemClock.elapsedRealtime()
        return (now - started - curPausedAccum).coerceAtLeast(0L)
    }

    fun play() {
        if (released) return
        if (pausedAt != 0L) {
            curPausedAccum += SystemClock.elapsedRealtime() - pausedAt
            pausedAt = 0L
        }
        paused = false
        synchronized(pauseLock) { pauseLock.notifyAll() }
        synchronized(trackLock) {
            if (!released) {
                try { track?.play() } catch (_: Exception) {}
            }
        }
        main.post { flushDeferredCallbacks() }
    }

    fun pause() {
        if (released) return
        if (!paused && pausedAt == 0L) pausedAt = SystemClock.elapsedRealtime()
        paused = true
        // pause() (khong phai stop()) giu nguyen du lieu con trong buffer, nen
        // resume tiep tuc dung cho da dung - khong mat mot mau nao.
        synchronized(trackLock) {
            if (!released) {
                try { track?.pause() } catch (_: Exception) {}
            }
        }
    }

    /** Xoa sach hang doi + buffer track. Dung khi seek / doi giong / doi chuong. */
    fun reset() {
        if (released) return
        generation++
        queue.clear()
        paused = true
        synchronized(pauseLock) { pauseLock.notifyAll() }
        main.post { deferredCallbacks.clear() }
        curIndex = -1
        curStartedAt = 0L
        curPausedAccum = 0L
        pausedAt = 0L
        writingIndex = -1
        lastWrittenIndex = -1
        synchronized(trackLock) {
            val t = track
            if (t != null) {
                try { t.pause() } catch (_: Exception) {}
                try { t.flush() } catch (_: Exception) {}
            }
            framesWritten = 0L
            headAccum = 0L
            // pause()+flush() on Android AudioTrack does not always reset playbackHeadPosition to 0.
            // Resyncing lastHeadRaw prevents framesPending() from collapsing to 0 on chapter 2+.
            lastHeadRaw = if (t != null) {
                try { t.playbackHeadPosition } catch (_: Exception) { 0 }
            } else 0
        }
    }

    fun setSpeed(v: Float) {
        val clamped = v.coerceIn(MIN_SPEED, MAX_SPEED)
        speed = clamped
        applyParams()
    }

    fun setVolume(v: Float) {
        volume = v.coerceIn(0f, 1f)
        synchronized(trackLock) {
            if (!released) {
                try { track?.setVolume(volume) } catch (_: Exception) {}
            }
        }
    }

    fun release() {
        released = true
        running = false
        generation++
        queue.clear()
        synchronized(pauseLock) { pauseLock.notifyAll() }
        main.post { deferredCallbacks.clear() }
        try { writer.interrupt() } catch (_: Exception) {}
        synchronized(trackLock) {
            val t = track
            track = null
            if (t != null) {
                try { t.pause() } catch (_: Exception) {}
                try { t.flush() } catch (_: Exception) {}
                try { t.release() } catch (_: Exception) {}
            }
            framesWritten = 0L
            headAccum = 0L
            lastHeadRaw = 0
        }
    }

    // ---------------- noi bo ----------------

    /** Chờ thụ động khi tạm dừng để không đánh thức CPU liên tục bằng Thread.sleep(). */
    private fun awaitWhilePaused(gen: Int): Boolean {
        if (!paused) return running && !released && gen == generation
        synchronized(pauseLock) {
            while (paused && running && !released && gen == generation) {
                try {
                    pauseLock.wait()
                } catch (_: InterruptedException) {
                    return false
                }
            }
        }
        return running && !released && gen == generation
    }

    private fun applyParams() {
        synchronized(trackLock) {
            if (released) return
            val t = track ?: return
            applyParamsLocked(t)
        }
    }

    private fun applyParamsLocked(t: AudioTrack) {
        try {
            t.playbackParams = PlaybackParams()
                .setSpeed(speed)
                .setPitch(1.0f)
        } catch (_: Exception) {}
    }

    private fun ensureTrack(item: Item, gen: Int): AudioTrack? {
        val channels = item.channels.coerceIn(1, 2)
        val existing = synchronized(trackLock) {
            if (released || !running) return null
            val current = track
            if (current != null &&
                current.state == AudioTrack.STATE_INITIALIZED &&
                trackSampleRate == item.sampleRate &&
                trackChannels == channels
            ) {
                if (!paused && current.playState != AudioTrack.PLAYSTATE_PLAYING) {
                    try { current.play() } catch (_: Exception) {}
                }
                return current
            }
            current
        }

        // Doi dinh dang giua chuong (rat it khi - chi khi doi nha cung cap TTS).
        // Phai cho buffer hien tai phat het roi moi thay track, neu khong se cat
        // ngang tieng dang doc.
        if (existing != null) {
            var guard = 0
            while (running && !released && gen == generation && guard < 400) {
                if (framesPending(existing) <= 0L) break
                try { Thread.sleep(20) } catch (_: InterruptedException) { return null }
                if (!paused) guard++
            }
            synchronized(trackLock) {
                if (track === existing) {
                    try { existing.pause() } catch (_: Exception) {}
                    try { existing.flush() } catch (_: Exception) {}
                    try { existing.release() } catch (_: Exception) {}
                    track = null
                    framesWritten = 0L
                    headAccum = 0L
                    lastHeadRaw = 0
                }
            }
            if (released || !running || gen != generation) return null
        }

        val channelMask = when (channels) {
            1 -> AudioFormat.CHANNEL_OUT_MONO
            else -> AudioFormat.CHANNEL_OUT_STEREO
        }
        val bytesPerFrame = 2 * channels
        val minBuf = AudioTrack.getMinBufferSize(
            item.sampleRate, channelMask, AudioFormat.ENCODING_PCM_16BIT
        )
        val wanted = (item.sampleRate.toLong() * BUFFER_MS / 1000L).toInt() * bytesPerFrame
        val bufSize = maxOf(if (minBuf > 0) minBuf else 0, wanted).coerceAtLeast(bytesPerFrame * 512)

        return try {
            val t = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(item.sampleRate)
                        .setChannelMask(channelMask)
                        .build()
                )
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setBufferSizeInBytes(bufSize)
                .build()
            synchronized(trackLock) {
                if (released || !running || gen != generation) {
                    try { t.release() } catch (_: Exception) {}
                    return null
                }
                trackSampleRate = item.sampleRate
                trackChannels = channels
                framesWritten = 0L
                headAccum = 0L
                lastHeadRaw = 0
                track = t
                try { t.setVolume(volume) } catch (_: Exception) {}
                applyParamsLocked(t)
                if (!paused) {
                    try { t.play() } catch (_: Exception) {}
                }
                t
            }
        } catch (e: Exception) {
            if (!released && running && gen == generation) {
                main.post {
                    if (!released && running && gen == generation) {
                        onFatal(e.message ?: "AudioTrack init failed")
                    }
                }
            }
            null
        }
    }

    /**
     * So frame da ghi nhung chua phat. [AudioTrack.getPlaybackHeadPosition] tra ve
     * Int co the tran vong, nen tich luy theo delta.
     */
    private fun framesPending(t: AudioTrack): Long = synchronized(trackLock) {
        if (released || track !== t) return 0L
        val raw = try { t.playbackHeadPosition } catch (_: Exception) { return 0L }
        val delta = raw - lastHeadRaw
        if (delta > 0) {
            headAccum += delta.toLong()
        } else if (delta < 0 && raw >= 0 && lastHeadRaw > 0 && raw.toLong() <= framesWritten) {
            // Mot so HAL reset playbackHeadPosition ve 0 bat dong bo sau flush()+play().
            headAccum += raw.toLong()
        }
        lastHeadRaw = raw
        (framesWritten - headAccum).coerceAtLeast(0L)
    }

    private fun pendingMs(pendingFrames: Long, sampleRate: Int): Long {
        if (sampleRate <= 0) return 0L
        val ms = pendingFrames * 1000L / sampleRate
        return (ms / speed.coerceAtLeast(MIN_SPEED)).toLong().coerceIn(0L, 4_000L)
    }

    private fun writeLoop() {
        try {
            // URGENT_AUDIO (-19) thay vi AUDIO (-16): khi giao dien dang chay
            // 120Hz, luong ghi PCM phai thang duoc cuoc tranh CPU voi luong ve,
            // neu khong se ro/vap tieng dung luc cuon danh sach.
            Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
        } catch (_: Exception) {}

        while (running) {
            // Lay mau generation TRUOC khi poll: lay sau poll thi mot reset
            // chen vao giua se lam doan cua phien cu lot qua kiem tra duoi
            // nhan phien moi.
            val gen = generation
            val item = try {
                queue.poll(200, java.util.concurrent.TimeUnit.MILLISECONDS)
            } catch (_: InterruptedException) {
                null
            } ?: continue

            if (!running || released || gen != generation) continue
            writingIndex = item.index
            val initialTrack = ensureTrack(item, gen)
            if (initialTrack == null) {
                writingIndex = -1
                continue
            }
            var activeTrack: AudioTrack = initialTrack
            val channels = item.channels.coerceIn(1, 2)
            val bytesPerFrame = 2 * channels

            // Moi khi AudioTrack moi tao hoac vua reset (framesWritten == 0), ghi 120ms
            // im lang moi truoc cau dau de Audio HAL / Bluetooth mo hoan toan, khong cat mat
            // am tiet dau hoac nuot tron cau tieu de ngan cua chuong moi.
            val needsWarmup = synchronized(trackLock) {
                !released && running && gen == generation && track === activeTrack && framesWritten == 0L
            }
            if (needsWarmup) {
                val warmupFrames = (item.sampleRate.toLong() * LEADING_WARMUP_MS / 1000L).coerceAtLeast(1L)
                var warmupBytes = warmupFrames * bytesPerFrame
                var warmupZeroRounds = 0
                while (warmupBytes > 0L && running && !released && gen == generation) {
                    if (paused) {
                        warmupZeroRounds = 0
                        if (!awaitWhilePaused(gen)) break
                        continue
                    }
                    val toWrite = minOf(warmupBytes, silenceBuf.size.toLong()).toInt()
                    val aligned = toWrite - (toWrite % bytesPerFrame)
                    if (aligned <= 0) break
                    val w = synchronized(trackLock) {
                        if (released || !running || gen != generation || track !== activeTrack) {
                            Int.MIN_VALUE
                        } else {
                            if (activeTrack.playState != AudioTrack.PLAYSTATE_PLAYING) {
                                try { activeTrack.play() } catch (_: Exception) {}
                            }
                            val n = try {
                                activeTrack.write(silenceBuf, 0, aligned, AudioTrack.WRITE_NON_BLOCKING)
                            } catch (_: Exception) {
                                -1
                            }
                            if (n > 0) framesWritten += n / bytesPerFrame
                            n
                        }
                    }
                    if (w == Int.MIN_VALUE || w < 0) break
                    if (w == 0) {
                        warmupZeroRounds++
                        if (warmupZeroRounds >= 80) break
                        try { Thread.sleep(16) } catch (_: InterruptedException) { break }
                        continue
                    }
                    warmupZeroRounds = 0
                    warmupBytes -= w
                }
            }

            var announced = false
            var deadTrackRecoveries = 0
            var zeroWriteRounds = 0
            var offset = 0

            while (offset < item.pcm.size && running && !released && gen == generation) {
                if (paused) {
                    zeroWriteRounds = 0
                    if (!awaitWhilePaused(gen)) break
                    continue
                }
                val written = synchronized(trackLock) {
                    if (released || !running || gen != generation || track !== activeTrack) {
                        Int.MIN_VALUE
                    } else {
                        val n = try {
                            activeTrack.write(
                                item.pcm, offset, item.pcm.size - offset, AudioTrack.WRITE_NON_BLOCKING
                            )
                        } catch (_: Exception) {
                            -1
                        }
                        if (n > 0) {
                            framesWritten += n / bytesPerFrame
                        }
                        n
                    }
                }
                if (written == Int.MIN_VALUE) break
                val needsRebuild = (written == AudioTrack.ERROR_DEAD_OBJECT ||
                    written == AudioTrack.ERROR_INVALID_OPERATION) &&
                    deadTrackRecoveries < 2 &&
                    running && !released && gen == generation
                if (needsRebuild) {
                    deadTrackRecoveries++
                    zeroWriteRounds = 0
                    synchronized(trackLock) {
                        if (track === activeTrack) {
                            try { activeTrack.pause() } catch (_: Exception) {}
                            try { activeTrack.flush() } catch (_: Exception) {}
                            try { activeTrack.release() } catch (_: Exception) {}
                            track = null
                            framesWritten = 0L
                            headAccum = 0L
                            lastHeadRaw = 0
                        }
                    }
                    val rebuilt = ensureTrack(item, gen)
                    if (rebuilt != null) {
                        activeTrack = rebuilt
                        continue
                    }
                }
                if (written < 0) {
                    if (!released && running && gen == generation) {
                        main.post {
                            if (!released && running && gen == generation) {
                                onFatal("AudioTrack.write $written")
                            }
                        }
                    }
                    break
                }
                if (written == 0) {
                    zeroWriteRounds++
                    // Neu AudioFlinger tu pause/dung track khi chay nen hoac doi thiet bi am thanh,
                    // kick lai play() va neu van treo qua ~2.4s thi tao lai AudioTrack thay vi treo vinh vien.
                    if (zeroWriteRounds == 5 || (zeroWriteRounds > 5 && zeroWriteRounds % 25 == 0)) {
                        synchronized(trackLock) {
                            if (!released && !paused && track === activeTrack &&
                                activeTrack.playState != AudioTrack.PLAYSTATE_PLAYING
                            ) {
                                try { activeTrack.play() } catch (_: Exception) {}
                            }
                        }
                    }
                    if (zeroWriteRounds >= 150 && deadTrackRecoveries < 2 &&
                        running && !released && gen == generation
                    ) {
                        deadTrackRecoveries++
                        zeroWriteRounds = 0
                        synchronized(trackLock) {
                            if (track === activeTrack) {
                                try { activeTrack.pause() } catch (_: Exception) {}
                                try { activeTrack.flush() } catch (_: Exception) {}
                                try { activeTrack.release() } catch (_: Exception) {}
                                track = null
                                framesWritten = 0L
                                headAccum = 0L
                                lastHeadRaw = 0
                            }
                        }
                        val rebuilt = ensureTrack(item, gen)
                        if (rebuilt != null) {
                            activeTrack = rebuilt
                            continue
                        }
                        break
                    }
                    // Buffer day - dung cach chinh xac de dieu tiet nhip ghi.
                    try { Thread.sleep(16) } catch (_: InterruptedException) { break }
                    continue
                }
                zeroWriteRounds = 0
                offset += written

                if (!announced) {
                    announced = true
                    // Tinh do tre thuc te TAI THOI DIEM ghi byte dau tien cua cau moi
                    // (tru di so frame vua ghi) de highlight/su kien chuyen cau khop chinh xac
                    // ngay ca khi buffer truoc do day va writer phai cho vai chuc ms.
                    val firstFrames = (written / bytesPerFrame).toLong()
                    val actualLead = (framesPending(activeTrack) - firstFrames).coerceAtLeast(0L)
                    scheduleStarted(item.index, gen, pendingMs(actualLead, item.sampleRate))
                }
            }

            // Ghi khoang nghi sau cau co bu toc do (wall-clock), giup khoang nghi giua
            // cac cau KHONG bi co ngan / don dap khi nghe o toc do 1.25x - 3.0x.
            if (running && !released && gen == generation && offset >= item.pcm.size && item.tailSilenceMs > 0) {
                val effectiveSpeed = speed.coerceIn(MIN_SPEED, MAX_SPEED).toDouble()
                val totalSilenceFrames = ((item.sampleRate.toDouble() * item.tailSilenceMs / 1000.0) * effectiveSpeed)
                    .toLong()
                    .coerceAtLeast(0L)
                var silenceBytesRemaining = totalSilenceFrames * bytesPerFrame
                var silenceZeroRounds = 0
                while (silenceBytesRemaining > 0L && running && !released && gen == generation) {
                    if (paused) {
                        silenceZeroRounds = 0
                        if (!awaitWhilePaused(gen)) break
                        continue
                    }
                    val toWrite = minOf(silenceBytesRemaining, silenceBuf.size.toLong()).toInt()
                    val aligned = toWrite - (toWrite % bytesPerFrame)
                    if (aligned <= 0) break
                    val written = synchronized(trackLock) {
                        if (released || !running || gen != generation || track !== activeTrack) {
                            Int.MIN_VALUE
                        } else {
                            val n = try {
                                activeTrack.write(silenceBuf, 0, aligned, AudioTrack.WRITE_NON_BLOCKING)
                            } catch (_: Exception) {
                                -1
                            }
                            if (n > 0) {
                                framesWritten += n / bytesPerFrame
                            }
                            n
                        }
                    }
                    if (written == Int.MIN_VALUE || written < 0) break
                    if (written == 0) {
                        silenceZeroRounds++
                        if (silenceZeroRounds >= 100) break
                        try { Thread.sleep(16) } catch (_: InterruptedException) { break }
                        continue
                    }
                    silenceZeroRounds = 0
                    silenceBytesRemaining -= written
                }
            }

            if (running && !released && gen == generation && offset >= item.pcm.size) {
                lastWrittenIndex = item.index
                writingIndex = -1
            }
            if (running && !released && gen == generation && offset >= item.pcm.size && queue.isEmpty()) {
                scheduleDrainCheck(item.index, gen, pendingMs(framesPending(activeTrack), item.sampleRate))
            } else if (writingIndex == item.index) {
                writingIndex = -1
            }
        }
    }

    /**
     * Bao "doan da bat dau" DUNG luc nguoi nghe nghe thay, khong phai luc ghi vao
     * buffer - neu khong thi cau duoc to sang se chay truoc tieng doc ca 400ms.
     */
    private fun flushDeferredCallbacks() {
        if (released || paused || deferredCallbacks.isEmpty()) return
        val pending = ArrayList(deferredCallbacks)
        deferredCallbacks.clear()
        for (callback in pending) {
            callback.run()
        }
    }

    private fun scheduleStarted(index: Int, gen: Int, delayMs: Long) {
        main.postDelayed(object : Runnable {
            override fun run() {
                if (released || gen != generation) return
                // Pause dap vao dung cua so tre nay: hoan callback lai cho den
                // khi play() duoc goi thay vi lap postDelayed 50ms gay hao pin.
                if (paused) {
                    deferredCallbacks.add(this)
                    return
                }
                curIndex = index
                curStartedAt = SystemClock.elapsedRealtime()
                curPausedAccum = 0L
                pausedAt = 0L
                onChunkStarted(index)
            }
        }, delayMs)
    }

    private fun scheduleDrainCheck(index: Int, gen: Int, delayMs: Long) {
        main.postDelayed(object : Runnable {
            private var lastRemFrames = Long.MAX_VALUE
            private var stallChecks = 0

            override fun run() {
                if (released || gen != generation) return
                if (paused) {
                    deferredCallbacks.add(this)
                    return
                }
                // Neu trong luc cho ma VM da nap them doan thi khong phai het - bo qua.
                if (queue.isNotEmpty()) return
                // Queue có thể rỗng vì writer đã lấy đoạn kế tiếp ra để ghi. Callback
                // cũ không được báo drained giữa lúc đoạn mới đang nằm trong AudioTrack.
                if (lastWrittenIndex != index || (writingIndex >= 0 && writingIndex != index)) {
                    return
                }
                // Xac minh AudioTrack da phat het frame that su truoc khi bao drained
                // (tranh nhay buffering som hoac cat duoi cau cuoi khi doi toc do).
                val currentTrack = track
                val remFrames = if (currentTrack != null) framesPending(currentTrack) else 0L
                if (remFrames > 0L) {
                    if (remFrames >= lastRemFrames) {
                        stallChecks++
                    } else {
                        stallChecks = 0
                    }
                    lastRemFrames = remFrames
                    if (stallChecks < 8) {
                        val extraDelay = pendingMs(remFrames, trackSampleRate).coerceIn(30L, 400L)
                        main.postDelayed(this, extraDelay)
                        return
                    }
                }
                onDrained(index)
            }
        }, delayMs + 60L)
    }
}
