package com.novel.book.app.presentation.screens
import androidx.compose.animation.core.snap

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import com.novel.book.app.model.ColorMode
import com.novel.book.app.model.CoverRadiusStyle
import com.novel.book.app.model.FrameRateMode
import com.novel.book.app.model.MONET
import com.novel.book.app.model.PlayerLayoutStyle
import com.novel.book.app.model.PlayerSeekStyle
import com.novel.book.app.model.TaskbarStyle
import com.novel.book.app.model.UiStyle
import com.novel.book.app.model.UiTheme
import com.novel.book.app.presentation.LocalBottomBarInset
import com.novel.book.app.presentation.PlayerViewModel
import com.novel.book.app.presentation.UiState
import com.novel.book.app.presentation.components.M3ExpressiveSlider
import com.novel.book.app.presentation.components.WallpaperFrameIcon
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
import com.novel.book.app.presentation.theme.nbCardSurface
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SettingsAppearancePage(
    vm: PlayerViewModel,
    ui: UiState,
    onOpenLayout: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    val themeReveal = LocalThemeRevealState.current
    val scope = rememberCoroutineScope()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = SettingsOuterPadding,
            top = 4.dp,
            end = SettingsOuterPadding,
            bottom = 28.dp + LocalBottomBarInset.current,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // 1. Chủ đề & màu sắc
        item("appearance_theme_colors") {
            Column(Modifier.fillMaxWidth()) {
                SettingsSubHeader("Chủ đề & màu sắc")
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    // Sáng tối
                    val topShape = nbGroupedTileShape(0, 3)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .nbCardSurface(shape = topShape)
                            .padding(SettingsCardPadding),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("Sáng tối", style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp))
                        ThemeModeSelector(
                            selected = ui.uiTheme,
                            onSelect = { mode, origin ->
                                if (ui.uiTheme != mode) {
                                    val reveal = themeReveal
                                    if (reveal == null) vm.setUiTheme(mode)
                                    else scope.launch {
                                        reveal.reveal(origin, cs.surface, smooth = ui.smoothAnimations) { vm.setUiTheme(mode) }
                                    }
                                }
                            },
                        )
                    }

                    // Đen tuyền AMOLED
                    SettingsToggleTile(
                        title = "Đen tuyền AMOLED",
                        subtitle = "Dùng nền đen tuyệt đối khi bật chế độ tối để tiết kiệm pin",
                        checked = ui.amoledDark,
                        onCheckedChange = { vm.setAmoledDark(it) },
                        shape = nbGroupedTileShape(1, 3),
                    )

                    // Nguồn màu + Monet palette
                    val bottomShape = nbGroupedTileShape(2, 3)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .nbCardSurface(shape = bottomShape)
                            .padding(SettingsCardPadding),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("Nguồn màu", style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ColorSourceCard(
                                label = "Hình nền",
                                selected = ui.colorMode == ColorMode.SYSTEM_WALLPAPER,
                                onClick = { vm.setColorMode(ColorMode.SYSTEM_WALLPAPER) },
                                modifier = Modifier.weight(1f),
                                iconContent = { tint -> WallpaperFrameIcon(modifier = Modifier.size(18.dp), tint = tint) },
                            )
                            ColorSourceCard(
                                label = "Tự chọn",
                                selected = ui.colorMode == ColorMode.CUSTOM_SEED,
                                onClick = { vm.setColorMode(ColorMode.CUSTOM_SEED) },
                                modifier = Modifier.weight(1f),
                                iconContent = { tint -> Icon(Icons.Outlined.Palette, null, tint = tint, modifier = Modifier.size(18.dp)) },
                            )
                            ColorSourceCard(
                                label = "Ảnh bìa",
                                selected = ui.colorMode == ColorMode.COVER_ART,
                                onClick = { vm.setColorMode(ColorMode.COVER_ART) },
                                modifier = Modifier.weight(1f),
                                iconContent = { tint -> Icon(Icons.Outlined.Image, null, tint = tint, modifier = Modifier.size(18.dp)) },
                            )
                        }

                        AnimatedVisibility(
                            visible = ui.colorMode == ColorMode.CUSTOM_SEED,
                            enter = Motion.expandFadeEnter(ui.smoothAnimations),
                            exit = Motion.shrinkFadeExit(ui.smoothAnimations),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    "Chọn màu gốc (${MONET.size} màu Monet)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant,
                                )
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
        }

        // 2. Bố cục & hiển thị
        item("appearance_layout_nav") {
            Column(Modifier.fillMaxWidth()) {
                SettingsSubHeader("Bố cục & hiển thị")
                SettingsGroupedTile(
                    title = "Tuỳ chỉnh bố cục & hiển thị",
                    subtitle = "Bo góc: ${ui.coverRadius.label} · Tiến độ bìa: ${if (ui.showCoverProgress) "Bật" else "Tắt"}",
                    shape = nbGroupedTileShape(0, 1),
                    trailingContent = {
                        Icon(
                            Icons.Outlined.ChevronRight,
                            contentDescription = null,
                            tint = cs.onSurfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    onClick = onOpenLayout,
                )
            }
        }

        // 3. Trình phát & hiệu ứng
        item("appearance_effects") {
            var blurDraft by remember(ui.playerBlur) { mutableFloatStateOf(ui.playerBlur.toFloat()) }
            var appBlurDraft by remember(ui.appBlur) { mutableFloatStateOf(ui.appBlur.toFloat()) }
            Column(Modifier.fillMaxWidth()) {
                SettingsSubHeader("Trình phát & hiệu ứng")
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    val blurShape = nbGroupedTileShape(0, 5)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .nbCardSurface(shape = blurShape)
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text("Nền Player", style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp))
                        Text(
                            "Độ mờ nền: ${blurDraft.roundToInt()}% · 0 = tắt nền",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                        )
                        M3ExpressiveSlider(
                            value = blurDraft,
                            onValueChange = {
                                blurDraft = it
                                vm.setPlayerBlurLive(it.roundToInt())
                            },
                            onValueChangeFinished = { vm.setPlayerBlur(blurDraft.roundToInt()) },
                            valueRange = 0f..60f,
                            steps = 11,
                        )
                    }

                    val appBlurShape = nbGroupedTileShape(1, 5)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .nbCardSurface(shape = appBlurShape)
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text("Độ mờ giao diện (Blur)", style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp))
                        Text(
                            "Độ blur Android: ${appBlurDraft.roundToInt()} dp · 0 = tắt",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                        )
                        M3ExpressiveSlider(
                            value = appBlurDraft,
                            onValueChange = {
                                appBlurDraft = it
                                vm.setAppBlurLive(it.roundToInt())
                            },
                            onValueChangeFinished = { vm.setAppBlur(appBlurDraft.roundToInt()) },
                            valueRange = 0f..32f,
                            steps = 15,
                        )
                    }

                    SettingsToggleTile(
                        title = "Hiệu ứng chuyển cảnh mượt",
                        subtitle = "Bật chuyển động chuyển trang, mở trình phát và thanh nổi",
                        checked = ui.smoothAnimations,
                        onCheckedChange = { vm.setSmoothAnimations(it) },
                        shape = nbGroupedTileShape(2, 5),
                    )

                    SettingsToggleTile(
                        title = "Giữ màn hình luôn sáng",
                        subtitle = "Không tự tắt màn hình khi đang mở lời truyện Karaoke",
                        checked = ui.keepScreenAwake,
                        onCheckedChange = { vm.setKeepScreenAwake(it) },
                        shape = nbGroupedTileShape(3, 5),
                    )

                    val fpsShape = nbGroupedTileShape(4, 5)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .nbCardSurface(shape = fpsShape)
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("Tần số quét màn hình", style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(
                                FrameRateMode.AUTO to "Tự động",
                                FrameRateMode.FPS_60 to "60 Hz",
                                FrameRateMode.FPS_90 to "90 Hz",
                                FrameRateMode.FPS_120 to "120 Hz",
                            ).forEach { (mode, label) ->
                                OptionPillButton(
                                    label = label,
                                    selected = ui.frameRateMode == mode,
                                    onClick = { vm.setFrameRateMode(mode) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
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
                        .nbCardSurface(shape = nbGroupedTileShape(0, 1))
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
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                            )
                            M3ExpressiveSlider(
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
    val cs = MaterialTheme.colorScheme
    val subItems = listOf(
        Triple(SettingsRoute.APPEARANCE_LAYOUT_UI, "Kiểu Giao Diện", Pair(ui.uiStyle.title, Icons.Outlined.Palette)),
        Triple(SettingsRoute.APPEARANCE_LAYOUT_DOCK, "Kiểu taskbar và Mini Player", Pair(ui.taskbarStyle.title, Icons.Outlined.Smartphone)),
        Triple(
            SettingsRoute.APPEARANCE_LAYOUT_PLAYER,
            "Kiểu Player",
            Pair("${ui.playerLayoutStyle.label} · ${ui.playerSeekStyle.label}", Icons.Outlined.VolumeUp),
        ),
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = SettingsOuterPadding,
            top = 4.dp,
            end = SettingsOuterPadding,
            bottom = 28.dp + LocalBottomBarInset.current,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item("layout_custom") {
            Column(Modifier.fillMaxWidth()) {
                SettingsSubHeader("Tuỳ biến giao diện")
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    subItems.forEachIndexed { idx, (id, title, meta) ->
                        SettingsGroupedTile(
                            title = title,
                            subtitle = meta.first,
                            shape = nbGroupedTileShape(idx, subItems.size),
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
                                    Icons.Outlined.ChevronRight,
                                    null,
                                    tint = cs.onSurfaceVariant.copy(alpha = 0.6f),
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
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    val topShape = nbGroupedTileShape(0, 2)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .nbCardSurface(shape = topShape)
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("Bo góc ảnh bìa", style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp))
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

                    SettingsToggleTile(
                        title = "Hiển thị tiến độ trên bìa truyện",
                        subtitle = "Hiện thanh phần trăm chương đã nghe ngay trên ảnh bìa",
                        checked = ui.showCoverProgress,
                        onCheckedChange = { vm.setShowCoverProgress(it) },
                        shape = nbGroupedTileShape(1, 2),
                    )
                }
            }
        }
    }
}

@Composable
internal fun SettingsUiStylePage(vm: PlayerViewModel, ui: UiState) {
    val cs = MaterialTheme.colorScheme
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = SettingsOuterPadding,
            top = 4.dp,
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
                    .nbCardSurface(shape = shape, active = selected)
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
                            style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                            color = if (selected) cs.onSecondaryContainer else cs.onSurface,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = style.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (selected) cs.onSecondaryContainer.copy(alpha = 0.85f) else cs.onSurfaceVariant,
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
    val cs = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(84.dp)
            .clip(RoundedCornerShape(16.dp)),
        contentAlignment = Alignment.Center,
    ) {
        when (style) {
            UiStyle.MORNYE -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    cs.surfaceContainerLow,
                                    cs.primaryContainer.copy(alpha = 0.45f),
                                ),
                            ),
                        )
                        .padding(10.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .height(34.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(cs.surface)
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(Modifier.size(18.dp).clip(RoundedCornerShape(6.dp)).background(cs.primary))
                        Box(Modifier.fillMaxWidth(0.55f).height(7.dp).clip(CircleShape).background(cs.onSurface.copy(alpha = 0.78f)))
                    }
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth(0.86f)
                            .height(24.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.32f))
                            .padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Box(
                            modifier = Modifier
                                .height(16.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.78f))
                                .padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("Mornye", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = cs.primary)
                        }
                        Box(Modifier.size(12.dp, 6.dp).clip(CircleShape).background(cs.onSurface.copy(alpha = 0.35f)))
                        Box(Modifier.size(12.dp, 6.dp).clip(CircleShape).background(cs.onSurface.copy(alpha = 0.35f)))
                    }
                }
            }
            UiStyle.MD3 -> {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(cs.surface)
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(Modifier.size(40.dp).clip(RoundedCornerShape(14.dp)).background(cs.primaryContainer))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(Modifier.fillMaxWidth(0.7f).height(9.dp).clip(CircleShape).background(cs.onSurface.copy(alpha = 0.8f)))
                        Box(Modifier.fillMaxWidth(0.45f).height(7.dp).clip(CircleShape).background(cs.onSurfaceVariant.copy(alpha = 0.45f)))
                    }
                    Box(
                        modifier = Modifier
                            .height(28.dp)
                            .clip(CircleShape)
                            .background(cs.primary)
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("MD3", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = cs.onPrimary)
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
internal fun SettingsTaskbarStylePage(vm: PlayerViewModel, ui: UiState) {
    val cs = MaterialTheme.colorScheme
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = SettingsOuterPadding,
            top = 4.dp,
            end = SettingsOuterPadding,
            bottom = 28.dp + LocalBottomBarInset.current,
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item("dock_hdr") {
            SettingsSubHeader("Chọn kiểu Taskbar & Mini Player (2 kiểu)")
        }
        items(TaskbarStyle.entries.size, key = { TaskbarStyle.entries[it].id }) { idx ->
            val style = TaskbarStyle.entries[idx]
            val selected = ui.taskbarStyle == style
            val shape = RoundedCornerShape(24.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .nbCardSurface(shape = shape, active = selected)
                    .clip(shape)
                    .noGrayClick { vm.setTaskbarStyle(style) }
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(cs.surfaceContainerLowest)
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    TaskbarPreviewDiagram(style = style)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = style.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                            color = if (selected) cs.onSecondaryContainer else cs.onSurface,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = style.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (selected) cs.onSecondaryContainer.copy(alpha = 0.85f) else cs.onSurfaceVariant,
                        )
                    }
                    RadioButton(selected = selected, onClick = null)
                }
            }
        }
    }
}

