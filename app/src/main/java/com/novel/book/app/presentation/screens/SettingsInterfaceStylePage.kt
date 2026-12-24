package com.novel.book.app.presentation.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.novel.book.app.presentation.LocalBottomBarInset
import com.novel.book.app.presentation.PlayerViewModel
import com.novel.book.app.presentation.ReaderInterfaceMode
import com.novel.book.app.presentation.UiState
import com.novel.book.app.presentation.components.ReaderGlassMaterialPreview
import com.novel.book.app.presentation.components.WallpaperCard
import com.novel.book.app.presentation.setReaderInterfaceMode
import com.novel.book.app.presentation.supportsMiuixGlass
import com.novel.book.app.presentation.updateMiuixAppearance
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.preference.SliderPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun SettingsInterfaceStylePage(vm: PlayerViewModel, ui: UiState) {
    val appearance = ui.miuixAppearance
    val selected = appearance.interfaceMode
    val modes = ReaderInterfaceMode.entries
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
        item("material_preview") {
            WallpaperCard(Modifier.fillMaxWidth(), insideMargin = PaddingValues(12.dp)) {
                ReaderGlassMaterialPreview(Modifier.fillMaxWidth(), cardMaterial = true)
                Text(
                    selected.label,
                    color = MiuixTheme.colorScheme.onSurface,
                    style = MiuixTheme.textStyles.body1,
                    modifier = Modifier.padding(top = 10.dp),
                )
                Text(
                    "Áp dụng cho vật liệu trong ứng dụng, không phụ thuộc hình nền.",
                    color = MiuixTheme.colorScheme.onSurfaceSecondary,
                    style = MiuixTheme.textStyles.footnote1,
                )
            }
        }
        item("interface_modes") {
            SettingsPreferenceGroup {
                modes.forEachIndexed { index, mode ->
                    SettingsRadioTile(
                        title = mode.label,
                        subtitle = when (mode) {
                            ReaderInterfaceMode.MIUIX -> "Giao diện Miuix với thẻ nền đặc"
                            ReaderInterfaceMode.MIUIX_GLASS -> "Vật liệu kính nguyên bản của Miuix"
                            ReaderInterfaceMode.FROSTED_GLASS -> "Kính mờ và độ đục có thể điều chỉnh"
                            ReaderInterfaceMode.KYANT_GLASS -> "Kính trong, khúc xạ mép và ánh sáng của AndroidLiquidGlass"
                        },
                        selected = selected == mode,
                        shape = nbGroupedTileShape(index, modes.size),
                        onClick = { vm.setReaderInterfaceMode(mode) },
                    )
                }
            }
        }
        if (selected == ReaderInterfaceMode.FROSTED_GLASS) {
            item("frosted_card_controls") {
                SettingsSubHeader("Vật liệu thẻ")
                WallpaperCard(Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                    FrostedValueSlider(
                        title = "Làm mờ nền thẻ",
                        value = appearance.frostedCardBlur,
                        max = 100,
                    ) { value -> vm.updateMiuixAppearance { it.copy(frostedCardBlur = value) } }
                    FrostedValueSlider(
                        title = "Độ đục của thẻ",
                        value = appearance.frostedCardOpacity,
                        max = 80,
                    ) { value -> vm.updateMiuixAppearance { it.copy(frostedCardOpacity = value) } }
                }
            }
        }
        if (!supportsMiuixGlass() && selected != ReaderInterfaceMode.MIUIX) {
            item("fallback") {
                Text(
                    "Thiết bị không hỗ trợ shader khúc xạ. Ứng dụng dùng hiệu ứng tương thích.",
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceSecondary,
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
            }
        }
    }
}

@Composable
private fun FrostedValueSlider(title: String, value: Int, max: Int, onSave: (Int) -> Unit) {
    var draft by remember(value) { mutableFloatStateOf(value.toFloat()) }
    SliderPreference(
        title = title,
        value = draft,
        valueText = "${draft.roundToInt()}%",
        onValueChange = { draft = it },
        onValueChangeFinished = { onSave(draft.roundToInt().coerceIn(0, max)) },
        valueRange = 0f..max.toFloat(),
    )
}
