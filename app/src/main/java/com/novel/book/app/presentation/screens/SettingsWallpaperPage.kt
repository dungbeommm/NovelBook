package com.novel.book.app.presentation.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.novel.book.app.presentation.LocalBottomBarInset
import com.novel.book.app.presentation.ReaderDialog
import com.novel.book.app.presentation.ReaderDropdownPreference
import com.novel.book.app.presentation.components.LocalReaderWallpaper
import com.novel.book.app.presentation.components.MAX_WALLPAPER_CARD_OPACITY
import com.novel.book.app.presentation.components.WallpaperCard
import com.novel.book.app.presentation.components.WallpaperKind
import com.novel.book.app.presentation.components.WallpaperColorSlot
import com.novel.book.app.presentation.components.colorSlots
import java.io.IOException
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SliderPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported

@Composable
internal fun SettingsWallpaperPage() {
    val wallpaper = LocalReaderWallpaper.current?.state ?: return
    val options = wallpaper.options
    val scope = rememberCoroutineScope()
    var importing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmRemove by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            importing = true
            error = null
            try {
                wallpaper.import(uri)
            } catch (failure: IOException) {
                error = failure.message ?: "Không lưu được hình nền."
            } catch (_: SecurityException) {
                error = "Không có quyền đọc ảnh đã chọn."
            } finally {
                importing = false
            }
        }
    }
    val photo = options.kind == WallpaperKind.IMAGE
    val available = !photo || wallpaper.hasImage
    val enabled = available && options.enabled && !importing
    val canAnimate = isRuntimeShaderSupported()
    val palette = wallpaper.palettes[options.kind].orEmpty()
    var editingColor by remember(options.kind) { mutableStateOf<WallpaperColorSlot?>(null) }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = SettingsOuterPadding,
            top = LocalSettingsHeaderInset.current + 4.dp,
            end = SettingsOuterPadding,
            bottom = 24.dp + LocalBottomBarInset.current,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            WallpaperCard(Modifier.fillMaxWidth()) {
                ReaderDropdownPreference(
                    title = "Kiểu hình nền",
                    items = WallpaperKind.entries.map { it.label },
                    selectedIndex = options.kind.ordinal,
                    enabled = !importing,
                    onSelectedIndexChange = { index ->
                        val kind = WallpaperKind.entries[index]
                        wallpaper.update { it.copy(kind = kind, enabled = true) }
                    },
                )
                SwitchPreference(
                    title = "Hiện hình nền",
                    summary = "Dùng chung cho các trang trong ứng dụng",
                    checked = available && options.enabled,
                    enabled = available && !importing,
                    onCheckedChange = { checked -> wallpaper.update { it.copy(enabled = checked) } },
                )
                if (photo) {
                    ArrowPreference(
                        title = "Chọn ảnh nền",
                        summary = if (importing) "Đang chuẩn bị ảnh…" else null,
                        enabled = !importing,
                        onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    )
                    if (wallpaper.hasImage) {
                        ArrowPreference(title = "Xóa ảnh nền", enabled = !importing, onClick = { confirmRemove = true })
                    }
                } else {
                    SwitchPreference(
                        title = "Chuyển động",
                        summary = if (canAnimate) null else "Thiết bị sử dụng nền chuyển màu tĩnh",
                        checked = canAnimate && options.animated,
                        enabled = canAnimate && enabled,
                        onCheckedChange = { checked -> wallpaper.update { it.copy(animated = checked) } },
                    )
                }
                error?.let { BasicComponent(summary = it) }
            }
        }
        if (canAnimate && !photo) {
            item {
                WallpaperCard(Modifier.fillMaxWidth()) {
                    for (slot in options.kind.colorSlots) {
                        ArrowPreference(
                            title = if (options.kind == WallpaperKind.BLACK_HOLE && slot == WallpaperColorSlot.CORE) {
                                "Màu lõi vòng sáng"
                            } else slot.label,
                            summary = palette[slot]?.toWallpaperHex() ?: "Mặc định",
                            onClick = { editingColor = slot },
                        )
                    }
                    ArrowPreference(
                        title = "Về màu mặc định",
                        enabled = palette.isNotEmpty(),
                        onClick = { wallpaper.resetWallpaperColors(options.kind) },
                    )
                }
            }
        }
        item {
            WallpaperCard(Modifier.fillMaxWidth()) {
                WallpaperSlider("Làm mờ hình nền", options.blur, enabled) { value ->
                    wallpaper.update { it.copy(blur = value) }
                }
                WallpaperSlider("Độ tối hình nền", options.dim, enabled) { value ->
                    wallpaper.update { it.copy(dim = value) }
                }
            }
        }
        item {
            WallpaperCard(Modifier.fillMaxWidth()) {
                WallpaperSlider("Làm mờ nền thẻ", options.cardBlur, enabled) { value ->
                    wallpaper.update { it.copy(cardBlur = value) }
                }
                WallpaperSlider("Độ đục của thẻ", options.cardOpacity, enabled, MAX_WALLPAPER_CARD_OPACITY) { value ->
                    wallpaper.update { it.copy(cardOpacity = value) }
                }
            }
        }
    }
    editingColor?.let { slot ->
        WallpaperColorDialog(
            title = if (options.kind == WallpaperKind.BLACK_HOLE && slot == WallpaperColorSlot.CORE) {
                "Màu lõi vòng sáng"
            } else slot.label,
            current = palette[slot],
            onDismiss = { editingColor = null },
            onSave = { color ->
                wallpaper.setWallpaperColor(options.kind, slot, color)
                editingColor = null
            },
        )
    }
    if (confirmRemove) {
        ReaderDialog(
            show = true,
            title = "Xóa ảnh nền?",
            summary = "Ảnh gốc trên máy vẫn được giữ.",
            onDismissRequest = { confirmRemove = false },
        ) {
            TextButton(
                text = "Xóa ảnh nền",
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    confirmRemove = false
                    scope.launch { wallpaper.remove() }
                },
            )
        }
    }
}

