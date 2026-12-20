package com.novel.book.app.engine.sources

import android.annotation.SuppressLint
import android.app.Activity
import android.content.MutableContextWrapper
import android.graphics.Bitmap
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import org.json.JSONObject
import com.novel.book.app.NovelBookApplication
import com.novel.book.app.engine.Config
import com.novel.book.app.engine.ReadingPreferences
import java.io.ByteArrayInputStream
import java.io.File
import java.lang.ref.WeakReference
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * Phiên Chromium WebView cho trình duyệt tích hợp trong app (SourceBrowserActivity),
 * hỗ trợ AdBlock, lịch sử, cookie đăng nhập và chụp DOM trang đang mở để nghe chương qua NovelBook extension.
 */
object BrowserSession {
    interface Observer {
        fun onUserNavigation(url: String): Boolean = false
        fun onUrlChanged(url: String) {}
        fun onTitleChanged(title: String) {}
        fun onProgressChanged(progress: Int) {}
        fun onNavigationChanged(canGoBack: Boolean, canGoForward: Boolean) {}
        fun onBrowserUnavailable() {}
    }

    const val HOME_URL = "file:///android_asset/browser_home.html"
    private const val MOBILE_UA =
        "Mozilla/5.0 (Linux; Android 13; SM-G991B) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/122.0.0.0 Mobile Safari/537.36"
    private const val DESKTOP_UA =
        "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/122.0.0.0 Safari/537.36"

    private val main = Handler(Looper.getMainLooper())
    private val json = Json { ignoreUnknownKeys = true }
    private val captureMutex = Mutex()

    @Volatile private var clearHistoryAfterBlank = false
    @Volatile private var visible = false
    @Volatile private var desktopMode = false
    @Volatile private var allowJs = true
    @Volatile private var allowCookies = true
    @Volatile private var allowPopups = false
    @Volatile private var textZoom = 100
    @Volatile private var searchEngine = "google"
    @Volatile private var restoreTabs = true
    @Volatile private var adFilters: Set<String> = setOf("easylist", "easyprivacy", "abpvn", "annoyances")
    private var webView: WebView? = null
    private var contextWrapper: MutableContextWrapper? = null
    private var observer = WeakReference<Observer>(null)
    private var attachedActivity = WeakReference<Activity>(null)
    private var navigationGeneration = 0L
    private var navigationUrl: String? = null
    private var loadingMainFrame = false
    private var homePaletteScript: String? = null
    private var pageBackgroundColor: Int? = null

