package com.novel.book.app.presentation.screens

import com.novel.book.app.presentation.LocalReaderMessage
import com.novel.book.app.presentation.components.wallpaperSurfaceColor
import com.novel.book.app.presentation.components.WallpaperSurface
import com.novel.book.app.presentation.components.LocalReaderWallpaper
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.novel.book.app.model.StoryCategory
import com.novel.book.app.model.BackPreviewStyle
import com.novel.book.app.model.GoogleProfile
import com.novel.book.app.model.Tab
import com.novel.book.app.presentation.ReaderGlassHeaderButton
import com.novel.book.app.presentation.ReaderPageBackdrop
import com.novel.book.app.presentation.components.abouteffect.BgEffectBackground
import com.novel.book.app.presentation.ReaderOverflowMenu
import com.novel.book.app.presentation.ReaderTopAppBar
import com.novel.book.app.presentation.readerTopNavigationHeight
import com.novel.book.app.presentation.LocalBottomBarInset
import com.novel.book.app.presentation.PlayerViewModel
import com.novel.book.app.presentation.UiState
import com.novel.book.app.engine.sources.TitleMatcher
import com.novel.book.app.presentation.components.ReaderIcons
import com.novel.book.app.presentation.components.ReaderMenuAction
import com.novel.book.app.presentation.components.ReaderPageGutter
import com.novel.book.app.presentation.components.noGrayClick
import com.novel.book.app.presentation.SETTINGS_HOME_ROUTE
import com.novel.book.app.presentation.consumePendingSettingsRoute
import com.novel.book.app.presentation.openSettingsRoute
import com.novel.book.app.presentation.motion.rememberHaptics
import com.novel.book.app.presentation.updateLocalProfile
import java.io.File
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import com.novel.book.app.presentation.components.WallpaperCard as Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.InputField
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SearchBar
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.RadioButtonLocation
import top.yukonga.miuix.kmp.preference.RadioButtonPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.novel.book.app.presentation.ReaderDialog

internal val SettingsOuterPadding = ReaderPageGutter
internal val LocalSettingsHeaderInset = staticCompositionLocalOf { 0.dp }
private val LocalSettingsGroupWallpaper = staticCompositionLocalOf { false }
internal val SettingsCardPadding = 16.dp

internal object SettingsRoute {
    const val SEARCH = "settings_search"
    const val QUICK_START = "quick_start"
    const val ACCOUNT = "account"
    const val APPEARANCE = "appearance"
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
    const val UPDATE = "update"
    const val ABOUT = "about"
    const val FEEDBACK = "feedback"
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
                "Chủ đề, màu sắc, hiệu ứng",
            ),
            SettingsCategory(
                SettingsRoute.READER_VOICE,
                "Trình đọc & giọng AI",
                "Cỡ chữ lời truyện, giọng đọc và phát âm",
            ),
            SettingsCategory(
                SettingsRoute.STATS,
                "Thống kê",
                "Số chương đã đọc, đã nghe và thời gian nghe",
            ),
        ),
    ),
    SettingsCategoryGroup(
        title = "Dữ liệu",
        items = listOf(
            SettingsCategory(
                SettingsRoute.STORAGE,
                "Lưu trữ",
                "Ngoại tuyến, bộ nhớ đệm, Google Drive",
            ),
            SettingsCategory(
                SettingsRoute.BACKUP,
                "Đồng bộ & sao lưu",
                "Sao lưu & khôi phục Google Drive",
            ),
        ),
    ),
    SettingsCategoryGroup(
        title = "Kết nối và tiện ích",
        items = listOf(
            SettingsCategory(
                SettingsRoute.BROWSER,
                "Trình duyệt & kết nối",
                "Chặn quảng cáo, DNS, WARP",
            ),
            SettingsCategory(
                SettingsRoute.EXTENSIONS,
                "Tiện ích mở rộng",
                "Kho extension truyện chữ NovelBook",
            ),
        ),
    ),
    SettingsCategoryGroup(
        title = "Thông tin",
        items = listOf(
            SettingsCategory(
                SettingsRoute.QUICK_START,
                "Bắt đầu nhanh",
                "Chọn cách đọc, thêm nguồn truyện và nghe thử giọng",
            ),
            SettingsCategory(
                SettingsRoute.UPDATE,
                "Cập nhật ứng dụng",
                "Kiểm tra và cài đặt phiên bản mới",
            ),
            SettingsCategory(
                SettingsRoute.ABOUT,
                "Giới thiệu",
                "Phiên bản, tính năng và ghi công",
            ),
            SettingsCategory(
                SettingsRoute.FEEDBACK,
                "Báo lỗi & góp ý",
                "Báo sự cố hoặc đề xuất tính năng",
            ),
        ),
    ),
)