@Composable
private fun TaskbarPreviewDiagram(style: TaskbarStyle) {
    val cs = MaterialTheme.colorScheme
    when (style) {
        TaskbarStyle.FLOATING_PILL -> {
            Row(
                modifier = Modifier
                    .width(230.dp)
                    .height(40.dp)
                    .clip(CircleShape)
                    .background(cs.surfaceContainer)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 36.dp, height = 22.dp)
                        .clip(CircleShape)
                        .background(cs.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.size(9.dp).clip(CircleShape).background(cs.primary))
                }
                Box(Modifier.size(9.dp).clip(CircleShape).background(cs.onSurfaceVariant.copy(alpha = 0.4f)))
                Box(Modifier.size(9.dp).clip(CircleShape).background(cs.onSurfaceVariant.copy(alpha = 0.4f)))
            }
        }
        TaskbarStyle.PILL_CD -> {
            Row(
                modifier = Modifier.width(245.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clip(CircleShape)
                        .background(cs.surfaceContainer)
                        .border(1.dp, cs.outlineVariant, CircleShape)
                        .padding(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(cs.surfaceContainerLowest),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(Modifier.size(9.dp).clip(CircleShape).background(cs.onSurface))
                    }
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        Box(Modifier.size(9.dp).clip(CircleShape).background(cs.onSurfaceVariant.copy(alpha = 0.4f)))
                    }
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        Box(Modifier.size(9.dp).clip(CircleShape).background(cs.onSurfaceVariant.copy(alpha = 0.4f)))
                    }
                }
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(cs.primaryContainer)
                        .border(1.5.dp, cs.outlineVariant, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(cs.surfaceContainerLowest)
                            .border(1.dp, cs.outline, CircleShape),
                    )
                }
            }
        }
    }
}

