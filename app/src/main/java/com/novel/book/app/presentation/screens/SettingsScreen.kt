package com.novel.book.app.presentation.screens

import com.novel.book.app.presentation.LocalReaderMessage
import com.novel.book.app.presentation.components.wallpaperSurfaceColor
import com.novel.book.app.presentation.components.WallpaperSurface
import com.novel.book.app.presentation.components.LocalReaderWallpaper
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.novel.book.app.model.StoryCategory
import com.novel.book.app.model.BackPreviewStyle
import com.novel.book.app.model.GoogleProfile
import com.novel.book.app.model.Tab
import com.novel.book.app.presentation.ReaderGlassHeaderButton
import com.novel.book.app.presentation.refreshStatsAndStorage
import com.novel.book.app.presentation.ReaderPageBackdrop
import com.novel.book.app.presentation.components.abouteffect.BgEffectBackground
import com.novel.book.app.presentation.ReaderOverflowMenu
import com.novel.book.app.presentation.ReaderTopAppBar
import com.novel.book.app.presentation.useReaderWideLayout
import com.novel.book.app.presentation.LocalBottomBarInset
import com.novel.book.app.presentation.PlayerViewModel
import com.novel.book.app.presentation.UiState
import com.novel.book.app.engine.sources.TitleMatcher
import com.novel.book.app.presentation.components.ReaderIcons
import com.novel.book.app.presentation.components.ReaderSearchField
import com.novel.book.app.presentation.components.ReaderMenuAction
import com.novel.book.app.presentation.components.ReaderPageGutter
import com.novel.book.app.presentation.components.noGrayClick
import com.novel.book.app.presentation.SETTINGS_HOME_ROUTE
import com.novel.book.app.presentation.consumePendingSettingsRoute
import com.novel.book.app.presentation.motion.rememberHaptics
import com.novel.book.app.presentation.updateLocalProfile
import java.io.File
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.novel.book.app.presentation.components.ReaderBasicComponent as BasicComponent
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import com.novel.book.app.presentation.components.ReaderButton as Button
import com.novel.book.app.presentation.components.WallpaperCard as Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import com.novel.book.app.presentation.components.ReaderTextButton as TextButton
import com.novel.book.app.presentation.components.ReaderThemedTextField as TextField
import top.yukonga.miuix.kmp.nav.core.NavController
import com.novel.book.app.presentation.components.ReaderArrowPreference as ArrowPreference
import top.yukonga.miuix.kmp.preference.RadioButtonLocation
import top.yukonga.miuix.kmp.preference.RadioButtonPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import com.novel.book.app.presentation.ReaderDialog
import com.novel.book.app.presentation.components.readerModalButtonColors
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import com.novel.book.app.presentation.components.readerModalTextButtonColors

internal val SettingsOuterPadding = ReaderPageGutter
private val SettingsSingleColumnMaxWidth = 600.dp
private val SettingsTwoColumnMaxWidth = 960.dp
private val SettingsMinColumnWidth = 288.dp
private val SettingsColumnGap = 16.dp
internal val LocalSettingsHeaderInset = compositionLocalOf { 0.dp }
private val LocalSettingsGroupWallpaper = staticCompositionLocalOf { false }
internal val SettingsCardPadding = 16.dp

internal object SettingsRoute {
    const val SEARCH = "settings_search"
    const val QUICK_START = "quick_start"
    const val ACCOUNT = "account"
    const val APPEARANCE = "appearance"
    const val APPEARANCE_STYLE = "appearance_style"
    const val APPEARANCE_WALLPAPER = "appearance_wallpaper"
    const val APPEARANCE_ICON = "appearance_icon"
    const val APPEARANCE_FONT = "appearance_font"
    const val APPEARANCE_LAYOUT = "appearance_layout"
    const val APPEARANCE_LAYOUT_DOCK = "appearance_layout_dock"
    const val APPEARANCE_LAYOUT_PLAYER = "appearance_layout_player"
    const val READER_VOICE = "reader_voice"
    const val VOICE_MODELS = "voice_models"
    const val VOICE_API = "voice_api"
    const val PRONUNCIATION = "pronunciation"
    const val STATS = "stats"
    const val STORAGE = "storage"
    const val BACKUP = "backup"
    const val BROWSER = "browser"
    const val EXTENSIONS = "extensions"
    const val EXTENSION_CATALOG = "extension_catalog"
    const val UPDATE = "update"
    const val ABOUT = "about"
    const val ABOUT_CREDITS = "about_credits"
    const val ABOUT_ENVIRONMENT = "about_environment"
    const val LOGS = "app_logs"
}

private data class SettingsCategory(
    val id: String,
    val title: String,
    val subtitle: String,
)

private data class SettingsCategoryGroup(
    val title: String,
    val items: List<SettingsCategory>,
)