private val settingsSearchEntries = SETTINGS_CATEGORY_GROUPS.flatMap { it.items } + listOf(
    SettingsCategory(SettingsRoute.ACCOUNT, "Tài khoản", "Hồ sơ, Google, đăng nhập và đồng bộ"),
    SettingsCategory(SettingsRoute.APPEARANCE_WALLPAPER, "Hình nền ứng dụng", "Ảnh nền, nền động, độ mờ và độ đục của thẻ"),
    SettingsCategory(SettingsRoute.APPEARANCE_ICON, "Biểu tượng ứng dụng", "Đổi icon trên màn hình chính"),
    SettingsCategory(SettingsRoute.APPEARANCE_FONT, "Phông chữ", "Phông hệ thống, font có sẵn và nhập tệp TTF hoặc OTF"),
    SettingsCategory(SettingsRoute.APPEARANCE_LAYOUT, "Bố cục & hiển thị", "Bo góc bìa, kiểu giao diện"),
    SettingsCategory(SettingsRoute.APPEARANCE_LAYOUT_DOCK, "Kiểu Mini Player", "Thanh phát thu nhỏ"),
    SettingsCategory(SettingsRoute.APPEARANCE_LAYOUT_PLAYER, "Kiểu Player", "Trình phát toàn màn hình và đĩa than"),
    SettingsCategory(SettingsRoute.VOICE_MODELS, "Quản lý mô hình", "Tải giọng AI ngoại tuyến"),
    SettingsCategory(SettingsRoute.VOICE_API, "Giọng tiện ích & nghe thử", "Tìm kiếm, nghe thử giọng tiện ích và hệ thống"),
    SettingsCategory(SettingsRoute.PRONUNCIATION, "Quy tắc phát âm", "Từ điển và cách đọc"),
)

private val settingsSearchKeywords = mapOf(
    SettingsRoute.APPEARANCE to "sáng tối amoled monet màu động blur kính rung phản hồi cử chỉ vuốt chéo trục aosp",
    SettingsRoute.READER_VOICE to "karaoke tts cỡ chữ tốc độ đọc giọng nói",
    SettingsRoute.BROWSER to "cookies webview quảng cáo mạng lịch sử trình duyệt clipboard tự dán link hộp thoại dán liên kết sao chép",
    SettingsRoute.BACKUP to "json google drive xuất nhập dữ liệu",
    SettingsRoute.EXTENSIONS to "extension plugin nguồn truyện kho tiện ích zip",
    SettingsRoute.UPDATE to "ota apk phiên bản nâng cấp",
)

private fun parentRoute(route: String?): String? = when (route) {
    SettingsRoute.APPEARANCE_LAYOUT_DOCK,
    SettingsRoute.APPEARANCE_LAYOUT_PLAYER -> SettingsRoute.APPEARANCE_LAYOUT
    SettingsRoute.APPEARANCE_FONT,
    SettingsRoute.APPEARANCE_ICON,
    SettingsRoute.APPEARANCE_WALLPAPER,
    SettingsRoute.APPEARANCE_LAYOUT -> SettingsRoute.APPEARANCE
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
    SettingsRoute.UPDATE -> "Cập nhật ứng dụng"
    SettingsRoute.ABOUT -> "Giới thiệu"
    SettingsRoute.FEEDBACK -> "Báo lỗi & góp ý"
    else -> "Cài đặt"
}

