package com.novel.book.app

import com.novel.book.app.presentation.components.readerPressClick
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.WindowManager.LayoutParams
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import com.novel.book.app.engine.BrowserOpenPolicy
import com.novel.book.app.engine.ReadingEngine
import com.novel.book.app.engine.UrlPolicy
import com.novel.book.app.engine.sources.BrowserHistoryManager
import com.novel.book.app.engine.sources.BrowserSession
import com.novel.book.app.model.ColorMode
import com.novel.book.app.model.DEFAULT_ACCENT
import com.novel.book.app.model.DEFAULT_SEED
import com.novel.book.app.model.MIUIX_MONET
import com.novel.book.app.model.UiStyle
import com.novel.book.app.model.placeholderStory
import com.novel.book.app.model.UiTheme
import com.novel.book.app.presentation.SettingsStore
import com.novel.book.app.presentation.PlayerViewModel
import com.novel.book.app.presentation.MiuixAppearance
import com.novel.book.app.presentation.components.ReaderIcons
import com.novel.book.app.presentation.components.ReaderMaterialSurface
import com.novel.book.app.presentation.components.rememberSolidMaterialBackdrop
import com.novel.book.app.presentation.components.ReaderSearchField
import com.novel.book.app.presentation.components.readerSearchBackground
import com.novel.book.app.presentation.motion.rememberHaptics
import com.novel.book.app.presentation.ReaderOverlayHost
import com.novel.book.app.presentation.ReaderMessageHost
import com.novel.book.app.presentation.showReaderToast
import com.novel.book.app.presentation.useMiuixGlass
import com.novel.book.app.presentation.ReaderDropdownPreference
import com.novel.book.app.presentation.screens.SettingsPreferenceGroup
import com.novel.book.app.presentation.theme.ReaderTheme
import com.novel.book.app.presentation.theme.rememberSystemNightMode
import com.novel.book.app.presentation.theme.hex
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import com.novel.book.app.presentation.components.ReaderBasicComponent as BasicComponent
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Icon
import com.novel.book.app.presentation.components.ReaderIconButton as IconButton
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.basic.Text
import com.novel.book.app.presentation.components.ReaderTextButton as TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.Colors
import top.yukonga.miuix.kmp.glass.GlassNavigationBarDefaults
import top.yukonga.miuix.kmp.glass.GlassRenderer
import top.yukonga.miuix.kmp.glass.LocalGlassRenderer
import top.yukonga.miuix.kmp.glass.glassPanel
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import com.novel.book.app.presentation.ReaderBottomSheet
import com.novel.book.app.presentation.ReaderDialog
import com.novel.book.app.presentation.components.readerModalTextButtonColors
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole

/** The reader's resolved Miuix palette, including dynamic, cover art and AMOLED colors. */
internal object BrowserReaderPalette {
    var colors by mutableStateOf<Colors?>(null)
}

/** Trình duyệt Miuix dùng chung phiên WebView với trình đọc truyện. */
open class SourceBrowserActivity : ComponentActivity(), BrowserSession.Observer {
    private var currentUrl by mutableStateOf("")
    private var homeQuery by mutableStateOf("")
    private var homeCategory by mutableIntStateOf(0)
    private var currentTitle by mutableStateOf("")
    private var loadProgress by mutableIntStateOf(0)
    private var canGoBackState by mutableStateOf(false)
    private var canGoForwardState by mutableStateOf(false)
    private var controlsHidden by mutableStateOf(false)
    private var browserUnavailable by mutableStateOf(false)
    private var requestedUrl = BrowserOpenPolicy.HOME
    private var webContainer: FrameLayout? = null
    private var listenJob: Job? = null
    private var preparingChapter by mutableStateOf(false)

    private var browserSettingsLoaded by mutableStateOf(false)
    private var uiTheme by mutableStateOf(UiTheme.SYSTEM)
    private var colorMode by mutableStateOf(ColorMode.MIUIX_DEFAULT)
    private var seedColor by mutableStateOf(hex(MIUIX_MONET[DEFAULT_SEED] ?: DEFAULT_ACCENT))
    private var uiStyle by mutableStateOf(UiStyle.MIUIX)
    private var amoledDark by mutableStateOf(false)
    private var appearance by mutableStateOf(MiuixAppearance())
    private var appBlur by mutableStateOf(16)
    private var smoothAnimations by mutableStateOf(true)

    override fun onCreate(savedInstanceState: Bundle?) {
        val transparent = android.graphics.Color.TRANSPARENT
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(transparent),
            navigationBarStyle = SystemBarStyle.dark(transparent),
        )
        super.onCreate(savedInstanceState)
        window.applyReaderEdgeToEdge()

