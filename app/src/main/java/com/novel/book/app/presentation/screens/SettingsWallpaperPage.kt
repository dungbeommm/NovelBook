package com.novel.book.app.presentation.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.novel.book.app.presentation.LocalBottomBarInset
import com.novel.book.app.presentation.ReaderDialog
import com.novel.book.app.presentation.ReaderDropdownPreference
import com.novel.book.app.presentation.components.LocalReaderWallpaper
import com.novel.book.app.presentation.components.MAX_WALLPAPER_CARD_OPACITY
import com.novel.book.app.presentation.components.WallpaperCard
import com.novel.book.app.presentation.components.WallpaperKind
import java.io.IOException
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.TextButton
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
