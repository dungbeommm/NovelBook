package com.novel.book.app.engine.extensions

import android.annotation.SuppressLint
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.View
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.serialization.json.JsonPrimitive
import com.novel.book.app.engine.Config
import com.novel.book.app.engine.ReadingPreferences
import com.novel.book.app.engine.sources.AdBlockManager
import java.io.ByteArrayInputStream
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/** Abstraction for `Engine.newBrowser()` so extension scripts work on Android and stay testable on JVM. */
interface ExtensionBrowserSession {
    fun setUserAgent(ua: String)
    fun block(patterns: List<String>)
    fun launch(url: String, timeoutMs: Long): String
    fun launchAsync(url: String)
    fun loadHtml(baseUrl: String, html: String)
    fun html(timeoutMs: Long): String
    fun callJs(script: String, timeoutMs: Long): String
    fun waitUrl(patterns: List<String>, timeoutMs: Long): String
    fun getVariable(name: String): String
    fun urls(): List<String>
    fun close()
}

fun interface ExtensionBrowserFactory {
    fun create(): ExtensionBrowserSession
}

object ExtensionBrowserProvider {
    @Volatile
    var factory: ExtensionBrowserFactory = ExtensionBrowserFactory { AndroidWebViewExtensionSession() }
}

/**
 * Upgraded headless WebView session for NovelBook `Engine.newBrowser()` calls:
 * - Real 1080x1920 measured viewport + WebChromeClient + active JS timers (matching NovelBook behavior)
 * - Strips `; wv` WebView marker from User-Agent so Cloudflare & anti-bot checks treat it like Chrome
 * - Keeps fonts & images unblocked (blocking only ads & heavy audio/video streams)
 * - Auto-waits for Cloudflare JS challenges and flushes CookieManager for downstream HTTP fetches
 */
private class AndroidWebViewExtensionSession : ExtensionBrowserSession {
    companion object {
        private val MEDIA_URL_RE = Regex("""\.(mp4|webm|mp3|m4a|avi|mkv)(\?.*)?$""")
    }

    private val main = Handler(Looper.getMainLooper())
    private val stateLock = Any()
    private val recordedUrls = Collections.synchronizedList(mutableListOf<String>())
    private val blockRegexes = Collections.synchronizedList(mutableListOf<Regex>())
    private val variables = ConcurrentHashMap<String, String>()
    @Volatile private var userAgent: String? = null
    @Volatile private var closed = false
    @Volatile private var lastUrl: String = ""
    private class PendingPageLoad(val token: Long, val latch: CountDownLatch)

    private val pageLoadSeq = java.util.concurrent.atomic.AtomicLong(0L)
    @Volatile private var webView: WebView? = null
    @Volatile private var activePageLoad: PendingPageLoad? = null

    private class VariableJsBridge(private val store: ConcurrentHashMap<String, String>) {
        @JavascriptInterface
        fun put(name: String?, value: String?) {
            val clean = name?.trim().orEmpty()
            if (clean.isNotEmpty()) store[clean] = value.orEmpty()
        }
    }

    private fun sanitizeUserAgent(raw: String): String =
        raw.replace("; wv)", ")")
            .replace("; wv;", ";")
            .replace("Version/4.0 ", "")
            .trim()