        val isFreshLaunch = savedInstanceState == null
        val explicitUrl = intent?.getStringExtra(EXTRA_URL)
        lifecycleScope.launch {
            val loadedSettings = runCatching { SettingsStore(this@SourceBrowserActivity).load() }.getOrNull()
            loadedSettings?.let { settings ->
                uiTheme = settings.uiTheme
                colorMode = settings.colorMode
                seedColor = if (settings.colorMode == ColorMode.COVER_ART && intent.hasExtra(EXTRA_COVER_SEED)) {
                    Color(intent.getIntExtra(EXTRA_COVER_SEED, 0))
                } else hex(MIUIX_MONET[settings.monetSeed] ?: DEFAULT_ACCENT)
                uiStyle = settings.uiStyle
                amoledDark = settings.amoledDark
                appearance = settings.miuixAppearance
                appBlur = settings.appBlur
                smoothAnimations = settings.smoothAnimations
                BrowserSession.applyBrowserPreferences(
                    allowJs = settings.browserAllowJs,
                    allowCookies = settings.browserAllowCookies,
                    allowPopups = settings.browserAllowPopups,
                    textZoom = settings.browserTextZoom,
                    searchEngine = settings.browserSearchEngine,
                    restoreTabs = settings.browserRestoreTabs,
                    adFilters = settings.browserAdFilters,
                    desktopMode = settings.browserDesktopMode,
                )
                com.novel.book.app.engine.sources.AdBlockManager.setEnabled(
                    this@SourceBrowserActivity,
                    settings.browserAdBlockEnabled,
                )
            }
            browserSettingsLoaded = true
            if (isFreshLaunch) {
                val restoreTabs = loadedSettings?.browserRestoreTabs ?: BrowserSession.shouldRestoreTabs()
                val target = withContext(Dispatchers.IO) {
                    NovelBookApplication.awaitReady()
                    val latest = if (restoreTabs) {
                        runCatching { com.novel.book.app.engine.Store.getHistory().firstOrNull() }.getOrNull()
                    } else null
                    fun value(key: String) = (latest?.get(key) as? kotlinx.serialization.json.JsonPrimitive)?.content
                    BrowserOpenPolicy.resolve(
                        explicit = explicitUrl,
                        chapterUrl = value("chapterUrl"),
                        storyUrl = value("storyUrl"),
                    )
                }
                openUrl(target)
            }
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (!goBackPage()) finish()
            }
        })

        setContent {
            if (!browserSettingsLoaded) return@setContent
            val systemDark = rememberSystemNightMode()
            val isDarkTheme = when (uiTheme) {
                UiTheme.DARK -> true
                UiTheme.LIGHT -> false
                UiTheme.SYSTEM -> systemDark
            }
            LaunchedEffect(isDarkTheme) {
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.isAppearanceLightStatusBars = !isDarkTheme
                controller.isAppearanceLightNavigationBars = !isDarkTheme

            }
            ReaderTheme(
                uiTheme = uiTheme,
                colorMode = colorMode,
                seedColor = seedColor,
                followActiveCover = colorMode == ColorMode.COVER_ART,
                coverImageUrl = intent.getStringExtra(EXTRA_COVER_URL),
                smoothAnimations = smoothAnimations,
                uiStyle = uiStyle,
                amoledDark = amoledDark,
                appearance = appearance,
                appBlurDp = appBlur,
            ) {
                val colors = BrowserReaderPalette.colors ?: MiuixTheme.colorScheme
                MiuixTheme(colors = colors) {
                    val surface = MiuixTheme.colorScheme.surface
                    LaunchedEffect(surface) {
                        window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(surface.toArgb()))
                    }
                    // WebView renders outside Compose; capture once before opening the
                    // menu, then keep the sample frozen throughout related modals.
                    val overlayBackdrop = if (useMiuixGlass() && appBlur > 0) {
                        remember(surface) { BrowserWindowBackdrop(surface) }
                    } else null
                    ReaderOverlayHost(blurEnabled = false, externalBackdrop = overlayBackdrop) {
                        ReaderMessageHost {
                            BrowserScreen(isDarkTheme, overlayBackdrop)
                        }
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        webContainer?.let(::attachBrowser)
    }

    override fun onStop() {
        detachBrowser()
        super.onStop()
    }

    @Composable
    private fun BrowserScreen(dark: Boolean, overlayBackdrop: BrowserWindowBackdrop?) {
        val cs = MiuixTheme.colorScheme
        val browserInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout)
        val webPalette = mapOf(
            "--bg" to cs.surface.toCss(),
            "--surface-lowest" to cs.surfaceContainer.toCss(),
            "--surface-low" to cs.surfaceContainerHigh.toCss(),
            "--surface-high" to cs.surfaceContainerHigh.toCss(),
            "--primary" to cs.primary.toCss(),
            "--primary-container" to cs.primaryContainer.toCss(),
            "--on-primary-container" to cs.onPrimaryContainer.toCss(),
            "--secondary-container" to cs.secondaryContainer.toCss(),
            "--on-secondary-container" to cs.onSecondaryContainer.toCss(),
            "--on-surface" to cs.onSurface.toCss(),
            "--on-surface-variant" to cs.onSurfaceVariantSummary.toCss(),
            "--outline-variant" to cs.dividerLine.toCss(),
        )
        val pageBackground = cs.surface.toArgb()
        LaunchedEffect(webPalette, dark, pageBackground) {
            BrowserSession.applyHomePalette(webPalette, dark, pageBackground)
        }
        val haptics = rememberHaptics()
        val history by BrowserHistoryManager.items.collectAsState()
        var menuOpen by remember { mutableStateOf(false) }
        var historyOpen by remember { mutableStateOf(false) }
        var findOpen by remember { mutableStateOf(false) }
        var findQuery by remember { mutableStateOf("") }
        var desktopMode by remember { mutableStateOf(isDesktopPage()) }

        var addressFocused by remember { mutableStateOf(false) }
        var editPopupAddress by remember { mutableStateOf(false) }
        var popupKeyboardOpened by remember { mutableStateOf(false) }
        val keyboardVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
        val blurDock = useMiuixGlass() && appBlur > 0
        val overlayOpen = menuOpen || historyOpen || findOpen
        val menuScope = rememberCoroutineScope()
        var menuOpening by remember { mutableStateOf(false) }
        var lastOverlayClosed by remember { mutableStateOf(-1L) }
        var hadOverlay by remember { mutableStateOf(false) }
        LaunchedEffect(overlayOpen) {
            if (overlayOpen) hadOverlay = true
            else if (hadOverlay) lastOverlayClosed = SystemClock.uptimeMillis()
        }
        val openMenu: () -> Unit = {
            if (!overlayOpen && !menuOpening) {
                menuOpening = true
                menuScope.launch {
                    try {
                        // Keep the UI responsive if a WebView/window frame is not ready.
                        // No PixelCopy requests are made while the menu is visible.
                        if (lastOverlayClosed < 0L || SystemClock.uptimeMillis() - lastOverlayClosed > 550L) {
                            try {
                                withTimeoutOrNull(250L) { overlayBackdrop?.captureBeforeOverlay(window) }
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (_: Exception) {
                                // Capture is optional; use the renderer's theme fallback.
                            }
                        }
                        // A quick reopen during the exit transition keeps the prior
                        // clean page sample instead of reading the outgoing sheet.
                        menuOpen = true
                    } finally {
                        menuOpening = false
                    }
                }
            }
            Unit
        }
        val requestFocus = remember { FocusRequester() }
        LaunchedEffect(editPopupAddress, keyboardVisible) {
            if (!editPopupAddress) {
                popupKeyboardOpened = false
            } else if (keyboardVisible) {
                popupKeyboardOpened = true
            } else if (popupKeyboardOpened) {
                editPopupAddress = false
                addressFocused = false
            }
        }

        Surface(Modifier.fillMaxSize(), color = cs.surface) {
            Column(
                Modifier.fillMaxSize()
                    .windowInsetsPadding(browserInsets.only(WindowInsetsSides.Horizontal))
                    .imePadding(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.weight(1f).fillMaxWidth().background(cs.background)) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize()
                            .windowInsetsPadding(browserInsets.only(WindowInsetsSides.Vertical)),
                        factory = { context ->
                            BrowserFrame(context) { hidden -> controlsHidden = hidden }.also { frame ->
                                webContainer = frame
                                attachBrowser(frame)
                            }
                        },
                    )
                    if (browserUnavailable) {
                        Column(
                            modifier = Modifier.align(Alignment.Center).padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text("Không mở được WebView", style = MiuixTheme.textStyles.title3)
                            TextButton(
                                text = "Thử lại",
                                onClick = {
                                    browserUnavailable = false
                                    webContainer?.let(::attachBrowser)
                                    openUrl(requestedUrl)
                                },
                                colors = ButtonDefaults.textButtonColorsPrimary(),
                            )
                        }
                    }
                    BrowserPageLoading(
                        loading = loadProgress in 1..99 && !browserUnavailable,
                        modifier = Modifier.align(Alignment.Center),
                    )
                    val dockVisible = (!controlsHidden || addressFocused) && (!keyboardVisible || addressFocused)
                    if (blurDock && !editPopupAddress) {
                        if (!overlayOpen) {
                            // A separate window keeps the dock out of the source used by PixelCopy.
                            Box(
                                Modifier.align(Alignment.BottomCenter)
                                    .windowInsetsPadding(browserInsets.only(WindowInsetsSides.Bottom))
                                    .fillMaxWidth(),
                            ) {
                                Spacer(Modifier.height(1.dp))
                                val touchFlags = if (dockVisible) 0 else LayoutParams.FLAG_NOT_TOUCHABLE
                                val dockDensity = LocalDensity.current
                                Popup(
                                    alignment = Alignment.BottomCenter,
                                    properties = PopupProperties(
                                        flags = LayoutParams.FLAG_NOT_FOCUSABLE or
                                            LayoutParams.FLAG_LAYOUT_NO_LIMITS or touchFlags,
                                        dismissOnBackPress = false,
                                        dismissOnClickOutside = false,
                                    ),
                                ) {
                                    CompositionLocalProvider(LocalDensity provides dockDensity) {
                                        MiuixTheme(colors = cs) {
                                            BrowserDock(
                                                visible = dockVisible,
                                                keyboardVisible = false,
                                                modifier = Modifier,
                                                captureBackdrop = true,
                                                onMenu = openMenu,
                                                address = { addressModifier ->
                                                    BrowserAddressPreview(addressModifier) { editPopupAddress = true }
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        BrowserDock(
                            visible = dockVisible || editPopupAddress,
                            keyboardVisible = keyboardVisible || editPopupAddress,
                            modifier = Modifier.align(Alignment.BottomCenter)
                                .windowInsetsPadding(browserInsets.only(WindowInsetsSides.Bottom)),
                            onMenu = openMenu,
                            address = { addressModifier ->
                                BrowserAddressField(
                                    modifier = addressModifier,
                                    inputModifier = if (editPopupAddress) Modifier.focusRequester(requestFocus) else Modifier,
                                    onFocusChanged = { focused ->
                                        val wasFocused = addressFocused
                                        addressFocused = focused
                                        if (focused) controlsHidden = false
                                        if (wasFocused && !focused) editPopupAddress = false
                                    },
                                )
                                if (editPopupAddress) LaunchedEffect(requestFocus) { requestFocus.requestFocus() }
                            },
                        )
                    }
                }
                DisposableEffect(Unit) {
                    onDispose {
                        detachBrowser()
                        webContainer = null
                    }
                }
            }
        }

        BrowserMenu(
            show = menuOpen,
            onDismiss = { menuOpen = false },
            desktopMode = desktopMode,
            onHistory = {
                menuOpen = false
                historyOpen = true
            },
            onFindInPage = {
                menuOpen = false
                findOpen = true
            },
            onDesktopMode = { enabled ->
                menuOpen = false
                desktopMode = enabled
                setDesktopPage(enabled)
            },
        )

        if (historyOpen) {
            var confirmHistory by remember { mutableStateOf(false) }
            if (confirmHistory) com.novel.book.app.presentation.ReaderDeleteDialog(
                "Xóa lịch sử duyệt web?", "Xóa toàn bộ lịch sử duyệt web trên thiết bị. Cookie và bộ nhớ đệm vẫn được giữ.",
                { confirmHistory = false },
            ) {
                confirmHistory = false
                haptics.snap()
                BrowserHistoryManager.clear(this@SourceBrowserActivity)
            }
            HistorySheet(
                historyEntries = history,
                onDismiss = { historyOpen = false },
                onOpen = { entry ->
                    haptics.tap()
                    historyOpen = false
                    openUrl(entry.url)
                },
                onRemove = { entry ->
                    haptics.tick()
                    BrowserHistoryManager.remove(this@SourceBrowserActivity, entry)
                },
                onClear = { confirmHistory = true },
            )
        }

        if (findOpen) {
            FindInPageDialog(
                query = findQuery,
                onQueryChange = {
                    findQuery = it
                    findOnPage(it)
                },
                onPrevious = { findNextOnPage(false) },
                onNext = { findNextOnPage(true) },
                onDismiss = {
                    findOpen = false
                    findOnPage("")
                },
            )
        }
    }

    @Composable
    private fun BrowserPageLoading(loading: Boolean, modifier: Modifier = Modifier) {
        var visible by remember { mutableStateOf(false) }
        LaunchedEffect(loading) {
            if (loading) {
                delay(180)
                visible = true
            } else {
                visible = false
            }
        }
        if (loading && visible) {
            ReaderMaterialSurface(
                modifier = modifier.size(52.dp).semantics { contentDescription = "Đang tải trang" },
                color = MiuixTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(20.dp),
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(26.dp), strokeWidth = 3.dp)
                }
            }
        }
    }

    @Composable
    private fun BrowserDock(
        visible: Boolean,
        keyboardVisible: Boolean,
        modifier: Modifier,
        captureBackdrop: Boolean = false,
        onMenu: () -> Unit,
        address: @Composable (Modifier) -> Unit,
    ) {
        val cs = MiuixTheme.colorScheme
        val progress = remember { Animatable(if (visible) 1f else 0f) }
        LaunchedEffect(visible, smoothAnimations) {
            val target = if (visible) 1f else 0f
            if (smoothAnimations) {
                val duration = (320f * abs(target - progress.value)).roundToInt()
                progress.animateTo(target, tween(duration, easing = LinearEasing))
            } else {
                progress.snapTo(target)
            }
        }
        // Keep the glass popup measured while hidden so Android keeps its window at the dock anchor.
        if (!captureBackdrop && !visible && progress.value == 0f) return

        val baseCorner = 28.dp
        val corner = baseCorner * (appearance.tuning().corner / 100f)
        val circle = 44.dp
        // Drive both the outline and opacity from the same reversible fraction.
        fun morphFraction() = FastOutSlowInEasing.transform(progress.value)

        val renderGlass = useMiuixGlass() && isRuntimeShaderSupported()
        val shadeMiuix = renderGlass && LocalGlassRenderer.current == GlassRenderer.Miuix
        val backdrop = if (captureBackdrop && renderGlass) remember(cs.surface) { BrowserWindowBackdrop(cs.surface) } else null
        val shellLayout = Modifier.layout { measurable, constraints ->
            val width = constraints.maxWidth
            val height = constraints.maxHeight
            val size = dockMorphSize(width, height, circle.roundToPx(), morphFraction())
            val placeable = measurable.measure(Constraints.fixed(size.width, size.height))
            layout(width, height) {
                placeable.place((width - size.width) / 2, (height - size.height) / 2)
            }
        }

        Box(
            modifier.widthIn(max = 440.dp).fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .semantics { if (!visible) hideFromAccessibility() }
                .graphicsLayer { alpha = morphFraction() },
        ) {
            val shell = Modifier.matchParentSize().then(shellLayout)
            if (renderGlass) {
                // The separate dock window samples the web page. Inline/keyboard
                // chrome must use an independent solid source to avoid self-capture,
                // but still use exactly the same dock material and active renderer.
                if (backdrop != null) backdrop.SampleWindow(window, visible)
                val materialBackdrop = backdrop ?: rememberSolidMaterialBackdrop(cs.surface)
                val shellSource = if (backdrop != null) shell.browserBackdropBounds(backdrop) else shell
                Box(
                    shellSource.glassPanel(
                        backdrop = materialBackdrop,
                        shape = GlassShape(corner),
                        material = GlassNavigationBarDefaults.material(),
                        stroke = GlassNavigationBarDefaults.stroke(),
                        shadow = GlassShadows.Float,
                        shading = shadeMiuix,
                    ),
                )
            } else {
                ReaderMaterialSurface(
                    modifier = shell,
                    shape = RoundedCornerShape(baseCorner),
                    color = cs.surfaceContainer,
                    shadowElevation = 4.dp,
                ) {}
            }

            // Keep the address and buttons at their normal size while the shell changes shape.
            Column(
                Modifier.fillMaxWidth()
                    .drawWithContent {
                        val morph = morphFraction()
                        if (morph > 0.62f) {
                            val bounds = dockMorphSize(
                                size.width.roundToInt(), size.height.roundToInt(), circle.roundToPx(), morph,
                            )
                            val left = (size.width - bounds.width) / 2f
                            val top = (size.height - bounds.height) / 2f
                            val radius = minOf(corner.toPx(), bounds.width / 2f, bounds.height / 2f)
                            val outline = Path().apply {
                                addRoundRect(RoundRect(
                                    Rect(left, top, left + bounds.width, top + bounds.height),
                                    CornerRadius(radius),
                                ))
                            }
                            clipPath(outline) { this@drawWithContent.drawContent() }
                        }
                    }
                    .graphicsLayer { alpha = ((morphFraction() - 0.62f) / 0.38f).coerceIn(0f, 1f) }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                address(Modifier.fillMaxWidth())
                if (!keyboardVisible) BrowserToolbar(onMenu = onMenu)
            }
        }
    }

    private fun dockMorphSize(width: Int, height: Int, circle: Int, morph: Float): IntSize {
        val diameter = minOf(width, height, circle)
        return IntSize(
            (diameter + (width - diameter) * morph).roundToInt(),
            (diameter + (height - diameter) * morph).roundToInt(),
        )
    }

    @Composable
    private fun BrowserAddressPreview(modifier: Modifier, onClick: () -> Unit) {
        val colors = MiuixTheme.colorScheme
        val home = currentUrl == BrowserOpenPolicy.HOME
        val address = if (home) homeQuery else currentUrl.takeUnless { it == "about:blank" }.orEmpty()
        val placeholder = if (home) "Tìm nguồn hoặc nhập địa chỉ" else "Nhập địa chỉ hoặc tìm kiếm"
        Row(
            modifier.height(44.dp)
                .readerSearchBackground(opacity = 0.78f)
                .readerPressClick(onClickLabel = "Sửa địa chỉ hoặc tìm kiếm", onClick = onClick)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(ReaderIcons.Search, null, Modifier.size(20.dp), tint = colors.onSurfaceContainerHigh)
            Text(
                address.ifBlank { placeholder },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = if (address.isBlank()) colors.onSurfaceContainerHigh else colors.onSurface,
            )
        }
    }

    @Composable
    private fun BrowserAddressField(
        modifier: Modifier = Modifier,
        inputModifier: Modifier = Modifier,
        onFocusChanged: (Boolean) -> Unit,
    ) {
        val home = currentUrl == BrowserOpenPolicy.HOME
        val address = currentUrl.takeUnless { it == "about:blank" || home }.orEmpty()
        var draft by remember(address) { mutableStateOf(address) }
        ReaderSearchField(
            query = if (home) homeQuery else draft,
            onQueryChange = { query ->
                if (home) {
                    homeQuery = query
                    applyHomeFilter()
                } else {
                    draft = query
                }
            },
            label = if (home) "Tìm nguồn hoặc nhập địa chỉ" else "Nhập địa chỉ hoặc tìm kiếm",
            modifier = modifier,
            inputModifier = inputModifier.onFocusChanged {
                onFocusChanged(it.isFocused)
                if (!it.isFocused) draft = address
            },
            clearOnCancel = false,
            onSearch = { value -> value.trim().takeIf(String::isNotEmpty)?.let(::openUrl) },
        )
    }

    @Composable
    private fun BrowserToolbar(onMenu: () -> Unit) {
        val cs = MiuixTheme.colorScheme
        val canListen = remember(currentUrl) { UrlPolicy.isHttpOrHttpsAllowed(currentUrl) }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BrowserIconButton(ReaderIcons.ChevronBackward, "Lùi trang", canGoBackState) { goBackPage() }
            BrowserIconButton(ReaderIcons.ChevronForward, "Tiến trang", canGoForwardState) { goForwardPage() }
            BrowserIconButton(ReaderIcons.HomeScreen, "Trang chủ trình duyệt", true) { openBrowserHome() }
            BrowserIconButton(ReaderIcons.Refresh, "Tải lại trang", currentUrl.isNotBlank()) { reloadPage() }
            if (intent.getBooleanExtra(EXTRA_RETURN_TO_COMIC, false)) {
                BrowserIconButton(ReaderIcons.Close1, "Về trang đọc truyện tranh", true, tint = cs.primary) { finish() }
            } else if (preparingChapter) {
                Box(
                    Modifier.size(44.dp).semantics { contentDescription = "Đang tải chương" },
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                }
            } else {
                BrowserIconButton(
                    ReaderIcons.Earphones,
                    "Nghe chương này",
                    canListen && !browserUnavailable,
                    tint = cs.primary,
                    action = ::listenCurrentChapter,
                )
            }
            BrowserIconButton(ReaderIcons.More, "Menu trình duyệt", true, action = onMenu)
        }
    }

    @Composable
    private fun BrowserMenu(
        show: Boolean,
        onDismiss: () -> Unit,
        desktopMode: Boolean,
        onHistory: () -> Unit,
        onFindInPage: () -> Unit,
        onDesktopMode: (Boolean) -> Unit,
    ) {
        val content: @Composable () -> Unit = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 300.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (currentUrl == BrowserOpenPolicy.HOME) {
                    SettingsPreferenceGroup {
                        ReaderDropdownPreference(
                            title = "Danh mục nguồn",
                            items = BrowserHomeCategories,
                            selectedIndex = homeCategory,
                            onSelectedIndexChange = { index ->
                                homeCategory = index
                                applyHomeFilter()
                                onDismiss()
                            },
                        )

                    }
                }
                SettingsPreferenceGroup {
                    BrowserMenuItem(ReaderIcons.Search, "Tìm trong trang", onFindInPage)
                    BrowserMenuItem(ReaderIcons.Recent, "Lịch sử", onHistory)
                    BrowserMenuItem(ReaderIcons.Copy, "Sao chép liên kết") {
                        onDismiss()
                        copyUrl()
                    }
                    BrowserMenuItem(ReaderIcons.Share, "Chia sẻ") {
                        onDismiss()
                        shareUrl()
                    }
                }
                SettingsPreferenceGroup {
                    SwitchPreference(
                        title = "Trang web cho máy tính",
                        checked = desktopMode,
                        onCheckedChange = onDesktopMode,
                        startAction = { Icon(ReaderIcons.Computer, null) },
                    )
                    BrowserMenuItem(ReaderIcons.OpenWithOtherApp, "Mở bằng trình duyệt khác") {
                        onDismiss()
                        openExternal()
                    }
                }
            }
            TextButton(
                colors = readerModalTextButtonColors(),
                text = "Về NovelBook",
                onClick = { finish() },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
        }
        ReaderBottomSheet(
            show = show,
            title = "Trình duyệt",
            insideMargin = DpSize(16.dp, 12.dp),
            onDismissRequest = onDismiss,
            content = content,
        )
    }

    @Composable
    private fun BrowserMenuItem(icon: ImageVector, label: String, action: () -> Unit) {
        BasicComponent(
            title = label,
            onClick = action,
            startAction = { Icon(icon, null) },
        )
    }

    @Composable
    private fun FindInPageDialog(
        query: String,
        onQueryChange: (String) -> Unit,
        onPrevious: () -> Unit,
        onNext: () -> Unit,
        onDismiss: () -> Unit,
    ) {
        ReaderDialog(
            show = true,
            title = "Tìm trong trang",
            onDismissRequest = onDismiss,
        ) {
            Column {
                ReaderSearchField(
                    query = query,
                    onQueryChange = onQueryChange,
                    label = "Nhập từ cần tìm",
                    modifier = Modifier.fillMaxWidth(),
                    onSearch = {
                        findOnPage(it)
                        findNextOnPage(true)
                    },
                )
                Row(
                    Modifier.fillMaxWidth().padding(top = 8.dp),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(
                        colors = readerModalTextButtonColors(),
                        text = "Trước",
                        onClick = onPrevious,
                        enabled = query.isNotBlank(),
                    )
                    TextButton(
                        colors = readerModalTextButtonColors(),
                        text = "Sau",
                        onClick = onNext,
                        enabled = query.isNotBlank(),
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            ) {
                TextButton(
                        text = "Xong",
                        onClick = onDismiss,
                        colors = readerModalTextButtonColors(GlassDialogButtonRole.Primary),
                    )
            }
        }
    }

    @Composable
    private fun HistorySheet(
        historyEntries: List<BrowserHistoryManager.Entry>,
        onDismiss: () -> Unit,
        onOpen: (BrowserHistoryManager.Entry) -> Unit,
        onRemove: (BrowserHistoryManager.Entry) -> Unit,
        onClear: () -> Unit,
    ) {
        val cs = MiuixTheme.colorScheme
        ReaderBottomSheet(
            show = true,
            insideMargin = DpSize.Zero,
            onDismissRequest = onDismiss,
        ) {
            Row(
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "Lịch sử duyệt web",
                        style = MiuixTheme.textStyles.title2,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        "${historyEntries.size} trang gần đây",
                        style = MiuixTheme.textStyles.body2,
                        color = cs.onSurfaceVariantSummary,
                    )
                }
                if (historyEntries.isNotEmpty()) {
                    TextButton(
                        colors = readerModalTextButtonColors(GlassDialogButtonRole.Destructive),
                        text = "Xóa tất cả",
                        onClick = onClear,
                    )
                }
            }
            if (historyEntries.isEmpty()) {
                Box(
                    Modifier.fillMaxWidth().height(180.dp).padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            ReaderIcons.Recent,
                            null,
                            Modifier.size(36.dp),
                            tint = cs.onSurfaceVariantSummary,
                        )
                        Spacer(Modifier.height(10.dp))
                        Text("Chưa có lịch sử", style = MiuixTheme.textStyles.title3)
                        Text(
                            "Các trang bạn mở trong browser sẽ xuất hiện tại đây",
                            style = MiuixTheme.textStyles.body2,
                            color = cs.onSurfaceVariantSummary,
                        )
                    }
                }
            } else {
                LazyColumn(
                    Modifier.fillMaxWidth().heightIn(max = 560.dp)
                        .navigationBarsPadding(),
                ) {
                    itemsIndexed(
                        items = historyEntries,
                        key = { index, it -> "$index:${it.visitedAt}:${it.url}" },
                    ) { _, entry ->
                        BasicComponent(
                            modifier = Modifier.fillMaxWidth(),
                            startAction = {
                                val glass = useMiuixGlass()
                                ReaderMaterialSurface(
                                    modifier = Modifier.size(40.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (glass) cs.surfaceContainerHigh else cs.secondaryContainer,
                                ) {
                                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        Icon(
                                            ReaderIcons.Recent,
                                            null,
                                            tint = if (glass) cs.onSurface else cs.onSecondaryContainer,
                                        )
                                    }
                                }
                            },
                            endActions = {
                                IconButton(onClick = { onRemove(entry) }) {
                                    Icon(ReaderIcons.Delete, "Xóa mục này")
                                }
                            },
                            onClick = { onOpen(entry) },
                        ) {
                            Text(
                                    entry.title,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            Column {
                                    Text(
                                        entry.url,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        formatHistoryTime(entry.visitedAt),
                                        color = cs.onSurfaceVariantSummary,
                                        style = MiuixTheme.textStyles.footnote2,
                                    )
                                }
                        }
                    }
                }
            }
        }
    }

    private fun formatHistoryTime(timestamp: Long): String =
        SimpleDateFormat("HH:mm · dd/MM/yyyy", Locale.getDefault()).format(Date(timestamp))

    @Composable
    private fun BrowserIconButton(
        icon: ImageVector,
        description: String,
        enabled: Boolean,
        size: Int = 44,
        iconSize: Int = 22,
        tint: Color = MiuixTheme.colorScheme.onSurface,
        action: () -> Unit,
    ) {
        val cs = MiuixTheme.colorScheme
        val haptics = rememberHaptics()
        IconButton(
            onClick = {
                haptics.tap()
                action()
            },
            enabled = enabled,
            minWidth = size.dp,
            minHeight = size.dp,
            cornerRadius = size.dp / 2,
        ) {
            BrowserIcon(
                icon,
                description,
                if (enabled) tint else cs.onSurface.copy(alpha = .28f),
                iconSize,
            )
        }
    }

    @Composable
    private fun BrowserIcon(icon: ImageVector, description: String?, tint: Color, size: Int) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            modifier = Modifier.size(size.dp),
            tint = tint,
        )
    }

    private fun listenCurrentChapter() {
        val url = browserUrl()
        if (!UrlPolicy.isHttpOrHttpsAllowed(url)) {
            showBrowserMessage("Hãy mở một trang truyện hoặc trang chương hợp lệ trước")
            return
        }
        if (listenJob?.isActive == true) return
        listenJob = lifecycleScope.launch {
            preparingChapter = true
            try {
                withContext(Dispatchers.IO) { NovelBookApplication.awaitReady() }
                val chapter = readBrowserChapter(url) ?: return@launch
                startActivity(ReaderActivity.browserChapterIntent(this@SourceBrowserActivity, url, chapter))
                finish()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                showBrowserMessage(error.message ?: "Không lấy được nội dung chương", isError = true)
            } finally {
                preparingChapter = false
            }
        }
    }

    private fun showBrowserMessage(message: String, isError: Boolean = false) {
        lifecycleScope.launch { showReaderToast(this@SourceBrowserActivity, message, isError) }
    }

    private fun copyUrl() {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("URL", browserUrl()))
        showBrowserMessage("Đã sao chép liên kết")
    }

    private fun shareUrl() {
        runCatching {
            startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, currentTitle)
                putExtra(Intent.EXTRA_TEXT, browserUrl())
            }, "Chia sẻ trang"))
        }.onFailure {
            showBrowserMessage("Không tìm thấy ứng dụng để chia sẻ")
        }
    }

    private fun openExternal() {
        runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(browserUrl()))) }
            .onFailure { showBrowserMessage("Không tìm thấy trình duyệt khác") }
    }

    private fun openUrl(url: String) {
        requestedUrl = url
        controlsHidden = false
        navigatePage(url)
    }

    override fun onUserNavigation(url: String): Boolean = false

    override fun onUrlChanged(url: String) {
        if (currentUrl != url) {
            controlsHidden = false
            homeQuery = ""
            homeCategory = 0
        }
        currentUrl = url
        if (url.isNotBlank()) browserUnavailable = false
    }

    override fun onBrowserUnavailable() {
        browserUnavailable = true
        controlsHidden = false
    }
    override fun onTitleChanged(title: String) { currentTitle = title }
    override fun onProgressChanged(progress: Int) {
        loadProgress = progress
        if (progress == 100 && currentUrl == BrowserOpenPolicy.HOME) applyHomeFilter()
    }
    private fun applyHomeFilter() {
        val category = if (homeCategory == 0) null else BrowserHomeCategories.getOrNull(homeCategory)
        BrowserSession.filterHomeSources(homeQuery, category)
    }

    override fun onNavigationChanged(canGoBack: Boolean, canGoForward: Boolean) {
        canGoBackState = canGoBack
        canGoForwardState = canGoForward
    }

    protected open fun attachBrowser(container: FrameLayout) {
        BrowserSession.attach(this, container, this)
    }

    protected open fun detachBrowser() = BrowserSession.detach(this)
    protected open fun browserUrl() = BrowserSession.currentUrl()
    protected open fun navigatePage(input: String) { BrowserSession.navigate(input) }
    protected open fun openBrowserHome() {
        requestedUrl = BrowserOpenPolicy.HOME
        homeQuery = ""
        homeCategory = 0
        controlsHidden = false
        applyHomeFilter()
        BrowserSession.home()
    }
    protected open fun goBackPage() = BrowserSession.goBack()
    protected open fun goForwardPage() { BrowserSession.goForward() }
    protected open fun reloadPage() { BrowserSession.reload() }
    protected open fun isDesktopPage() = BrowserSession.isDesktopMode()
    protected open fun setDesktopPage(enabled: Boolean) { BrowserSession.setDesktopMode(enabled) }
    protected open fun findOnPage(query: String) { BrowserSession.findInPage(query) }
    protected open fun findNextOnPage(forward: Boolean) { BrowserSession.findNext(forward) }

    protected open suspend fun readBrowserChapter(url: String): String? {
        // 100% giao cho extension NovelBook xử lý thông qua đúng luồng lõi như "Dán link truyện".
        val chapter = withContext(Dispatchers.IO) {
            ReadingEngine.resolveLinkForListen(url)
        }
        val currentAfter = browserUrl()
        check(currentAfter.isBlank() || currentAfter == url) {
            "Trang đã thay đổi. Hãy bấm nghe lại trên chương đang mở."
        }
        return chapter
    }

    private fun Color.toCss(): String = "#" + (toArgb() and 0xFFFFFF).toString(16).padStart(6, '0')

    companion object {
        /** URL tùy chọn để mở ngay khi khởi động trình duyệt. */
        const val EXTRA_URL = "browser_open_url"
        private const val EXTRA_COVER_URL = "browser_cover_url"
        private const val EXTRA_COVER_SEED = "browser_cover_seed"
        private const val EXTRA_RETURN_TO_COMIC = "browser_return_to_comic"

        internal fun createIntent(
            context: Context,
            url: String,
            vm: PlayerViewModel,
            returnToComic: Boolean = false,
        ): Intent {
            val story = vm.ui.value.activeStory?.takeIf { it.id != placeholderStory.id }
            return Intent(context, SourceBrowserActivity::class.java)
                .putExtra(EXTRA_URL, url)
                .putExtra(EXTRA_COVER_URL, story?.coverUrl)
                .putExtra(EXTRA_COVER_SEED, vm.currentSeedColor().toArgb())
                .putExtra(EXTRA_RETURN_TO_COMIC, returnToComic)
        }

        private val BrowserHomeCategories = listOf(
            "Tất cả", "Phổ biến", "Dịch & Convert", "Light Novel", "Sáng tác & Sách", "Ngôn tình & Đam mỹ",
        )
    }
}

/** Observes drags without intercepting WebView touch events, links, or pinch zoom. */
private class BrowserFrame(
    context: Context,
    private val onControlsHiddenChange: (Boolean) -> Unit,
) : FrameLayout(context) {
    private val threshold = ViewConfiguration.get(context).scaledTouchSlop * 2
    private var tracking = false
    private var startX = 0f
    private var startY = 0f

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                tracking = true
                startX = event.x
                startY = event.y
            }
            MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                tracking = false
            }
            MotionEvent.ACTION_MOVE -> if (tracking) {
                val dx = event.x - startX
                val dy = event.y - startY
                if (abs(dx) > threshold && abs(dx) > abs(dy)) {
                    tracking = false
                } else if (abs(dy) > threshold) {
                    val web = getChildAt(0)
                    if (dy > 0f || web?.canScrollVertically(1) == true || web?.canScrollVertically(-1) == true) {
                        onControlsHiddenChange(dy < 0f)
                    }
                    startX = event.x
                    startY = event.y
                }
            }
        }
        return super.dispatchTouchEvent(event)
    }
}