private val SETTINGS_CATEGORY_GROUPS = listOf(
    SettingsCategoryGroup(
        title = "Giao diện và đọc truyện",
        items = listOf(
            SettingsCategory(
                SettingsRoute.APPEARANCE,
                "Giao diện",
                "Chủ đề, phông chữ, hình nền và cử chỉ",
            ),
            SettingsCategory(
                SettingsRoute.READER_VOICE,
                "Trình đọc & giọng AI",
                "Cỡ chữ lời truyện, nguồn giọng đọc và quy tắc phát âm",
            ),
            SettingsCategory(
                SettingsRoute.STATS,
                "Thống kê",
                "Tiến độ đọc truyện tranh và thống kê nghe truyện chữ",
            ),
        ),
    ),
    SettingsCategoryGroup(
        title = "Dữ liệu",
        items = listOf(
            SettingsCategory(
                SettingsRoute.STORAGE,
                "Lưu trữ",
                "Dung lượng mô hình giọng, bộ nhớ đệm và dữ liệu trình duyệt",
            ),
            SettingsCategory(
                SettingsRoute.BACKUP,
                "Đồng bộ & sao lưu",
                "Google Drive, bản sao lưu trên máy và tệp JSON",
            ),
        ),
    ),
    SettingsCategoryGroup(
        title = "Kết nối và tiện ích",
        items = listOf(
            SettingsCategory(
                SettingsRoute.BROWSER,
                "Trình duyệt & kết nối",
                "Tab, chặn quảng cáo, quyền trang web và DNS",
            ),
            SettingsCategory(
                SettingsRoute.EXTENSIONS,
                "Tiện ích mở rộng",
                "Cài và cập nhật nguồn truyện, giọng đọc và tiện ích khác",
            ),
        ),
    ),
    SettingsCategoryGroup(
        title = "Thông tin",
        items = listOf(
            SettingsCategory(
                SettingsRoute.QUICK_START,
                "Bắt đầu nhanh",
                "Thêm nguồn truyện và thiết lập đọc truyện tranh hoặc nghe truyện chữ",
            ),
            SettingsCategory(
                SettingsRoute.UPDATE,
                "Cập nhật ứng dụng",
                "Kiểm tra, tải và cài đặt bản cập nhật",
            ),
            SettingsCategory(
                SettingsRoute.ABOUT,
                "Giới thiệu",
                "Phiên bản, mã nguồn và ghi công",
            ),
            SettingsCategory(
                SettingsRoute.LOGS,
                "Nhật ký ứng dụng",
                "Xem dung lượng, lọc theo thời gian và xuất nhật ký ZIP",
            ),
        ),
    ),
)

private val settingsSearchEntries = SETTINGS_CATEGORY_GROUPS.flatMap { it.items } + listOf(
    SettingsCategory(SettingsRoute.ACCOUNT, "Tài khoản", "Hồ sơ, tài khoản Google và phiên đăng nhập web"),
    SettingsCategory(SettingsRoute.APPEARANCE_STYLE, "Kiểu giao diện", "Miuix thường, Miuix Glass, Frosted Glass, Liquid Glass"),
    SettingsCategory(SettingsRoute.APPEARANCE_WALLPAPER, "Hình nền ứng dụng", "Ảnh nền, nền động và độ mờ của hình nền"),
    SettingsCategory(SettingsRoute.APPEARANCE_ICON, "Biểu tượng ứng dụng", "Đổi icon trên màn hình chính"),
    SettingsCategory(SettingsRoute.APPEARANCE_FONT, "Phông chữ", "Phông hệ thống, font có sẵn và nhập tệp TTF hoặc OTF"),
    SettingsCategory(SettingsRoute.APPEARANCE_LAYOUT, "Bố cục & hiển thị", "Kiểu thanh phát, nền trình phát và tiến độ trên bìa truyện"),
    SettingsCategory(SettingsRoute.APPEARANCE_LAYOUT_DOCK, "Kiểu Mini Player", "Thanh phát thu nhỏ"),
    SettingsCategory(SettingsRoute.APPEARANCE_LAYOUT_PLAYER, "Kiểu Player", "Bố cục, nền và ảnh bìa của trình phát toàn màn hình"),
    SettingsCategory(SettingsRoute.VOICE_MODELS, "Quản lý mô hình", "Tải mô hình giọng ngoại tuyến và nhân bản giọng"),
    SettingsCategory(SettingsRoute.VOICE_API, "Giọng tiện ích & nghe thử", "Tìm kiếm, nghe thử giọng tiện ích và hệ thống"),
    SettingsCategory(SettingsRoute.PRONUNCIATION, "Quy tắc phát âm", "Thay cách đọc tên riêng, từ viết tắt và thuật ngữ"),
)

private val settingsSearchKeywords = mapOf(
    SettingsRoute.APPEARANCE to "sáng tối amoled monet màu động blur kính rung phản hồi cử chỉ vuốt chéo trục aosp",
    SettingsRoute.APPEARANCE_STYLE to "frosted glass liquid glass kyant miuix kiểu kính vật liệu làm mờ thẻ độ đục",
    SettingsRoute.READER_VOICE to "karaoke tts cỡ chữ tốc độ đọc giọng nói",
    SettingsRoute.BROWSER to "cookies webview quảng cáo mạng lịch sử trình duyệt clipboard tự dán link hộp thoại dán liên kết sao chép",
    SettingsRoute.BACKUP to "json google drive xuất nhập dữ liệu",
    SettingsRoute.EXTENSIONS to "extension plugin nguồn truyện kho tiện ích zip",
    SettingsRoute.UPDATE to "ota apk phiên bản nâng cấp",
)

private fun parentRoute(route: String?): String? = when (route) {
    SettingsRoute.APPEARANCE_LAYOUT_DOCK,
    SettingsRoute.APPEARANCE_LAYOUT_PLAYER -> SettingsRoute.APPEARANCE_LAYOUT
    SettingsRoute.APPEARANCE_STYLE,
    SettingsRoute.APPEARANCE_FONT,
    SettingsRoute.APPEARANCE_ICON,
    SettingsRoute.APPEARANCE_WALLPAPER,
    SettingsRoute.APPEARANCE_LAYOUT -> SettingsRoute.APPEARANCE
    SettingsRoute.ABOUT_CREDITS, SettingsRoute.ABOUT_ENVIRONMENT -> SettingsRoute.ABOUT
    SettingsRoute.EXTENSION_CATALOG -> SettingsRoute.EXTENSIONS
    SettingsRoute.VOICE_MODELS,
    SettingsRoute.VOICE_API,
    SettingsRoute.PRONUNCIATION -> SettingsRoute.READER_VOICE
    else -> null
}