@Composable
internal fun SettingsPlayerStylePage(vm: PlayerViewModel, ui: UiState) {
    val cs = MaterialTheme.colorScheme
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = SettingsOuterPadding,
            top = 4.dp,
            end = SettingsOuterPadding,
            bottom = 28.dp + LocalBottomBarInset.current,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item("player_layout_section") {
            Column(Modifier.fillMaxWidth()) {
                SettingsSubHeader("Bố cục màn hình Player")
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    val entries = PlayerLayoutStyle.entries
                    entries.forEachIndexed { idx, style ->
                        SettingsRadioTile(
                            title = style.label,
                            subtitle = style.description,
                            selected = ui.playerLayoutStyle == style,
                            shape = nbGroupedTileShape(idx, entries.size),
                            leadingContent = { PlayerLayoutSchematic(style) },
                            onClick = { vm.setPlayerLayoutStyle(style) },
                        )
                    }
                }
            }
        }

        item("player_seek_section") {
            Column(Modifier.fillMaxWidth()) {
                SettingsSubHeader("Thanh tiến trình & hiệu ứng phát")
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    val entries = PlayerSeekStyle.entries
                    entries.forEachIndexed { idx, style ->
                        SettingsRadioTile(
                            title = style.label,
                            subtitle = style.description,
                            selected = ui.playerSeekStyle == style,
                            shape = nbGroupedTileShape(idx, entries.size),
                            leadingContent = { PlayerSeekPreview(style) },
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
    val cs = MaterialTheme.colorScheme
    val isNight = false
    val frameBg = cs.surfaceContainerHighest
    val accent = cs.primary
    Column(
        modifier = Modifier
            .size(width = 42.dp, height = 56.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(frameBg)
            .border(1.dp, cs.outlineVariant, RoundedCornerShape(10.dp))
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
                    Box(Modifier.fillMaxWidth(0.75f).height(3.dp).clip(CircleShape).background(cs.onSurfaceVariant.copy(alpha = 0.45f)))
                    Box(Modifier.fillMaxWidth(0.85f).height(3.dp).clip(CircleShape).background(cs.onSurfaceVariant.copy(alpha = 0.45f)))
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
private fun PlayerSeekPreview(style: PlayerSeekStyle) {
    val cs = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(cs.surfaceContainerHighest),
        contentAlignment = Alignment.Center,
    ) {
        when (style) {
            PlayerSeekStyle.WAVE -> {
                val primary = cs.primary
                Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = 7.dp)) {
                    val cy = size.height / 2f
                    val path = Path().apply {
                        moveTo(0f, cy)
                        for (i in 1..24) {
                            val t = i / 24f
                            val x = t * size.width
                            val y = cy + sin(t * 3f * 2f * PI.toFloat()) * (size.height * 0.16f)
                            lineTo(x, y)
                        }
                    }
                    drawPath(path, color = primary, style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round))
                }
            }
            PlayerSeekStyle.LINEAR -> {
                val primary = cs.primary
                val track = cs.outlineVariant
                Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = 7.dp)) {
                    val cy = size.height / 2f
                    drawLine(track, Offset(0f, cy), Offset(size.width, cy), strokeWidth = 3.5.dp.toPx(), cap = StrokeCap.Round)
                    drawLine(primary, Offset(0f, cy), Offset(size.width * 0.6f, cy), strokeWidth = 4.dp.toPx(), cap = StrokeCap.Round)
                    drawRoundRect(
                        color = primary,
                        topLeft = Offset(size.width * 0.6f - 2.dp.toPx(), cy - 7.dp.toPx()),
                        size = Size(4.dp.toPx(), 14.dp.toPx()),
                        cornerRadius = CornerRadius(2.dp.toPx()),
                    )
                }
            }
            PlayerSeekStyle.VINYL -> {
                val primary = cs.primary
                val disc = cs.onSurface.copy(alpha = 0.85f)
                val centerBg = cs.surfaceContainerHighest
                Canvas(modifier = Modifier.size(30.dp)) {
                    drawCircle(color = disc, radius = size.minDimension / 2f)
                    drawCircle(color = primary.copy(alpha = 0.35f), radius = size.minDimension * 0.35f, style = Stroke(1.2.dp.toPx()))
                    drawCircle(color = primary, radius = size.minDimension * 0.20f)
                    drawCircle(color = centerBg, radius = size.minDimension * 0.08f)
                }
            }
        }
    }
}