@Composable
internal fun SettingsScreen(
    vm: PlayerViewModel,
    ui: UiState,
    selectedRoute: MutableState<String?>,
    standaloneRoot: String? = null,
) {
    val cs = MiuixTheme.colorScheme
    val context = LocalContext.current
    val haptics = rememberHaptics()

    var selectedId by selectedRoute
    var pronMenuOpen by remember { mutableStateOf(false) }
    var pronFeedback by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    var profilePopupOpen by remember { mutableStateOf(false) }

    val settingsSelected = ui.currentTab == Tab.SETTINGS
    LaunchedEffect(settingsSelected, ui.pendingSettingsRoute) {
        val pending = ui.pendingSettingsRoute
        if (standaloneRoot != null) return@LaunchedEffect
        if (!settingsSelected) {
            selectedId = null
            pronMenuOpen = false
            profilePopupOpen = false
        } else if (!pending.isNullOrBlank()) {
            selectedId = pending.takeUnless { it == SETTINGS_HOME_ROUTE }
            vm.consumePendingSettingsRoute()
        }
    }

    val navigationActive = if (standaloneRoot != null) {
        ui.standaloneSettingsRoute == standaloneRoot
    } else {
        settingsSelected && ui.standaloneSettingsRoute == null && !ui.isPlayerOpen && !ui.storyDetail.isOpen
    }
    val canNavigate = navigationActive && ui.sheet == null && !ui.pasteOpen && ui.novelbook.exploreExt == null
    val routes = remember(selectedId, standaloneRoot) {
        val parents = generateSequence(selectedId, ::parentRoute)
        listOf(standaloneRoot) + if (standaloneRoot == null) {
            parents.toList().asReversed()
        } else {
            parents.takeWhile { it != standaloneRoot }.toList().asReversed()
        }
    }

    val navigateTo: (String) -> Unit = { nextId ->
        if (canNavigate && selectedId != nextId) {
            haptics.tap()
            pronMenuOpen = false
            if (nextId == SettingsRoute.QUICK_START) vm.openSettingsRoute(nextId)
            else selectedId = nextId
        }
    }

    val navigateBack: () -> Unit = {
        if (canNavigate) {
            haptics.back()
            pronMenuOpen = false
            if (selectedId == standaloneRoot) {
                vm.goBack()
            } else {
                selectedId = routes.getOrNull(routes.lastIndex - 1)
            }
        }
    }

    val pageCanGoBack = canNavigate && selectedId != standaloneRoot && !pronMenuOpen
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
            routes = routes,
            previewStyle = ui.backPreviewStyle,
            appearance = ui.miuixAppearance,
            backEnabled = pageCanGoBack,
            background = wallpaperSurfaceColor(cs.surface),
            modifier = Modifier.fillMaxSize().clipToBounds(),
            onBack = navigateBack,
        ) { route ->
            if (route == SettingsRoute.EXTENSIONS) {
                SettingsExtensionsPage(vm, ui, onBack = navigateBack)
                return@SettingsNavigationHost
            }
            if (route == SettingsRoute.QUICK_START) {
                CompositionLocalProvider(LocalReaderWallpaper provides null) {
                    QuickStartPage(vm, ui, onClose = navigateBack)
                }
                return@SettingsNavigationHost
            }
            val aboutListState = if (route == SettingsRoute.ABOUT) rememberLazyListState() else null
            var listeningMetric by rememberSaveable { mutableStateOf(ListeningMetric.CHAPTERS) }
            var statsCategory by rememberSaveable { mutableStateOf(StoryCategory.TEXT) }
            val comicStats = statsCategory == StoryCategory.COMICS
            val showColorfulBg = route == SettingsRoute.ABOUT || route == SettingsRoute.UPDATE
            val settingsVisible = !ui.isPlayerOpen && !ui.storyDetail.isOpen &&
                (standaloneRoot != null || ui.currentTab == Tab.SETTINGS)
            SettingsPageFrame(
                title = if (aboutListState != null && !aboutListState.canScrollBackward) "" else routeTitle(route),
                containerColor = cs.surface,
                colorfulBackground = showColorfulBg && LocalReaderWallpaper.current?.background == null,
                animateBackground = showColorfulBg && ui.smoothAnimations && settingsVisible,
                onBack = if (route != null) navigateBack else null,
                navigationEnabled = canNavigate,
                expandable = route == null || route == SettingsRoute.APPEARANCE ||
                    route == SettingsRoute.VOICE_API || route == SettingsRoute.STATS || route == SettingsRoute.UPDATE,
                actions = {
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
            ) {
                when (route) {
                    null -> SettingsRootPage(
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
                        onOpenLayout = { navigateTo(SettingsRoute.APPEARANCE_LAYOUT) },
                        onOpenFont = { navigateTo(SettingsRoute.APPEARANCE_FONT) },
                        onOpenIcon = { navigateTo(SettingsRoute.APPEARANCE_ICON) },
                        onOpenWallpaper = if (LocalReaderWallpaper.current != null) {
                            { navigateTo(SettingsRoute.APPEARANCE_WALLPAPER) }
                        } else null,
                    )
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
                    SettingsRoute.VOICE_MODELS -> VoiceManagerPage(vm, ui)
                    SettingsRoute.VOICE_API -> SettingsVoiceApiPage(vm, ui)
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
                    SettingsRoute.STORAGE -> SettingsStoragePage(vm, ui, onOpenVoiceModels = {
                        navigateTo(SettingsRoute.VOICE_MODELS)
                    })
                    SettingsRoute.BACKUP -> SettingsBackupPage(vm, ui, onManageAccount = {
                        navigateTo(SettingsRoute.ACCOUNT)
                    })
                    SettingsRoute.BROWSER -> SettingsBrowserPage(vm, ui)
                    SettingsRoute.UPDATE -> SettingsUpdatePage()
                    SettingsRoute.ABOUT -> SettingsAboutPage(checkNotNull(aboutListState))
                    SettingsRoute.FEEDBACK -> SettingsFeedbackPage()
                    else -> Unit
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
    content: @Composable BoxScope.() -> Unit,
) {
    val topNavigationHeight = readerTopNavigationHeight()
    val scrollBehavior = MiuixScrollBehavior()
    val scrollState = scrollBehavior.state
    val headerScroll = remember(scrollBehavior, expandable) {
        val miuixScroll = scrollBehavior.nestedScrollConnection
        object : NestedScrollConnection by miuixScroll {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (expandable && available.y > 0f && scrollState.heightOffset < 0f) {
                    val oldOffset = scrollState.heightOffset
                    scrollState.heightOffset += available.y
                    return Offset(0f, scrollState.heightOffset - oldOffset)
                }
                return miuixScroll.onPreScroll(available, source)
            }
        }
    }
    ReaderPageBackdrop(captureHeader = false) { backdropModifier ->
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = wallpaperSurfaceColor(containerColor),
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                ReaderTopAppBar(
                    title = title,
                    hideTitleWithTopNavigation = true,
                    expandable = expandable,
                    color = containerColor,
                    scrollBehavior = scrollBehavior,
                    navigationIcon = {
                        if (onBack != null) {
                            ReaderGlassHeaderButton(onClick = onBack, enabled = navigationEnabled) {
                                Icon(ReaderIcons.Back, "Quay lại")
                            }
                        }
                    },
                    actions = actions,
                )
            },
        ) { padding ->
            Box(Modifier.fillMaxSize().then(backdropModifier)) {
                if (colorfulBackground) {
                    BgEffectBackground(
                        modifier = Modifier.matchParentSize(),
                        dynamicBackground = animateBackground,
                        isFullSize = true,
                    ) {}
                }
                val contentInsets = object : PaddingValues by padding {
                    override fun calculateTopPadding() = maxOf(padding.calculateTopPadding(), topNavigationHeight)
                }
                Box(
                    Modifier.fillMaxSize()
                        .nestedScroll(headerScroll)
                        .padding(contentInsets),
                    content = content,
                )
            }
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
    profile: GoogleProfile,
    onEditProfile: () -> Unit,
    onNavigate: (String) -> Unit,
) {
    val updateTag = LocalAppUpdateState.current.update?.tag
    var query by rememberSaveable { mutableStateOf("") }
    var searchActive by remember { mutableStateOf(false) }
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
        searchActive = false
        query = ""
    }
    LazyColumn(
        state = rememberLazyListState(),
        modifier = Modifier.fillMaxSize().imePadding(),
        contentPadding = PaddingValues(
            start = SettingsOuterPadding,
            top = LocalSettingsHeaderInset.current + 4.dp,
            end = SettingsOuterPadding,
            bottom = 28.dp + LocalBottomBarInset.current,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(key = "root_settings_search") {
            SettingsSearchEntry(
                query = query,
                expanded = searchActive,
                onQueryChange = { query = it },
                onActivate = { searchActive = true },
                onCancel = closeSearch,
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
        SETTINGS_CATEGORY_GROUPS.forEach { group ->
            item(key = "group_${group.title}") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    SettingsSubHeader(group.title)
                    SettingsPreferenceGroup {
                        group.items.forEachIndexed { index, category ->
                            if (index > 0) {
                                HorizontalDivider(Modifier.padding(start = 66.dp, end = 16.dp))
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
        }
    }
}

@Composable
private fun SettingsSearchEntry(
    query: String,
    expanded: Boolean,
    onQueryChange: (String) -> Unit,
    onActivate: () -> Unit,
    onCancel: () -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val keyboard = LocalSoftwareKeyboardController.current
    SearchBar(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = DpSize.Zero,
        expanded = expanded,
        onExpandedChange = { if (it) onActivate() else onCancel() },
        inputField = {
            InputField(
                query = query,
                onQueryChange = onQueryChange,
                onSearch = { keyboard?.hide() },
                expanded = expanded,
                onExpandedChange = { if (it) onActivate() else onCancel() },
                modifier = Modifier.fillMaxWidth().border(
                    0.75.dp,
                    if (focused) colors.primary.copy(alpha = 0.55f) else colors.dividerLine,
                    CircleShape,
                ),
                label = "Tìm kiếm cài đặt",
                color = colors.surfaceContainer,
                interactionSource = interaction,
                leadingIcon = {
                    Box(Modifier.padding(start = 16.dp, end = 10.dp).height(46.dp), contentAlignment = Alignment.Center) {
                        Icon(ReaderIcons.Search, null, Modifier.size(23.dp), tint = colors.onSurfaceVariantSummary)
                    }
                },
            )
        },
        outsideEndAction = {
            TextButton(
                text = "Hủy",
                onClick = onCancel,
                modifier = Modifier.padding(start = 8.dp),
                colors = ButtonDefaults.textButtonColors(color = Color.Transparent, textColor = colors.primary),
            )
        },
    ) {}
}

@Composable
private fun SettingsCategoryIcon(route: String) {
    val (icon, accent) = when (route) {
        SettingsRoute.APPEARANCE -> ReaderIcons.Theme to Color(0xFFAB2971)
        SettingsRoute.READER_VOICE -> ReaderIcons.Earphones to Color(0xFF6549BD)
        SettingsRoute.STATS -> ReaderIcons.DigitalStatistics to Color(0xFF9B590B)
        SettingsRoute.STORAGE -> ReaderIcons.Folder to Color(0xFF9A6513)
        SettingsRoute.BACKUP -> ReaderIcons.Backup to Color(0xFF187760)
        SettingsRoute.BROWSER -> ReaderIcons.Compass to Color(0xFF2262B9)
        SettingsRoute.EXTENSIONS -> ReaderIcons.ThirdPartyAppsData to Color(0xFF10757E)
        SettingsRoute.QUICK_START -> ReaderIcons.Book to Color(0xFF6549BD)
        SettingsRoute.UPDATE -> ReaderIcons.Update to Color(0xFF3959B8)
        SettingsRoute.FEEDBACK -> ReaderIcons.Notes to Color(0xFF187760)
        else -> ReaderIcons.Info to Color(0xFF2262B9)
    }
    val colors = MiuixTheme.colorScheme
    val dark = colors.surface.luminance() < 0.5f
    val ink = if (dark) lerp(accent, Color.White, 0.45f) else accent
    val shape = RoundedCornerShape(11.dp)
    Box(
        modifier = Modifier.size(36.dp)
            .background(lerp(colors.surfaceContainer, ink, if (dark) 0.16f else 0.07f), shape)
            .border(0.5.dp, ink.copy(alpha = 0.18f), shape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, Modifier.size(19.dp), tint = ink)
    }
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
            summary = "Hồ sơ và quản lý tài khoản",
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
                colors = ButtonDefaults.buttonColorsPrimary(),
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
                    colors = ButtonDefaults.textButtonColors(textColor = cs.primary),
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
        CompositionLocalProvider(LocalSettingsGroupWallpaper provides (LocalReaderWallpaper.current?.background != null)) {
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