private fun routeTitle(route: String?): String = when (route) {
    null -> "Cài đặt"
    SettingsRoute.QUICK_START -> "Bắt đầu nhanh"
    SettingsRoute.ACCOUNT -> "Tài khoản"
    SettingsRoute.APPEARANCE -> "Giao diện"
    SettingsRoute.APPEARANCE_STYLE -> "Kiểu giao diện"
    SettingsRoute.APPEARANCE_WALLPAPER -> "Hình nền ứng dụng"
    SettingsRoute.APPEARANCE_FONT -> "Phông chữ"
    SettingsRoute.APPEARANCE_ICON -> "Biểu tượng ứng dụng"
    SettingsRoute.APPEARANCE_LAYOUT -> "Bố cục & hiển thị"
    SettingsRoute.APPEARANCE_LAYOUT_DOCK -> "Kiểu Mini Player"
    SettingsRoute.APPEARANCE_LAYOUT_PLAYER -> "Kiểu Player"
    SettingsRoute.READER_VOICE -> "Trình đọc & giọng AI"
    SettingsRoute.VOICE_MODELS -> "Quản lý mô hình"
    SettingsRoute.VOICE_API -> "Giọng tiện ích & nghe thử"
    SettingsRoute.PRONUNCIATION -> "Quy tắc phát âm"
    SettingsRoute.STATS -> "Thống kê"
    SettingsRoute.STORAGE -> "Lưu trữ"
    SettingsRoute.BACKUP -> "Đồng bộ & sao lưu"
    SettingsRoute.BROWSER -> "Trình duyệt & kết nối"
    SettingsRoute.EXTENSIONS -> "Tiện ích mở rộng"
    SettingsRoute.EXTENSION_CATALOG -> "Kho tiện ích"
    SettingsRoute.UPDATE -> "Cập nhật ứng dụng"
    SettingsRoute.ABOUT -> "Giới thiệu"
    SettingsRoute.ABOUT_CREDITS -> "Ghi công"
    SettingsRoute.ABOUT_ENVIRONMENT -> "Thiết bị và phiên bản"
    SettingsRoute.LOGS -> "Nhật ký ứng dụng"
    else -> "Cài đặt"
}

