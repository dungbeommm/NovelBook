package com.novel.book.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.FindInPage
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import com.novel.book.app.engine.ReadingEngine
import com.novel.book.app.engine.sources.BrowserHistoryManager
import com.novel.book.app.engine.sources.BrowserSession
import com.novel.book.app.model.ColorMode
import com.novel.book.app.model.DEFAULT_ACCENT
import com.novel.book.app.model.DEFAULT_SEED
import com.novel.book.app.model.MONET
import com.novel.book.app.model.UiStyle
import com.novel.book.app.model.UiTheme
import com.novel.book.app.presentation.SettingsStore
import com.novel.book.app.presentation.components.noGrayClick
import com.novel.book.app.presentation.motion.rememberHaptics
import com.novel.book.app.presentation.theme.ReaderTheme
import com.novel.book.app.presentation.theme.hex
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.FloatingActionButton
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.ProgressIndicatorDefaults
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowBottomSheet
import top.yukonga.miuix.kmp.window.WindowDialog
import top.yukonga.miuix.kmp.window.WindowListPopup

/** Browser MD3/Monet, bố cục gọn theo mẫu Via và dùng chung WebView tải truyện ngầm. */
open class SourceBrowserActivity : ComponentActivity(), BrowserSession.Observer {
    private var currentUrl by mutableStateOf("")
    private var currentTitle by mutableStateOf("")
    private var loadProgress by mutableIntStateOf(0)
    private var canGoBackState by mutableStateOf(false)
    private var canGoForwardState by mutableStateOf(false)
    private var webContainer: FrameLayout? = null
    private var listenJob: Job? = null
    private var preparingChapter by mutableStateOf(false)

