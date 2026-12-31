package com.novel.book.app.presentation.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.maxLengthReject
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.novel.book.app.presentation.LocalBottomBarInset
import com.novel.book.app.presentation.ReaderDialog
import com.novel.book.app.presentation.ReaderDropdownPreference
import com.novel.book.app.presentation.components.LocalReaderWallpaper
import com.novel.book.app.presentation.components.WallpaperCard
import com.novel.book.app.presentation.components.WallpaperKind
import com.novel.book.app.presentation.components.WallpaperColorSlot
import com.novel.book.app.presentation.components.colorSlots
import java.io.IOException
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import com.novel.book.app.presentation.components.ReaderBasicComponent as BasicComponent
import top.yukonga.miuix.kmp.basic.ColorPalette
import top.yukonga.miuix.kmp.basic.Text
import com.novel.book.app.presentation.components.ReaderTextButton as TextButton
import com.novel.book.app.presentation.components.ReaderThemedTextField as TextField
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.novel.book.app.presentation.components.ReaderArrowPreference as ArrowPreference
import com.novel.book.app.presentation.components.PreciseSliderPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import com.novel.book.app.presentation.components.readerModalTextButtonColors
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole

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
    val canAnimate = !com.novel.book.app.engine.RenderRecovery.restricted && isRuntimeShaderSupported()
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
                if (photo) {
                    SwitchPreference(
                        title = "Lớp phủ chế độ sáng",
                        summary = "Phủ nhẹ màu nền giao diện (35%) lên ảnh khi dùng chế độ sáng",
                        checked = options.lightOverlay,
                        enabled = enabled,
                        onCheckedChange = { checked -> wallpaper.update { it.copy(lightOverlay = checked) } },
                    )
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
                colors = readerModalTextButtonColors(GlassDialogButtonRole.Destructive),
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

private fun Int.toWallpaperHex(): String {
    val argb = toUInt()
    return if (argb shr 24 == 0xFFu) {
        "#" + (argb and 0xFFFFFFu).toString(16).padStart(6, '0').uppercase()
    } else {
        "#" + argb.toString(16).padStart(8, '0').uppercase()
    }
}

private fun String.toWallpaperArgb(): Int? {
    val digits = trim().removePrefix("#")
    if (digits.length != 6 && digits.length != 8) return null
    if (digits.any { it !in '0'..'9' && it.lowercaseChar() !in 'a'..'f' }) return null
    val value = digits.toUInt(16)
    return (if (digits.length == 6) value or 0xFF000000u else value).toInt()
}

@Composable
internal fun WallpaperColorDialog(
    title: String,
    current: Int?,
    onDismiss: () -> Unit,
    onSave: (Int) -> Unit,
) {
    val initialColor = current?.let(::Color) ?: MiuixTheme.colorScheme.primary
    val hex = rememberTextFieldState(initialText = initialColor.toArgb().toHexString(HexFormat.UpperCase))
    val selected = hex.text.toString().toWallpaperArgb()
    val paletteColor = selected?.let(::Color) ?: initialColor
    ReaderDialog(show = true, title = title, onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val red = (paletteColor.red * 255).roundToInt()
            val green = (paletteColor.green * 255).roundToInt()
            val blue = (paletteColor.blue * 255).roundToInt()
            val alpha = (paletteColor.alpha * 100).roundToInt() / 100f
            Text("RGBA: $red, $green, $blue, $alpha")
            ColorPalette(
                color = paletteColor,
                onColorChanged = { color ->
                    hex.setTextAndPlaceCursorAtEnd(color.toArgb().toHexString(HexFormat.UpperCase))
                },
                showPreview = false,
            )
            TextField(
                state = hex,
                lineLimits = TextFieldLineLimits.SingleLine,
                inputTransformation = WallpaperHexInput,
                leadingIcon = { Text("HEX: #", modifier = Modifier.padding(start = 16.dp)) },
                modifier = Modifier.fillMaxWidth(),
            )
            TextButton(
                text = "Áp dụng",
                enabled = selected != null,
                colors = readerModalTextButtonColors(GlassDialogButtonRole.Primary),
                modifier = Modifier.fillMaxWidth(),
                onClick = { selected?.let(onSave) },
            )
        }
    }
}

private val WallpaperHexInput = InputTransformation {
    val input = asCharSequence()
    val filtered = input.filter { it in '0'..'9' || it.lowercaseChar() in 'a'..'f' }.toString().uppercase()
    if (input.toString() != filtered) replace(0, length, filtered)
}.maxLengthReject(8)

@Composable
private fun WallpaperSlider(
    title: String,
    value: Int,
    enabled: Boolean,
    maxPercent: Int = 100,
    onSave: (Int) -> Unit,
) {
    var draft by remember(value) { mutableFloatStateOf(value.toFloat()) }
    PreciseSliderPreference(
        title = title,
        value = draft,
        valueText = { "${it.roundToInt()}%" },
        defaultValue = 0f,
        inputUnit = "%",
        enabled = enabled,
        onValueChange = { draft = it },
        onValueChangeFinished = { onSave(draft.roundToInt().coerceIn(0, maxPercent)) },
        valueRange = 0f..maxPercent.toFloat(),
    )
}
