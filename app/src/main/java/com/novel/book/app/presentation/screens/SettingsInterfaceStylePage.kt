package com.novel.book.app.presentation.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import com.novel.book.app.presentation.components.ReaderTextButton
import com.novel.book.app.presentation.components.ReaderArrowPreference
import top.yukonga.miuix.kmp.glass.GlassTuning
import top.yukonga.miuix.kmp.preference.SwitchPreference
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
    val selected = appearance.effectiveInterfaceMode
    val tuning = appearance.tuning(selected)
    val modes = if (supportsMiuixGlass()) ReaderInterfaceMode.entries else listOf(ReaderInterfaceMode.MIUIX)
    var colorDialog by remember(selected) { mutableStateOf<String?>(null) }
    val update: ((GlassTuning) -> GlassTuning) -> Unit = { change ->
        vm.updateUiState { state ->
            state.copy(miuixAppearance = state.miuixAppearance.withTuning(selected, change(state.miuixAppearance.tuning(selected))))
        }
    }
    val save: () -> Unit = { vm.persist() }
    if (colorDialog != null) {
        val edge = colorDialog == "edge"
        WallpaperColorDialog(
            title = if (edge) "Màu viền kính" else "Màu kính",
            current = if (edge) tuning.edgeColor else tuning.tint,
            onDismiss = { colorDialog = null },
            onSave = { color ->
                update { if (edge) it.copy(edgeColor = color) else it.copy(tint = color) }
                save()
                colorDialog = null
            },
        )
    }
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
        item("card_geometry") {
            SettingsSubHeader("Hình dạng thẻ")
            SettingsPreferenceGroup {
                MaterialSlider("Bo góc thẻ", tuning.corner, 0..200, onSave = save) { v -> update { it.copy(corner = v) } }
            }
        }
        if (selected != ReaderInterfaceMode.MIUIX) {
            item("glass_body") {
                SettingsSubHeader("Vật liệu kính")
                SettingsPreferenceGroup {
                    if (selected == ReaderInterfaceMode.FROSTED_GLASS) {
                        MaterialSlider("Làm mờ nền thẻ", appearance.frostedCardBlur, 0..100, onSave = save) { v ->
                            vm.updateUiState { it.copy(miuixAppearance = it.miuixAppearance.copy(frostedCardBlur = v)) }
                        }
                        MaterialSlider("Độ đục của thẻ", appearance.frostedCardOpacity, 0..80, onSave = save) { v ->
                            vm.updateUiState { it.copy(miuixAppearance = it.miuixAppearance.copy(frostedCardOpacity = v)) }
                        }
                    } else {
                        MaterialSlider("Độ mờ của kính", tuning.blur, 0..200, onSave = save) { v -> update { it.copy(blur = v) } }
                        MaterialSlider("Cường độ màu kính", tuning.opacity, 0..200, onSave = save) { v -> update { it.copy(opacity = v) } }
                        MaterialSlider("Khúc xạ", tuning.refraction, 0..200, onSave = save) { v -> update { it.copy(refraction = v) } }
                        if (selected == ReaderInterfaceMode.KYANT_GLASS) {
                            MaterialSlider("Độ sâu vùng khúc xạ", tuning.depth, 0..200, onSave = save) { v -> update { it.copy(depth = v) } }
                        }
                    }
                    MaterialSlider("Độ bão hòa", tuning.saturation, 0..200, onSave = save) { v -> update { it.copy(saturation = v) } }
                    ReaderArrowPreference(title = "Màu kính", summary = if (tuning.tint == null) "Theo bộ màu giao diện" else "Màu tùy chỉnh", onClick = { colorDialog = "tint" })
                    if (tuning.tint != null) {
                        ReaderTextButton(text = "Dùng màu tự động", onClick = { update { it.copy(tint = null) }; save() }, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }
        if (selected == ReaderInterfaceMode.MIUIX_GLASS || selected == ReaderInterfaceMode.KYANT_GLASS) {
            item("glass_rim") {
                SettingsSubHeader("Viền kính và ánh sáng")
                SettingsPreferenceGroup {
                    MaterialSlider("Độ dày viền", tuning.edge, 0..200, onSave = save) { v -> update { it.copy(edge = v) } }
                    MaterialSlider("Độ sáng viền", tuning.light, 0..200, onSave = save) { v -> update { it.copy(light = v) } }
                    if (selected == ReaderInterfaceMode.KYANT_GLASS) {
                        MaterialSlider("Độ mờ viền", tuning.edgeBlur, 0..200, onSave = save) { v -> update { it.copy(edgeBlur = v) } }
                        MaterialSlider("Hướng ánh sáng", tuning.angle, -180..180, "°", save) { v -> update { it.copy(angle = v) } }
                        MaterialSlider("Độ lan ánh sáng", tuning.falloff, 25..200, onSave = save) { v -> update { it.copy(falloff = v) } }
                        ReaderArrowPreference(title = "Màu viền kính", summary = if (tuning.edgeColor == null) "Tự động" else "Màu tùy chỉnh", onClick = { colorDialog = "edge" })
                        if (tuning.edgeColor != null) ReaderTextButton(text = "Dùng màu viền tự động", onClick = { update { it.copy(edgeColor = null) }; save() }, modifier = Modifier.fillMaxWidth())
                        SwitchPreference(title = "Tán sắc", checked = tuning.dispersion, onCheckedChange = { v -> update { it.copy(dispersion = v) }; save() })
                    }
                    MaterialSlider("Cường độ bóng", tuning.shadow, 0..200, onSave = save) { v -> update { it.copy(shadow = v) } }
                }
            }
        }
        item("reset_material") {
            SettingsPreferenceGroup {
                ReaderTextButton(
                    text = "Khôi phục mặc định · ${selected.label}",
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { vm.updateMiuixAppearance { it.resetTuning(selected) } },
                )
            }
        }
        if (!supportsMiuixGlass()) {
            item("fallback") {
                Text(
                    "Thiết bị không hỗ trợ shader kính. Ứng dụng tự dùng Miuix thường.",
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceSecondary,
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
            }
        }
    }
}

@Composable
private fun MaterialSlider(
    title: String, value: Int, range: IntRange,
    suffix: String = "%", onSave: () -> Unit, onChange: (Int) -> Unit,
) {
    SliderPreference(
        title = title,
        value = value.toFloat(),
        valueText = "$value$suffix",
        onValueChange = { onChange(it.roundToInt().coerceIn(range)) },
        onValueChangeFinished = onSave,
        valueRange = range.first.toFloat()..range.last.toFloat(),
    )
}