    @SuppressLint("SetJavaScriptEnabled")
    private fun ensureWebView(): WebView {
        synchronized(stateLock) {
            check(!closed) { "Phiên trình duyệt đã bị đóng." }
            webView?.let { return it }
        }
        val appCtx = checkNotNull(Config.appContext) {
            "Engine.newBrowser() chỉ khả dụng trên Android runtime."
        }
        val ref = AtomicReference<WebView>()
        val err = AtomicReference<Throwable>()
        val ready = CountDownLatch(1)
        main.post {
            try {
                synchronized(stateLock) {
                    if (closed) {
                        err.set(IllegalStateException("Phiên trình duyệt đã bị đóng."))
                        return@post
                    }
                    webView?.let { existing ->
                        ref.set(existing)
                        return@post
                    }
                }
                val web = WebView(appCtx)
                web.measure(
                    View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY),
                )
                web.layout(0, 0, 1080, 1920)
                web.addJavascriptInterface(VariableJsBridge(variables), "__nb_vars")
                web.settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    @Suppress("DEPRECATION")
                    databaseEnabled = true
                    useWideViewPort = true
                    loadWithOverviewMode = true
                    javaScriptCanOpenWindowsAutomatically = true
                    mediaPlaybackRequiresUserGesture = false
                    allowFileAccess = false
                    allowContentAccess = false
                    @Suppress("DEPRECATION")
                    allowFileAccessFromFileURLs = false
                    @Suppress("DEPRECATION")
                    allowUniversalAccessFromFileURLs = false
                    mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                    blockNetworkImage = false
                    val chosenUa = userAgent?.takeIf { it.isNotBlank() } ?: userAgentString
                    userAgentString = sanitizeUserAgent(chosenUa)
                }
                val cookieManager = CookieManager.getInstance()
                cookieManager.setAcceptCookie(true)
                cookieManager.setAcceptThirdPartyCookies(web, true)
                web.webChromeClient = WebChromeClient()
                web.webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                        val next = request?.url?.toString().orEmpty()
                        return runCatching { NovelBookUrlNormalizer.assertSafeExternalUrl(next, allowHttp = true) }.isFailure
                    }

                    override fun shouldInterceptRequest(
                        view: WebView?,
                        request: WebResourceRequest?,
                    ): WebResourceResponse? {
                        val reqUrl = request?.url?.toString().orEmpty()
                        if (reqUrl.startsWith("https://") || reqUrl.startsWith("http://")) {
                            recordedUrls.add(reqUrl)
                        }
                        if (AdBlockManager.shouldBlock(reqUrl) || matchesBlockedPattern(reqUrl)) {
                            return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                        }
                        // Only skip heavy video/audio streams; keep fonts & images intact so Cloudflare/anti-bot passes.
                        if (request?.isForMainFrame == false &&
                            MEDIA_URL_RE.containsMatchIn(reqUrl.lowercase())
                        ) {
                            return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                        }
                        return null
                    }