@Composable
internal fun SettingsScreen(
    vm: PlayerViewModel,
    ui: UiState,
    navigator: NavController,
    standaloneRoot: String? = null,
    onRootDrawn: (() -> Unit)? = null,
    rootContent: (@Composable (@Composable (Modifier, Dp) -> Unit) -> Unit)? = null,
) {
    val cs = MiuixTheme.colorScheme
    val context = LocalContext.current
    val haptics = rememberHaptics()

    val selectedId = (navigator.backStack.lastOrNull() as? SettingsPageKey)?.route
    var pronMenuOpen by remember { mutableStateOf(false) }
    var pronFeedback by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    var profilePopupOpen by remember { mutableStateOf(false) }

    val settingsSelected = ui.currentTab == Tab.SETTINGS
    LaunchedEffect(settingsSelected, ui.pendingSettingsRoute) {
        val pending = ui.pendingSettingsRoute
        if (standaloneRoot != null) return@LaunchedEffect
        if (!settingsSelected) {
            pronMenuOpen = false
            profilePopupOpen = false
        } else if (!pending.isNullOrBlank()) {
            val destination = pending.takeUnless { it == SETTINGS_HOME_ROUTE }
            Snapshot.withMutableSnapshot {
                navigator.popUntil { it == SettingsPageKey(null) }
                generateSequence(destination, ::parentRoute).toList().asReversed().forEach {
                    navigator.push(SettingsPageKey(it))
                }
            }
            vm.consumePendingSettingsRoute()
        }
    }

    val navigationActive = if (standaloneRoot != null) {
        ui.standaloneSettingsRoute == standaloneRoot
    } else {
        settingsSelected && ui.standaloneSettingsRoute == null && !ui.isPlayerOpen && !ui.storyDetail.isOpen
    }
    val canNavigate = navigationActive && ui.sheet == null && !ui.pasteOpen && ui.novelbook.exploreExt == null

    val navigateTo: (String) -> Unit = { nextId ->
        if (canNavigate && selectedId != nextId) {
            haptics.tap()
            pronMenuOpen = false
            val key = SettingsPageKey(nextId)
            when {
                key in navigator.backStack -> Snapshot.withMutableSnapshot { navigator.popUntil { it == key } }
                else -> navigator.push(key)
            }
        }
    }

    val navigateBack: () -> Unit = {
        if (canNavigate) {
            haptics.back()
            pronMenuOpen = false
            if (!navigator.pop()) vm.goBack()
        }
    }

    val pageCanGoBack = canNavigate && navigator.backStack.size > 1 &&
        selectedId != SettingsRoute.QUICK_START && !pronMenuOpen
    BackHandler(enabled = pageCanGoBack && ui.backPreviewStyle == BackPreviewStyle.OFF, onBack = navigateBack)

    val pronScope = rememberCoroutineScope()
    val pronImportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            pronScope.launch {
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                            ?: error("Không đọc được tệp JSON")
                        vm.importPronunciationRulesJson(raw)
                    }
                }
                pronFeedback = res.fold(
                    onSuccess = { added ->
                        if (added > 0) "Đã nhập $added quy tắc phát âm" to false
                        else "Tệp không có quy tắc hợp lệ" to true
                    },
                    onFailure = { (it.message ?: "Không thể đọc tệp JSON quy tắc phát âm") to true },
                )
            }
        }
    }

    val pronExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            val ruleCount = ui.pronunciationRules.size
            pronScope.launch {
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        val json = vm.exportPronunciationRulesJson()
                        context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(json) }
                            ?: error("Không thể ghi tệp")
                    }
                }
                pronFeedback = res.fold(
                    onSuccess = { "Đã xuất $ruleCount quy tắc phát âm" to false },
                    onFailure = { (it.message ?: "Xuất quy tắc phát âm thất bại") to true },
                )
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(wallpaperSurfaceColor(cs.surface)),
    ) {
        SettingsNavigationHost(
            navigator = navigator,
            previewStyle = ui.backPreviewStyle,
            appearance = ui.miuixAppearance,
            backEnabled = pageCanGoBack,
            background = wallpaperSurfaceColor(cs.surface),
            modifier = Modifier.fillMaxSize().clipToBounds(),
            onBack = navigateBack,
            onRootDrawn = onRootDrawn,
        ) { route ->
            if (route == null && rootContent != null) {
                rootContent { modifier, headerInset ->
                    CompositionLocalProvider(LocalSettingsHeaderInset provides headerInset) {
                        SettingsRootPage(
                            modifier = modifier,
                            profile = ui.googleProfile,
                            onEditProfile = { navigateTo(SettingsRoute.ACCOUNT) },
                            onNavigate = navigateTo,
                        )
                    }
                }
                return@SettingsNavigationHost
            }
            val bottomInset = if (route != null) {
                WindowInsets.navigationBars.union(WindowInsets.captionBar).union(WindowInsets.displayCutout)
                    .asPaddingValues().calculateBottomPadding()
            } else LocalBottomBarInset.current
            CompositionLocalProvider(LocalBottomBarInset provides bottomInset) {
                val foregroundRoute = route == selectedId
                if (route == SettingsRoute.EXTENSIONS) {
                    SettingsExtensionsPage(
                        vm, ui,
                        onBack = navigateBack,
                        onOpenCatalog = { navigateTo(SettingsRoute.EXTENSION_CATALOG) },
                        navigationEnabled = canNavigate && foregroundRoute,
                    )
                    return@CompositionLocalProvider
                }
                if (route == SettingsRoute.EXTENSION_CATALOG) {
                    NovelBookCatalogPage(
                        vm, ui,
                        onBack = navigateBack,
                        navigationEnabled = canNavigate && foregroundRoute,
                    )
                    return@CompositionLocalProvider
                }
                if (route == SettingsRoute.QUICK_START) {
                    CompositionLocalProvider(LocalReaderWallpaper provides null) {
                        QuickStartPage(
                            vm, ui,
                            onClose = navigateBack,
                            onOpenCatalog = { navigateTo(SettingsRoute.EXTENSION_CATALOG) },
                            navigationActive = canNavigate && foregroundRoute,
                        )
                    }
                    return@CompositionLocalProvider
                }
                if (route == SettingsRoute.ABOUT) {
                    SettingsAboutPage(
                        onBack = navigateBack,
                        onOpenCredits = { navigateTo(SettingsRoute.ABOUT_CREDITS) },
                        onOpenEnvironment = { navigateTo(SettingsRoute.ABOUT_ENVIRONMENT) },
                        animateBackground = foregroundRoute && ui.smoothAnimations && !ui.isPlayerOpen && !ui.storyDetail.isOpen,
                        videoUnlocked = ui.videoUnlocked,
                        onUnlockVideo = vm::unlockVideo,
                    )
                    return@CompositionLocalProvider
                }
                if (route == SettingsRoute.ABOUT_ENVIRONMENT) {
                    SettingsAboutEnvironmentScreen(onBack = navigateBack, navigationEnabled = canNavigate)
                    return@CompositionLocalProvider
                }
                if (route == SettingsRoute.VOICE_MODELS) {
                    VoiceManagerPage(vm, ui, onBack = navigateBack, navigationEnabled = canNavigate && foregroundRoute)
                    return@CompositionLocalProvider
                }
                if (route == SettingsRoute.VOICE_API) {
                    SettingsVoiceApiPage(vm, ui, onBack = navigateBack, navigationEnabled = canNavigate && foregroundRoute)
                    return@CompositionLocalProvider
                }
                var listeningMetric by rememberSaveable { mutableStateOf(ListeningMetric.CHAPTERS) }
                var statsCategory by rememberSaveable { mutableStateOf(StoryCategory.TEXT) }
                val comicStats = statsCategory == StoryCategory.COMICS
                var showStorageReminder by rememberSaveable { mutableStateOf(false) }
                val showColorfulBg = route == SettingsRoute.UPDATE
                val settingsVisible = !ui.isPlayerOpen && !ui.storyDetail.isOpen &&
                    (standaloneRoot != null || ui.currentTab == Tab.SETTINGS)
                SettingsPageFrame(
                    title = routeTitle(route),
                    containerColor = cs.surface,
                    colorfulBackground = showColorfulBg && LocalReaderWallpaper.current?.background == null,
                    animateBackground = showColorfulBg && foregroundRoute && ui.smoothAnimations && settingsVisible,
                    onBack = if (route != null) navigateBack else null,
                    navigationEnabled = canNavigate,
                    expandable = true,
                    actions = {
                        if (route == SettingsRoute.STORAGE) {
                            ReaderGlassHeaderButton(onClick = { showStorageReminder = true }) {
                                Icon(ReaderIcons.Edit, "Chỉnh ngưỡng nhắc dung lượng")
                            }
                            ReaderGlassHeaderButton(onClick = vm::refreshStatsAndStorage) {
                                Icon(ReaderIcons.Refresh, "Đo lại dung lượng")
                            }
                        }
                        if (route == SettingsRoute.PRONUNCIATION) {
                            ReaderOverflowMenu(
                                description = "Tuỳ chọn quy tắc phát âm",
                                show = pronMenuOpen,
                                onShowChange = { pronMenuOpen = it },
                                actions = listOf(
                                    ReaderMenuAction("Nhập JSON", ReaderIcons.Download) {
                                        pronImportLauncher.launch(arrayOf("application/json", "text/plain"))
                                    },
                                    ReaderMenuAction("Xuất JSON", ReaderIcons.Import) {
                                        pronExportLauncher.launch("novelbook-pronunciation.json")
                                    },
                                ),
                            )
                        }
                        if (route == SettingsRoute.STATS) {
                            if (!comicStats) ListeningMetricMenu(listeningMetric) { listeningMetric = it }
                            StatsFilterMenu(
                                comic = comicStats,
                                onCategoryChange = { statsCategory = it },
                            )
                        }
                    },
                ) { scrollModifier ->
                    when (route) {
                        null -> SettingsRootPage(
                            modifier = scrollModifier,
                            profile = ui.googleProfile,
                            onEditProfile = { navigateTo(SettingsRoute.ACCOUNT) },
                            onNavigate = navigateTo,
                        )
                        SettingsRoute.ACCOUNT -> SettingsAccountPage(
                            vm = vm,
                            ui = ui,
                            onEditProfile = { profilePopupOpen = true },
                        )
                        SettingsRoute.APPEARANCE -> SettingsAppearancePage(
                            vm = vm,
                            ui = ui,
                            onOpenStyle = { navigateTo(SettingsRoute.APPEARANCE_STYLE) },
                            onOpenLayout = { navigateTo(SettingsRoute.APPEARANCE_LAYOUT) },
                            onOpenFont = { navigateTo(SettingsRoute.APPEARANCE_FONT) },
                            onOpenIcon = { navigateTo(SettingsRoute.APPEARANCE_ICON) },
                            onOpenWallpaper = if (LocalReaderWallpaper.current != null) {
                                { navigateTo(SettingsRoute.APPEARANCE_WALLPAPER) }
                            } else null,
                        )
                        SettingsRoute.APPEARANCE_STYLE -> SettingsInterfaceStylePage(vm, ui)
                        SettingsRoute.APPEARANCE_WALLPAPER -> SettingsWallpaperPage()
                        SettingsRoute.APPEARANCE_FONT -> SettingsFontPage()
                        SettingsRoute.APPEARANCE_ICON -> SettingsAppIconPage()
                        SettingsRoute.APPEARANCE_LAYOUT -> SettingsAppearanceLayoutPage(
                            vm = vm,
                            ui = ui,
                            onNavigate = navigateTo,
                        )
                        SettingsRoute.APPEARANCE_LAYOUT_DOCK -> SettingsMiniPlayerStylePage(vm, ui)
                        SettingsRoute.APPEARANCE_LAYOUT_PLAYER -> SettingsPlayerStylePage(vm, ui)
                        SettingsRoute.READER_VOICE -> SettingsReaderVoicePage(
                            vm = vm,
                            ui = ui,
                            onNavigate = navigateTo,
                        )
                        SettingsRoute.PRONUNCIATION -> SettingsPronunciationPage(
                            vm = vm,
                            ui = ui,
                            externalFeedback = pronFeedback,
                            onClearExternalFeedback = { pronFeedback = null },
                        )
                        SettingsRoute.STATS -> SettingsStatsPage(
                            ui = ui,
                            tracker = vm.listeningTime,
                            metric = if (comicStats) ListeningMetric.CHAPTERS else listeningMetric,
                            comic = comicStats,
                        )
                        SettingsRoute.STORAGE -> SettingsStoragePage(
                            vm = vm,
                            ui = ui,
                            onOpenVoiceModels = { navigateTo(SettingsRoute.VOICE_MODELS) },
                            showReminderEditor = showStorageReminder,
                            onDismissReminderEditor = { showStorageReminder = false },
                        )
                        SettingsRoute.BACKUP -> SettingsBackupPage(vm, ui, onManageAccount = {
                            navigateTo(SettingsRoute.ACCOUNT)
                        })
                        SettingsRoute.BROWSER -> SettingsBrowserPage(vm, ui)
                        SettingsRoute.UPDATE -> SettingsUpdatePage()
                        SettingsRoute.ABOUT_CREDITS -> SettingsAboutCreditsPage()
                        SettingsRoute.LOGS -> SettingsLogsPage()
                        else -> Unit
                    }
                }
            }
        }
    }

    if (profilePopupOpen) {
        ProfileEditPopup(
            profile = ui.googleProfile,
            onDismiss = { profilePopupOpen = false },
            onSave = { newName, newPhoto ->
                vm.updateLocalProfile(newName, newPhoto)
                profilePopupOpen = false
            },
            onOpenGoogleAccount = if (selectedId == SettingsRoute.ACCOUNT) {
                null
            } else {
                {
                    profilePopupOpen = false
                    navigateTo(SettingsRoute.ACCOUNT)
                }
            },
        )
    }
}

