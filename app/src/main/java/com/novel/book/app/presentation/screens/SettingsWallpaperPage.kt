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
import com.novel.book.app.presentation.components.LocalWallpaperPages
import com.novel.book.app.presentation.components.WallpaperPage
import com.novel.book.app.presentation.components.WallpaperCard
import java.io.IOException
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SliderPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference

@Composable
internal fun SettingsWallpaperPage() {
    val pages = LocalWallpaperPages.current ?: return
    val page = pages.previewPage
    val wallpaper = pages[page]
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
    val enabled = wallpaper.hasImage && options.enabled && !importing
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
                    title = "Áp dụng cho",
                    items = WallpaperPage.entries.map { it.label },
                    selectedIndex = page.ordinal,
                    enabled = !importing,
                    onSelectedIndexChange = { index ->
                        pages.previewPage = WallpaperPage.entries[index]
                        error = null
                    },
                )
                ArrowPreference(
                    title = "Chọn ảnh nền",
                    summary = if (importing) "Đang chuẩn bị ảnh…" else null,
                    enabled = !importing,
                    onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                )
                SwitchPreference(
                    title = "Hiện ảnh nền",
                    checked = wallpaper.hasImage && options.enabled,
                    enabled = wallpaper.hasImage && !importing,
                    onCheckedChange = { checked -> wallpaper.update { it.copy(enabled = checked) } },
                )
                if (wallpaper.hasImage) {
                    ArrowPreference(title = "Xóa ảnh nền", enabled = !importing, onClick = { confirmRemove = true })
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
                WallpaperSlider("Độ đục của thẻ", options.cardOpacity, enabled) { value ->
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
private fun WallpaperSlider(title: String, value: Int, enabled: Boolean, onSave: (Int) -> Unit) {
    var draft by remember(value) { mutableFloatStateOf(value.toFloat()) }
    SliderPreference(
        title = title,
        value = draft,
        valueText = "${draft.roundToInt()}%",
        enabled = enabled,
        onValueChange = { draft = it },
        onValueChangeFinished = { onSave(draft.roundToInt().coerceIn(0, 100)) },
        valueRange = 0f..100f,
    )
}
