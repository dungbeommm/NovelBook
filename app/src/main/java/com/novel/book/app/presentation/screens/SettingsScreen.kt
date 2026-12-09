package com.novel.book.app.presentation.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.novel.book.app.model.BackPreviewStyle
import com.novel.book.app.model.GoogleProfile
import com.novel.book.app.model.Tab
import com.novel.book.app.presentation.ReaderGlassHeaderButton
import com.novel.book.app.presentation.ReaderPageBackdrop
import com.novel.book.app.presentation.ReaderOverflowMenu
import com.novel.book.app.presentation.ReaderTopAppBar
import com.novel.book.app.presentation.hasReaderTopNavigation
import com.novel.book.app.presentation.LocalBottomBarInset
import com.novel.book.app.presentation.PlayerViewModel
import com.novel.book.app.presentation.UiState
import com.novel.book.app.presentation.clearAudioAndCoverCache
import com.novel.book.app.presentation.clearBrowserPrivacyData
import com.novel.book.app.presentation.components.ReaderDivider
import com.novel.book.app.presentation.components.ReaderSearchField
import com.novel.book.app.engine.sources.TitleMatcher
import com.novel.book.app.presentation.components.ReaderIcons
import com.novel.book.app.presentation.components.ReaderMenuAction
import com.novel.book.app.presentation.components.ReaderPageGutter
import com.novel.book.app.presentation.components.noGrayClick
import com.novel.book.app.presentation.SETTINGS_HOME_ROUTE
import com.novel.book.app.presentation.consumePendingSettingsRoute
import com.novel.book.app.presentation.motion.rememberHaptics
import com.novel.book.app.presentation.resetReadingPreferencesToDefault
import com.novel.book.app.presentation.theme.LocalUiStyleConfig
import com.novel.book.app.presentation.updateLocalProfile
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.novel.book.app.presentation.components.readerDestructiveTextButtonColors
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.RadioButtonLocation
import top.yukonga.miuix.kmp.preference.RadioButtonPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import com.novel.book.app.presentation.ReaderDialog

internal val SettingsOuterPadding = ReaderPageGutter
internal val LocalSettingsHeaderInset = staticCompositionLocalOf { 0.dp }
internal val SettingsCardPadding = 16.dp

internal object SettingsRoute {
    const val SEARCH = "settings_search"
    const val ACCOUNT = "account"
    const val APPEARANCE = "appearance"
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
    const val ABOUT = "about"
    const val FEEDBACK = "feedback"
}

private data class SettingsCategory(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
)

private data class SettingsCategoryGroup(
    val title: String,
    val items: List<SettingsCategory>,
)

private val SETTINGS_CATEGORY_GROUPS = listOf(
    SettingsCategoryGroup(
        title = "Đọc & nghe",
        items = listOf(
            SettingsCategory(
                SettingsRoute.APPEARANCE,
                "Giao diện",
                "Chủ đề, màu sắc, hiệu ứng",
                ReaderIcons.Theme,
            ),
            SettingsCategory(
                SettingsRoute.READER_VOICE,
                "Trình đọc & giọng AI",
                "Phông chữ, giọng đọc và phát âm",
                ReaderIcons.Read,
            ),
            SettingsCategory(
                SettingsRoute.STATS,
                "Thống kê",
                "Thời gian đọc, tiến độ, chuỗi ngày",
                ReaderIcons.DigitalStatistics,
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
                ReaderIcons.AllSdCardData,
            ),
            SettingsCategory(
                SettingsRoute.BACKUP,
                "Đồng bộ & sao lưu",
                "Sao lưu & khôi phục Google Drive",
                ReaderIcons.Backup,
            ),
        ),
    ),
    SettingsCategoryGroup(
        title = "Hệ thống",
        items = listOf(
            SettingsCategory(
                SettingsRoute.BROWSER,
                "Trình duyệt & kết nối",
                "Chặn quảng cáo, DNS, WARP",
                ReaderIcons.HtmlViewer,
            ),
            SettingsCategory(
                SettingsRoute.EXTENSIONS,
                "Tiện ích mở rộng",
                "Kho extension truyện chữ NovelBook",
                ReaderIcons.ThirdPartyAppsData,
            ),
        ),
    ),
    SettingsCategoryGroup(
        title = "Thông tin",
        items = listOf(
            SettingsCategory(
                SettingsRoute.ABOUT,
                "Giới thiệu",
                "Phiên bản, tính năng và ghi công",
                ReaderIcons.Info,
            ),
            SettingsCategory(
                SettingsRoute.FEEDBACK,
                "Báo lỗi & góp ý",
                "Báo sự cố hoặc đề xuất tính năng",
                ReaderIcons.Notes,
            ),
        ),
    ),
)