    internal val comicImageCookieJar: CookieJar = object : CookieJar {
        override fun loadForRequest(url: HttpUrl): List<Cookie> {
            if (!allowCookies) return emptyList()
            val cookies = runCatching { CookieManager.getInstance().getCookie(url.toString()) }
                .getOrNull() ?: return emptyList()
            return cookies.split(';').mapNotNull { Cookie.parse(url, it.trim()) }
        }

        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            if (!allowCookies || cookies.isEmpty()) return
            runCatching {
                val manager = CookieManager.getInstance()
                cookies.forEach { manager.setCookie(url.toString(), it.toString()) }
            }
        }
    }

    class ChapterSnapshot internal constructor(
        val url: String,
        val html: String,
        internal val generation: Long,
    )

    @SuppressLint("SetJavaScriptEnabled")
    private fun getOrCreate(): WebView {
        webView?.let { return it }
        check(Looper.myLooper() == Looper.getMainLooper()) { "WebView phải được tạo trên main thread" }
        val app = checkNotNull(Config.appContext ?: NovelBookApplication.appContext) {
            "Chưa có application context cho WebView"
        }
        val wrapper = MutableContextWrapper(app)
        contextWrapper = wrapper
        return WebView(wrapper).also { web ->
            pageBackgroundColor?.let(web::setBackgroundColor)
            with(web.settings) {
                javaScriptEnabled = allowJs
                domStorageEnabled = true
                databaseEnabled = true
                loadsImagesAutomatically = visible
                blockNetworkImage = !visible
                userAgentString = if (desktopMode) DESKTOP_UA else MOBILE_UA
                useWideViewPort = desktopMode
                loadWithOverviewMode = desktopMode
                textZoom = this@BrowserSession.textZoom.coerceIn(70, 150)
                cacheMode = WebSettings.LOAD_DEFAULT
                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                javaScriptCanOpenWindowsAutomatically = allowPopups
                setSupportMultipleWindows(allowPopups)
                allowFileAccess = false
                allowContentAccess = false
                mediaPlaybackRequiresUserGesture = true
            }
            CookieManager.getInstance().setAcceptCookie(allowCookies)
            CookieManager.getInstance().setAcceptThirdPartyCookies(web, allowCookies)
            web.webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    observer.get()?.onProgressChanged(newProgress)
                }

                override fun onReceivedTitle(view: WebView?, title: String?) {
                    if (!title.isNullOrBlank()) observer.get()?.onTitleChanged(title)
                }
            }
            web.webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                    request.isForMainFrame && request.hasGesture() &&
                        observer.get()?.onUserNavigation(request.url.toString()) == true

                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                    navigationGeneration++
                    navigationUrl = url
                    loadingMainFrame = true
                    url?.let { observer.get()?.onUrlChanged(it) }
                    notifyNavigation(web)
                }

                override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                    if (url != navigationUrl) {
                        navigationGeneration++
                        navigationUrl = url
                        url?.let { observer.get()?.onUrlChanged(it) }
                        notifyNavigation(web)
                    }
                }

                override fun onPageCommitVisible(view: WebView?, url: String?) {
                    if (url == HOME_URL) homePaletteScript?.let(::runHomeScript)
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    if (url == web.url) loadingMainFrame = false
                    if (clearHistoryAfterBlank) {
                        if (url != "about:blank") return
                        web.clearHistory()
                        clearHistoryAfterBlank = false
                    }
                    url?.let { observer.get()?.onUrlChanged(it) }
                    notifyNavigation(web)
                    if (AdBlockManager.state.value.enabled &&
                        adFilters.isNotEmpty() &&
                        !url.isNullOrBlank() &&
                        (url.startsWith("https://") || url.startsWith("http://"))
                    ) {
                        val guard = bannerGuardJs()
                        if (guard.isNotBlank()) {
                            try { view?.evaluateJavascript(guard, null) } catch (_: Exception) {}
                        }
                        val cosmetic = cosmeticJs()
                        if (cosmetic.isNotBlank()) {
                            try { view?.evaluateJavascript(cosmetic, null) } catch (_: Exception) {}
                        }
                    }
                    if (url == HOME_URL) homePaletteScript?.let(::runHomeScript)
                    if (visible && !url.isNullOrBlank()) {
                        BrowserHistoryManager.record(
                            context = Config.appContext,
                            url = url,
                            title = view?.title.orEmpty(),
                        )
                    }
                }

                override fun shouldInterceptRequest(
                    view: WebView?,
                    request: WebResourceRequest?,
                ): WebResourceResponse? {
                    if (request == null || request.isForMainFrame) return null
                    val url = request.url.toString().lowercase()
                    if (adFilters.isNotEmpty() && AdBlockManager.shouldBlock(url)) return emptyResponse()
                    return null
                }
            }
            webView = web
        }
    }

    /** Chụp DOM đang mở trên màn hình trình duyệt hiện tại. */
    suspend fun captureCurrentChapter(url: String): ChapterSnapshot =
        withTimeoutOrNull(8_000L) {
            captureMutex.withLock {
                suspendCancellableCoroutine { cont ->
                    main.post {
                        val web = runCatching { getOrCreate() }.getOrElse {
                            if (cont.isActive) cont.resumeWith(Result.failure(it))
                            return@post
                        }
                        if (!cont.isActive) return@post
                        if (!visible || web.url != url) {
                            cont.resumeWith(Result.failure(IllegalStateException("Trang đã thay đổi. Hãy bấm nghe lại trên chương đang mở.")))
                            return@post
                        }
                        val generation = navigationGeneration
                        val snapshotScript = runCatching {
                            checkNotNull(Config.appContext).assets.open("browser_chapter_snapshot.js")
                                .bufferedReader(Charsets.UTF_8).use { it.readText() }
                        }.getOrNull()
                        val js = if (!snapshotScript.isNullOrBlank()) {
                            "$snapshotScript(${JsonPrimitive(url)}, null)"
                        } else {
                            "(document.documentElement?document.documentElement.outerHTML:'')"
                        }
                        web.evaluateJavascript(js) { raw ->
                            if (!cont.isActive) return@evaluateJavascript
                            val html = decode(raw)
                            if (html.isBlank()) {
                                cont.resumeWith(Result.failure(IllegalStateException("Trang chưa sẵn sàng. Hãy đợi nội dung hiển thị rồi thử lại.")))
                            } else {
                                cont.resumeWith(Result.success(ChapterSnapshot(url, html, generation)))
                            }
                        }
                    }
                }
            }
        } ?: throw IllegalStateException("Trang chưa sẵn sàng. Hãy đợi nội dung chương hiển thị rồi thử lại.")

    fun isCurrent(snapshot: ChapterSnapshot): Boolean =
        visible && !loadingMainFrame && snapshot.generation == navigationGeneration && snapshot.url == currentUrl()

    fun attach(activity: Activity, container: ViewGroup, newObserver: Observer) {
        main.post {
            if (activity.isFinishing || activity.isDestroyed) return@post
            val web = createForBrowser(newObserver) ?: return@post
            visible = true
            attachedActivity = WeakReference(activity)
            observer = WeakReference(newObserver)
            contextWrapper?.baseContext = activity
            if (web.parent !== container) {
                (web.parent as? ViewGroup)?.removeView(web)
                container.addView(web, ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
                ))
            }
            web.settings.loadsImagesAutomatically = true
            web.settings.blockNetworkImage = false
            web.resumeTimers()
            newObserver.onUrlChanged(web.url.orEmpty())
            newObserver.onTitleChanged(web.title.orEmpty())
            newObserver.onProgressChanged(web.progress)
            notifyNavigation(web)
        }
    }

    fun detach(activity: Activity) {
        main.post {
            if (attachedActivity.get() !== activity) return@post
            val web = webView ?: return@post
            (web.parent as? ViewGroup)?.removeView(web)
            contextWrapper?.baseContext = Config.appContext ?: activity.applicationContext
            observer.clear()
            attachedActivity.clear()
            visible = false
            web.settings.loadsImagesAutomatically = false
            web.settings.blockNetworkImage = true
        }
    }

    private fun createForBrowser(target: Observer?): WebView? = try {
        getOrCreate()
    } catch (error: RuntimeException) {
        Log.e("BrowserSession", "Không khởi tạo được WebView", error)
        target?.onBrowserUnavailable()
        null
    }

    fun navigate(input: String) = main.post {
        val web = createForBrowser(observer.get()) ?: return@post
        web.settings.loadsImagesAutomatically = true
        web.settings.blockNetworkImage = false
        web.loadUrl(normalizeInput(input), mapOf("Accept-Language" to ReadingPreferences.acceptLanguageHeader()))
    }

    fun home() = navigate(HOME_URL)

    fun filterHomeSources(query: String, category: String?) {
        runHomeScript("window.filterBrowserSources?.(${JsonPrimitive(query)}, ${JsonPrimitive(category ?: "all")})")
    }

    fun applyHomePalette(colors: Map<String, String>, dark: Boolean, backgroundColor: Int) {
        pageBackgroundColor = backgroundColor
        webView?.setBackgroundColor(backgroundColor)
        val palette = JsonObject(colors.mapValues { JsonPrimitive(it.value) })
        val script = "window.applyBrowserHomePalette?.($palette, $dark)"
        homePaletteScript = script
        runHomeScript(script)
    }

    private fun runHomeScript(script: String) {
        val web = webView ?: return
        if (web.url != HOME_URL) return
        web.evaluateJavascript("if (location.href === ${JsonPrimitive(HOME_URL)}) $script;", null)
    }

    fun reload() = main.post { webView?.reload() }

    suspend fun clearStoryData(urls: Set<String>) = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
        val web = webView ?: return@withContext
        web.stopLoading()
        expireCookiesForHosts(urls)
        val current = com.novel.book.app.model.StoryIds.normalizeUrl(web.url)
        if (urls.any { current == it || current.startsWith("$it/") }) {
            web.loadUrl("about:blank")
        }
    }

    private fun expireCookiesForHosts(urls: Set<String>) {
        val cm = CookieManager.getInstance()
        val hosts = urls.mapNotNull { runCatching { java.net.URI(it).host }.getOrNull() }.distinct()
        for (host in hosts) {
            val base = "https://$host/"
            val raw = runCatching { cm.getCookie(base) }.getOrNull().orEmpty()
            for (part in raw.split(';')) {
                val name = part.substringBefore('=').trim()
                if (name.isEmpty()) continue
                runCatching {
                    cm.setCookie(base, "$name=; Expires=Thu, 01 Jan 1970 00:00:00 GMT; Path=/")
                }
            }
        }
        runCatching { cm.flush() }
    }

    fun stopLoading() = main.post { webView?.stopLoading() }
    fun goBack(): Boolean {
        val web = webView ?: return false
        return if (web.canGoBack()) { main.post { web.goBack() }; true } else false
    }
    fun goForward() = main.post { webView?.takeIf { it.canGoForward() }?.goForward() }
    fun currentUrl(): String = webView?.url.orEmpty()
    fun currentTitle(): String = webView?.title.orEmpty()
    fun isDesktopMode(): Boolean = desktopMode
    fun shouldRestoreTabs(): Boolean = restoreTabs
    fun activeAdFilters(): Set<String> = adFilters

    @SuppressLint("SetJavaScriptEnabled")
    fun applyBrowserPreferences(
        allowJs: Boolean = this.allowJs,
        allowCookies: Boolean = this.allowCookies,
        allowPopups: Boolean = this.allowPopups,
        textZoom: Int = this.textZoom,
        searchEngine: String = this.searchEngine,
        restoreTabs: Boolean = this.restoreTabs,
        adFilters: Set<String> = this.adFilters,
        desktopMode: Boolean = this.desktopMode,
    ) {
        val safeZoom = textZoom.coerceIn(70, 150)
        this.allowJs = allowJs
        this.allowCookies = allowCookies
        this.allowPopups = allowPopups
        this.textZoom = safeZoom
        this.searchEngine = searchEngine.trim().lowercase().ifBlank { "google" }
        this.restoreTabs = restoreTabs
        this.adFilters = adFilters
        this.desktopMode = desktopMode
        main.post {
            val web = webView ?: return@post
            with(web.settings) {
                javaScriptEnabled = allowJs
                javaScriptCanOpenWindowsAutomatically = allowPopups
                setSupportMultipleWindows(allowPopups)
                this.textZoom = safeZoom
                userAgentString = if (desktopMode) DESKTOP_UA else MOBILE_UA
                useWideViewPort = desktopMode
                loadWithOverviewMode = desktopMode
            }
            runCatching {
                CookieManager.getInstance().setAcceptCookie(allowCookies)
                CookieManager.getInstance().setAcceptThirdPartyCookies(web, allowCookies)
            }
        }
    }

    fun setDesktopMode(enabled: Boolean) = main.post {
        desktopMode = enabled
        val web = webView ?: return@post
        web.settings.userAgentString = if (enabled) DESKTOP_UA else MOBILE_UA
        web.settings.useWideViewPort = enabled
        web.settings.loadWithOverviewMode = enabled
        web.reload()
    }

    fun findInPage(query: String) = main.post {
        val q = query.trim()
        if (q.isEmpty()) webView?.clearMatches()
        else webView?.findAllAsync(q)
    }

    fun findNext(forward: Boolean) = main.post {
        webView?.findNext(forward)
    }

    fun clearFindMatches() = main.post {
        webView?.clearMatches()
    }

    private fun notifyNavigation(web: WebView) {
        observer.get()?.onNavigationChanged(web.canGoBack(), web.canGoForward())
    }

    private fun emptyResponse() = WebResourceResponse(
        "text/plain", "utf-8", ByteArrayInputStream(ByteArray(0))
    )

    fun normalizeInput(raw: String): String {
        val value = raw.trim()
        if (value.isBlank()) return HOME_URL
        if (value.startsWith(HOME_URL, true)) return value
        val noScheme = !value.startsWith("http://", true) && !value.startsWith("https://", true)
        if (noScheme && (value.contains(' ') || !value.contains('.'))) {
            val query = URLEncoder.encode(value, StandardCharsets.UTF_8.name())
            return when (searchEngine.lowercase()) {
                "duckduckgo" -> "https://duckduckgo.com/?q=$query"
                "bing" -> "https://www.bing.com/search?q=$query"
                "brave" -> "https://search.brave.com/search?q=$query"
                "coccoc" -> "https://coccoc.com/search?query=$query"
                else -> "https://www.google.com/search?q=$query"
            }
        }
        val candidate = if (value.contains("://")) value else "https://$value"
        return com.novel.book.app.engine.UrlPolicy.normalizeHttps(candidate) ?: HOME_URL
    }

    @Volatile private var cosmeticCache: String? = null
    @Volatile private var bannerGuardCache: String? = null

    fun invalidateAdBlockExtensionScripts() {
        cosmeticCache = null
        bannerGuardCache = null
    }

    private fun cosmeticJs(): String {
        cosmeticCache?.let { return it }
        val text = adBlockScript("adblock_cosmetic.js")
        cosmeticCache = text
        return text
    }

    private fun bannerGuardJs(): String {
        bannerGuardCache?.let { return it }
        val text = adBlockScript("browser_ad_guard.js")
        bannerGuardCache = text
        return text
    }

    private fun adBlockScript(fileName: String): String {
        val context = Config.appContext ?: return ""
        val extensionDir = File(context.filesDir, "adblock_extension")
        val manifest = File(extensionDir, "manifest.json")
        val currentExtension = runCatching {
            JSONObject(manifest.readText(Charsets.UTF_8))
                .optString("rules_format") == "tramtruyen-adblock-rules-v1"
        }.getOrDefault(false)
        val downloaded = File(extensionDir, fileName)
        if (currentExtension && downloaded.isFile) {
            runCatching { downloaded.readText(Charsets.UTF_8) }
                .getOrNull()?.takeIf { it.isNotBlank() }?.let { return it }
        }
        return runCatching {
            context.assets.open(fileName).bufferedReader(Charsets.UTF_8).use { it.readText() }
        }.getOrDefault("")
    }

    private fun decode(raw: String?): String {
        if (raw == null || raw == "null") return ""
        return runCatching { json.parseToJsonElement(raw).jsonPrimitive.contentOrNull ?: "" }
            .getOrElse { raw.trim('"').replace("\\n", "\n").replace("\\\"", "\"") }
    }
}
