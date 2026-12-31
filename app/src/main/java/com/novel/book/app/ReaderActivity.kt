package com.novel.book.app
import androidx.core.view.WindowCompat
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.foundation.background

import android.content.Intent
import android.app.PictureInPictureParams
import android.content.pm.ActivityInfo
import android.util.Rational
import android.widget.Toast
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.Window
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.novel.book.app.model.FrameRateMode
import com.novel.book.app.model.Tab
import com.novel.book.app.engine.RenderRecovery
import com.novel.book.app.presentation.ReaderNavigation
import com.novel.book.app.presentation.SettingsStore
import com.novel.book.app.video.VideoEntryRoute
import com.novel.book.app.video.VideoViewModel
import com.novel.book.app.video.VideoMediaControls
import com.novel.book.app.video.pipAspect
import com.novel.book.app.video.shouldAutoPip
import com.novel.book.app.presentation.PlayerViewModel
import com.novel.book.app.presentation.collectAsStateSafe
import com.novel.book.app.presentation.openSettingsRoute
import com.novel.book.app.presentation.closeStoryDetail
import com.novel.book.app.presentation.closeNovelBookExplore
import com.novel.book.app.presentation.screens.SettingsRoute
import com.novel.book.app.presentation.motion.HapticConfig
import com.novel.book.app.presentation.motion.LocalHapticConfig
import com.novel.book.app.presentation.motion.LocalThemeRevealState
import com.novel.book.app.presentation.motion.ThemeRevealOverlay
import com.novel.book.app.presentation.motion.rememberThemeRevealState
import com.novel.book.app.presentation.screens.rememberPlayerBackdropColors
import com.novel.book.app.presentation.theme.ReaderTheme
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ReaderActivity : ComponentActivity() {

    private val vm: PlayerViewModel by lazy(LazyThreadSafetyMode.NONE) {
        (application as NovelBookApplication).getPlayerViewModel()
    }

    // Browsing never owns the player; this one Activity ViewModel does.
    private val videoBrowser by lazy(LazyThreadSafetyMode.NONE) {
        ViewModelProvider(this)["reader-video-browser", VideoViewModel::class.java]
    }
    private val videoPlayback by lazy(LazyThreadSafetyMode.NONE) {
        ViewModelProvider(this)["reader-video-playback", VideoViewModel::class.java]
    }
    private val filmOpenAction = "com.novel.book.app.OPEN_FILM." + java.util.UUID.randomUUID()
    private val supportsVideoPip by lazy { packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE) }
    private var pipTransition: kotlinx.coroutines.Job? = null
    private var videoPip by mutableStateOf(false)
    private var videoStarted = false
    private var videoResumed = false
    private var videoBarsHidden = false
    private var orientationBeforeVideo: Int? = null
    private var manualVideoRotation = false
    private var readerStatusBarHidden = false

    private val launchRouteReady = mutableStateOf(false)
    private val launchAnimationFinished = mutableStateOf(false)
    private val platformSplashReleased = mutableStateOf(false)
    private val homeLaunchReady = mutableStateOf(false)
    private val homeLaunchFallback = mutableStateOf(false)
    private val reportHomeLaunchReady: (Boolean) -> Unit = { homeLaunchReady.value = it }
    private var contentBarsDark by mutableStateOf(true)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        window.applyReaderEdgeToEdge()

        val freshLauncherEntry = savedInstanceState == null && intent?.action == Intent.ACTION_MAIN && intent?.data == null
        val hasPlatformSplash = freshLauncherEntry && Build.VERSION.SDK_INT >= 31
        if (Build.VERSION.SDK_INT >= 31 && hasPlatformSplash) {
            splashScreen.setOnExitAnimationListener { splash ->
                splash.remove()
                platformSplashReleased.value = true
            }
        } else {
            platformSplashReleased.value = true
        }

        videoPip = isInPictureInPictureMode
        videoPlayback.connectMiniPlayer()
        observeFilmPlayback()
        setContent {
            val ui by vm.contentUi.collectAsStateSafe()
            val videoExpanded by videoPlayback.expanded.collectAsStateSafe()
            val filmOptions by videoPlayback.gestureSettings.state.collectAsStateSafe()
            // Manual changes last for this opening. Reopening starts from the saved preference.
            var videoFull by androidx.compose.runtime.remember(videoExpanded, filmOptions.alwaysFullscreen) {
                mutableStateOf(filmOptions.alwaysFullscreen)
            }
            LaunchedEffect(videoExpanded, videoFull, videoPip, ui.videoUnlocked, filmOptions.autoLandscape) {
                updateVideoWindow(videoExpanded && ui.videoUnlocked, videoFull, filmOptions.autoLandscape)
            }
            val mainReady = !RenderRecovery.checking && ui.settingsLoaded && (launchRouteReady.value || !freshLauncherEntry)
            val splashVisible = freshLauncherEntry && !launchAnimationFinished.value
            val awaitHome = splashVisible && ui.currentTab == Tab.HOME &&
                ui.standaloneSettingsRoute == null && !ui.isPlayerOpen && !ui.storyDetail.isOpen
            val waitingForHome = awaitHome && !homeLaunchReady.value
            LaunchedEffect(mainReady, splashVisible) {
                if (mainReady && splashVisible) {
                    delay(5_000L)
                    homeLaunchFallback.value = true
                }
            }
            SideEffect {
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.isAppearanceLightStatusBars = splashVisible || !contentBarsDark
                controller.isAppearanceLightNavigationBars = splashVisible || !contentBarsDark
            }
            Box(Modifier.fillMaxSize()) {
                if (mainReady) {
                    val activeStory = ui.activeStory?.takeIf { story ->
                        story.id != com.novel.book.app.model.placeholderStory.id
                    }
                    val hideReaderStatusBar = ui.isPlayerOpen && ui.standaloneSettingsRoute == null &&
                        activeStory != null && when {
                            ui.isTextReader -> ui.textSettings.hideStatusBar
                            activeStory.isComic || ui.comicImages.isNotEmpty() -> ui.comicHideStatusBar
                            else -> false
                        }
                    DisposableEffect(hideReaderStatusBar) {
                        if (hideReaderStatusBar) setReaderStatusBarHidden(true)
                        onDispose {
                            if (hideReaderStatusBar) setReaderStatusBarHidden(false)
                        }
                    }
                    val followCover = ui.colorMode == com.novel.book.app.model.ColorMode.COVER_ART &&
                        activeStory != null
                    val themeReveal = rememberThemeRevealState()
                    CompositionLocalProvider(LocalThemeRevealState provides themeReveal) {
                        ReaderTheme(
                            uiTheme = ui.uiTheme,
                            colorMode = ui.colorMode,
                            seedColor = vm.currentSeedColor(),
                            followActiveCover = followCover,
                            coverImageUrl = if (followCover) activeStory?.coverUrl else null,
                            uiStyle = ui.uiStyle,
                            amoledDark = ui.amoledDark,
                            coverRadius = ui.coverRadius,
                            smoothAnimations = ui.smoothAnimations,
                            appBlurDp = ui.appBlur,
                            appearance = ui.miuixAppearance,
                        ) {
                            if (RenderRecovery.active && !splashVisible) {
                                androidx.compose.runtime.DisposableEffect(Unit) {
                                    val warning = android.app.AlertDialog.Builder(this@ReaderActivity)
                                        .setTitle("Chế độ hiển thị an toàn")
                                        .setMessage("Vulkan gặp lỗi VK_ERROR_DEVICE_LOST trên RenderThread. NovelBook đã tạm tắt kính, làm mờ và nền động trong lần mở này. Cài đặt của bạn vẫn được giữ nguyên.")
                                        .setPositiveButton("Tiếp tục an toàn", null)
                                        .setNegativeButton("Khôi phục hiệu ứng") { _, _ -> RenderRecovery.restore() }
                                        .show()
                                    onDispose { warning.dismiss() }
                                }
                            }
                            val readerColors = MiuixTheme.colorScheme
                            SideEffect { BrowserReaderPalette.colors = readerColors }
                            val playerBackdrop = if (ui.isPlayerOpen && activeStory != null && !activeStory.isComic && !ui.isTextReader && ui.comicImages.isEmpty()) {
                                rememberPlayerBackdropColors(activeStory)
                            } else null
                            LaunchedEffect(readerColors.surface, playerBackdrop) {
                                val backdrop = if (playerBackdrop != null) {
                                    GradientDrawable(
                                        GradientDrawable.Orientation.TOP_BOTTOM,
                                        playerBackdrop.map { it.toArgb() }.toIntArray(),
                                    )
                                } else ColorDrawable(readerColors.surface.toArgb())
                                window.setBackgroundDrawable(backdrop)
                            }
                            CompositionLocalProvider(
                                LocalHomeLaunchReady provides if (awaitHome) reportHomeLaunchReady else null,
                                LocalHomeLaunchFallback provides homeLaunchFallback.value,
                                LocalQuickStartEntranceReady provides !splashVisible,
                                LocalHapticConfig provides HapticConfig(
                                    enabled = ui.hapticEnabled,
                                    intensity = ui.hapticIntensity,
                                ),
                            ) {
                                Box(Modifier.fillMaxSize().background(readerColors.surface)) {
                                    ReaderNavigation(
                                        vm, videoBrowser, videoPlayback, videoPip, videoFull,
                                        supportsVideoPip,
                                        onVideoFullscreen = { videoFull = !videoFull },
                                        onVideoRotate = {
                                            manualVideoRotation = true
                                            requestFilmOrientation(
                                                if (resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE)
                                                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                                                else ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                            )
                                        },
                                        onVideoPip = {
                                            if (supportsVideoPip && videoPlayback.expanded.value) {
                                                val entered = enterFilmPip()
                                                if (!entered) Toast.makeText(this@ReaderActivity,
                                                    "Không mở được cửa sổ nổi", Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                    ) { dark -> contentBarsDark = dark }
                                    ThemeRevealOverlay(themeReveal)
                                }
                            }
                        }
                    }
                }
                if (splashVisible) {
                    ReaderLaunchSplash(
                        platformReleased = platformSplashReleased.value,
                        settingsLoaded = ui.settingsLoaded,
                        readyToReveal = mainReady && (!waitingForHome || homeLaunchFallback.value),
                        smoothAnimations = ui.smoothAnimations,
                        onFinished = { launchAnimationFinished.value = true },
                    )
                }
            }
        }

        // Apply preferred refresh rate from settings
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                vm.ui.map { it.frameRateMode }.distinctUntilChanged().collect { mode ->
                    applyFrameRate(mode)
                }
            }
        }

        // The ViewModel now drives ReadingPlaybackService directly, including while this
        // Activity is STOPPED behind the lock screen. This collector owns both the
        // Activity-specific keep-screen-on flag and the user's keepScreenAwake setting.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                vm.ui.map { st ->
                    val comicAwake = st.isPlayerOpen &&
                        st.comicKeepScreenOn &&
                        (st.activeStory?.isComic == true || st.comicImages.isNotEmpty())
                    val textAwake = st.isPlayerOpen && st.isTextReader && st.textSettings.keepScreenOn
                    st.playback.isPlaying || st.keepScreenAwake || comicAwake || textAwake
                }.combine(videoPlayback.state.map { it.playing }) { readerAwake, videoAwake -> readerAwake || videoAwake }
                    .distinctUntilChanged().collect { keepOn ->
                    setKeepScreenOn(keepOn)
                }
            }
        }

        val openedFromLauncher = intent?.action == Intent.ACTION_MAIN
        handleMediaIntent(intent)
        handleVideoIntent(intent)
        lifecycleScope.launch {
            if (openedFromLauncher && shouldShowQuickStart() &&
                vm.ui.value.currentTab == Tab.HOME &&
                vm.ui.value.standaloneSettingsRoute == null && !vm.ui.value.isPlayerOpen
            ) {
                vm.openSettingsRoute(SettingsRoute.QUICK_START, requireQuickStart = true)
            }
            launchRouteReady.value = true
            vm.ui.first { it.standaloneSettingsRoute != SettingsRoute.QUICK_START }
            if (freshLauncherEntry) snapshotFlow { launchAnimationFinished.value }.first { it }
            requestNotificationPermission()
        }
    }

    @Suppress("DEPRECATION")
    private suspend fun shouldShowQuickStart(): Boolean = withContext(Dispatchers.IO) {
        if (getSharedPreferences("quick_start", MODE_PRIVATE).getBoolean("shown", false)) return@withContext false
        val info = packageManager.getPackageInfo(packageName, 0)
        // A user updating an already installed build can open Quick Start from Settings.
        info.firstInstallTime == info.lastUpdateTime
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            // Cho frame Compose dau tien duoc ve xong roi moi mo dialog he thong;
            // tranh chen viec WindowManager vao cold-start tren Android 16.
            window.decorView.post {
                if (!isFinishing && !isDestroyed) {
                    ActivityCompat.requestPermissions(
                        this, arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 1001
                    )
                }
            }
        }
    }

    /** Che do khung hinh dang ap dung -- dat lai moi lan cua so lay lai focus. */
    private var frameRateMode: FrameRateMode = FrameRateMode.AUTO

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        window.decorView.post { if (!isDestroyed) window.applyReaderEdgeToEdge() }
    }

    /**
     * Ep man hinh chay o TAN SO QUET CAO NHAT ma phan cung ho tro.
     *
     * Ba tang chong len nhau, tang sau bu cho tang truoc khi ROM bo qua:
     *   1. preferredDisplayModeId -- chon dung display mode 90/120/144Hz.
     *   2. preferredRefreshRate -- nhac lai muc Hz mong muon cho cac ROM chi doc
     *      truong nay ma bo qua modeId.
     *   3. requestedFrameRate = CATEGORY_HIGH (Android 15+) -- bao voi lop ghep
     *      hinh moi cua he thong rang cua so nay can nhip cao, chong viec he
     *      thong tu ha ve 60Hz khi thay man hinh "it thay doi".
     *
     * Luu y: preferredMin/MaxDisplayRefreshRate KHONG nam trong SDK cong khai
     * (chi la truong @hide cua AOSP) nen khong dung duoc o day.
     */
    private fun applyFrameRate(mode: FrameRateMode) {
        frameRateMode = mode
        try {
            // AUTO means adaptive/system managed. Forcing the highest panel mode
            // permanently shrinks the frame budget to 6.9-8.3 ms on 120/144 Hz
            // devices and makes otherwise small Compose work visibly janky.
            if (mode == FrameRateMode.AUTO) {
                val lp = window.attributes
                lp.preferredDisplayModeId = 0
                @Suppress("DEPRECATION")
                lp.preferredRefreshRate = 0f
                window.attributes = lp
                applyAdaptiveFrameRateCategory()
                return
            }
            val display = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                display
            } else {
                @Suppress("DEPRECATION")
                windowManager.defaultDisplay
            } ?: return

            val modes = display.supportedModes
            if (modes.isNullOrEmpty()) return

            // Chi xet cac mode CUNG do phan giai voi mode dang chay, de khong vo
            // tinh ha net man hinh chi de doi lay Hz cao.
            val active = display.mode
            val candidates = modes.filter {
                it.physicalWidth == active.physicalWidth && it.physicalHeight == active.physicalHeight
            }.ifEmpty { modes.toList() }

            val maxHz = candidates.maxOf { it.refreshRate }
            val wantHz = when (mode) {
                FrameRateMode.FPS_60 -> 60f
                FrameRateMode.FPS_90 -> 90f
                FrameRateMode.FPS_120 -> 120f
                FrameRateMode.AUTO -> maxHz
            }.coerceAtMost(maxHz)

            // Tran FPS la TRAN THAT: lay mode CAO NHAT khong vuot muc mong muon
            // (cong dung sai 0.5Hz). Cach cu lay mode thap nhat >= wantHz - 0.5
            // nen xin 90Hz tren panel {60,120} lai chon 120Hz -- vuot tran nguoi
            // dung dat ma khong bao. Khong co mode nao duoi tran thi moi lay
            // mode thap nhat san co.
            val best = candidates
                .filter { it.refreshRate <= wantHz + 0.5f }
                .maxByOrNull { it.refreshRate }
                ?: candidates.minByOrNull { it.refreshRate }
                ?: return

            val lp = window.attributes
            lp.preferredDisplayModeId = best.modeId
            @Suppress("DEPRECATION")
            lp.preferredRefreshRate = best.refreshRate
            window.attributes = lp
            if (mode == FrameRateMode.FPS_60) {
                applyNormalFrameRateCategory()
            } else {
                applyHighFrameRateCategory()
            }
        } catch (_: Exception) {}
    }

    /** Android 15+: danh dau cua so nay thuoc nhom can nhip khung hinh cao. */
    @Suppress("NewApi")
    private fun applyHighFrameRateCategory() {
        if (Build.VERSION.SDK_INT < 35) return
        try {
            window.decorView.requestedFrameRate = View.REQUESTED_FRAME_RATE_CATEGORY_HIGH
        } catch (_: Throwable) {}
    }

    /** Android 15+: giu cua so o nhom tan so quet tieu chuan (60Hz). */
    @Suppress("NewApi")
    private fun applyNormalFrameRateCategory() {
        if (Build.VERSION.SDK_INT < 35) return
        try {
            window.decorView.requestedFrameRate = View.REQUESTED_FRAME_RATE_CATEGORY_NORMAL
        } catch (_: Throwable) {}
    }

    /** Android 15+: return AUTO mode to the platform's adaptive/default policy. */
    @Suppress("NewApi")
    private fun applyAdaptiveFrameRateCategory() {
        if (Build.VERSION.SDK_INT < 35) return
        try {
            window.decorView.requestedFrameRate = View.REQUESTED_FRAME_RATE_CATEGORY_DEFAULT
        } catch (_: Throwable) {}
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        // Nhieu ROM tra cua so ve 60Hz sau khi bi che khuat (thong bao, da nhiem,
        // khoa man hinh) -> dat lai moi lan quay tro lai.
        if (hasFocus) {
            window.applyReaderEdgeToEdge()
            if (videoBarsHidden) WindowCompat.getInsetsController(window, window.decorView)
                .hide(WindowInsetsCompat.Type.systemBars())
            else if (readerStatusBarHidden) setReaderStatusBarHidden(true)
            applyFrameRate(frameRateMode)
        }
    }

    private fun setReaderStatusBarHidden(hidden: Boolean) {
        readerStatusBarHidden = hidden
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        val statusBars = WindowInsetsCompat.Type.statusBars()
        if (hidden || videoBarsHidden) controller.hide(statusBars) else controller.show(statusBars)
    }

    private fun requestFilmOrientation(orientation: Int) {
        if (orientationBeforeVideo == null) orientationBeforeVideo = requestedOrientation
        if (requestedOrientation != orientation) requestedOrientation = orientation
    }

    private fun updateVideoWindow(expanded: Boolean, videoFull: Boolean, autoLandscape: Boolean) {
        if (!expanded) manualVideoRotation = false
        if (!expanded || (!autoLandscape && !manualVideoRotation)) {
            orientationBeforeVideo?.let { requestedOrientation = it }
            orientationBeforeVideo = null
        } else if (!videoPip && !manualVideoRotation && autoLandscape) {
            requestFilmOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE)
        }
        val hide = expanded && (videoFull || videoPip)
        if (hide == videoBarsHidden) return
        videoBarsHidden = hide
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        if (hide) {
            controller.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
            if (readerStatusBarHidden) controller.hide(WindowInsetsCompat.Type.statusBars())
        }
    }

    private fun allowAutoPip(): Boolean {
        val state = videoPlayback.state.value
        return supportsVideoPip && shouldAutoPip(videoPlayback.gestureSettings.state.value.autoPip,
            state.playing && state.player != null, videoPlayback.miniHidden.value, state.error != null)
    }

    private fun filmPipParams(auto: Boolean): PictureInPictureParams {
        val aspect = pipAspect(videoPlayback.state.value.videoAspect)
        return PictureInPictureParams.Builder()
            .setAspectRatio(Rational((aspect * 1000).toInt(), 1000))
            .apply { if (Build.VERSION.SDK_INT >= 31) setAutoEnterEnabled(auto) }
            .build()
    }

    private fun enterFilmPip(): Boolean = runCatching {
        enterPictureInPictureMode(filmPipParams(allowAutoPip()))
    }.getOrDefault(false)

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (Build.VERSION.SDK_INT < 31 && !isInPictureInPictureMode && allowAutoPip()) enterFilmPip()
    }

    private fun observeFilmPlayback() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                if (supportsVideoPip) launch {
                    combine(videoPlayback.state, videoPlayback.gestureSettings.state, videoPlayback.miniHidden) { state, _, _ ->
                        allowAutoPip() to pipAspect(state.videoAspect)
                    }.distinctUntilChanged().collect { (auto, _) ->
                        runCatching { setPictureInPictureParams(filmPipParams(auto)) }
                    }
                }
                val controls = VideoMediaControls(application, videoPlayback, this, filmOpenAction)
                try {
                    combine(videoPlayback.state, videoPlayback.miniHidden,
                        vm.ui.map { it.playback.isPlaying }.distinctUntilChanged()) { state, hidden, audio ->
                        state.takeUnless { hidden || audio || it.error != null }
                    }.distinctUntilChanged().collect { controls.bind(it) }
                } finally {
                    controls.close()
                }
            }
        }
    }

    private fun syncVideoLifecycle() =
        videoPlayback.lifecycle(videoStarted, videoResumed, videoPip || isInPictureInPictureMode)

    private fun setKeepScreenOn(on: Boolean) = runOnUiThread {
        if (on) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action != Intent.ACTION_MAIN) launchAnimationFinished.value = true
        setIntent(intent)
        handleMediaIntent(intent)
        handleVideoIntent(intent)
    }

    private fun handleVideoIntent(intent: Intent?) {
        if (intent?.action == filmOpenAction) {
            if (vm.currentUi().videoUnlocked) videoPlayback.expand()
            return
        }
        val request = VideoEntryRoute.consume(intent) ?: return
        lifecycleScope.launch {
            val allowed = runCatching { SettingsStore(applicationContext).isVideoUnlocked() }.getOrDefault(false)
            if (!allowed || !vm.ui.first { it.settingsLoaded }.videoUnlocked) return@launch
            vm.updateUiState {
                it.copy(standaloneSettingsRoute = null, pendingSettingsRoute = null, sheet = null, pasteOpen = false)
            }
            if (vm.currentUi().isPlayerOpen) vm.closePlayer()
            if (vm.currentUi().storyDetail.isOpen) vm.closeStoryDetail()
            if (vm.currentUi().novelbook.exploreExt != null) vm.closeNovelBookExplore()
            vm.setTab(Tab.VIDEO)
            videoBrowser.open(request.source, request.shelf)
            if (request.source != null && request.title != null && request.episode != null) {
                videoPlayback.openEpisode(request.source, request.title, request.episode)
            }
        }
    }

    private fun handleMediaIntent(intent: Intent?) {
        // Duong du phong neu co Intent nao do van mo Activity voi action cu.
        // Duong chinh (MediaSession + nut notification) di qua ReadingMediaBridge,
        // khong can toi day.
        when (intent?.action) {
            ReadingMediaNotifier.ACTION_PLAY -> ReadingMediaBridge.play()
            ReadingMediaNotifier.ACTION_PAUSE -> ReadingMediaBridge.pause()
            ReadingMediaNotifier.ACTION_STOP -> ReadingMediaBridge.stop()
            ReadingMediaNotifier.ACTION_NEXT -> ReadingMediaBridge.next()
            ReadingMediaNotifier.ACTION_PREV -> ReadingMediaBridge.prev()
            ACTION_LISTEN_BROWSER_CHAPTER -> {
                val ticket = intent.getStringExtra(EXTRA_BROWSER_TICKET)
                val chapter = pendingBrowserChapter
                if (chapter != null && chapter.ticket == ticket) {
                    pendingBrowserChapter = null
                    vm.listenFromBrowser(chapter.url, chapter.response)
                }
                intent.action = null
            }
        }
    }

    override fun onStart() {
        super.onStart()
        videoStarted = true
        syncVideoLifecycle()
        try { vm.ensurePlaybackServiceForeground() } catch (_: Exception) {}
    }

    override fun onResume() {
        super.onResume()
        pipTransition?.cancel()
        videoResumed = true
        videoPip = isInPictureInPictureMode
        syncVideoLifecycle()
    }

    override fun onPause() {
        videoResumed = false
        // Some devices deliver onPause before the PiP callback. Do not pause
        // the player and disable auto-enter halfway through that transition.
        pipTransition?.cancel()
        if (allowAutoPip() && !isInPictureInPictureMode) {
            pipTransition = lifecycleScope.launch {
                delay(500)
                syncVideoLifecycle()
            }
        } else syncVideoLifecycle()
        super.onPause()
    }

    override fun onStop() {
        // Reading service stays independent; video pauses/releases outside the foreground/PiP.
        pipTransition?.cancel()
        videoStarted = false
        syncVideoLifecycle()
        try { vm.forceSaveProgress() } catch (_: Exception) {}
        super.onStop()
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        pipTransition?.cancel()
        videoPip = isInPictureInPictureMode
        syncVideoLifecycle()
    }

    override fun onDestroy() {
        super.onDestroy()
    }

    companion object {
        private const val EXTRA_BROWSER_TICKET = "browser_chapter_ticket"

        // The rendered chapter can exceed the size of an Activity Intent.
        private data class BrowserChapter(val ticket: String, val url: String, val response: String)
        private var pendingBrowserChapter: BrowserChapter? = null

        fun browserChapterIntent(context: android.content.Context, url: String, response: String): Intent {
            val ticket = java.util.UUID.randomUUID().toString()
            pendingBrowserChapter = BrowserChapter(ticket, url, response)
            return Intent(context, ReaderActivity::class.java)
                .setAction(ACTION_LISTEN_BROWSER_CHAPTER)
                .putExtra(EXTRA_BROWSER_TICKET, ticket)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        const val ACTION_LISTEN_BROWSER_CHAPTER =
            "com.novel.book.app.action.LISTEN_BROWSER_CHAPTER"
    }
}

@Suppress("DEPRECATION")
internal fun Window.applyReaderEdgeToEdge() {
    WindowCompat.setDecorFitsSystemWindows(this, false)
    clearFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION)
    addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
    navigationBarColor = Color.TRANSPARENT
    if (Build.VERSION.SDK_INT >= 28) {
        navigationBarDividerColor = Color.TRANSPARENT
        val cutoutMode = if (Build.VERSION.SDK_INT >= 30) {
            WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        } else {
            WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        if (attributes.layoutInDisplayCutoutMode != cutoutMode) {
            attributes = attributes.apply { layoutInDisplayCutoutMode = cutoutMode }
        }
    }
    if (Build.VERSION.SDK_INT >= 29) isNavigationBarContrastEnforced = false
    ViewCompat.requestApplyInsets(decorView)
}