private val settingsSearchEntries = SETTINGS_CATEGORY_GROUPS.flatMap { it.items } + listOf(
    SettingsCategory(SettingsRoute.ACCOUNT, "Tài khoản", "Hồ sơ, Google, đăng nhập và đồng bộ", ReaderIcons.Profile),
    SettingsCategory(SettingsRoute.APPEARANCE_LAYOUT, "Bố cục & hiển thị", "Bo góc bìa, kiểu giao diện", ReaderIcons.Theme),
    SettingsCategory(SettingsRoute.APPEARANCE_LAYOUT_DOCK, "Kiểu Mini Player", "Thanh phát thu nhỏ", ReaderIcons.Play),
    SettingsCategory(SettingsRoute.APPEARANCE_LAYOUT_PLAYER, "Kiểu Player", "Trình phát toàn màn hình và đĩa than", ReaderIcons.Play),
    SettingsCategory(SettingsRoute.VOICE_MODELS, "Quản lý mô hình", "Tải giọng AI ngoại tuyến", ReaderIcons.Download),
    SettingsCategory(SettingsRoute.VOICE_API, "Giọng API", "Nghe thử, Gemini, Google TTS, Edge, CapCut và Zalo", ReaderIcons.Mic),
    SettingsCategory(SettingsRoute.PRONUNCIATION, "Quy tắc phát âm", "Từ điển và cách đọc", ReaderIcons.Notes),
)

private val settingsSearchKeywords = mapOf(
    SettingsRoute.APPEARANCE to "sáng tối amoled monet màu động blur kính rung phản hồi cử chỉ vuốt chéo trục aosp",
    SettingsRoute.READER_VOICE to "karaoke tts phông chữ tốc độ đọc giọng nói",
    SettingsRoute.BROWSER to "cookies webview quảng cáo mạng lịch sử trình duyệt",
    SettingsRoute.BACKUP to "json google drive xuất nhập dữ liệu",
    SettingsRoute.EXTENSIONS to "extension plugin nguồn truyện kho tiện ích zip",
)

private fun parentRoute(route: String?): String? = when (route) {
    SettingsRoute.APPEARANCE_LAYOUT_DOCK,
    SettingsRoute.APPEARANCE_LAYOUT_PLAYER -> SettingsRoute.APPEARANCE_LAYOUT
    SettingsRoute.APPEARANCE_LAYOUT -> SettingsRoute.APPEARANCE
    SettingsRoute.VOICE_MODELS,
    SettingsRoute.VOICE_API,
    SettingsRoute.PRONUNCIATION -> SettingsRoute.READER_VOICE
    else -> null
}

private fun routeTitle(route: String?): String = when (route) {
    null -> "Cài đặt"
    SettingsRoute.SEARCH -> "Tìm cài đặt"
    SettingsRoute.ACCOUNT -> "Tài khoản"
    SettingsRoute.APPEARANCE -> "Giao diện"
    SettingsRoute.APPEARANCE_LAYOUT -> "Bố cục & hiển thị"
    SettingsRoute.APPEARANCE_LAYOUT_DOCK -> "Kiểu Mini Player"
    SettingsRoute.APPEARANCE_LAYOUT_PLAYER -> "Kiểu Player"
    SettingsRoute.READER_VOICE -> "Trình đọc & giọng AI"
    SettingsRoute.VOICE_MODELS -> "Quản lý mô hình"
    SettingsRoute.VOICE_API -> "Giọng API"
    SettingsRoute.PRONUNCIATION -> "Quy tắc phát âm"
    SettingsRoute.STATS -> "Thống kê"
    SettingsRoute.STORAGE -> "Lưu trữ"
    SettingsRoute.BACKUP -> "Đồng bộ & sao lưu"
    SettingsRoute.BROWSER -> "Trình duyệt & kết nối"
    SettingsRoute.EXTENSIONS -> "Tiện ích mở rộng"
    SettingsRoute.ABOUT -> "Giới thiệu"
    SettingsRoute.FEEDBACK -> "Báo lỗi & góp ý"
    else -> "Cài đặt"
}

