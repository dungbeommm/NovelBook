package com.novel.book.app.presentation.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import com.novel.book.app.presentation.MusicExternalAction
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.disabled
import top.yukonga.miuix.kmp.squircle.squircleBorder
import com.novel.book.app.model.BackPreviewStyle
import com.novel.book.app.model.ColorMode
import com.novel.book.app.model.FrameRateMode
import com.novel.book.app.model.MIUIX_MONET
import com.novel.book.app.model.TaskbarStyle
import com.novel.book.app.model.UiTheme
import com.novel.book.app.presentation.MiuixAppearance
import com.novel.book.app.presentation.setBackPreviewStyle
import com.novel.book.app.presentation.useReaderWideLayout
import com.novel.book.app.presentation.LocalBottomBarInset
import com.novel.book.app.presentation.MiuixBackdropBlur
import com.novel.book.app.presentation.MiuixDarkStyle
import com.novel.book.app.presentation.MiuixPagerGesture
import com.novel.book.app.presentation.updateMiuixAppearance
import com.novel.book.app.presentation.PlayerViewModel
import com.novel.book.app.presentation.UiState
import com.novel.book.app.presentation.components.ReaderIcons
import com.novel.book.app.presentation.components.PlaybackOptionsPreferences
import com.novel.book.app.presentation.components.ReadingDisplayPreferences
import com.novel.book.app.presentation.MusicCover
import com.novel.book.app.presentation.melox.ImmersiveFeather
import com.novel.book.app.presentation.rememberMusicArtwork
import androidx.compose.ui.graphics.asImageBitmap
import com.novel.book.app.model.PlayerBackdropStyle
import com.novel.book.app.model.DynamicFlowColorMode
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.preference.SwitchPreference
import com.novel.book.app.presentation.components.ReaderFilterTabs
import com.novel.book.app.presentation.components.ReaderTabPager
import com.novel.book.app.presentation.components.rememberReaderTabSelection
import com.novel.book.app.presentation.motion.LocalThemeRevealState
import com.novel.book.app.presentation.motion.rememberHaptics
import com.novel.book.app.presentation.setMiuixBackdropBlur
import com.novel.book.app.presentation.setMiuixGlobalBlurEnabled
import com.novel.book.app.presentation.setMiuixDarkStyle
import com.novel.book.app.presentation.setKeepScreenAwake
import com.novel.book.app.presentation.setShowCoverProgress
import com.novel.book.app.presentation.setSmoothAnimations
import com.novel.book.app.presentation.setTaskbarStyle
import com.novel.book.app.presentation.theme.LocalUiStyleConfig
import com.novel.book.app.presentation.theme.readerThemePreviewColors
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.anim.folmeSpring
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.utils.PressFeedbackType
import com.novel.book.app.presentation.DockOrderSettings
import com.novel.book.app.presentation.components.WallpaperCard as Card
import top.yukonga.miuix.kmp.basic.Icon
import com.novel.book.app.presentation.components.PreciseSliderPreference
import com.novel.book.app.presentation.components.ReaderArrowPreference as ArrowPreference
import com.novel.book.app.presentation.ReaderDropdownPreference
import top.yukonga.miuix.kmp.theme.Colors
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeColorSpec
import top.yukonga.miuix.kmp.theme.ThemePaletteStyle

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SettingsAppearancePage(
    vm: PlayerViewModel,
    ui: UiState,
    onOpenStyle: () -> Unit,
    onNavigate: (String) -> Unit,
    onOpenFont: () -> Unit,
    onOpenIcon: () -> Unit,
    onOpenWallpaper: (() -> Unit)?,
) {
    val cs = MiuixTheme.colorScheme
    val haptics = rememberHaptics()
    val themeReveal = LocalThemeRevealState.current
    val wide = useReaderWideLayout()
    val scope = rememberCoroutineScope()

    val tabs = listOf("Màu sắc", "Kiểu & nền", "Bố cục", "Tương tác")
    val pager = rememberPagerState(pageCount = { tabs.size })
    val tabSelection = rememberReaderTabSelection(pager, ui.smoothAnimations)
    var rememberedSource by rememberSaveable { mutableStateOf(ColorMode.SYSTEM_WALLPAPER) }
    // Each group keeps its own scroll position when switching tabs.
    val colorScroll = rememberLazyListState()
    val styleScroll = rememberLazyListState()
    val layoutScroll = rememberLazyListState()
    val interactionScroll = rememberLazyListState()
    val scrollStates = listOf(colorScroll, styleScroll, layoutScroll, interactionScroll)

    // Keep the native rounded TabRow outside the scrolling content so it remains
    // accessible just below the app bar, including on wider settings pages.
    Column(
        Modifier.fillMaxSize().padding(top = LocalSettingsHeaderInset.current + 4.dp),
    ) {
        ReaderFilterTabs(
            tabs = tabs,
            selectedTabIndex = tabSelection.selectedIndex,
            onTabSelected = tabSelection.onSelect,
            modifier = Modifier.fillMaxWidth().padding(horizontal = SettingsOuterPadding),
            minWidth = 76.dp,
            maxWidth = 112.dp,
        )
        Spacer(Modifier.height(12.dp))
        ReaderTabPager(
            pager = pager,
            selection = tabSelection,
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) { selectedTab ->
            LazyColumn(
                state = scrollStates[selectedTab],
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = SettingsOuterPadding,
                    end = SettingsOuterPadding,
                    bottom = 28.dp + LocalBottomBarInset.current,
                ),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                when (selectedTab) {
                    0 -> {
                        item("appearance_theme") {
                            var origin by remember { mutableStateOf(Offset.Zero) }
                            val changeTheme: (UiTheme) -> Unit = { theme ->
                                if (ui.uiTheme != theme) {
                                    if (themeReveal == null) vm.setUiTheme(theme)
                                    else scope.launch {
                                        themeReveal.reveal(origin, cs.surface, smooth = ui.smoothAnimations) {
                                            vm.setUiTheme(theme)
                                        }
                                    }
                                }
                            }
                            val dark = LocalUiStyleConfig.current.isDark
                            val useMonet = ui.colorMode != ColorMode.MIUIX_DEFAULT
                            val darkStyle = ui.miuixAppearance.darkStyle
                            val lightPreview = if (useMonet) readerThemePreviewColors(dark = false, colorMode = ui.colorMode) else null
                            val darkPreview = if (useMonet || ui.amoledDark) {
                                readerThemePreviewColors(dark = true, colorMode = ui.colorMode)
                            } else null
                            val previews: @Composable () -> Unit = {
                                Row(
                                    Modifier.fillMaxWidth().onGloballyPositioned { origin = it.boundsInWindow().center },
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    ThemeModePreview(
                                        "Chế độ sáng", false, wide, darkStyle, lightPreview, !dark,
                                        onClick = { changeTheme(UiTheme.LIGHT) }, modifier = Modifier.weight(1f),
                                    )
                                    ThemeModePreview(
                                        "Chế độ tối", true, wide, darkStyle, darkPreview, dark,
                                        onClick = { changeTheme(UiTheme.DARK) }, modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                            val systemOptions: @Composable () -> Unit = {
                                Card(Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                                    SwitchPreference(
                                        title = "Theo hệ thống",
                                        checked = ui.uiTheme == UiTheme.SYSTEM,
                                        onCheckedChange = { follow ->
                                            changeTheme(if (follow) UiTheme.SYSTEM else if (dark) UiTheme.DARK else UiTheme.LIGHT)
                                        },
                                    )
                                    ReaderDropdownPreference(
                                        title = "Kiểu nền tối",
                                        summary = "Áp dụng khi giao diện dùng chế độ tối",
                                        items = MiuixDarkStyle.entries.map { it.label } + "Đen tuyền AMOLED",
                                        selectedIndex = if (ui.amoledDark) MiuixDarkStyle.entries.size else ui.miuixAppearance.darkStyle.ordinal,
                                        onSelectedIndexChange = { vm.setMiuixDarkStyle(MiuixDarkStyle.entries.getOrNull(it)) },
                                    )
                                }
                            }
                            BoxWithConstraints(Modifier.fillMaxWidth()) {
                                if (wide && maxWidth >= 560.dp) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                        Column(Modifier.weight(0.58f)) { previews() }
                                        Column(Modifier.weight(0.42f)) { systemOptions() }
                                    }
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                        previews()
                                        systemOptions()
                                    }
                                }
                            }
                        }

                        item("appearance_monet") {
                            val sources = listOf(
                                ColorMode.SYSTEM_WALLPAPER to "Hình nền hệ thống",
                                ColorMode.CUSTOM_SEED to "Màu tự chọn",
                                ColorMode.COVER_ART to "Ảnh bìa đang nghe",
                            )
                            val monetEnabled = ui.colorMode != ColorMode.MIUIX_DEFAULT
                            Column {
                                SettingsSubHeader("Màu động")
                                Card(Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                                    SwitchPreference(
                                        title = "Màu động Monet",
                                        checked = monetEnabled,
                                        onCheckedChange = { enabled ->
                                            if (!enabled) rememberedSource = ui.colorMode
                                            vm.setColorMode(if (enabled) rememberedSource else ColorMode.MIUIX_DEFAULT)
                                        },
                                    )
                                    if (monetEnabled) {
                                        ReaderDropdownPreference(
                                            title = "Nguồn màu",
                                            items = sources.map { it.second },
                                            selectedIndex = sources.indexOfFirst { it.first == ui.colorMode }.coerceAtLeast(0),
                                            onSelectedIndexChange = { vm.setColorMode(sources[it].first) },
                                        )
                                        if (ui.colorMode != ColorMode.COVER_ART) {
                                            val seeds = MIUIX_MONET.keys.toList()
                                            ReaderDropdownPreference(
                                                title = "Màu gốc",
                                                items = listOf("Mặc định", "Xanh dương", "Xanh lá", "Tím", "Vàng", "Cam", "Hồng", "Xanh ngọc"),
                                                selectedIndex = if (ui.colorMode == ColorMode.SYSTEM_WALLPAPER) 0
                                                    else (seeds.indexOf(ui.monetSeed) + 1).coerceAtLeast(0),
                                                onSelectedIndexChange = { index ->
                                                    if (index == 0) vm.setColorMode(ColorMode.SYSTEM_WALLPAPER)
                                                    else vm.setSeed(seeds[index - 1])
                                                },
                                            )
                                        }
                                        if (ui.colorMode != ColorMode.SYSTEM_WALLPAPER) {
                                            ReaderDropdownPreference(
                                                title = "Kiểu bảng màu",
                                                items = ThemePaletteStyle.entries.map { it.name },
                                                selectedIndex = ui.miuixAppearance.paletteStyle.ordinal,
                                                onSelectedIndexChange = { index ->
                                                    vm.updateMiuixAppearance { it.copy(paletteStyle = ThemePaletteStyle.entries[index]) }
                                                },
                                            )
                                            ReaderDropdownPreference(
                                                title = "Chuẩn màu",
                                                items = ThemeColorSpec.entries.map { it.name },
                                                selectedIndex = ui.miuixAppearance.colorSpec.ordinal,
                                                onSelectedIndexChange = { index ->
                                                    vm.updateMiuixAppearance { it.copy(colorSpec = ThemeColorSpec.entries[index]) }
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    1 -> {
                        item("appearance_style") {
                            val appearance = ui.miuixAppearance
                            Column {
                                SettingsSubHeader("Kiểu & nền")
                                Card(Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                                    ArrowPreference(
                                        title = "Kiểu giao diện",
                                        summary = appearance.effectiveInterfaceMode.label,
                                        onClick = onOpenStyle,
                                    )
                                    SwitchPreference(
                                        title = "Góc bo Squircle",
                                        checked = appearance.squircle,
                                        onCheckedChange = { value -> vm.updateMiuixAppearance { it.copy(squircle = value) } },
                                    )
                                    SwitchPreference(
                                        title = "Bật hiệu ứng làm mờ",
                                        summary = "Bật hoặc tắt hiệu ứng làm mờ toàn ứng dụng, giữ nguyên kiểu thanh đầu đã chọn.",
                                        checked = ui.appBlur > 0,
                                        onCheckedChange = vm::setMiuixGlobalBlurEnabled,
                                    )
                                    ReaderDropdownPreference(
                                        title = "Làm mờ thanh đầu",
                                        summary = "Chỉ chọn kiểu làm mờ thanh đầu của giao diện kính; không đổi hiệu ứng ở các thành phần khác.",
                                        items = MiuixBackdropBlur.entries.map { it.label },
                                        selectedIndex = appearance.backdropBlur.ordinal,
                                        onSelectedIndexChange = { vm.setMiuixBackdropBlur(MiuixBackdropBlur.entries[it]) },
                                    )
                                    if (onOpenWallpaper != null) {
                                        ArrowPreference(
                                            title = "Hình nền ứng dụng",
                                            summary = "Chọn ảnh và chỉnh nền thẻ",
                                            onClick = onOpenWallpaper,
                                        )
                                    }
                                    ArrowPreference(
                                        title = "Biểu tượng ứng dụng",
                                        summary = "Đổi icon trên màn hình chính",
                                        onClick = onOpenIcon,
                                    )
                                }
                            }
                        }
                    }
                    2 -> {
                        item("appearance_layout_nav") {
                            val appearance = ui.miuixAppearance
                            Column {
                                SettingsSubHeader("Bố cục & hiển thị")
                                Card(Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                                    SettingsScalePreference(appearance) { auto, percent ->
                                        vm.updateMiuixAppearance { it.copy(autoScale = auto, scalePercent = percent) }
                                    }
                                    ArrowPreference(
                                        title = "Phông chữ",
                                        summary = "Chọn hoặc nhập phông cho ứng dụng",
                                        onClick = onOpenFont,
                                    )
                                    ArrowPreference(title = "Thanh phát thu nhỏ", summary = ui.taskbarStyle.title,
                                        onClick = { onNavigate(SettingsRoute.APPEARANCE_LAYOUT_DOCK) })
                                    ArrowPreference(title = "Giao diện phát nhạc", summary = "Kiểu bìa, nền, phổ âm thanh và thông tin phát",
                                        onClick = { onNavigate(SettingsRoute.APPEARANCE_MUSIC) })
                                    ArrowPreference(title = "Giao diện phát Audio", summary = "Chuyển chương, bìa, nền và lời truyện",
                                        onClick = { onNavigate(SettingsRoute.APPEARANCE_AUDIO) })
                                    ArrowPreference(title = "Danh sách bài hát", summary = "Hiển thị và tỷ lệ ảnh bìa trong danh sách",
                                        onClick = { onNavigate(SettingsRoute.APPEARANCE_SONGS) })
                                    SwitchPreference(title = "Tiến độ trên bìa trong Thư viện", checked = ui.showCoverProgress,
                                        onCheckedChange = vm::setShowCoverProgress)
                                }
                            }
                        }

                        item("appearance_navigation_order") {
                            Column {
                                SettingsSubHeader("Thứ tự thanh điều hướng")
                                Card(Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                                    DockOrderSettings(vm.dockLayout, ui.videoUnlocked)
                                }
                            }
                        }

                        item("appearance_effects") {
                            val frameRates = listOf(
                                FrameRateMode.AUTO to "Tự động",
                                FrameRateMode.FPS_60 to "60 Hz",
                                FrameRateMode.FPS_90 to "90 Hz",
                                FrameRateMode.FPS_120 to "120 Hz",
                            )
                            Column {
                                SettingsSubHeader("Màn hình")
                                Card(Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                                    SwitchPreference(
                                        title = "Giữ màn hình luôn sáng",
                                        summary = "Không tự tắt màn hình khi đang sử dụng NovelBook",
                                        checked = ui.keepScreenAwake,
                                        onCheckedChange = vm::setKeepScreenAwake,
                                    )
                                    ReaderDropdownPreference(
                                        title = "Tần số quét màn hình",
                                        items = frameRates.map { it.second },
                                        selectedIndex = frameRates.indexOfFirst { it.first == ui.frameRateMode },
                                        onSelectedIndexChange = { vm.setFrameRateMode(frameRates[it].first) },
                                    )
                                }
                            }
                        }
                    }
                    3 -> {
                        item("appearance_swipe") {
                            val appearance = ui.miuixAppearance
                            Column {
                                SettingsSubHeader("Cử chỉ đổi trang")
                                Card(Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                                    SwitchPreference(
                                        title = "Vuốt để đổi trang",
                                        checked = appearance.swipePages,
                                        onCheckedChange = { value -> vm.updateMiuixAppearance { it.copy(swipePages = value) } },
                                    )
                                    if (appearance.swipePages) {
                                        ReaderDropdownPreference(
                                            title = "Kiểu cử chỉ đổi trang",
                                            items = MiuixPagerGesture.entries.map { it.label },
                                            selectedIndex = appearance.pagerGesture.ordinal,
                                            onSelectedIndexChange = { index ->
                                                vm.updateMiuixAppearance { it.copy(pagerGesture = MiuixPagerGesture.entries[index]) }
                                            },
                                        )
                                    }
                                }
                            }
                        }

                        item("appearance_navigation") {
                            val appearance = ui.miuixAppearance
                            var followDraft by remember(appearance.backFollowPercent) {
                                mutableFloatStateOf(appearance.backFollowPercent.toFloat())
                            }
                            Column {
                                SettingsSubHeader("Điều hướng")
                                Card(Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                                    ReaderDropdownPreference(
                                        title = "Chuyển trang và xem trước khi quay lại",
                                        summary = "Dùng chung trong Cài đặt và các màn hình khác",
                                        items = BackPreviewStyle.entries.map { it.label },
                                        selectedIndex = ui.backPreviewStyle.ordinal,
                                        onSelectedIndexChange = { index -> vm.setBackPreviewStyle(BackPreviewStyle.entries[index]) },
                                    )
                                    if (ui.backPreviewStyle == BackPreviewStyle.MIUIX) {
                                        val range = MiuixAppearance.backFollowRange
                                        PreciseSliderPreference(
                                            title = "Tỷ lệ bám tay",
                                            valueText = { if (it.roundToInt() == 100) "100% (1:1)" else "${it.roundToInt()}%" },
                                            defaultValue = 100f,
                                            inputUnit = "%",
                                            value = followDraft,
                                            onValueChange = { followDraft = it },
                                            onValueChangeFinished = {
                                                vm.updateMiuixAppearance {
                                                    it.copy(backFollowPercent = followDraft.roundToInt().coerceIn(range))
                                                }
                                            },
                                            valueRange = range.first.toFloat()..range.last.toFloat(),
                                            steps = 5,
                                            showKeyPoints = true,
                                        )
                                    }
                                    if (ui.backPreviewStyle != BackPreviewStyle.OFF) {
                                        SwitchPreference(
                                            title = "Bo góc khi chuyển trang",
                                            checked = appearance.cornerClip,
                                            onCheckedChange = { value -> vm.updateMiuixAppearance { it.copy(cornerClip = value) } },
                                        )
                                        SwitchPreference(
                                            title = "Làm tối trang phía sau",
                                            checked = appearance.dim,
                                            onCheckedChange = { value -> vm.updateMiuixAppearance { it.copy(dim = value) } },
                                        )
                                        SwitchPreference(
                                            title = "Chặn chạm khi chuyển trang",
                                            checked = appearance.blockInput,
                                            onCheckedChange = { value -> vm.updateMiuixAppearance { it.copy(blockInput = value) } },
                                        )
                                    }
                                    SwitchPreference(
                                        title = "Vuốt để quay lại",
                                        summary = "Vuốt ngang trên trang con theo hướng quay lại",
                                        checked = appearance.swipeBack,
                                        onCheckedChange = { value -> vm.updateMiuixAppearance { it.copy(swipeBack = value) } },
                                    )
                                }
                            }
                        }

                        item("appearance_feedback") {
                            val appearance = ui.miuixAppearance
                            var intensityDraft by remember(ui.hapticIntensity) {
                                mutableFloatStateOf(ui.hapticIntensity.toFloat())
                            }
                            Column {
                                SettingsSubHeader("Chuyển động & phản hồi")
                                Card(Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                                    SwitchPreference(
                                        title = "Chuyển động giao diện",
                                        summary = "Hiệu ứng trong nội dung, ảnh bìa và điều khiển phát",
                                        checked = ui.smoothAnimations,
                                        onCheckedChange = vm::setSmoothAnimations,
                                    )
                                    SwitchPreference(
                                        title = "Phản hồi rung",
                                        checked = ui.hapticEnabled,
                                        onCheckedChange = { enabled ->
                                            vm.setHapticEnabled(enabled)
                                            if (enabled) haptics.preview(ui.hapticIntensity, force = true)
                                        },
                                    )
                                    if (ui.hapticEnabled) {
                                        SwitchPreference(
                                            title = "Rung khi cuộn đến cuối",
                                            checked = appearance.scrollEndHaptic,
                                            onCheckedChange = { value -> vm.updateMiuixAppearance { it.copy(scrollEndHaptic = value) } },
                                        )
                                        PreciseSliderPreference(
                                            title = "Cường độ rung",
                                            valueText = { "${it.roundToInt()}%" },
                                            defaultValue = 55f,
                                            inputUnit = "%",
                                            value = intensityDraft,
                                            onValueChange = { intensityDraft = it },
                                            onValueChangeFinished = {
                                                val level = intensityDraft.roundToInt().coerceIn(1, 100)
                                                vm.setHapticIntensity(level)
                                                haptics.preview(level)
                                            },
                                            valueRange = 1f..100f,
                                            steps = 9,
                                            showKeyPoints = true,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SettingsMiniPlayerStylePage(vm: PlayerViewModel, ui: UiState) {
    val colors = MiuixTheme.colorScheme
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = SettingsOuterPadding,
            top = LocalSettingsHeaderInset.current + 4.dp,
            end = SettingsOuterPadding,
            bottom = 28.dp + LocalBottomBarInset.current,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item("mini_player_hint") {
            Text(
                "Áp dụng cho các thanh phát thu nhỏ. Với kiểu nổi, nhấn giữ rồi kéo để đổi vị trí.",
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                style = MiuixTheme.textStyles.body2,
                color = colors.onSurfaceVariantSummary,
            )
        }
        item("mini_gallery") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TaskbarStyle.entries.forEach { style ->
                    AppearancePreviewCard(when (style) {
                        TaskbarStyle.FIXED -> "Cố định"
                        TaskbarStyle.FLOATING_PILL -> "Nổi đầy đủ"
                        TaskbarStyle.PILL_CD -> "Nổi thu gọn"
                    }, ui.taskbarStyle == style, { vm.setTaskbarStyle(style) }, Modifier.weight(1f)) {
                        MiniPlayerPreview(style)
                    }
                }
            }
        }
    }
}

// Melox ThemeModeSelector / PlaybackStyleSettingsScreen (GPL-3.0).
@Composable
internal fun AppearancePreviewCard(
    label: String,
    isSelected: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    preview: @Composable () -> Unit,
) {
    MiuixCard(
        modifier = modifier.semantics(mergeDescendants = true) {
            role = Role.RadioButton
            selected = isSelected
            if (onClick == null) disabled()
        },
        cornerRadius = 26.dp,
        insideMargin = PaddingValues(vertical = 6.dp),
        colors = CardDefaults.defaultColors(color = Color.Transparent),
        onClick = onClick,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .squircleBorder(
                    width = 3.dp,
                    color = if (isSelected) MiuixTheme.colorScheme.primary else Color.Transparent,
                    cornerRadius = 26.dp,
                )
                .padding(6.dp),
        ) {
            preview()
        }
        Text(
            text = label,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            color = if (isSelected) MiuixTheme.colorScheme.primary
                else MiuixTheme.colorScheme.onSurfaceSecondary,
            style = MiuixTheme.textStyles.body2,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
        )
    }
}


@Composable
private fun MiniPlayerPreview(style: TaskbarStyle) {
    val cs = MiuixTheme.colorScheme
    val fixed = style == TaskbarStyle.FIXED
    val compact = style == TaskbarStyle.PILL_CD
    BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(.56f).clip(RoundedCornerShape(20.dp)).background(cs.surfaceContainer)) {
        val unit = maxWidth / 100
        val pill = RoundedCornerShape(50)
        Column(Modifier.fillMaxSize().padding(unit * 7), verticalArrangement = Arrangement.spacedBy(unit * 6)) {
            Box(Modifier.fillMaxWidth(.55f).height(unit * 7).background(cs.onSurface.copy(alpha = .22f), pill))
            repeat(4) {
                Box(Modifier.fillMaxWidth().height(unit * 18).background(cs.onSurface.copy(alpha = .07f), RoundedCornerShape(unit * 4)))
            }
        }
        Box(Modifier.align(Alignment.BottomCenter).padding(bottom = unit * 5).fillMaxWidth(.92f)
            .height(unit * 13).background(cs.onSurface.copy(alpha = .12f), pill))
        // Model the portrait dock at 400dp. FloatingDock caps the full pill at 324dp.
        Row(Modifier.align(if (compact) Alignment.BottomEnd else Alignment.BottomCenter)
            .padding(end = if (compact) unit * 3 else 0.dp, bottom = unit * 20)
            .width(unit * when { fixed -> 92f; compact -> 48f; else -> 81f }).height(unit * 13)
            .background(cs.primary, pill).padding(horizontal = unit * 4),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Box(Modifier.size(unit * 10).background(cs.onPrimary, RoundedCornerShape(unit * 3)))
            if (!compact) Box(Modifier.fillMaxWidth(.58f).height(unit * 3).background(cs.onPrimary, pill))
            Icon(ReaderIcons.PlayFill, null, Modifier.size(unit * 10), tint = cs.onPrimary)
        }
    }
}

@Composable
private fun PlaybackStylePreviews(music: com.novel.book.app.presentation.LocalMusic) {
    val look = music.appearance
    val song = music.current ?: music.songs.firstOrNull()
    val bitmap = rememberMusicArtwork(song, song != null)?.bitmap
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        MusicCover.entries.forEach { cover ->
            AppearancePreviewCard(cover.label, look.cover == cover, {
                if (cover != look.cover) music.updateAppearance(look.copy(cover = cover))
            }, Modifier.weight(1f)) {
                val immersive = cover == MusicCover.IMMERSIVE
                val circle = cover == MusicCover.CIRCLE
                val fit = if (immersive) look.immersiveRectangular else !circle && look.rectangular
                MiuixCard(Modifier.fillMaxWidth(), cornerRadius = 20.dp, insideMargin = PaddingValues(0.dp)) {
                    BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(.9f), contentAlignment = Alignment.Center) {
                        val edge = if (fit && bitmap != null && bitmap.width < bitmap.height) .14f else 0f
                        val size = Modifier.size(if (immersive) maxWidth else maxWidth * .74f)
                            .then(if (immersive && !com.novel.book.app.engine.RenderRecovery.restricted)
                                ImmersiveFeather(edge, edge, .14f, .14f).previewMask(1f) else Modifier)
                        if (bitmap != null) androidx.compose.foundation.Image(bitmap.asImageBitmap(), null,
                            size.clip(RoundedCornerShape(if (circle) 100.dp else if (immersive) 0.dp else 10.dp)),
                            contentScale = if (fit) androidx.compose.ui.layout.ContentScale.Fit else androidx.compose.ui.layout.ContentScale.Crop)
                        else Box(size.clip(RoundedCornerShape(if (circle) 100.dp else 10.dp))
                            .background(MiuixTheme.colorScheme.primary.copy(alpha = .15f)), contentAlignment = Alignment.Center) {
                            Icon(ReaderIcons.Music1, null)
                        }
                    }
                }
            }
        }
    }
}

// Adapted from KeiHome's ThemeAppearancePreview (Apache-2.0).
@Composable
internal fun ThemeModePreview(
    title: String,
    dark: Boolean,
    wide: Boolean,
    darkStyle: MiuixDarkStyle,
    monetColors: Colors?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MiuixTheme.colorScheme
    val accent = scheme.primary
    val borderColor by animateColorAsState(
        targetValue = if (selected) accent else Color.Transparent,
        animationSpec = folmeSpring(damping = 0.95f, response = 0.32f),
        label = "theme-preview-border",
    )
    val labelColor by animateColorAsState(
        targetValue = if (selected) accent else scheme.onSurfaceSecondary,
        animationSpec = folmeSpring(damping = 0.95f, response = 0.32f),
        label = "theme-preview-label",
    )
    val gradientTop by animateColorAsState(
        targetValue = monetColors?.background ?: when {
            !dark -> Color(0xFF406EFF)
            darkStyle == MiuixDarkStyle.ENHANCED -> Color(0xFF1F387E)
            else -> Color(0xFF2D4EC2)
        },
        animationSpec = folmeSpring(damping = 0.95f, response = 0.32f),
        label = "theme-preview-top",
    )
    val gradientBottom by animateColorAsState(
        targetValue = monetColors?.background ?: when {
            !dark -> Color(0xFF55B9FA)
            darkStyle == MiuixDarkStyle.ENHANCED -> Color(0xFF2B609A)
            else -> Color(0xFF3E89C8)
        },
        animationSpec = folmeSpring(damping = 0.95f, response = 0.32f),
        label = "theme-preview-bottom",
    )
    val defaultPanel = if (dark) Color.Black.copy(alpha = if (darkStyle == MiuixDarkStyle.ENHANCED) 0.34f else 0.24f)
        else Color.White.copy(alpha = 0.24f)
    val accentPanelColor by animateColorAsState(
        targetValue = monetColors?.secondaryContainerVariant ?: defaultPanel,
        animationSpec = folmeSpring(damping = 0.95f, response = 0.32f),
        label = "theme-preview-accent-panel",
    )
    val panelColor by animateColorAsState(
        targetValue = monetColors?.surfaceContainer ?: defaultPanel,
        animationSpec = folmeSpring(damping = 0.95f, response = 0.32f),
        label = "theme-preview-panel",
    )
    val defaultLine = if (dark) Color.White.copy(alpha = 0.36f) else Color(0xFF285ABC).copy(alpha = 0.58f)
    val defaultSubLine = if (dark) Color.White.copy(alpha = 0.22f) else Color(0xFF285ABC).copy(alpha = 0.36f)
    val accentLineColor by animateColorAsState(
        targetValue = monetColors?.onSecondaryContainerVariant ?: defaultLine,
        animationSpec = folmeSpring(damping = 0.95f, response = 0.32f),
        label = "theme-preview-accent-line",
    )
    val accentSubLineColor by animateColorAsState(
        targetValue = monetColors?.onSecondaryContainerVariant?.copy(alpha = 0.65f) ?: defaultSubLine,
        animationSpec = folmeSpring(damping = 0.95f, response = 0.32f),
        label = "theme-preview-accent-subline",
    )
    val lineColor by animateColorAsState(
        targetValue = monetColors?.onSurfaceContainer ?: defaultLine,
        animationSpec = folmeSpring(damping = 0.95f, response = 0.32f),
        label = "theme-preview-line",
    )
    val subLineColor by animateColorAsState(
        targetValue = monetColors?.onSurfaceContainer?.copy(alpha = 0.65f) ?: defaultSubLine,
        animationSpec = folmeSpring(damping = 0.95f, response = 0.32f),
        label = "theme-preview-subline",
    )
    val panelStroke by animateColorAsState(
        targetValue = monetColors?.outline?.copy(alpha = if (dark) 0.28f else 0.22f)
            ?: if (dark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.22f),
        animationSpec = folmeSpring(damping = 0.95f, response = 0.32f),
        label = "theme-preview-stroke",
    )
    MiuixCard(
        modifier = modifier.semantics(mergeDescendants = true) {
            role = Role.RadioButton
            this.selected = selected
        },
        cornerRadius = 26.dp,
        insideMargin = PaddingValues(vertical = 4.dp),
        colors = CardDefaults.defaultColors(color = Color.Transparent),
        pressFeedbackType = PressFeedbackType.Sink,
        onClick = onClick,
    ) {
        Box(
            Modifier.fillMaxWidth()
                .squircleBorder(width = 3.dp, color = borderColor, cornerRadius = 26.dp)
                .padding(6.dp),
        ) {
            Canvas(Modifier.fillMaxWidth().aspectRatio(if (wide) 1.75f else 1f).squircleClip(20.dp)) {
                drawRect(Brush.verticalGradient(listOf(gradientTop, gradientBottom)))
                val illustrationWidth = size.width * if (wide) 0.72f else 1f
                val start = (size.width - illustrationWidth) / 2f
                val unitX = illustrationWidth / 680f
                val unitY = size.height / 680f
                val cornerUnit = minOf(unitX, unitY)
                listOf(148f, 356f).forEachIndexed { index, top ->
                    val panelLeft = start + 48f * unitX
                    val panelTop = top * unitY
                    val panelSize = Size(584f * unitX, 176f * unitY)
                    val panelRadius = CornerRadius(44f * cornerUnit)
                    drawRoundRect(if (index == 0) accentPanelColor else panelColor,
                        Offset(panelLeft, panelTop), panelSize, panelRadius)
                    drawRoundRect(panelStroke, Offset(panelLeft, panelTop), panelSize, panelRadius,
                        style = Stroke(width = 1.dp.toPx()))
                    drawRoundRect(if (index == 0) accentLineColor else lineColor,
                        Offset(start + 108f * unitX, (top + 52f) * unitY),
                        Size(456f * unitX, 24f * unitY), CornerRadius(12f * cornerUnit))
                    drawRoundRect(if (index == 0) accentSubLineColor else subLineColor,
                        Offset(start + 108f * unitX, (top + 102f) * unitY),
                        Size(304f * unitX, 22f * unitY), CornerRadius(11f * cornerUnit))
                }
            }
        }
        Text(
            text = title,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            color = labelColor,
            style = MiuixTheme.textStyles.body2,
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
internal fun PlaybackAppearancePage(vm: PlayerViewModel, ui: UiState, route: String, navigateTo: (String) -> Unit) {
    val music = vm.music
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(
        start = SettingsOuterPadding, end = SettingsOuterPadding, top = LocalSettingsHeaderInset.current + 4.dp,
        bottom = 28.dp + LocalBottomBarInset.current), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        when (route) {
            SettingsRoute.APPEARANCE_AUDIO -> {
                item { PlaybackOptionsPreferences(vm, ui) }
                item { ReadingDisplayPreferences(vm, ui) }
            }
            SettingsRoute.APPEARANCE_SONGS -> {
                item { SettingsPreferenceGroup {
                    MusicSwitch(music, "covers", "Hiện ảnh bìa trong danh sách", true)
                    if (music.optionEnabled("covers", true)) MusicSwitch(music, "rect", "Cho phép ảnh bìa chữ nhật")
                } }
                item {
                    SettingsSubHeader("Chỉnh sửa siêu dữ liệu")
                    SettingsPreferenceGroup {
                        MusicExternalAction.entries.distinctBy { it.optionKey }.forEach { action ->
                            MusicSwitch(music, action.optionKey, action.label, true)
                        }
                    }
                }
            }
            SettingsRoute.APPEARANCE_LYRICS -> item {
                com.novel.book.app.presentation.LyricsLongTermPreferences(music)
            }
            SettingsRoute.APPEARANCE_MUSIC -> item { SettingsPreferenceGroup {
                ArrowPreference(title = "Kiểu trang phát", summary = music.appearance.cover.label,
                    onClick = { navigateTo(SettingsRoute.APPEARANCE_COVER) })
                ArrowPreference(title = "Giao diện lời bài hát", summary = "Lời dưới bìa, trình phát thu nhỏ và nguồn lời",
                    onClick = { navigateTo(SettingsRoute.APPEARANCE_LYRICS) })
                MusicSwitch(music, "progress", "Thanh tiến trình của trình phát thu nhỏ")
                ReaderDropdownPreference(title = "Phổ âm thanh", items = listOf("Tắt", "Cột", "Sóng"),
                    selectedIndex = music.option("spectrum"), onSelectedIndexChange = { music.setOption("spectrum", it) })
                ReaderDropdownPreference(title = "Thông tin dưới thanh tiến trình",
                    items = listOf("Tắt", "Thiết bị phát", "Chất lượng", "Định dạng", "Bitrate", "Tần số lấy mẫu"),
                    selectedIndex = music.option("info", 1), onSelectedIndexChange = { music.setOption("info", it) })
                MusicSwitch(music, "awake", "Giữ màn hình sáng khi mở trình phát nhạc")
            } }
            SettingsRoute.APPEARANCE_COVER -> {
                item { PlaybackStylePreviews(music) }
                item { SettingsPreferenceGroup {
                    val look = music.appearance
                    val immersive = look.cover == MusicCover.IMMERSIVE
            if (look.cover != MusicCover.CIRCLE) SwitchPreference(title = "Cho phép bìa chữ nhật",
                checked = if (immersive) look.immersiveRectangular else look.rectangular,
                onCheckedChange = { music.updateAppearance(if (immersive) look.copy(immersiveRectangular = it)
                    else look.copy(rectangular = it)) })
            if (!immersive) {
                val styles = PlayerBackdropStyle.entries
                ReaderDropdownPreference(title = "Kiểu nền", items = styles.map { it.label },
                    selectedIndex = music.musicBackdropStyle.ordinal,
                    onSelectedIndexChange = { music.changeBackdrop(styles[it]) })
            }
            if (immersive || music.musicBackdropStyle == PlayerBackdropStyle.DYNAMIC_FLOW) {
                val modes = DynamicFlowColorMode.entries
                ReaderDropdownPreference(title = if (immersive) "Màu nền Immersive" else "Màu nền động",
                    items = modes.map { it.label }, selectedIndex = look.colorMode.ordinal,
                    onSelectedIndexChange = { music.updateAppearance(if (immersive) look.copy(immersive = modes[it])
                        else look.copy(flow = modes[it])) })
            }
            if (!immersive) SwitchPreference(title = "Lật bìa khi đổi bài", checked = look.flip,
                onCheckedChange = { music.updateAppearance(look.copy(flip = it)) })
                } }
            }
        }
    }
}

@Composable
private fun MusicSwitch(music: com.novel.book.app.presentation.LocalMusic, key: String, title: String, default: Boolean = false) {
    SwitchPreference(title = title, checked = music.optionEnabled(key, default),
        onCheckedChange = { music.setOption(key, if (it) 1 else 0) })
}
