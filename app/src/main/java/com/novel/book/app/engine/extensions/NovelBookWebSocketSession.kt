package com.novel.book.app.engine.extensions

import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import okio.ByteString.Companion.toByteString
import java.io.Closeable
import java.util.Base64
import java.util.concurrent.CountDownLatch
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * Synchronous (blocking) WebSocket used by `novelbook_core.js` to mirror NovelBook's
 * `WebSocket(url, headers)` API: `connect()`, `message()`, `send*()`, `close()`, `readyState`.
 *
 * NovelBook scripts are fully synchronous, so incoming frames are queued by OkHttp's reader thread and
 * handed to the script one at a time via [receive].
 */
internal class NovelBookWebSocketSession(
    private val client: OkHttpClient,
    private val request: Request,
) : Closeable {

    companion object {
        const val CONNECTING = 0
        const val OPEN = 1
        const val CLOSING = 2
        const val CLOSED = 3

        const val TYPE_TEXT = "text"
        const val TYPE_BINARY = "binary"
        const val TYPE_CLOSE = "close"
        const val TYPE_ERROR = "error"
        const val TYPE_TIMEOUT = "timeout"

        const val MAX_QUEUED_FRAMES = 2_000
        const val MAX_FRAME_BYTES = 8 * 1024 * 1024
        const val DEFAULT_CONNECT_TIMEOUT_MS = 15_000L
        const val DEFAULT_RECEIVE_TIMEOUT_MS = 30_000L
        const val MAX_RECEIVE_TIMEOUT_MS = 60_000L
    }

    data class Frame(val type: String, val data: String)

    private val state = AtomicInteger(CONNECTING)
    private val frames = LinkedBlockingQueue<Frame>()
    private val opened = CountDownLatch(1)

    @Volatile private var socket: WebSocket? = null
    @Volatile private var failure: String? = null
    @Volatile private var started = false

    private val listener = object : WebSocketListener() {
        override fun onOpen(webSocket: WebSocket, response: Response) {
            state.set(OPEN)
            opened.countDown()
        }

        override fun onMessage(webSocket: WebSocket, text: String) {
            enqueue(Frame(TYPE_TEXT, text))
        }

        override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
            if (bytes.size > MAX_FRAME_BYTES) return
            enqueue(Frame(TYPE_BINARY, Base64.getEncoder().encodeToString(bytes.toByteArray())))
        }

        override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
            state.set(CLOSING)
            runCatching { webSocket.close(code, null) }
        }

        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
            state.set(CLOSED)
            enqueue(Frame(TYPE_CLOSE, reason))
            opened.countDown()
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            failure = buildString {
                append(t.message ?: t::class.java.simpleName)
                response?.let { append(" (HTTP ").append(it.code).append(')') }
            }
            state.set(CLOSED)
            enqueue(Frame(TYPE_ERROR, failure.orEmpty()))
            opened.countDown()
        }
    }

    private fun enqueue(frame: Frame) {
        if (frames.size < MAX_QUEUED_FRAMES || frame.type == TYPE_CLOSE || frame.type == TYPE_ERROR) {
            frames.offer(frame)
        }
    }

    val readyState: Int get() = state.get()

    /** Opens the connection and blocks until the handshake completes (or fails). */
    fun connect(timeoutMs: Long = DEFAULT_CONNECT_TIMEOUT_MS) {
        if (started) return
        started = true
        // No call/read timeout: the socket may sit idle between frames; ping keeps it alive.
        val wsClient = client.newBuilder()
            .callTimeout(0, TimeUnit.MILLISECONDS)
            .readTimeout(0, TimeUnit.MILLISECONDS)
            .pingInterval(20, TimeUnit.SECONDS)
            .build()
        socket = wsClient.newWebSocket(request, listener)
        val ok = opened.await(timeoutMs.coerceIn(1_000L, 30_000L), TimeUnit.MILLISECONDS)
        if (!ok) {
            close()
            throw java.io.IOException("WebSocket kết nối quá thời gian.")
        }
        if (state.get() != OPEN) {
            throw java.io.IOException("WebSocket kết nối thất bại: ${failure ?: "đã đóng"}")
        }
    }

    /**
     * Blocks for the next frame. Never returns null so scripts can always read `.type` / `.data`:
     * a closed socket yields `close` (or `error`), an idle one yields `timeout`.
     */
    fun receive(timeoutMs: Long = DEFAULT_RECEIVE_TIMEOUT_MS): Frame {
        val wait = timeoutMs.coerceIn(0L, MAX_RECEIVE_TIMEOUT_MS)
        frames.poll()?.let { return it }
        if (state.get() == CLOSED) return Frame(TYPE_CLOSE, "")
        val frame = frames.poll(wait, TimeUnit.MILLISECONDS)
        return frame ?: if (state.get() == CLOSED) Frame(TYPE_CLOSE, "") else Frame(TYPE_TIMEOUT, "")
    }

    fun sendText(text: String): Boolean {
        check(state.get() == OPEN) { "WebSocket chưa mở hoặc đã đóng." }
        return socket?.send(text) ?: false
    }

    /** [base64] is the payload encoded as Base64 (matching how NovelBook passes binary data). */
    fun sendBuffer(base64: String): Boolean {
        check(state.get() == OPEN) { "WebSocket chưa mở hoặc đã đóng." }
        val bytes = Base64.getDecoder().decode(base64.trim())
        require(bytes.size <= MAX_FRAME_BYTES) { "Gói WebSocket quá lớn." }
        return socket?.send(bytes.toByteString()) ?: false
    }

    /** Graceful close requested by the script (sends a close frame). */
    fun closeGracefully() {
        if (state.get() == CLOSED) return
        state.set(CLOSING)
        runCatching { socket?.close(1000, null) }
    }

    /** Hard teardown used when the script run ends: never leaves a socket dangling. */
    override fun close() {
        runCatching { socket?.cancel() }
        state.set(CLOSED)
        opened.countDown()
    }
}