@Composable
fun SettingsScreen(vm: PlayerViewModel, ui: UiState, onSubpageChanged: (Boolean) -> Unit = {}) {
    val cs = MiuixTheme.colorScheme
    val context = LocalContext.current
    val haptics = rememberHaptics()

    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(selectedId) { onSubpageChanged(selectedId != null) }
    var pronMenuOpen by remember { mutableStateOf(false) }
    var pronFeedback by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    var confirmResetAll by remember { mutableStateOf(false) }
    var profilePopupOpen by remember { mutableStateOf(false) }
    var rootResetStatus by remember { mutableStateOf<String?>(null) }

    val settingsSelected = ui.currentTab == Tab.SETTINGS
    LaunchedEffect(settingsSelected, ui.pendingSettingsRoute) {
        val pending = ui.pendingSettingsRoute
        if (!settingsSelected) {
            selectedId = null
            pronMenuOpen = false
            profilePopupOpen = false
        } else if (!pending.isNullOrBlank()) {
            selectedId = pending.takeUnless { it == SETTINGS_HOME_ROUTE }
            vm.consumePendingSettingsRoute()
        }
    }

    val navigationActive = settingsSelected && !ui.isPlayerOpen && ui.sheet == null &&
        !ui.pasteOpen && !ui.storyDetail.isOpen && ui.novelbook.exploreExt == null
    val routes = remember(selectedId) {
        listOf<String?>(null) + generateSequence(selectedId, ::parentRoute).toList().asReversed()
    }

    val navigateTo: (String) -> Unit = { nextId ->
        if (navigationActive && selectedId != nextId) {
            haptics.tap()
            pronMenuOpen = false
            selectedId = nextId
        }
    }

    val navigateBack: () -> Unit = {
        if (navigationActive) {
            haptics.back()
            pronMenuOpen = false
            if (selectedId == null) {
                vm.goBack()
            } else {
                selectedId = parentRoute(selectedId)
            }
        }
    }

    val pageCanGoBack = navigationActive && selectedId != null && !pronMenuOpen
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
            .background(cs.surface),
    ) {
        SettingsNavigationHost(
            routes = routes,
            previewStyle = ui.backPreviewStyle,
            appearance = ui.miuixAppearance,
            backEnabled = pageCanGoBack,
            background = cs.surface,
            modifier = Modifier.fillMaxSize().clipToBounds(),
            onBack = navigateBack,
        ) { route ->
            if (route == SettingsRoute.EXTENSIONS) {
                SettingsExtensionsPage(vm, ui, onBack = navigateBack)
                return@SettingsNavigationHost
            }
            SettingsPageFrame(
                title = routeTitle(route),
                containerColor = if (route == SettingsRoute.ABOUT) aboutPageTopColor() else cs.surface,
                onBack = if (route != null) navigateBack else null,
                navigationEnabled = navigationActive,
                expandable = route == null || route == SettingsRoute.APPEARANCE || route == SettingsRoute.VOICE_API,
                actions = {
                    if (route == null) {
                        ReaderGlassHeaderButton(
                            onClick = { navigateTo(SettingsRoute.SEARCH) },
                            enabled = navigationActive,
                        ) {
                            Icon(ReaderIcons.Search, "Tìm cài đặt")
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
                },
            ) {
                when (route) {
                    null -> SettingsRootPage(
                        profile = ui.googleProfile,
                        onEditProfile = { navigateTo(SettingsRoute.ACCOUNT) },
                        onNavigate = navigateTo,
                        statusMsg = rootResetStatus,
                        onAskResetAll = { confirmResetAll = true },
                    )
                    SettingsRoute.SEARCH -> SettingsSearchPage(onNavigate = navigateTo)
                    SettingsRoute.ACCOUNT -> SettingsAccountPage(
                        vm = vm,
                        ui = ui,
                        onEditProfile = { profilePopupOpen = true },
                    )
                    SettingsRoute.APPEARANCE -> SettingsAppearancePage(
                        vm = vm,
                        ui = ui,
                        onOpenLayout = { navigateTo(SettingsRoute.APPEARANCE_LAYOUT) },
                    )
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
                    SettingsRoute.STATS -> SettingsStatsPage(vm, ui)
                    SettingsRoute.STORAGE -> SettingsStoragePage(vm, ui, onOpenVoiceModels = {
                        navigateTo(SettingsRoute.VOICE_MODELS)
                    })
                    SettingsRoute.BACKUP -> SettingsBackupPage(vm, ui)
                    SettingsRoute.BROWSER -> SettingsBrowserPage(vm, ui)
                    SettingsRoute.ABOUT -> SettingsAboutPage(vm)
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

    if (confirmResetAll) {
        ReaderDialog(
            show = true,
            title = "Xoá bộ nhớ đệm & đặt lại?",
            onDismissRequest = { confirmResetAll = false },
        ) {
            Text(
                    "Thao tác này sẽ dọn bộ nhớ đệm âm thanh, ảnh bìa, lịch sử/cookie trình duyệt " +
                        "và khôi phục các thiết lập giao diện về mặc định. Sách trong thư viện vẫn được giữ nguyên.",
                )
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            ) {
                TextButton(
                        text = "Huỷ",
                        onClick = { confirmResetAll = false },
                    )
                TextButton(
                        text = "Xác nhận",
                        onClick = {
                            confirmResetAll = false
                            vm.clearAudioAndCoverCache()
                            vm.clearBrowserPrivacyData(clearHistory = true, clearCookies = true, clearCache = true)
                            vm.resetReadingPreferencesToDefault()
                            rootResetStatus = "Đã dọn dữ liệu đệm và khôi phục cài đặt mặc định"
                        },
                        colors = readerDestructiveTextButtonColors(),
                    )
            }
        }
    }
}

@Composable
internal fun SettingsPageFrame(
    title: String,
    onBack: (() -> Unit)?,
    navigationEnabled: Boolean = true,
    expandable: Boolean = onBack == null,
    containerColor: Color = MiuixTheme.colorScheme.surface,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable BoxScope.() -> Unit,
) {
    val pinnedHeader = hasReaderTopNavigation()
    val scrollBehavior = MiuixScrollBehavior()
    val scrollState = scrollBehavior.state
    val reportOverscroll = remember(scrollState) {
        { offset: Float -> scrollState.overscrollOffset = offset }
    }
    ReaderPageBackdrop { backdropModifier ->
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = containerColor,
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
            val headerInset = padding.calculateTopPadding()
            Box(
                Modifier.fillMaxSize()
                    .then(if (pinnedHeader) Modifier.padding(top = headerInset).clipToBounds() else Modifier)
                    .nestedScroll(scrollBehavior.nestedScrollConnection)
                    .then(backdropModifier)
                    .overScrollVertical(onOffsetChanged = reportOverscroll),
            ) {
                CompositionLocalProvider(LocalSettingsHeaderInset provides if (pinnedHeader) 0.dp else headerInset) {
                    content()
                }
            }
        }
    }
}

@Composable
private fun SettingsSearchPage(onNavigate: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val results = remember(query) {
        val words = TitleMatcher.normalize(query).split(' ').filter { it.isNotEmpty() }
        settingsSearchEntries.filter { entry ->
            val searchable = TitleMatcher.normalize(
                "${entry.title} ${entry.subtitle} ${settingsSearchKeywords[entry.id].orEmpty()}",
            )
            words.all { searchable.contains(it) }
        }
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = SettingsOuterPadding,
            end = SettingsOuterPadding,
            top = LocalSettingsHeaderInset.current + 8.dp,
            bottom = 24.dp + LocalBottomBarInset.current,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "settings_query") {
            ReaderSearchField(
                query = query,
                onQueryChange = { query = it },
                label = "Tên hoặc chức năng cài đặt",
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item(key = "settings_matches") {
            SettingsPreferenceGroup {
                if (results.isEmpty()) {
                    BasicComponent(title = "Không tìm thấy cài đặt phù hợp")
                }
                results.forEachIndexed { index, entry ->
                    if (index > 0) ReaderDivider()
                    ArrowPreference(
                        title = entry.title,
                        summary = entry.subtitle,
                        startAction = {
                            Icon(entry.icon, null, Modifier.size(22.dp), tint = MiuixTheme.colorScheme.onSurfaceVariantActions)
                        },
                        onClick = { onNavigate(entry.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsRootPage(
    profile: GoogleProfile,
    onEditProfile: () -> Unit,
    onNavigate: (String) -> Unit,
    statusMsg: String?,
    onAskResetAll: () -> Unit,
) {
    val cs = MiuixTheme.colorScheme
    SettingsStatusToastEffect(message = statusMsg)
    LazyColumn(
        state = rememberLazyListState(),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = SettingsOuterPadding,
            top = LocalSettingsHeaderInset.current + 4.dp,
            end = SettingsOuterPadding,
            bottom = 28.dp + LocalBottomBarInset.current,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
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
                            if (index > 0) ReaderDivider()
                            ArrowPreference(
                                title = category.title,
                                summary = category.subtitle,
                                startAction = {
                                    Icon(
                                        imageVector = category.icon,
                                        contentDescription = null,
                                        tint = cs.onSurfaceVariantActions,
                                        modifier = Modifier.size(24.dp),
                                    )
                                },
                                onClick = { onNavigate(category.id) },
                            )
                        }
                    }
                }
            }
        }

        item(key = "root_reset") {
            Card(
                modifier = Modifier.fillMaxWidth(),
                insideMargin = PaddingValues(0.dp),
            ) {
                ArrowPreference(
                    title = "Xoá dữ liệu đệm & đặt lại",
                    summary = "Dọn cache âm thanh, trình duyệt và khôi phục giao diện gốc",
                    titleColor = BasicComponentDefaults.titleColor(cs.error),
                    startAction = {
                        Icon(ReaderIcons.Reset, null, Modifier.size(24.dp), tint = cs.error)
                    },
                    onClick = onAskResetAll,
                )
            }
        }
    }
}

// =============================================================================
@Composable
private fun SettingsProfileHeroCard(
    profile: GoogleProfile,
    onClick: () -> Unit,
) {
    val cs = MiuixTheme.colorScheme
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
                    modifier = Modifier.size(52.dp).clip(CircleShape).background(cs.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    if (profile.photoUrl.isNotBlank()) {
                        AsyncImage(
                            model = profile.photoUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(
                            imageVector = ReaderIcons.Profile,
                            contentDescription = null,
                            tint = cs.onPrimaryContainer,
                            modifier = Modifier.size(28.dp),
                        )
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
                    AsyncImage(
                        model = photoDraft,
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
        content = content,
    )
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
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = containerColor ?: if (active) cs.secondaryContainer else cs.surfaceContainer,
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
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = MiuixTheme.colorScheme.surfaceContainer,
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
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = MiuixTheme.colorScheme.surfaceContainer,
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
    val context = LocalContext.current
    LaunchedEffect(message, isError) {
        val text = message?.trim().orEmpty()
        if (text.isNotEmpty()) {
            Toast.makeText(
                context,
                text,
                if (isError) Toast.LENGTH_LONG else Toast.LENGTH_SHORT,
            ).show()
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

internal fun formatRelativeTime(timestamp: Long): String {
    if (timestamp <= 0L) return "Chưa đồng bộ"
    val diffMin = ((System.currentTimeMillis() - timestamp) / 60_000L).coerceAtLeast(0L)
    if (diffMin < 1L) return "Vừa xong"
    if (diffMin < 60L) return "$diffMin phút trước"
    val diffHours = diffMin / 60L
    if (diffHours < 24L) return "$diffHours giờ trước"
    return SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date(timestamp))
}
