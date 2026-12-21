package com.novel.book.app.presentation.screens

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.sp
import com.novel.book.app.model.BackPreviewStyle
import com.novel.book.app.model.ColorMode
import com.novel.book.app.model.FrameRateMode
import com.novel.book.app.model.MIUIX_MONET
import com.novel.book.app.model.PlayerBackdropStyle
import com.novel.book.app.model.PlayerLayoutStyle
import com.novel.book.app.model.PlayerSeekStyle
import com.novel.book.app.model.TaskbarStyle
import com.novel.book.app.model.UiTheme
import com.novel.book.app.presentation.setBackPreviewStyle
import com.novel.book.app.presentation.useReaderWideLayout
import com.novel.book.app.presentation.LocalBottomBarInset
import com.novel.book.app.presentation.MiuixAppearance
import com.novel.book.app.presentation.MiuixBackdropBlur
import com.novel.book.app.presentation.MiuixDarkStyle
import com.novel.book.app.presentation.MiuixPagerGesture
import com.novel.book.app.presentation.supportsMiuixGlass
import com.novel.book.app.presentation.updateMiuixAppearance
import com.novel.book.app.presentation.PlayerViewModel
import com.novel.book.app.presentation.UiState
import com.novel.book.app.presentation.components.ReaderIcons
import com.novel.book.app.presentation.components.ReaderChapterSkipIcon
import com.novel.book.app.presentation.components.noGrayClick
import com.novel.book.app.presentation.motion.LocalThemeRevealState
import com.novel.book.app.presentation.motion.rememberHaptics
import com.novel.book.app.presentation.setMiuixBackdropBlur
import com.novel.book.app.presentation.setMiuixDarkStyle
import com.novel.book.app.presentation.setKeepScreenAwake
import com.novel.book.app.presentation.setPlayerBackdropStyle
import com.novel.book.app.presentation.setPlayerLayoutStyle
import com.novel.book.app.presentation.setPlayerSeekStyle
import com.novel.book.app.presentation.setShowCoverProgress
import com.novel.book.app.presentation.setSmoothAnimations
import com.novel.book.app.presentation.setTaskbarStyle
import com.novel.book.app.presentation.theme.LocalUiStyleConfig
import com.novel.book.app.presentation.theme.readerThemePreviewColors
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.BasicComponent
import com.novel.book.app.presentation.components.WallpaperCard as Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.RadioButton
import top.yukonga.miuix.kmp.preference.SliderPreference
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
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
    onOpenLayout: () -> Unit,
    onOpenFont: () -> Unit,
    onOpenIcon: () -> Unit,
    onOpenWallpaper: (() -> Unit)?,
) {
    val cs = MiuixTheme.colorScheme
    val haptics = rememberHaptics()
    val themeReveal = LocalThemeRevealState.current
    val wide = useReaderWideLayout()
    val scope = rememberCoroutineScope()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = SettingsOuterPadding,
            top = LocalSettingsHeaderInset.current + 4.dp,
            end = SettingsOuterPadding,
            bottom = 28.dp + LocalBottomBarInset.current,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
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
            val lightPreview = readerThemePreviewColors(dark = false, colorMode = ui.colorMode)
            val darkPreview = readerThemePreviewColors(dark = true, colorMode = ui.colorMode)
            val previews: @Composable () -> Unit = {
                Row(
                    Modifier.fillMaxWidth().onGloballyPositioned { origin = it.boundsInWindow().center },
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ThemeModePreview("Chế độ sáng", lightPreview, !dark, Modifier.weight(1f)) { changeTheme(UiTheme.LIGHT) }
                    ThemeModePreview("Chế độ tối", darkPreview, dark, Modifier.weight(1f)) { changeTheme(UiTheme.DARK) }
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
            var rememberedSource by remember { mutableStateOf(ColorMode.SYSTEM_WALLPAPER) }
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

        item("appearance_interaction") {
            val appearance = ui.miuixAppearance
            var draftScale by remember(appearance.scalePercent) {
                mutableFloatStateOf(appearance.scalePercent.toFloat())
            }
            var intensityDraft by remember(ui.hapticIntensity) {
                mutableFloatStateOf(ui.hapticIntensity.toFloat())
            }
            Column {
                SettingsSubHeader("Giao diện & tương tác")
                Card(Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                    if (supportsMiuixGlass()) {
                        ReaderDropdownPreference(
                            title = "Kiểu giao diện",
                            items = listOf("Miuix thường", "Miuix Glass"),
                            selectedIndex = if (appearance.glass) 1 else 0,
                            onSelectedIndexChange = { index ->
                                vm.updateMiuixAppearance { it.copy(glass = index == 1) }
                            },
                        )
                    }
                    SwitchPreference(
                        title = "Góc bo Squircle",
                        checked = appearance.squircle,
                        onCheckedChange = { value -> vm.updateMiuixAppearance { it.copy(squircle = value) } },
                    )
                    ReaderDropdownPreference(
                        title = "Làm mờ và kính trong ứng dụng",
                        summary = "Chọn kiểu làm mờ của thanh đầu Miuix Glass. Tắt sẽ dùng nền đặc.",
                        items = MiuixBackdropBlur.entries.map { it.label },
                        selectedIndex = if (ui.appBlur <= 0) MiuixBackdropBlur.OFF.ordinal else appearance.backdropBlur.ordinal,
                        onSelectedIndexChange = { vm.setMiuixBackdropBlur(MiuixBackdropBlur.entries[it]) },
                    )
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
                    SliderPreference(
                        title = "Tỷ lệ giao diện",
                        valueText = "${draftScale.roundToInt()}%",
                        value = draftScale,
                        onValueChange = { draftScale = it },
                        onValueChangeFinished = {
                            val value = draftScale.roundToInt().coerceIn(MiuixAppearance.scaleRange)
                            vm.updateMiuixAppearance { it.copy(scalePercent = value) }
                        },
                        valueRange = MiuixAppearance.scaleRange.first.toFloat()..MiuixAppearance.scaleRange.last.toFloat(),
                        steps = 5,
                        showKeyPoints = true,
                    )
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
                        SliderPreference(
                            title = "Cường độ rung",
                            valueText = "${intensityDraft.roundToInt()}%",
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

        item("appearance_navigation") {
            val appearance = ui.miuixAppearance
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

        item("appearance_layout_nav") {
            Column {
                SettingsSubHeader("Bố cục & hiển thị")
                Card(Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                    ArrowPreference(
                        title = "Tuỳ chỉnh bố cục & hiển thị",
                        summary = "Mini Player, trình phát và tiến độ trên bìa",
                        onClick = onOpenLayout,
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
                    ArrowPreference(
                        title = "Phông chữ",
                        summary = "Chọn hoặc nhập phông cho ứng dụng",
                        onClick = onOpenFont,
                    )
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
                SettingsSubHeader("Trình phát & màn hình")
                Card(Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                    SwitchPreference(
                        title = "Giữ màn hình luôn sáng",
                        summary = "Giữ màn hình sáng khi đang mở lời truyện",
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
}

@Composable
internal fun SettingsAppearanceLayoutPage(
    vm: PlayerViewModel,
    ui: UiState,
    onNavigate: (String) -> Unit,
) {
    val cs = MiuixTheme.colorScheme
    val subItems = listOf(
        Triple(SettingsRoute.APPEARANCE_LAYOUT_DOCK, "Kiểu Mini Player", Pair(ui.taskbarStyle.title, ReaderIcons.Earphones)),
        Triple(
            SettingsRoute.APPEARANCE_LAYOUT_PLAYER,
            "Kiểu Player",
            Pair("${ui.playerLayoutStyle.label} · ${ui.playerSeekStyle.label}", ReaderIcons.VolumeUp),
        ),
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = SettingsOuterPadding,
            top = LocalSettingsHeaderInset.current + 4.dp,
            end = SettingsOuterPadding,
            bottom = 28.dp + LocalBottomBarInset.current,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item("layout_custom") {
            Column(Modifier.fillMaxWidth()) {
                SettingsSubHeader("Tuỳ biến giao diện")
                SettingsPreferenceGroup {
                    subItems.forEachIndexed { idx, (id, title, meta) ->
                        SettingsGroupedTile(
                            title = title,
                            subtitle = meta.first,
                            shape = RectangleShape,
                            leadingContent = {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(cs.secondaryContainer),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(meta.second, null, tint = cs.onSecondaryContainer, modifier = Modifier.size(18.dp))
                                }
                            },
                            trailingContent = {
                                Icon(
                                    ReaderIcons.ChevronForward,
                                    null,
                                    tint = cs.onSurfaceVariantSummary.copy(alpha = 0.6f),
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                            onClick = { onNavigate(id) },
                        )
                    }
                }
            }
        }

        item("layout_cover") {
            Column(Modifier.fillMaxWidth()) {
                SettingsSubHeader("Ảnh bìa & danh sách")
                SettingsPreferenceGroup {
                    SettingsToggleTile(
                        title = "Hiển thị phần trăm tiến độ",
                        subtitle = "Hiện phần trăm đã đọc hoặc nghe trên thẻ truyện trong Thư viện",
                        checked = ui.showCoverProgress,
                        onCheckedChange = { vm.setShowCoverProgress(it) },
                        shape = RectangleShape,
                    )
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
                "Nhấn giữ Mini Player ở kiểu nổi rồi kéo đến vị trí bạn muốn.",
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                style = MiuixTheme.textStyles.body2,
                color = colors.onSurfaceVariantSummary,
            )
        }
        items(TaskbarStyle.entries.size, key = { TaskbarStyle.entries[it].id }, contentType = { "taskbar_style_card" }) { index ->
            val style = TaskbarStyle.entries[index]
            val selected = ui.taskbarStyle == style
            Card(
                modifier = Modifier.fillMaxWidth().semantics { this.selected = selected },
                insideMargin = PaddingValues(12.dp),
                onClick = { vm.setTaskbarStyle(style) },
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp)).background(colors.surface)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    contentAlignment = if (style == TaskbarStyle.PILL_CD) Alignment.CenterEnd else Alignment.Center,
                ) {
                    MiniPlayerPreview(style)
                }
                Row(
                    Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 12.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            style.title,
                            style = MiuixTheme.textStyles.body1,
                            fontWeight = FontWeight.SemiBold,
                            color = if (selected) colors.primary else colors.onSurface,
                        )
                        Text(style.subtitle, style = MiuixTheme.textStyles.body2, color = colors.onSurfaceVariantSummary)
                    }
                    RadioButton(selected = selected, onClick = null)
                }
            }
        }
    }
}

@Composable
private fun MiniPlayerPreview(style: TaskbarStyle) {
    val colors = MiuixTheme.colorScheme
    val compact = style == TaskbarStyle.PILL_CD
    val widthModifier = when (style) {
        TaskbarStyle.FIXED -> Modifier.fillMaxWidth()
        TaskbarStyle.FLOATING_PILL -> Modifier.widthIn(max = 248.dp).fillMaxWidth()
        TaskbarStyle.PILL_CD -> Modifier.width(148.dp)
    }
    Card(
        modifier = widthModifier.shadow(3.dp, RoundedCornerShape(24.dp)),
        cornerRadius = 24.dp,
        insideMargin = PaddingValues(0.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                Modifier.size(30.dp).clip(RoundedCornerShape(8.dp)).background(colors.secondaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(ReaderIcons.Book, null, Modifier.size(17.dp), tint = colors.onSurfaceVariantSummary)
            }
            if (compact) {
                Spacer(Modifier.weight(1f))
            } else {
                Column(Modifier.weight(1f)) {
                    Text("Tên truyện", style = MiuixTheme.textStyles.footnote1, maxLines = 1)
                    Text("Chương 1", style = MiuixTheme.textStyles.footnote2, maxLines = 1, color = colors.onSurfaceVariantSummary)
                }
            }
            if (compact) ReaderChapterSkipIcon(previous = true, size = 16.dp, tint = colors.onSurface)
            Icon(ReaderIcons.Play, null, Modifier.size(18.dp), tint = colors.onSurface)
            if (compact) {
                ReaderChapterSkipIcon(previous = false, size = 16.dp, tint = colors.onSurface)
            } else {
                Icon(ReaderIcons.Playlist, null, Modifier.size(17.dp), tint = colors.onSurfaceVariantSummary)
            }
        }
    }
}

@Composable
internal fun SettingsPlayerStylePage(vm: PlayerViewModel, ui: UiState) {
    val cs = MiuixTheme.colorScheme
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = SettingsOuterPadding,
            top = LocalSettingsHeaderInset.current + 4.dp,
            end = SettingsOuterPadding,
            bottom = 28.dp + LocalBottomBarInset.current,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item("player_layout_section") {
            Column(Modifier.fillMaxWidth()) {
                SettingsSubHeader("Bố cục màn hình Player")
                SettingsPreferenceGroup {
                    val entries = PlayerLayoutStyle.entries
                    entries.forEachIndexed { idx, style ->
                        SettingsRadioTile(
                            title = style.label,
                            subtitle = style.description,
                            selected = ui.playerLayoutStyle == style,
                            shape = RectangleShape,
                            leadingContent = { PlayerLayoutSchematic(style) },
                            onClick = { vm.setPlayerLayoutStyle(style) },
                        )
                    }
                }
            }
        }

        item("player_backdrop_section") {
            Column(Modifier.fillMaxWidth()) {
                SettingsSubHeader("Nền trình phát")
                SettingsPreferenceGroup {
                    PlayerBackdropStyle.entries.forEach { style ->
                        SettingsRadioTile(
                            title = style.label,
                            subtitle = style.description,
                            selected = ui.playerBackdropStyle == style,
                            shape = RectangleShape,
                            onClick = { vm.setPlayerBackdropStyle(style) },
                        )
                    }
                }
            }
        }

        item("player_seek_section") {
            Column(Modifier.fillMaxWidth()) {
                SettingsSubHeader("Bìa trình phát")
                SettingsPreferenceGroup {
                    val entries = listOf(PlayerSeekStyle.LINEAR, PlayerSeekStyle.VINYL)
                    entries.forEachIndexed { idx, style ->
                        SettingsRadioTile(
                            title = style.label,
                            subtitle = style.description,
                            selected = ui.playerSeekStyle == style,
                            shape = RectangleShape,
                            onClick = { vm.setPlayerSeekStyle(style) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerLayoutSchematic(style: PlayerLayoutStyle) {
    val cs = MiuixTheme.colorScheme
    val isNight = false
    val frameBg = cs.surfaceContainerHighest
    val accent = cs.primary
    Column(
        modifier = Modifier
            .size(width = 42.dp, height = 56.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(frameBg)
            .border(1.dp, cs.dividerLine, RoundedCornerShape(10.dp))
            .padding(5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        when (style) {
            PlayerLayoutStyle.FULL -> {
                Box(Modifier.fillMaxWidth().height(22.dp).clip(RoundedCornerShape(5.dp)).background(cs.primaryContainer))
                Box(Modifier.fillMaxWidth(0.8f).height(4.dp).clip(CircleShape).background(cs.onSurface.copy(alpha = 0.5f)))
                Box(Modifier.size(12.dp).clip(CircleShape).background(accent))
            }
            PlayerLayoutStyle.KARAOKE -> {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(cs.primaryContainer))
                    Box(Modifier.weight(1f).height(4.dp).align(Alignment.CenterVertically).clip(CircleShape).background(cs.onSurface.copy(alpha = 0.5f)))
                }
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(accent))
                    Box(Modifier.fillMaxWidth(0.75f).height(3.dp).clip(CircleShape).background(cs.onSurfaceVariantSummary.copy(alpha = 0.45f)))
                    Box(Modifier.fillMaxWidth(0.85f).height(3.dp).clip(CircleShape).background(cs.onSurfaceVariantSummary.copy(alpha = 0.45f)))
                }
                Box(Modifier.size(10.dp).clip(CircleShape).background(accent))
            }
            PlayerLayoutStyle.NIGHT -> {
                Box(
                    Modifier
                        .size(22.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(cs.primaryContainer),
                )
                Box(Modifier.size(12.dp).clip(CircleShape).background(accent))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    Box(Modifier.weight(1f).height(5.dp).clip(CircleShape).background(cs.onSurface.copy(alpha = 0.25f)))
                    Box(Modifier.width(7.dp).height(5.dp).clip(CircleShape).background(cs.onSurface.copy(alpha = 0.25f)))
                    Box(Modifier.weight(1f).height(5.dp).clip(CircleShape).background(cs.onSurface.copy(alpha = 0.25f)))
                }
            }
        }
    }
}

@Composable
private fun ThemeModePreview(
    title: String,
    colors: Colors,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val cs = MiuixTheme.colorScheme
    val wide = useReaderWideLayout()
    val shape = RoundedCornerShape(23.dp)
    val previewBackground by animateColorAsState(colors.background)
    val previewEdge by animateColorAsState(colors.surfaceContainerHighest)
    val panelTint by animateColorAsState(colors.surfaceContainer)
    val lineTint by animateColorAsState(colors.primary.copy(alpha = 0.75f))
    Column(
        modifier = modifier.clip(shape).noGrayClick(onClick = onClick)
            .semantics { this.selected = selected },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            Modifier.fillMaxWidth().then(if (wide) Modifier.height(108.dp) else Modifier.aspectRatio(1f))
                .border(2.dp, if (selected) cs.primary else Color.Transparent, shape)
                .padding(5.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Brush.verticalGradient(listOf(previewBackground, previewEdge))),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 13.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                repeat(2) {
                    Column(
                        Modifier.fillMaxWidth().background(panelTint, RoundedCornerShape(9.dp)).padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Box(Modifier.fillMaxWidth().height(5.dp).background(lineTint, CircleShape))
                        Box(Modifier.fillMaxWidth(0.64f).height(5.dp).background(lineTint, CircleShape))
                    }
                }
            }
        }
        Text(
            title,
            modifier = Modifier.padding(bottom = 4.dp),
            style = MiuixTheme.textStyles.body2,
            color = if (selected) cs.primary else cs.onSurface,
        )
    }
}