    private var uiTheme by mutableStateOf(UiTheme.SYSTEM)
    private var colorMode by mutableStateOf(ColorMode.SYSTEM_WALLPAPER)
    private var seedColor by mutableStateOf(hex(MONET[DEFAULT_SEED] ?: DEFAULT_ACCENT))
    private var uiStyle by mutableStateOf(UiStyle.MD3)
    private var amoledDark by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val isFreshLaunch = savedInstanceState == null
        val explicitUrl = intent?.getStringExtra(EXTRA_URL)
        lifecycleScope.launch {
            val loadedSettings = runCatching { SettingsStore(this@SourceBrowserActivity).load() }.getOrNull()
            loadedSettings?.let { settings ->
                uiTheme = settings.uiTheme
                colorMode = settings.colorMode
                seedColor = hex(MONET[settings.monetSeed] ?: settings.accentColor)
                uiStyle = settings.uiStyle
                amoledDark = settings.amoledDark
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
            if (isFreshLaunch) {
                val restoreTabs = loadedSettings?.browserRestoreTabs ?: BrowserSession.shouldRestoreTabs()
                val target = withContext(Dispatchers.IO) {
                    NovelBookApplication.awaitReady()
                    val latest = if (restoreTabs) {
                        runCatching { com.novel.book.app.engine.Store.getHistory().firstOrNull() }.getOrNull()
                    } else null
                    fun value(key: String) = (latest?.get(key) as? kotlinx.serialization.json.JsonPrimitive)?.content
                    com.novel.book.app.engine.BrowserOpenPolicy.resolve(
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
            val systemDark = isSystemInDarkTheme()
            val isDarkTheme = when (uiTheme) {
                UiTheme.DARK -> true
                UiTheme.LIGHT -> false
                UiTheme.SYSTEM -> systemDark
            }
            LaunchedEffect(isDarkTheme, amoledDark) {
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.isAppearanceLightStatusBars = !isDarkTheme
                controller.isAppearanceLightNavigationBars = !isDarkTheme
                val bgColor = when {
                    isDarkTheme && amoledDark -> android.graphics.Color.BLACK
                    isDarkTheme -> android.graphics.Color.parseColor("#121216")
                    else -> android.graphics.Color.parseColor("#FAF9FF")
                }
                window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(bgColor))
            }
            ReaderTheme(
                uiTheme = uiTheme,
                colorMode = colorMode,
                seedColor = seedColor,
                uiStyle = uiStyle,
                amoledDark = amoledDark,
            ) {
                BrowserScreen()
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
    private fun BrowserScreen() {
        val cs = MiuixTheme.colorScheme
        val haptics = rememberHaptics()
        val history by BrowserHistoryManager.items.collectAsState()
        var addressDraft by remember { mutableStateOf(currentUrl) }
        var addressFocused by remember { mutableStateOf(false) }
        var menuOpen by remember { mutableStateOf(false) }
        var historyOpen by remember { mutableStateOf(false) }
        var findOpen by remember { mutableStateOf(false) }
        var findQuery by remember { mutableStateOf("") }
        var desktopMode by remember { mutableStateOf(isDesktopPage()) }
        val focusManager = LocalFocusManager.current

        LaunchedEffect(currentUrl, addressFocused) {
            if (!addressFocused && currentUrl.isNotBlank() && currentUrl != "about:blank") {
                addressDraft = currentUrl
            }
        }

        Surface(
            Modifier.fillMaxSize(),
            color = cs.background,
        ) {
            Column(Modifier.fillMaxSize()) {
                Surface(
                    color = cs.surface,
                    shadowElevation = 0.dp,
                ) {
                    Column(Modifier.statusBarsPadding().displayCutoutPadding()) {
                        Row(
                            Modifier.fillMaxWidth()
                                .height(64.dp)
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            BrowserIconButton(
                                icon = Icons.Rounded.Home,
                                description = "Trang chủ",
                                enabled = true,
                                size = 48,
                                iconSize = 26,
                            ) { openBrowserHome() }

                            Surface(
                                modifier = Modifier.weight(1f).height(48.dp),
                                shape = RoundedCornerShape(24.dp),
                                color = cs.surfaceContainerHigh,
                            ) {
                                Row(
                                    Modifier.fillMaxSize().padding(horizontal = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    BrowserIcon(
                                        icon = Icons.Rounded.Tune,
                                        description = "Điều khiển trang",
                                        tint = cs.onSurface,
                                        size = 24,
                                    )
                                    Spacer(Modifier.size(10.dp))
                                    BasicTextField(
                                        value = addressDraft,
                                        onValueChange = { addressDraft = it },
                                        modifier = Modifier.weight(1f).onFocusChanged {
                                            addressFocused = it.isFocused
                                        },
                                        singleLine = true,
                                        textStyle = MiuixTheme.textStyles.main.copy(
                                            color = cs.onSurface,
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                        cursorBrush = SolidColor(cs.primary),
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = KeyboardType.Uri,
                                            imeAction = ImeAction.Go,
                                        ),
                                        keyboardActions = KeyboardActions(onGo = {
                                            openUrl(addressDraft.trim())
                                            focusManager.clearFocus()
                                            addressFocused = false
                                        }),
                                        decorationBox = { inner ->
                                            Box(contentAlignment = Alignment.CenterStart) {
                                                if (addressDraft.isBlank()) {
                                                    Text(
                                                        "Tìm kiếm hoặc nhập địa chỉ",
                                                        color = cs.onSurfaceVariantSummary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        style = MiuixTheme.textStyles.main,
                                                    )
                                                }
                                                inner()
                                            }
                                        },
                                    )
                                }
                            }

                            Box {
                                BrowserIconButton(
                                    icon = Icons.Rounded.MoreVert,
                                    description = "Menu trình duyệt",
                                    enabled = true,
                                    size = 48,
                                    iconSize = 26,
                                ) { menuOpen = true }
                                BrowserMenu(
                                    expanded = menuOpen,
                                    onDismiss = { menuOpen = false },
                                    canGoBack = canGoBackState,
                                    canGoForward = canGoForwardState,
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
                                    onCloseBrowser = {
                                        menuOpen = false
                                        finish()
                                    },
                                )
                            }
                        }
                        if (loadProgress in 0..99) {
                            LinearProgressIndicator(
                                progress = { loadProgress / 100f },
                                modifier = Modifier.fillMaxWidth().height(2.dp),
                                colors = ProgressIndicatorDefaults.progressIndicatorColors(
                                    foregroundColor = cs.primary,
                                    backgroundColor = Color.Transparent,
                                ),
                            )
                        } else {
                            Spacer(Modifier.height(2.dp))
                        }
                    }
                }

                Box(Modifier.weight(1f).fillMaxWidth().background(cs.surface)) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { context ->
                            FrameLayout(context).also { frame ->
                                webContainer = frame
                                attachBrowser(frame)
                            }
                        },
                    )
                    DisposableEffect(Unit) {
                        onDispose {
                            detachBrowser()
                            webContainer = null
                        }
                    }

                    // Giữ hành động nghe tách khỏi thanh điều hướng, giống một FAB
                    // thực thụ và không làm các nút browser bị phình to.
                    FloatingActionButton(
                        onClick = {
                            haptics.snap()
                            listenCurrentChapter()
                        },
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(14.dp)
                            .size(48.dp),
                        shape = CircleShape,
                        containerColor = cs.primaryContainer,
                    ) {
                        CompositionLocalProvider(LocalContentColor provides cs.onPrimaryContainer) {
                        if (preparingChapter) {
                            CircularProgressIndicator(
                                Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                            )
                        } else BrowserIcon(
                            Icons.Rounded.GraphicEq,
                            "Nghe chương này",
                            cs.onPrimaryContainer,
                            22,
                        )
                    }
                    }
                }

            }
        }

        if (historyOpen) {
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
                onClear = {
                    haptics.snap()
                    BrowserHistoryManager.clear(this@SourceBrowserActivity)
                },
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
    private fun BrowserMenu(
        expanded: Boolean,
        onDismiss: () -> Unit,
        canGoBack: Boolean,
        canGoForward: Boolean,
        desktopMode: Boolean,
        onHistory: () -> Unit,
        onFindInPage: () -> Unit,
        onDesktopMode: (Boolean) -> Unit,
        onCloseBrowser: () -> Unit,
    ) {
        val cs = MiuixTheme.colorScheme
        WindowListPopup(
            onDismissRequest = onDismiss,
            popupModifier = Modifier.widthIn(min = 290.dp),
            show = expanded,
            enableWindowDim = false,
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BrowserIconButton(Icons.Rounded.ArrowBack, "Quay lại", canGoBack) {
                    onDismiss()
                    goBackPage()
                }
                BrowserIconButton(Icons.Rounded.ArrowForward, "Tiến tới", canGoForward) {
                    onDismiss()
                    goForwardPage()
                }
                BrowserIconButton(Icons.Rounded.Refresh, "Tải lại", true) {
                    onDismiss()
                    reloadPage()
                }
                BrowserIconButton(Icons.Rounded.Home, "Trang chủ", true) {
                    onDismiss()
                    openBrowserHome()
                }
            }
            HorizontalDivider()
            BrowserMenuItem(Icons.Rounded.GraphicEq, "Nghe chương này") {
                onDismiss()
                listenCurrentChapter()
            }
            BrowserMenuItem(Icons.Rounded.FindInPage, "Tìm trong trang", onFindInPage)
            BrowserMenuItem(Icons.Rounded.History, "Lịch sử", onHistory)
            BrowserMenuItem(Icons.Rounded.ContentCopy, "Sao chép liên kết") {
                onDismiss()
                copyUrl()
            }
            BrowserMenuItem(Icons.Rounded.Share, "Chia sẻ") {
                onDismiss()
                shareUrl()
            }
            BasicComponent(
                title = "Trang web cho máy tính",
                onClick = { onDesktopMode(!desktopMode) },
                startAction = { Icon(Icons.Rounded.DesktopWindows, null) },
                endActions = {
                    Switch(
                        checked = desktopMode,
                        onCheckedChange = onDesktopMode,
                    )
                },
            )
            BrowserMenuItem(Icons.Rounded.OpenInBrowser, "Mở bằng trình duyệt khác") {
                onDismiss()
                openExternal()
            }
            HorizontalDivider()
            BasicComponent(
                title = "Đóng trình duyệt",
                onClick = onCloseBrowser,
                titleColor = BasicComponentDefaults.titleColor(cs.error),
                startAction = {
                    Icon(Icons.Rounded.Close, null, tint = cs.error)
                },
            )
        }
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
        WindowDialog(
            show = true,
            title = "Tìm trong trang",
            onDismissRequest = onDismiss,
        ) {
            Column {
                    TextField(
                        value = query,
                        onValueChange = onQueryChange,
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = {
                            findOnPage(query)
                            findNextOnPage(true)
                        }),
                        label = "Nhập từ cần tìm",
                        useLabelAsPlaceholder = true,
                    )
                    Row(
                        Modifier.fillMaxWidth().padding(top = 8.dp),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(
                            text = "Trước",
                            onClick = onPrevious,
                            enabled = query.isNotBlank(),
                        )
                        TextButton(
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
        WindowBottomSheet(
            show = true,
            insideMargin = DpSize.Zero,
            onDismissRequest = onDismiss,
            backgroundColor = cs.surface,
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
                        text = "Xóa tất cả",
                        onClick = onClear,
                    )
                }
            }
            HorizontalDivider(color = cs.dividerLine)
            if (historyEntries.isEmpty()) {
                Box(
                    Modifier.fillMaxWidth().height(180.dp).padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Rounded.History,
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
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = cs.secondaryContainer,
                                ) {
                                    Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Rounded.History,
                                            null,
                                            tint = cs.onSecondaryContainer,
                                        )
                                    }
                                }
                            },
                            endActions = {
                                IconButton(onClick = { onRemove(entry) }) {
                                    Icon(Icons.Rounded.DeleteOutline, "Xóa mục này")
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
                        HorizontalDivider(
                            Modifier.padding(start = 76.dp),
                            color = cs.dividerLine.copy(alpha = .65f),
                        )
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
        iconSize: Int = 23,
        action: () -> Unit,
    ) {
        val cs = MiuixTheme.colorScheme
        val haptics = rememberHaptics()
        Box(
            modifier = Modifier.size(size.dp)
                .clip(CircleShape)
                .noGrayClick(enabled = enabled) {
                    haptics.tap()
                    action()
                },
            contentAlignment = Alignment.Center,
        ) {
            BrowserIcon(
                icon,
                description,
                if (enabled) cs.onSurface else cs.onSurface.copy(alpha = .28f),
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
        if (!com.novel.book.app.engine.UrlPolicy.isHttpOrHttpsAllowed(url)) {
            Toast.makeText(this, "Hãy mở một trang truyện hoặc trang chương hợp lệ trước", Toast.LENGTH_SHORT).show()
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
                Toast.makeText(
                    this@SourceBrowserActivity,
                    error.message ?: "Không lấy được nội dung chương",
                    Toast.LENGTH_LONG,
                ).show()
            } finally {
                preparingChapter = false
            }
        }
    }

    private fun copyUrl() {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("URL", browserUrl()))
        Toast.makeText(this, "Đã sao chép liên kết", Toast.LENGTH_SHORT).show()
    }

    private fun shareUrl() {
        runCatching {
            startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, currentTitle)
                putExtra(Intent.EXTRA_TEXT, browserUrl())
            }, "Chia sẻ trang"))
        }.onFailure {
            Toast.makeText(this, "Không tìm thấy ứng dụng để chia sẻ", Toast.LENGTH_SHORT).show()
        }
    }

    private fun openExternal() {
        runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(browserUrl()))) }
            .onFailure { Toast.makeText(this, "Không tìm thấy trình duyệt khác", Toast.LENGTH_SHORT).show() }
    }

    private fun openUrl(url: String) {
        navigatePage(url)
    }

    override fun onUserNavigation(url: String): Boolean = false

    override fun onUrlChanged(url: String) { currentUrl = url }
    override fun onTitleChanged(title: String) { currentTitle = title }
    override fun onProgressChanged(progress: Int) { loadProgress = progress }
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
    protected open fun openBrowserHome() { BrowserSession.home() }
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

    companion object {
        /** URL tùy chọn để mở ngay khi khởi động trình duyệt. */
        const val EXTRA_URL = "browser_open_url"
    }
}
