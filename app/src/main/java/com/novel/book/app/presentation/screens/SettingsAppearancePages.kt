package com.novel.book.app.presentation.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.sp
import com.novel.book.app.model.BackPreviewStyle
import com.novel.book.app.model.ColorMode
import com.novel.book.app.model.CoverRadiusStyle
import com.novel.book.app.model.FrameRateMode
import com.novel.book.app.model.MONET
import com.novel.book.app.model.PlayerLayoutStyle
import com.novel.book.app.model.PlayerSeekStyle
import com.novel.book.app.model.TaskbarStyle
import com.novel.book.app.model.UiStyle
import com.novel.book.app.model.UiTheme
import com.novel.book.app.presentation.setBackPreviewStyle
import com.novel.book.app.presentation.LocalBottomBarInset
import com.novel.book.app.presentation.PlayerViewModel
import com.novel.book.app.presentation.UiState
import com.novel.book.app.presentation.components.ReaderDivider
import com.novel.book.app.presentation.components.ReaderIcons
import com.novel.book.app.presentation.components.ReaderChapterSkipIcon
import com.novel.book.app.presentation.components.noGrayClick
import com.novel.book.app.presentation.motion.LocalThemeRevealState
import com.novel.book.app.presentation.motion.Motion
import com.novel.book.app.presentation.motion.rememberHaptics
import com.novel.book.app.presentation.setAmoledDark
import com.novel.book.app.presentation.setCoverRadius
import com.novel.book.app.presentation.setKeepScreenAwake
import com.novel.book.app.presentation.setPlayerLayoutStyle
import com.novel.book.app.presentation.setPlayerSeekStyle
import com.novel.book.app.presentation.setShowCoverProgress
import com.novel.book.app.presentation.setSmoothAnimations
import com.novel.book.app.presentation.setTaskbarStyle
import com.novel.book.app.presentation.setUiStyle
import com.novel.book.app.presentation.theme.LocalUiStyleConfig
import com.novel.book.app.presentation.theme.hex
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.RadioButton
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import com.novel.book.app.presentation.ReaderDropdownPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SettingsAppearancePage(
    vm: PlayerViewModel,
    ui: UiState,
    onOpenLayout: () -> Unit,
) {
    val cs = MiuixTheme.colorScheme
    val haptics = rememberHaptics()
    val themeReveal = LocalThemeRevealState.current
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
        item("appearance_theme_colors") {
            val themeModes = listOf(
                UiTheme.SYSTEM to "Theo hệ thống",
                UiTheme.LIGHT to "Sáng",
                UiTheme.DARK to "Tối",
            )
            val colorSources = listOf(
                ColorMode.MIUIX_DEFAULT to "Miuix mặc định",
                ColorMode.SYSTEM_WALLPAPER to "Monet theo hình nền",
                ColorMode.CUSTOM_SEED to "Monet theo màu chọn",
                ColorMode.COVER_ART to "Monet theo ảnh bìa",
            )
            var themeOrigin by remember { mutableStateOf(Offset.Zero) }

            Column {
                SettingsSubHeader("Chủ đề & màu sắc")
                Card(Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                    ReaderDropdownPreference(
                        title = "Chủ đề",
                        items = themeModes.map { it.second },
                        selectedIndex = themeModes.indexOfFirst { it.first == ui.uiTheme },
                        modifier = Modifier.onGloballyPositioned { themeOrigin = it.boundsInWindow().center },
                        onSelectedIndexChange = { index ->
                            val mode = themeModes[index].first
                            if (ui.uiTheme != mode) {
                                val reveal = themeReveal
                                if (reveal == null) vm.setUiTheme(mode)
                                else scope.launch {
                                    reveal.reveal(themeOrigin, cs.surface, smooth = ui.smoothAnimations) {
                                        vm.setUiTheme(mode)
                                    }
                                }
                            }
                        },
                    )
                    ReaderDivider()
                    SwitchPreference(
                        title = "Đen tuyền AMOLED",
                        summary = "Dùng nền đen tuyệt đối trong chế độ tối",
                        checked = ui.amoledDark,
                        onCheckedChange = vm::setAmoledDark,
                    )
                    ReaderDivider()
                    ReaderDropdownPreference(
                        title = "Bảng màu",
                        items = colorSources.map { it.second },
                        selectedIndex = colorSources.indexOfFirst { it.first == ui.colorMode },
                        onSelectedIndexChange = { vm.setColorMode(colorSources[it].first) },
                    )
                    AnimatedVisibility(
                        visible = ui.colorMode == ColorMode.CUSTOM_SEED,
                        enter = Motion.expandFadeEnter(ui.smoothAnimations),
                        exit = Motion.shrinkFadeExit(ui.smoothAnimations),
                    ) {
                        Column(
                            Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text("Màu gốc Monet", style = MiuixTheme.textStyles.body2, color = cs.onSurfaceVariantSummary)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                MONET.entries.forEach { (name, colorHex) ->
                                    ColorSeedDot(
                                        color = hex(colorHex),
                                        selected = name == ui.monetSeed,
                                        onClick = { vm.setSeed(name) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item("appearance_layout_nav") {
            Column {
                SettingsSubHeader("Bố cục & hiển thị")
                Card(Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                    ArrowPreference(
                        title = "Tuỳ chỉnh bố cục & hiển thị",
                        summary = "Bo góc: ${ui.coverRadius.label} · Tiến độ bìa: ${if (ui.showCoverProgress) "Bật" else "Tắt"}",
                        onClick = onOpenLayout,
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
                SettingsSubHeader("Trình phát & hiệu ứng")
                Card(Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                    SwitchPreference(
                        title = "Hiệu ứng chuyển cảnh mượt",
                        summary = "Bật chuyển động ở những màn hình có hiệu ứng tùy chọn",
                        checked = ui.smoothAnimations,
                        onCheckedChange = vm::setSmoothAnimations,
                    )
                    ReaderDivider()
                    ReaderDropdownPreference(
                        title = "Quay lại có xem trước",
                        items = BackPreviewStyle.entries.map { it.label },
                        selectedIndex = ui.backPreviewStyle.ordinal,
                        onSelectedIndexChange = { vm.setBackPreviewStyle(BackPreviewStyle.entries[it]) },
                    )
                    ReaderDivider()
                    SwitchPreference(
                        title = "Giữ màn hình luôn sáng",
                        summary = "Giữ màn hình sáng khi đang mở lời truyện",
                        checked = ui.keepScreenAwake,
                        onCheckedChange = vm::setKeepScreenAwake,
                    )
                    ReaderDivider()
                    ReaderDropdownPreference(
                        title = "Tần số quét màn hình",
                        items = frameRates.map { it.second },
                        selectedIndex = frameRates.indexOfFirst { it.first == ui.frameRateMode },
                        onSelectedIndexChange = { vm.setFrameRateMode(frameRates[it].first) },
                    )
                }
            }
        }

        // 4. Phản hồi rung
        item("appearance_haptics") {
            var intensityDraft by remember(ui.hapticIntensity) {
                mutableFloatStateOf(ui.hapticIntensity.toFloat())
            }
            Column(Modifier.fillMaxWidth()) {
                SettingsSubHeader("Phản hồi rung")
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(nbGroupedTileShape(0, 1)).background(cs.surfaceContainer)
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SettingsSwitchRow(
                        title = "Rung khi thao tác",
                        subtitle = "Nút, vuốt, cuộn, đổi tab và thao tác quay lại",
                        checked = ui.hapticEnabled,
                        onCheckedChange = { enabled ->
                            vm.setHapticEnabled(enabled)
                            if (enabled) haptics.preview(ui.hapticIntensity, force = true)
                        },
                    )
                    AnimatedVisibility(
                        visible = ui.hapticEnabled,
                        enter = Motion.expandFadeEnter(ui.smoothAnimations),
                        exit = Motion.shrinkFadeExit(ui.smoothAnimations),
                    ) {
                        Column {
                            val label = when {
                                intensityDraft < 34f -> "Nhẹ"
                                intensityDraft < 68f -> "Vừa"
                                else -> "Mạnh"
                            }
                            Text(
                                "Cường độ: $label · ${intensityDraft.roundToInt()}%",
                                style = MiuixTheme.textStyles.body2,
                                color = cs.onSurfaceVariantSummary,
                            )
                            Slider(
                                value = intensityDraft,
                                onValueChange = { intensityDraft = it },
                                onValueChangeFinished = {
                                    val level = intensityDraft.roundToInt().coerceIn(1, 100)
                                    vm.setHapticIntensity(level)
                                    haptics.preview(level)
                                },
                                valueRange = 1f..100f,
                                steps = 9,
                            )
                        }
                    }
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
        Triple(SettingsRoute.APPEARANCE_LAYOUT_UI, "Kiểu Giao Diện", Pair(ui.uiStyle.title, ReaderIcons.Theme)),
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
                        if (idx > 0) ReaderDivider()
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
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("Bo góc ảnh bìa", style = MiuixTheme.textStyles.title4.copy(fontSize = 15.sp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(
                                CoverRadiusStyle.SOFT to "Vừa phải",
                                CoverRadiusStyle.ROUND to "Tròn mềm",
                                CoverRadiusStyle.SHARP to "Vuông gọn",
                            ).forEach { (style, label) ->
                                OptionPillButton(
                                    label = label,
                                    selected = ui.coverRadius == style,
                                    onClick = { vm.setCoverRadius(style) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }

                    ReaderDivider()
                    SettingsToggleTile(
                        title = "Hiển thị tiến độ trên bìa truyện",
                        subtitle = "Hiện thanh phần trăm chương đã nghe ngay trên ảnh bìa",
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
internal fun SettingsUiStylePage(vm: PlayerViewModel, ui: UiState) {
    val cs = MiuixTheme.colorScheme
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = SettingsOuterPadding,
            top = LocalSettingsHeaderInset.current + 4.dp,
            end = SettingsOuterPadding,
            bottom = 28.dp + LocalBottomBarInset.current,
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item("ui_style_hdr") {
            SettingsSubHeader("Ngôn ngữ thiết kế toàn ứng dụng (${UiStyle.entries.size} kiểu)")
        }
        items(UiStyle.entries.size, key = { UiStyle.entries[it].id }) { idx ->
            val style = UiStyle.entries[idx]
            val selected = ui.uiStyle == style
            val shape = RoundedCornerShape(24.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape).background(if (selected) cs.secondaryContainer else cs.surface)
                    .clip(shape)
                    .noGrayClick { vm.setUiStyle(style) }
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                UiStylePreviewCard(style = style)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = style.title,
                            style = MiuixTheme.textStyles.title4.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                            color = if (selected) cs.onSecondaryContainer else cs.onSurface,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = style.subtitle,
                            style = MiuixTheme.textStyles.body2,
                            color = if (selected) cs.onSecondaryContainer.copy(alpha = 0.85f) else cs.onSurfaceVariantSummary,
                        )
                    }
                    RadioButton(selected = selected, onClick = null)
                }
            }
        }
    }
}

@Composable
private fun UiStylePreviewCard(style: UiStyle) {
    val cs = MiuixTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(84.dp)
            .clip(RoundedCornerShape(16.dp)),
        contentAlignment = Alignment.Center,
    ) {
        when (style) {
            UiStyle.MIUIX -> {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(cs.surfaceContainer)
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(Modifier.size(40.dp).clip(RoundedCornerShape(14.dp)).background(cs.primaryContainer))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(Modifier.fillMaxWidth(0.7f).height(9.dp).clip(CircleShape).background(cs.onSurface.copy(alpha = 0.8f)))
                        Box(Modifier.fillMaxWidth(0.45f).height(7.dp).clip(CircleShape).background(cs.onSurfaceVariantSummary.copy(alpha = 0.45f)))
                    }
                    Box(
                        modifier = Modifier
                            .height(28.dp)
                            .clip(CircleShape)
                            .background(cs.primary)
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("Miuix", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = cs.onPrimary)
                    }
                }
            }
            UiStyle.MINIMALIST -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFFF3F7EC))
                        .padding(10.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White)
                            .border(1.5.dp, Color(0xFF18181B), RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF9CCF54))
                                .border(1.dp, Color(0xFF18181B), RoundedCornerShape(8.dp)),
                        )
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(Modifier.fillMaxWidth(0.6f).height(9.dp).clip(CircleShape).background(Color(0xFF18181B)))
                            Box(Modifier.fillMaxWidth(0.4f).height(7.dp).clip(CircleShape).background(Color(0xFFA1A1AA)))
                        }
                        Box(
                            modifier = Modifier
                                .height(24.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF18181B))
                                .padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("Min", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFC9F086))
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
                "Nhấn giữ Mini Player ở kiểu nổi rồi kéo đến vị trí bạn muốn.",
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                style = MiuixTheme.textStyles.body2,
                color = colors.onSurfaceVariantSummary,
            )
        }
        items(TaskbarStyle.entries.size, key = { TaskbarStyle.entries[it].id }) { index ->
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
                        if (idx > 0) ReaderDivider()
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

        item("player_seek_section") {
            Column(Modifier.fillMaxWidth()) {
                SettingsSubHeader("Bìa trình phát")
                SettingsPreferenceGroup {
                    val entries = listOf(PlayerSeekStyle.LINEAR, PlayerSeekStyle.VINYL)
                    entries.forEachIndexed { idx, style ->
                        if (idx > 0) ReaderDivider()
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
private fun ColorSeedDot(
    color: Color,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val cs = MiuixTheme.colorScheme
    val smooth = LocalUiStyleConfig.current.smoothAnimations
    val borderWidth by animateDpAsState(
        targetValue = if (selected) 3.dp else 1.dp,
        animationSpec = Motion.spatialDp(smooth),
        label = "seedBorderWidth",
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) cs.onSurface else cs.dividerLine,
        animationSpec = Motion.effectsColor(smooth),
        label = "seedBorderColor",
    )
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.12f else 1f,
        animationSpec = Motion.spatialFloat(smooth),
        label = "seedScale",
    )
    Box(
        Modifier
            .size(40.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(color)
            .border(borderWidth, borderColor, CircleShape)
            .noGrayClick(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            val checkTint = if (color.luminance() > 0.55f) Color.Black else Color.White
            Icon(ReaderIcons.Ok, "Đã chọn", tint = checkTint, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun OptionPillButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MiuixTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = modifier.height(38.dp),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) cs.secondaryContainer else cs.surface,
        border = BorderStroke(1.dp, if (selected) cs.primary else cs.dividerLine),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
            Text(
                text = label,
                style = MiuixTheme.textStyles.footnote1,
                color = if (selected) cs.onSecondaryContainer else cs.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