@Composable
internal fun SettingsPageFrame(
    title: String,
    onBack: (() -> Unit)?,
    navigationEnabled: Boolean = true,
    expandable: Boolean = onBack == null,
    containerColor: Color = MiuixTheme.colorScheme.surface,
    colorfulBackground: Boolean = false,
    animateBackground: Boolean = colorfulBackground,
    actions: @Composable RowScope.() -> Unit = {},
    bottomContent: (@Composable () -> Unit)? = null,
    headerScrollModifier: @Composable (ScrollBehavior) -> Modifier = {
        Modifier.nestedScroll(it.nestedScrollConnection)
    },
    scrollBehavior: ScrollBehavior = MiuixScrollBehavior(),
    pagePopup: (@Composable BoxScope.() -> Unit)? = null,
    content: @Composable BoxScope.(Modifier) -> Unit,
) {
    val wide = useReaderWideLayout()
    val headerScroll = headerScrollModifier(scrollBehavior)
    val scrollState = scrollBehavior.state
    val reportOverscroll = remember(scrollState) {
        { offset: Float -> scrollState.overscrollOffset = offset }
    }
    ReaderPageBackdrop { backdropModifier ->
        val pageContent: @Composable () -> Unit = {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = wallpaperSurfaceColor(containerColor),
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                topBar = {
                    val backButton: @Composable () -> Unit = {
                        if (onBack != null) {
                            ReaderGlassHeaderButton(onClick = onBack, enabled = navigationEnabled) {
                                Icon(ReaderIcons.Back, "Quay lại")
                            }
                        }
                    }
                    ReaderTopAppBar(
                        title = title,
                        hideTitleWithTopNavigation = onBack == null,
                        expandable = expandable,
                        color = containerColor,
                        scrollBehavior = scrollBehavior,
                        navigationIcon = backButton,
                        actions = actions,
                        bottomContent = {
                            if (bottomContent != null) {
                                if (wide) {
                                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                                        Box(Modifier.widthIn(max = SettingsSingleColumnMaxWidth)) {
                                            bottomContent()
                                        }
                                    }
                                } else {
                                    bottomContent()
                                }
                            }
                        },
                    )
                },
            ) { padding ->
                val headerInset = padding.calculateTopPadding()
                CompositionLocalProvider(LocalSettingsHeaderInset provides headerInset) {
                    if (onBack == null) {
                        Box(Modifier.fillMaxSize().then(backdropModifier)) {
                            content(
                                Modifier.fillMaxSize().consumeWindowInsets(padding)
                                    .then(headerScroll),
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier.fillMaxSize().then(backdropModifier),
                            contentAlignment = Alignment.TopCenter,
                        ) {
                            if (colorfulBackground) {
                                BgEffectBackground(
                                    modifier = Modifier.matchParentSize(),
                                    dynamicBackground = animateBackground,
                                    isFullSize = true,
                                ) {}
                            }
                            val contentWidth = if (wide) {
                                Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                                    .widthIn(max = SettingsSingleColumnMaxWidth)
                            } else Modifier
                            Box(
                                contentWidth.fillMaxSize()
                                    .overScrollVertical(onOffsetChanged = reportOverscroll)
                                    .then(headerScroll),
                            ) {
                                CompositionLocalProvider(LocalOverscrollFactory provides null) {
                                    content(Modifier)
                                }
                            }
                        }
                    }
                }
            }
        }
        if (pagePopup == null) pageContent()
        else Box(Modifier.fillMaxSize()) {
            pageContent()
            pagePopup()
        }
    }
}