                    override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                        installVariableBridge(view)
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        installVariableBridge(view)
                        if (!url.isNullOrBlank()) lastUrl = url
                        runCatching { CookieManager.getInstance().flush() }
                        val pending = activePageLoad
                        if (pending != null && pending.token == pageLoadSeq.get()) {
                            pending.latch.countDown()
                        }
                    }
                }
                web.onResume()
                web.resumeTimers()
                val shouldDestroy = synchronized(stateLock) {
                    if (closed) {
                        true
                    } else {
                        webView = web
                        ref.set(web)
                        false
                    }
                }
                if (shouldDestroy) {
                    runCatching {
                        web.stopLoading()
                        web.loadUrl("about:blank")
                        web.clearHistory()
                        web.destroy()
                    }
                    err.set(IllegalStateException("Phiên trình duyệt đã bị đóng."))
                }
            } catch (t: Throwable) {
                err.set(t)
            } finally {
                ready.countDown()
            }
        }
        ready.await(5, TimeUnit.SECONDS)
        err.get()?.let { throw RuntimeException(it) }
        return ref.get() ?: throw IllegalStateException("Không khởi tạo được WebView.")
    }

    private fun installVariableBridge(view: WebView?) {
        view ?: return
        runCatching {
            view.evaluateJavascript(
                "(function(){if(typeof window.putVariable!=='function'){window.putVariable=function(k,v){try{__nb_vars.put(String(k),v==null?'':String(v));}catch(_){};window[String(k)]=v;};}if(!window.Cache){window.Cache={putVariable:window.putVariable};}else if(typeof window.Cache.putVariable!=='function'){window.Cache.putVariable=window.putVariable;}})();",
                null,
            )
        }
    }

    override fun setUserAgent(ua: String) {
        val cleaned = sanitizeUserAgent(ua)
        userAgent = cleaned
        val w = webView ?: return
        main.post { if (!closed) w.settings.userAgentString = cleaned }
    }

    override fun block(patterns: List<String>) {
        val compiled = patterns.mapNotNull(::compilePattern)
        blockRegexes.clear()
        blockRegexes.addAll(compiled)
    }

    override fun launch(url: String, timeoutMs: Long): String {
        val safeUrl = NovelBookUrlNormalizer.assertSafeExternalUrl(url, allowHttp = true)
        val web = ensureWebView()
        val latch = CountDownLatch(1)
        val boundedTimeout = timeoutMs.coerceIn(1_500L, 25_000L)
        val startedAt = System.currentTimeMillis()
        main.post {
            if (!closed) {
                activePageLoad = PendingPageLoad(pageLoadSeq.incrementAndGet(), latch)
                web.onResume()
                web.resumeTimers()
                web.loadUrl(safeUrl, mapOf("Accept-Language" to ReadingPreferences.acceptLanguageHeader()))
            } else {
                latch.countDown()
            }
        }
        latch.await(boundedTimeout, TimeUnit.MILLISECONDS)
        Thread.sleep(150)
        val remaining = (boundedTimeout - (System.currentTimeMillis() - startedAt)).coerceAtLeast(1_200L)
        waitForDeferredHydration(remainingBudgetMs = minOf(remaining, 7_500L))
        runCatching { CookieManager.getInstance().flush() }
        return snapshotOuterHtml(boundedTimeout.coerceIn(1_000L, 10_000L))
    }

    override fun launchAsync(url: String) {
        val safeUrl = NovelBookUrlNormalizer.assertSafeExternalUrl(url, allowHttp = true)
        val web = ensureWebView()
        main.post {
            if (!closed) {
                activePageLoad = PendingPageLoad(pageLoadSeq.incrementAndGet(), CountDownLatch(1))
                web.onResume()
                web.resumeTimers()
                web.loadUrl(safeUrl, mapOf("Accept-Language" to ReadingPreferences.acceptLanguageHeader()))
            }
        }
    }

    override fun loadHtml(baseUrl: String, html: String) {
        val safeBase = NovelBookUrlNormalizer.assertSafeExternalUrl(baseUrl, allowHttp = true)
        val web = ensureWebView()
        val latch = CountDownLatch(1)
        main.post {
            if (!closed) {
                activePageLoad = PendingPageLoad(pageLoadSeq.incrementAndGet(), latch)
                web.loadDataWithBaseURL(safeBase, html, "text/html", "UTF-8", null)
            } else {
                latch.countDown()
            }
        }
        latch.await(5, TimeUnit.SECONDS)
    }

    override fun html(timeoutMs: Long): String {
        val bounded = timeoutMs.coerceIn(500L, 15_000L)
        val pendingLatch = activePageLoad?.latch
        if (pendingLatch != null && pendingLatch.count > 0) {
            pendingLatch.await(bounded, TimeUnit.MILLISECONDS)
            Thread.sleep(250)
        }
        return snapshotOuterHtml(bounded)
    }

    override fun callJs(script: String, timeoutMs: Long): String {
        val web = ensureWebView()
        val done = CountDownLatch(1)
        val result = AtomicReference<String>("")
        main.post {
            if (closed) {
                done.countDown()
                return@post
            }
            installVariableBridge(web)
            web.evaluateJavascript(script) { raw ->
                result.set(decodeEvalJson(raw))
                done.countDown()
            }
        }
        val varsBefore = variables.size
        done.await(12_000L, TimeUnit.MILLISECONDS)
        val rawRet = result.get()
        if (rawRet.startsWith("<")) return rawRet
        // If JS already returned a value or populated Cache.putVariable(), return immediately without sleeping!
        val settleMs = timeoutMs.coerceIn(0L, 15_000L)
        if (rawRet.isBlank() && variables.size == varsBefore && settleMs > 0L) {
            val deadline = System.currentTimeMillis() + minOf(settleMs, 6_000L)
            while (!closed && System.currentTimeMillis() < deadline && variables.size == varsBefore) {
                Thread.sleep(100L)
            }
        } else if (settleMs > 0L) {
            Thread.sleep(minOf(settleMs, 150L))
        }
        return snapshotOuterHtml(3_000L).ifBlank { rawRet }
    }

    override fun waitUrl(patterns: List<String>, timeoutMs: Long): String {
        val regexes = patterns.mapNotNull(::compilePattern)
        val deadline = System.currentTimeMillis() + timeoutMs.coerceIn(500L, 25_000L)
        while (!closed && System.currentTimeMillis() < deadline) {
            val hit = synchronized(recordedUrls) {
                recordedUrls.firstOrNull { candidate -> regexes.any { it.containsMatchIn(candidate) } }
            } ?: lastUrl.takeIf { candidate -> candidate.isNotBlank() && regexes.any { it.containsMatchIn(candidate) } }
            if (hit != null) {
                Thread.sleep(400)
                runCatching { CookieManager.getInstance().flush() }
                return hit
            }
            Thread.sleep(200)
        }
        return ""
    }

    override fun getVariable(name: String): String {
        val safeName = name.trim()
        if (!safeName.matches(Regex("[A-Za-z_][A-Za-z0-9_]*"))) return ""
        variables[safeName]?.let { return it }
        return evalRawSync("(function(){try{var v=window[${JsonPrimitive(safeName)}];return v==null?'':(typeof v==='object'?JSON.stringify(v):String(v));}catch(e){return '';}})()")
    }

    /**
     * Waits for both Cloudflare JS challenges ("Just a moment...") and deferred RocketLoader/SPA scripts
     * so `launch()` returns the actual rendered novel page rather than an intermediate challenge shell.
     */
    private fun waitForDeferredHydration(remainingBudgetMs: Long) {
        if (closed || remainingBudgetMs <= 150L) return
        val deadline = System.currentTimeMillis() + remainingBudgetMs
        while (!closed && System.currentTimeMillis() < deadline) {
            val state = evalRawSync(
                "(function(){try{" +
                    "var t=(document.title||'').toLowerCase();" +
                    "if(t.indexOf('just a moment')>=0||t.indexOf('attention required')>=0||document.querySelector('#challenge-form,#cf-challenge-running'))return 'cf';" +
                    "if(document.querySelector('script[type$=\"-text/javascript\"]'))return 'rocket';" +
                    "return 'ok';" +
                    "}catch(e){return 'ok';}})()",
                timeoutMs = 800L,
            )
            if (state == "ok") break
            Thread.sleep(if (state == "cf") 450L else 180L)
        }
    }

    private fun compilePattern(raw: String): Regex? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        return runCatching { Regex(trimmed, RegexOption.IGNORE_CASE) }.getOrElse {
            val glob = buildString {
                for (ch in trimmed) when (ch) {
                    '*' -> append(".*")
                    '?' -> append('.')
                    else -> append(Regex.escape(ch.toString()))
                }
            }
            runCatching { Regex(glob, RegexOption.IGNORE_CASE) }.getOrNull()
        }
    }

    override fun urls(): List<String> = synchronized(recordedUrls) { recordedUrls.toList() }

    override fun close() {
        val w = synchronized(stateLock) {
            closed = true
            val existing = webView
            webView = null
            existing
        } ?: return
        main.post {
            runCatching {
                CookieManager.getInstance().flush()
                w.stopLoading()
                w.loadUrl("about:blank")
                w.clearHistory()
                w.destroy()
            }
        }
    }

    private fun snapshotOuterHtml(timeoutMs: Long): String =
        evalRawSync(
            "(function(){return document.documentElement?document.documentElement.outerHTML:'';})()",
            timeoutMs,
        )

    private fun evalRawSync(js: String, timeoutMs: Long = 5_000L): String {
        val web = webView ?: return ""
        val done = CountDownLatch(1)
        val out = AtomicReference("")
        main.post {
            if (closed) {
                done.countDown()
                return@post
            }
            web.evaluateJavascript(js) { raw ->
                out.set(decodeEvalJson(raw))
                done.countDown()
            }
        }
        done.await(timeoutMs.coerceIn(300L, 15_000L), TimeUnit.MILLISECONDS)
        return out.get()
    }

    private fun decodeEvalJson(raw: String?): String {
        if (raw.isNullOrBlank() || raw == "null") return ""
        return runCatching {
            org.json.JSONArray("[$raw]").optString(0, "")
        }.getOrDefault(raw)
    }

    private fun matchesBlockedPattern(url: String): Boolean {
        val lower = url.lowercase()
        val hostOk = runCatching { Uri.parse(url).scheme }.getOrNull() != null
        return hostOk && synchronized(blockRegexes) {
            blockRegexes.any { it.containsMatchIn(lower) || it.containsMatchIn(url) }
        }
    }
}