@Composable
private fun ThemeModeSelector(
    selected: UiTheme,
    onSelect: (UiTheme, Offset) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val options = remember {
        listOf(
            Triple(UiTheme.DARK, Icons.Outlined.DarkMode, "Tối"),
            Triple(UiTheme.LIGHT, Icons.Outlined.LightMode, "Sáng"),
            Triple(UiTheme.SYSTEM, Icons.Outlined.PhoneAndroid, "Máy"),
        )
    }
    val selectedIndex = options.indexOfFirst { it.first == selected }.coerceAtLeast(0)
    val smooth = LocalUiStyleConfig.current.smoothAnimations
    val indicatorPosition by animateFloatAsState(
        targetValue = selectedIndex.toFloat(),
        animationSpec = if (smooth) Motion.TabPageSpring else snap(),
        label = "themeModeIndicator",
    )
    var innerWidthPx by remember { mutableIntStateOf(0) }
    val selectorHeight = maxOf(76.dp, (54f + 18f * LocalDensity.current.fontScale).dp)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = cs.surfaceContainerLowest,
        border = BorderStroke(1.dp, cs.outlineVariant),
    ) {
        Box(Modifier.fillMaxWidth().height(selectorHeight).padding(4.dp)) {
            Box(Modifier.fillMaxSize().onSizeChanged { innerWidthPx = it.width }) {
                Box(
                    Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(1f / options.size)
                        .graphicsLayer {
                            translationX = innerWidthPx * indicatorPosition / options.size
                        }
                        .clip(RoundedCornerShape(18.dp))
                        .background(cs.primaryContainer),
                )
                Row(Modifier.fillMaxSize()) {
                    options.forEach { (mode, icon, label) ->
                        ThemeModeItem(
                            icon = icon,
                            label = label,
                            selected = mode == selected,
                            modifier = Modifier.weight(1f),
                            onClick = { origin -> onSelect(mode, origin) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemeModeItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: (Offset) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val smooth = LocalUiStyleConfig.current.smoothAnimations
    var centerInWindow by remember { mutableStateOf(Offset.Zero) }
    val contentColor by animateColorAsState(
        targetValue = if (selected) cs.onPrimary else cs.onSurfaceVariant,
        animationSpec = Motion.effectsColor(smooth),
        label = "themeModeContent",
    )
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.10f else 1f,
        animationSpec = Motion.spatialFloat(smooth),
        label = "themeModeIcon",
    )
    Column(
        modifier
            .fillMaxHeight()
            .onGloballyPositioned { centerInWindow = it.boundsInWindow().center }
            .clip(RoundedCornerShape(18.dp))
            .noGrayClick { onClick(centerInWindow) }
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            icon,
            null,
            tint = contentColor,
            modifier = Modifier.size(22.dp).graphicsLayer {
                scaleX = iconScale
                scaleY = iconScale
            },
        )
        Spacer(Modifier.height(4.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) cs.primary else cs.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ColorSourceCard(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconContent: @Composable (Color) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = if (selected) cs.secondaryContainer else cs.surfaceContainerLowest,
        border = BorderStroke(1.5.dp, if (selected) cs.primary else cs.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) cs.primary else cs.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                iconContent(if (selected) cs.onPrimary else cs.onSurfaceVariant)
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) cs.onSecondaryContainer else cs.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ColorSeedDot(
    color: Color,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val smooth = LocalUiStyleConfig.current.smoothAnimations
    val borderWidth by animateDpAsState(
        targetValue = if (selected) 3.dp else 1.dp,
        animationSpec = Motion.spatialDp(smooth),
        label = "seedBorderWidth",
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) cs.onSurface else cs.outlineVariant,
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
            Icon(Icons.Filled.Check, "Đã chọn", tint = Color.White, modifier = Modifier.size(18.dp))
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
    val cs = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = modifier.height(38.dp),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) cs.secondaryContainer else cs.surfaceContainerLowest,
        border = BorderStroke(1.dp, if (selected) cs.primary else cs.outlineVariant),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) cs.onSecondaryContainer else cs.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
