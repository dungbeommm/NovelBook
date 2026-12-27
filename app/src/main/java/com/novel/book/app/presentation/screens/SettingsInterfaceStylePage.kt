package com.novel.book.app.presentation.screens

import com.novel.book.app.presentation.components.ReaderTip
import com.novel.book.app.presentation.components.ReaderRichTooltip
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.novel.book.app.presentation.LocalBottomBarInset
import com.novel.book.app.presentation.InterfacePreset
import com.novel.book.app.presentation.InterfacePresetCodec
import com.novel.book.app.presentation.ReaderDialog
import com.novel.book.app.presentation.ReaderDropdownPreference
import com.novel.book.app.presentation.components.ReaderFilterTabs
import com.novel.book.app.presentation.components.ReaderTabPager
import com.novel.book.app.presentation.components.rememberReaderTabSelection
import com.novel.book.app.presentation.components.ReaderIconButton
import com.novel.book.app.presentation.theme.LocalMiuixAppearance
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.novel.book.app.presentation.PlayerViewModel
import com.novel.book.app.presentation.ReaderInterfaceMode
import com.novel.book.app.presentation.UiState
import com.novel.book.app.presentation.components.ReaderGlassMaterialPreview
import com.novel.book.app.presentation.components.WallpaperCard
import com.novel.book.app.presentation.components.ReaderTextButton
import com.novel.book.app.presentation.components.ReaderArrowPreference
import top.yukonga.miuix.kmp.glass.GlassTuning
import top.yukonga.miuix.kmp.glass.GlassRenderer
import top.yukonga.miuix.kmp.glass.LocalGlassRenderer
import top.yukonga.miuix.kmp.glass.LocalGlassTuning
import top.yukonga.miuix.kmp.glass.LocalFrostedMaterialTuning
import top.yukonga.miuix.kmp.glass.FrostedMaterialTuning
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.preference.SwitchPreference
import com.novel.book.app.presentation.setReaderInterfaceMode
import com.novel.book.app.presentation.supportsMiuixGlass
import com.novel.book.app.presentation.useReaderWideLayout
import com.novel.book.app.presentation.updateMiuixAppearance
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.preference.SliderPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun SettingsInterfaceStylePage(vm: PlayerViewModel, ui: UiState) {
    val compactPreview = useReaderWideLayout()
    val appearance = ui.miuixAppearance
    val selected = appearance.effectiveInterfaceMode
    val tuning = appearance.tuning(selected)
    val modes = if (supportsMiuixGlass()) ReaderInterfaceMode.entries else listOf(ReaderInterfaceMode.MIUIX)
    val tabs = when (selected) {
        ReaderInterfaceMode.MIUIX -> listOf(MaterialGroup.CORNER)
        ReaderInterfaceMode.FROSTED_GLASS -> listOf(MaterialGroup.BODY, MaterialGroup.CORNER)
        else -> MaterialGroup.entries
    }
    val pager = key(selected.name) { rememberPagerState(pageCount = { tabs.size }) }
    val tabScrollStates = key(selected.name) {
        MaterialGroup.entries.associateWith { group -> key(group) { rememberLazyListState() } }
    }
    val tabSelection = rememberReaderTabSelection(pager, ui.smoothAnimations)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf<String?>(null) }
    var imported by remember { mutableStateOf<InterfacePreset?>(null) }
    // Capture the selected mode's settings before launching the document picker.
    var exportJson by rememberSaveable { mutableStateOf<String?>(null) }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val raw = exportJson
        exportJson = null
        if (uri != null && raw != null) {
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri, "wt")?.bufferedWriter(Charsets.UTF_8)
                            ?.use { it.write(raw) } ?: error("Không thể ghi tệp")
                    }
                }
                status = if (result.isSuccess) "Đã xuất cấu hình giao diện" else result.exceptionOrNull()?.message ?: "Xuất cấu hình thất bại"
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        val raw = context.contentResolver.openInputStream(uri)?.use { input ->
                            val bytes = ByteArrayOutputStream()
                            val buffer = ByteArray(4096)
                            while (true) {
                                val count = input.read(buffer)
                                if (count < 0) break
                                require(bytes.size() + count <= InterfacePresetCodec.MAX_BYTES) { "Tệp cấu hình quá lớn" }
                                bytes.write(buffer, 0, count)
                            }
                            bytes.toByteArray().decodeToString(throwOnInvalidSequence = true)
                        } ?: error("Không thể đọc tệp")
                        InterfacePresetCodec.decode(raw)
                    }
                }
                result.onSuccess { imported = it }.onFailure { status = it.message ?: "Tệp cấu hình không hợp lệ" }
            }
        }
    }
    SettingsStatusToastEffect(message = status, onShown = { status = null })
    imported?.let { preset ->
        InterfacePresetDialog(
            appearance = appearance, preset = preset,
            onDismiss = { imported = null },
            onApply = {
                vm.updateMiuixAppearance { preset.applyTo(it) }
                imported = null
                status = "Đã lưu cấu hình ${preset.mode.label}"
            },
        )
    }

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
    Column(
        modifier = Modifier.fillMaxSize()
            .padding(top = LocalSettingsHeaderInset.current + 4.dp),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = SettingsOuterPadding)) {
            SettingsPreferenceGroup {
                ReaderDropdownPreference(
                    title = "Kiểu giao diện",
                    items = modes.map { it.label },
                    selectedIndex = modes.indexOf(selected).coerceAtLeast(0),
                    onSelectedIndexChange = { modes.getOrNull(it)?.let(vm::setReaderInterfaceMode) },
                    enabled = modes.size > 1,
                )
            }
            // A single live preview is shared by all material groups.
            // Keep it compact in wide/short windows so controls retain scrolling space.
            Spacer(Modifier.height(10.dp))
            WallpaperCard(
                Modifier.fillMaxWidth(),
                insideMargin = PaddingValues(if (compactPreview) 6.dp else 10.dp),
            ) {
                ReaderGlassMaterialPreview(
                    Modifier.fillMaxWidth().heightIn(max = if (compactPreview) 64.dp else 110.dp),
                    cardMaterial = true,
                )
                if (!compactPreview) {
                    Text(
                        "Áp dụng cho vật liệu trong ứng dụng, không phụ thuộc hình nền.",
                        color = MiuixTheme.colorScheme.onSurfaceSecondary,
                        style = MiuixTheme.textStyles.footnote1,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
            if (tabs.size > 1) {
                Spacer(Modifier.height(12.dp))
                ReaderFilterTabs(
                    tabs = tabs.map { it.label },
                    selectedTabIndex = tabSelection.selectedIndex,
                    onTabSelected = tabSelection.onSelect,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        ReaderTabPager(
            pager = pager,
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) { page ->
            val group = tabs[page]
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = tabScrollStates.getValue(group),
                contentPadding = PaddingValues(
                    start = SettingsOuterPadding,
                    top = 16.dp,
                    end = SettingsOuterPadding,
                    bottom = 28.dp + LocalBottomBarInset.current,
                ),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (group == MaterialGroup.CORNER) item("card_geometry") {
                    SettingsSubHeader("Hình dạng thẻ")
                    SettingsPreferenceGroup {
                        MaterialSlider(ReaderTip.Corner, tuning.corner, 0..200, onSave = save) { v -> update { it.copy(corner = v) } }
                    }
                }
                if (group == MaterialGroup.BODY) {
                    item("glass_body") {
                        SettingsSubHeader("Vật liệu kính")
                        SettingsPreferenceGroup {
                            if (selected == ReaderInterfaceMode.FROSTED_GLASS) {
                                MaterialSlider(ReaderTip.FrostBlur, appearance.frostedCardBlur, 0..100, default = 35, onSave = save) { v ->
                                    vm.updateUiState { it.copy(miuixAppearance = it.miuixAppearance.copy(frostedCardBlur = v)) }
                                }
                                MaterialSlider(ReaderTip.FrostOpacity, appearance.frostedCardOpacity, 0..80, default = 80, onSave = save) { v ->
                                    vm.updateUiState { it.copy(miuixAppearance = it.miuixAppearance.copy(frostedCardOpacity = v)) }
                                }
                            } else {
                                MaterialSlider(ReaderTip.Blur, tuning.blur, 0..200, onSave = save) { v -> update { it.copy(blur = v) } }
                                MaterialSlider(ReaderTip.Tint, tuning.opacity, 0..200, onSave = save) { v -> update { it.copy(opacity = v) } }
                                MaterialSlider(ReaderTip.Refraction, tuning.refraction, 0..200, onSave = save) { v -> update { it.copy(refraction = v) } }
                                if (selected == ReaderInterfaceMode.KYANT_GLASS) {
                                    MaterialSlider(ReaderTip.Depth, tuning.depth, 0..200, onSave = save) { v -> update { it.copy(depth = v) } }
                                }
                            }
                            MaterialSlider(ReaderTip.Saturation, tuning.saturation, 0..200, onSave = save) { v -> update { it.copy(saturation = v) } }
                            ReaderArrowPreference(title = "Màu kính", summary = if (tuning.tint == null) "Theo bộ màu giao diện" else "Màu tùy chỉnh", onClick = { colorDialog = "tint" })
                            if (tuning.tint != null) {
                                ReaderTextButton(text = "Dùng màu tự động", onClick = { update { it.copy(tint = null) }; save() }, modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }
                }
                if (group == MaterialGroup.RIM) {
                    item("glass_rim") {
                        SettingsSubHeader("Viền kính và ánh sáng")
                        SettingsPreferenceGroup {
                            MaterialSlider(ReaderTip.Edge, tuning.edge, 0..200, onSave = save) { v -> update { it.copy(edge = v) } }
                            MaterialSlider(ReaderTip.Light, tuning.light, 0..200, onSave = save) { v -> update { it.copy(light = v) } }
                            if (selected == ReaderInterfaceMode.KYANT_GLASS) {
                                MaterialSlider(ReaderTip.EdgeBlur, tuning.edgeBlur, 0..200, onSave = save) { v -> update { it.copy(edgeBlur = v) } }
                                MaterialSlider(ReaderTip.Angle, tuning.angle, -180..180, suffix = "°", default = 0, onSave = save) { v -> update { it.copy(angle = v) } }
                                MaterialSlider(ReaderTip.Falloff, tuning.falloff, 25..200, onSave = save) { v -> update { it.copy(falloff = v) } }
                                ReaderArrowPreference(title = "Màu viền kính", summary = if (tuning.edgeColor == null) "Tự động" else "Màu tùy chỉnh", onClick = { colorDialog = "edge" })
                                if (tuning.edgeColor != null) ReaderTextButton(text = "Dùng màu viền tự động", onClick = { update { it.copy(edgeColor = null) }; save() }, modifier = Modifier.fillMaxWidth())
                                SwitchPreference(
                                    title = "Tán sắc",
                                    endActions = { ReaderRichTooltip(ReaderTip.Dispersion) },
                                    checked = tuning.dispersion,
                                    onCheckedChange = { v -> update { it.copy(dispersion = v) }; save() },
                                )
                            }
                            MaterialSlider(ReaderTip.Shadow, tuning.shadow, 0..200, onSave = save) { v -> update { it.copy(shadow = v) } }
                        }
                    }
                }
                item("presets") {
                    SettingsSubHeader("Cấu hình giao diện")
                    SettingsPreferenceGroup {
                        ReaderArrowPreference(
                            title = "Nhập JSON",
                            summary = "Nhận diện kiểu kính và xem trước khi áp dụng",
                            onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
                        )
                        ReaderArrowPreference(
                            title = "Xuất JSON",
                            summary = selected.label,
                            onClick = {
                                exportJson = InterfacePresetCodec.encode(InterfacePreset.fromAppearance(appearance, selected))
                                exportLauncher.launch("NovelBook-${selected.name.lowercase()}-v1.json")
                            },
                        )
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
    }
}

@Composable
internal fun MaterialSlider(
    tip: ReaderTip, value: Int, range: IntRange,
    suffix: String = "%", default: Int = 100, onSave: () -> Unit, onChange: (Int) -> Unit,
) {
    val title = tip.title
    SliderPreference(
        title = title,
        value = value.toFloat(),
        onValueChange = { onChange(it.roundToInt().coerceIn(range)) },
        onValueChangeFinished = onSave,
        valueRange = range.first.toFloat()..range.last.toFloat(),
        showKeyPoints = true,
        keyPoints = listOf(default.toFloat()),
        endActions = {
            // The preference's stock valueText sits at the top of its end-action row.
            // Put the number and native refresh symbol in one centered row instead.
            Row(
                modifier = Modifier.heightIn(min = 40.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ReaderRichTooltip(tip)
                val tint = MiuixTheme.colorScheme.onSurfaceVariantActions
                Text(
                    text = "$value$suffix",
                    fontSize = MiuixTheme.textStyles.body2.fontSize,
                    color = tint,
                )
                if (value != default) {
                    ReaderIconButton(onClick = { onChange(default); onSave() }) {
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.Refresh, defaultSize = 20.dp),
                            contentDescription = "Khôi phục ${title.lowercase()} về $default$suffix",
                            modifier = Modifier.size(20.dp),
                            tint = tint,
                        )
                    }
                }
            }
        },
    )
}

private enum class MaterialGroup(val label: String) {
    BODY("Vật liệu"), RIM("Viền & ánh sáng"), CORNER("Bo góc"),
}

@Composable
private fun InterfacePresetDialog(
    appearance: com.novel.book.app.presentation.MiuixAppearance,
    preset: InterfacePreset,
    onDismiss: () -> Unit,
    onApply: () -> Unit,
) {
    val previewAppearance = preset.applyTo(appearance).withInterfaceMode(preset.mode)
    val canPreview = preset.mode == ReaderInterfaceMode.MIUIX || supportsMiuixGlass()
    ReaderDialog(show = true, title = "Nhập cấu hình giao diện", onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(preset.mode.label, style = MiuixTheme.textStyles.body1)
            if (canPreview) {
                CompositionLocalProvider(
                    LocalMiuixAppearance provides previewAppearance,
                    LocalGlassTuning provides preset.tuning,
                    LocalFrostedMaterialTuning provides FrostedMaterialTuning(previewAppearance.frostedCardBlur, previewAppearance.frostedCardOpacity),
                    LocalGlassRenderer provides when (preset.mode) {
                        ReaderInterfaceMode.KYANT_GLASS -> GlassRenderer.Kyant
                        ReaderInterfaceMode.FROSTED_GLASS -> GlassRenderer.Frosted
                        else -> GlassRenderer.Miuix
                    },
                ) {
                    ReaderGlassMaterialPreview(Modifier.fillMaxWidth(), cardMaterial = true)
                }
            } else {
                Text("Thiết bị không hỗ trợ xem trước kiểu kính này. Bạn vẫn có thể lưu cấu hình.",
                    color = MiuixTheme.colorScheme.onSurfaceSecondary)
            }
            val t = preset.tuning
            Text("Bo góc: ${t.corner}%")
            if (preset.mode != ReaderInterfaceMode.MIUIX) {
                if (preset.mode == ReaderInterfaceMode.FROSTED_GLASS) {
                    Text("Làm mờ: ${preset.frostedBlur}% · Độ đục: ${preset.frostedOpacity}%")
                } else {
                    Text("Độ mờ: ${t.blur}% · Cường độ màu: ${t.opacity}% · Khúc xạ: ${t.refraction}%")
                    Text("Viền: ${t.edge}% · Độ sáng: ${t.light}%")
                }
            }
            Text(
                "Chỉ thay thông số của ${preset.mode.label}. Kiểu đang sử dụng và dữ liệu khác không thay đổi.",
                style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.onSurfaceSecondary,
            )
            ReaderTextButton(text = "Áp dụng", modifier = Modifier.fillMaxWidth(), onClick = onApply)
            ReaderTextButton(text = "Hủy", modifier = Modifier.fillMaxWidth(), onClick = onDismiss)
        }
    }
}