private data class SettingsSearchRecord(val category: SettingsCategory, val keywords: String)

private val settingsSearchIndex by lazy {
    settingsSearchEntries.map { entry ->
        SettingsSearchRecord(
            entry,
            TitleMatcher.normalize("${entry.title} ${entry.subtitle} ${settingsSearchKeywords[entry.id].orEmpty()}"),
        )
    }
}

@Composable
private fun SettingsRootPage(
    modifier: Modifier,
    profile: GoogleProfile,
    onEditProfile: () -> Unit,
    onNavigate: (String) -> Unit,
) {
    val updateTag = LocalAppUpdateState.current.update?.tag
    var query by rememberSaveable { mutableStateOf("") }
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val canSetWallpaper = LocalReaderWallpaper.current != null
    val matches = remember(query, canSetWallpaper) {
        val words = TitleMatcher.normalize(query).split(' ').filter(String::isNotBlank)
        if (words.isEmpty()) emptyList() else settingsSearchIndex
            .filter { (entry, index) ->
                (entry.id != SettingsRoute.APPEARANCE_WALLPAPER || canSetWallpaper) &&
                    words.all { word -> index.contains(word) }
            }
            .map(SettingsSearchRecord::category)
    }
    val closeSearch = {
        keyboard?.hide()
        focus.clearFocus(force = true)
        query = ""
    }
    val wide = useReaderWideLayout()
    val listState = rememberLazyListState()
    val minimumColumnWidth = SettingsMinColumnWidth * LocalDensity.current.fontScale.coerceAtLeast(1f)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val availableWidth = (maxWidth - SettingsOuterPadding * 2).coerceAtLeast(0.dp)
        val twoColumnWidth = minOf(availableWidth, SettingsTwoColumnMaxWidth)
        val twoColumns = wide && twoColumnWidth >= minimumColumnWidth * 2 + SettingsColumnGap
        val contentWidth = when {
            twoColumns -> twoColumnWidth
            wide -> minOf(availableWidth, SettingsSingleColumnMaxWidth)
            else -> availableWidth
        }
        val sidePadding = maxOf(SettingsOuterPadding, (maxWidth - contentWidth) / 2)
        val groupRows = remember(twoColumns) { SETTINGS_CATEGORY_GROUPS.chunked(if (twoColumns) 2 else 1) }
        LazyColumn(
            state = listState,
            modifier = modifier.imePadding(),
            contentPadding = PaddingValues(
                start = sidePadding,
                top = LocalSettingsHeaderInset.current + 4.dp,
                end = sidePadding,
                bottom = 28.dp + LocalBottomBarInset.current,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "root_settings_search") {
                ReaderSearchField(
                    query = query,
                    onQueryChange = { query = it },
                    label = "Tìm kiếm cài đặt",
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (query.isNotBlank()) {
                if (matches.isEmpty()) {
                    item(key = "settings_empty") {
                        SettingsPreferenceGroup { BasicComponent(title = "Không tìm thấy cài đặt phù hợp") }
                    }
                }
                items(matches, key = { "match_${it.id}" }) { entry ->
                    SettingsPreferenceGroup {
                        ArrowPreference(
                            title = entry.title,
                            summary = entry.subtitle,
                            onClick = {
                                closeSearch()
                                onNavigate(entry.id)
                            },
                        )
                    }
                }
                return@LazyColumn
            }
            item(key = "root_profile_hero") {
                SettingsProfileHeroCard(
                    profile = profile,
                    onClick = onEditProfile,
                )
            }
            groupRows.forEach { groups ->
                item(key = "group_${groups.first().title}") {
                    if (twoColumns) {
                        Row(horizontalArrangement = Arrangement.spacedBy(SettingsColumnGap)) {
                            groups.forEach { group ->
                                SettingsCategorySection(group, updateTag, onNavigate, Modifier.weight(1f))
                            }
                            if (groups.size == 1) Spacer(Modifier.weight(1f))
                        }
                    } else {
                        SettingsCategorySection(groups.single(), updateTag, onNavigate, Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsCategorySection(
    group: SettingsCategoryGroup,
    updateTag: String?,
    onNavigate: (String) -> Unit,
    modifier: Modifier,
) {
    Column(modifier) {
        SettingsSubHeader(group.title)
        SettingsPreferenceGroup {
            group.items.forEachIndexed { index, category ->
                if (index > 0) {
                    SettingsGlassDivider(Modifier.padding(start = 64.dp, end = 16.dp))
                }
                ArrowPreference(
                    startAction = { SettingsCategoryIcon(category.id) },
                    title = category.title,
                    summary = if (category.id == SettingsRoute.UPDATE && updateTag != null) {
                        "Có phiên bản $updateTag"
                    } else category.subtitle,
                    onClick = { onNavigate(category.id) },
                )
            }
        }
    }
}

@Composable
private fun SettingsCategoryIcon(route: String) {
    val (icon, light, dark) = when (route) {
        SettingsRoute.APPEARANCE -> Triple(ReaderIcons.Theme, Color(0xFFAB2971), Color(0xFFF58ABC))
        SettingsRoute.READER_VOICE -> Triple(ReaderIcons.Earphones, Color(0xFF6549BD), Color(0xFFB29AFF))
        SettingsRoute.STATS -> Triple(ReaderIcons.DigitalStatistics, Color(0xFF9B590B), Color(0xFFF4B45F))
        SettingsRoute.STORAGE -> Triple(ReaderIcons.Folder, Color(0xFF9A6513), Color(0xFFF2C36E))
        SettingsRoute.BACKUP -> Triple(ReaderIcons.Backup, Color(0xFF187760), Color(0xFF5BD7B3))
        SettingsRoute.BROWSER -> Triple(ReaderIcons.Compass, Color(0xFF2262B9), Color(0xFF79B2FF))
        SettingsRoute.EXTENSIONS -> Triple(ReaderIcons.ThirdPartyAppsData, Color(0xFF10757E), Color(0xFF64D2DE))
        SettingsRoute.QUICK_START -> Triple(ReaderIcons.Book, Color(0xFF6549BD), Color(0xFFB29AFF))
        SettingsRoute.UPDATE -> Triple(ReaderIcons.Update, Color(0xFF3959B8), Color(0xFF8EA7FF))
        SettingsRoute.LOGS -> Triple(ReaderIcons.Log, Color(0xFF5B38C8), Color(0xFFA68BFF))
        else -> Triple(ReaderIcons.Info, Color(0xFF2262B9), Color(0xFF79B2FF))
    }
    SettingsIconBadge(icon, light, dark)
}

// =============================================================================
@Composable
private fun SettingsProfileHeroCard(
    profile: GoogleProfile,
    onClick: () -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    val title = profile.name.ifBlank { "Tài khoản" }
    Card(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(0.dp),
    ) {
        ArrowPreference(
            title = title,
            summary = "Hồ sơ, tài khoản Google và phiên đăng nhập web",
            startAction = {
                Box(
                    modifier = Modifier.size(52.dp).clip(CircleShape).background(colors.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    if (profile.photoUrl.isNotBlank()) {
                        val avatarCtx = LocalContext.current
                        val avatarReq = remember(avatarCtx, profile.photoUrl) {
                            coil.request.ImageRequest.Builder(avatarCtx)
                                .data(profile.photoUrl)
                                .size(192)
                                .precision(coil.size.Precision.INEXACT)
                                .allowHardware(true)
                                .crossfade(false)
                                .build()
                        }
                        AsyncImage(
                            model = avatarReq,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(ReaderIcons.Profile, null, Modifier.size(28.dp), tint = colors.onPrimaryContainer)
                    }
                }
            },
            onClick = onClick,
        )
    }
}

@Composable
private fun ProfileEditPopup(
    profile: GoogleProfile,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
    onOpenGoogleAccount: (() -> Unit)? = null,
) {
    val cs = MiuixTheme.colorScheme
    val context = LocalContext.current
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    var nameDraft by remember(profile.name) { mutableStateOf(profile.name) }
    var photoDraft by remember(profile.photoUrl) { mutableStateOf(profile.photoUrl) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val savedPath = withContext(Dispatchers.IO) {
                    runCatching {
                        val dst = File(context.filesDir, "profile_avatar_${System.currentTimeMillis()}.jpg")
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            dst.outputStream().use { output -> input.copyTo(output) }
                        }
                        dst.takeIf { it.exists() && it.length() > 0L }?.absolutePath
                    }.getOrNull()
                }
                if (!savedPath.isNullOrBlank()) {
                    photoDraft = savedPath
                }
            }
        }
    }

    ReaderDialog(
        show = true,
        title = "Hồ sơ",
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(116.dp)
                    .clip(CircleShape)
                    .background(cs.primaryContainer)
                    .noGrayClick {
                        haptics.tap()
                        imagePicker.launch("image/*")
                    },
                contentAlignment = Alignment.Center,
            ) {
                if (photoDraft.isNotBlank()) {
                    val draftReq = remember(context, photoDraft) {
                        coil.request.ImageRequest.Builder(context)
                            .data(photoDraft)
                            .size(320)
                            .precision(coil.size.Precision.INEXACT)
                            .allowHardware(true)
                            .crossfade(false)
                            .build()
                    }
                    AsyncImage(
                        model = draftReq,
                        contentDescription = "Ảnh đại diện",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        imageVector = ReaderIcons.Profile,
                        contentDescription = null,
                        tint = cs.onPrimaryContainer,
                        modifier = Modifier.size(56.dp),
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            Button(
                colors = readerModalButtonColors(),
                onClick = {
                    haptics.tap()
                    imagePicker.launch("image/*")
                },
                insideMargin = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
            ) {
                Icon(
                    imageVector = ReaderIcons.Photos,
                    contentDescription = null,
                    tint = cs.onSurface,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Chọn ảnh",
                    style = MiuixTheme.textStyles.subtitle,
                    color = cs.onSurface,
                )
            }

            Spacer(Modifier.height(22.dp))

            TextField(
                value = nameDraft,
                onValueChange = { nameDraft = it },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp),
                label = "Tên",
                useLabelAsPlaceholder = true,
            )

            Spacer(Modifier.height(18.dp))

            Button(
                onClick = {
                    haptics.snap()
                    onSave(nameDraft, photoDraft)
                },
                colors = readerModalButtonColors(GlassDialogButtonRole.Primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
            ) {
                Icon(
                    imageVector = ReaderIcons.Ok,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Lưu",
                    style = MiuixTheme.textStyles.title4.copy(fontWeight = FontWeight.SemiBold),
                )
            }

            if (onOpenGoogleAccount != null) {
                Spacer(Modifier.height(8.dp))

                TextButton(
                    text = "Quản lý tài khoản Google & đồng bộ",
                    onClick = onOpenGoogleAccount,
                    colors = readerModalTextButtonColors(),
                    textStyle = MiuixTheme.textStyles.subtitle,
                )
            }
        }
    }
}

// Shared Settings Building Blocks (used across all 4 subpage files)
// =============================================================================

internal fun nbGroupedTileShape(
    index: Int,
    count: Int,
    outerCorner: Dp = 22.dp,
    innerCorner: Dp = 6.dp,
): RoundedCornerShape {
    val top = if (index == 0) outerCorner else innerCorner
    val bottom = if (index == count - 1) outerCorner else innerCorner
    return RoundedCornerShape(
        topStart = top,
        topEnd = top,
        bottomStart = bottom,
        bottomEnd = bottom,
    )
}

@Composable
internal fun SettingsPreferenceGroup(content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(0.dp),
    ) {
        CompositionLocalProvider(LocalSettingsGroupWallpaper provides com.novel.book.app.presentation.useGlassCards()) {
            content()
        }
    }
}

@Composable
internal fun SettingsSubHeader(
    title: String,
    modifier: Modifier = Modifier,
) {
    SmallTitle(
        text = title,
        modifier = modifier,
        insideMargin = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
    )
}

@Composable
internal fun SettingsGroupedTile(
    title: String,
    subtitle: String? = null,
    leadingIcon: ImageVector? = null,
    leadingContent: (@Composable () -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    shape: Shape = nbGroupedTileShape(0, 1),
    active: Boolean = false,
    containerColor: Color? = null,
    titleColor: Color = Color.Unspecified,
    iconTint: Color? = null,
    onClick: () -> Unit,
) {
    val cs = MiuixTheme.colorScheme
    val startAction = leadingContent ?: leadingIcon?.let { image ->
        @Composable {
            Icon(
                imageVector = image,
                contentDescription = null,
                tint = iconTint ?: if (active) cs.primary else cs.onSurfaceVariantActions,
                modifier = Modifier.size(24.dp),
            )
        }
    }
    WallpaperSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = when {
            containerColor != null -> containerColor
            active -> cs.secondaryContainer
            LocalSettingsGroupWallpaper.current -> Color.Transparent
            else -> cs.surfaceContainer
        },
    ) {
        BasicComponent(
            title = title,
            summary = subtitle,
            titleColor = BasicComponentDefaults.titleColor(
                if (titleColor == Color.Unspecified) cs.onSurface else titleColor,
            ),
            startAction = startAction,
            endActions = { trailingContent?.invoke() },
            onClick = onClick,
        )
    }
}

@Composable
internal fun SettingsSwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    SwitchPreference(
        title = title,
        summary = subtitle,
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        enabled = enabled,
        insideMargin = PaddingValues(vertical = 12.dp),
    )
}

@Composable
internal fun SettingsToggleTile(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    shape: Shape = nbGroupedTileShape(0, 1),
    leadingIcon: ImageVector? = null,
    enabled: Boolean = true,
) {
    WallpaperSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = if (LocalSettingsGroupWallpaper.current) Color.Transparent else MiuixTheme.colorScheme.surfaceContainer,
    ) {
        SwitchPreference(
            title = title,
            summary = subtitle,
            checked = checked,
            onCheckedChange = onCheckedChange,
            startAction = leadingIcon?.let { image ->
                @Composable {
                    Icon(
                        imageVector = image,
                        contentDescription = null,
                        tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
                        modifier = Modifier.size(24.dp),
                    )
                }
            },
            enabled = enabled,
        )
    }
}

@Composable
internal fun SettingsRadioTile(
    title: String,
    subtitle: String? = null,
    selected: Boolean,
    onClick: () -> Unit,
    shape: Shape = nbGroupedTileShape(0, 1),
    leadingContent: (@Composable () -> Unit)? = null,
) {
    WallpaperSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = if (LocalSettingsGroupWallpaper.current) Color.Transparent else MiuixTheme.colorScheme.surfaceContainer,
    ) {
        RadioButtonPreference(
            title = title,
            summary = subtitle,
            selected = selected,
            onClick = onClick,
            startAction = leadingContent,
            radioButtonLocation = RadioButtonLocation.End,
        )
    }
}

@Composable
internal fun SettingsStatusToastEffect(
    message: String?,
    isError: Boolean = false,
    onShown: (() -> Unit)? = null,
) {
    val showMessage = LocalReaderMessage.current
    LaunchedEffect(message, isError) {
        val text = message?.trim().orEmpty()
        if (text.isNotEmpty()) {
            showMessage(text, isError)
            onShown?.invoke()
        }
    }
}

internal fun formatByteSize(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.getDefault(), "%.0f KB", kb.coerceAtLeast(1.0))
    val mb = kb / 1024.0
    if (mb < 1024.0) return String.format(Locale.getDefault(), "%.1f MB", mb)
    val gb = mb / 1024.0
    return String.format(Locale.getDefault(), "%.2f GB", gb)
}

private val RELATIVE_DATE_FMT: java.time.format.DateTimeFormatter = java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")

internal fun formatRelativeTime(timestamp: Long): String {
    if (timestamp <= 0L) return "Chưa đồng bộ"
    val diffMin = ((System.currentTimeMillis() - timestamp) / 60_000L).coerceAtLeast(0L)
    if (diffMin < 1L) return "Vừa xong"
    if (diffMin < 60L) return "$diffMin phút trước"
    val diffHours = diffMin / 60L
    if (diffHours < 24L) return "$diffHours giờ trước"
    return java.time.Instant.ofEpochMilli(timestamp).atZone(java.time.ZoneId.systemDefault()).format(RELATIVE_DATE_FMT)
}