private val wallpaperColorPresets = listOf(
    "Trắng" to 0xFFFFFFFF.toInt(),
    "Vàng" to 0xFFFFCD76.toInt(),
    "Cam" to 0xFFFF9560.toInt(),
    "Hồng" to 0xFFFF91B7.toInt(),
    "Tím" to 0xFFBDA3F9.toInt(),
    "Lam" to 0xFF79B5FF.toInt(),
    "Lục" to 0xFF85EAB6.toInt(),
)

private fun Int.toWallpaperHex(): String = "#" + (this and 0xFFFFFF)
    .toString(16).padStart(6, '0').uppercase()

@Composable
private fun WallpaperColorDialog(
    title: String,
    current: Int?,
    onDismiss: () -> Unit,
    onSave: (Int) -> Unit,
) {
    var hex by remember(title, current) { mutableStateOf(current?.toWallpaperHex().orEmpty()) }
    val rgb = hex.trim().removePrefix("#")
    val selected = rgb.toIntOrNull(16)?.takeIf { rgb.length == 6 && it in 0..0xFFFFFF }
        ?.or(0xFF000000.toInt())
    ReaderDialog(show = true, title = title, onDismissRequest = onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for ((name, argb) in wallpaperColorPresets) {
                    TextButton(
                        text = name,
                        minHeight = 36.dp,
                        insideMargin = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        onClick = { hex = argb.toWallpaperHex() },
                    )
                }
            }
            TextField(
                value = hex,
                onValueChange = { hex = it },
                label = "Mã màu HEX (ví dụ #79B5FF)",
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            if (selected != null) {
                Box(
                    Modifier.fillMaxWidth().height(24.dp)
                        .background(Color(selected), CircleShape)
                        .border(1.dp, MiuixTheme.colorScheme.onSurface.copy(alpha = 0.22f), CircleShape),
                )
            }
            TextButton(
                text = "Áp dụng",
                enabled = selected != null,
                modifier = Modifier.fillMaxWidth(),
                onClick = { selected?.let(onSave) },
            )
        }
    }
}

@Composable
private fun WallpaperSlider(
    title: String,
    value: Int,
    enabled: Boolean,
    maxPercent: Int = 100,
    onSave: (Int) -> Unit,
) {
    var draft by remember(value) { mutableFloatStateOf(value.toFloat()) }
    SliderPreference(
        title = title,
        value = draft,
        valueText = "${draft.roundToInt()}%",
        enabled = enabled,
        onValueChange = { draft = it },
        onValueChangeFinished = { onSave(draft.roundToInt().coerceIn(0, maxPercent)) },
        valueRange = 0f..maxPercent.toFloat(),
    )
}
