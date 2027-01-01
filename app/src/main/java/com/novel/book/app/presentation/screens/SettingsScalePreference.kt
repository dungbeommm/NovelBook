package com.novel.book.app.presentation.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.novel.book.app.presentation.MiuixAppearance
import com.novel.book.app.presentation.ReaderBottomSheet
import com.novel.book.app.presentation.theme.LocalAutomaticScale
import top.yukonga.miuix.kmp.preference.SwitchPreference
import com.novel.book.app.presentation.components.ReaderIcons
import com.novel.book.app.presentation.components.readerModalTextButtonColors
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.Text
import com.novel.book.app.presentation.components.ReaderTextButton as TextButton
import com.novel.book.app.presentation.components.ReaderThemedTextField as TextField
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import com.novel.book.app.presentation.components.ReaderArrowPreference as ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val scalePresets = listOf(85, 95, 100, 110)
private val scaleKeyPoints = listOf(80f, 90f, 100f, 110f)

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun SettingsScalePreference(appearance: MiuixAppearance, onChange: (Boolean, Int) -> Unit) {
    val automatic = LocalAutomaticScale.current
    val percent = if (appearance.autoScale) automatic else appearance.scalePercent
    var auto by rememberSaveable { mutableStateOf(appearance.autoScale) }
    var editing by rememberSaveable { mutableStateOf(false) }
    val input = rememberTextFieldState()
    val range = MiuixAppearance.scaleRange
    val title = "Tỷ lệ giao diện"
    val summary = "Thay đổi kích thước giao diện NovelBook."
    val colors = MiuixTheme.colorScheme

    ArrowPreference(
        title = title,
        summary = if (appearance.autoScale) "Tự động" else "Thủ công",
        endActions = { Text("$percent%", color = colors.onSurfaceVariantActions) },
        holdDownState = editing,
        onClick = {
            auto = appearance.autoScale
            input.setTextAndPlaceCursorAtEnd(appearance.scalePercent.toString())
            editing = true
        },
    )

    ReaderBottomSheet(scrollBody = true, show = editing, title = title, onDismissRequest = { editing = false }) {
        val entered = input.text.toString().toIntOrNull()?.takeIf { it in range }
        val preview = if (auto) automatic else entered ?: appearance.scalePercent
        val density = LocalDensity.current
        val filter = InputTransformation {
            if (length > 3 || asCharSequence().any { it !in '0'..'9' }) revertAllChanges()
        }
        val fieldLabel = "Tỷ lệ (${range.first}–${range.last}%)"

        Column(
            Modifier.fillMaxWidth().imePadding().then(com.novel.book.app.presentation.LocalSheetScroll.current ?: Modifier.verticalScroll(rememberScrollState())),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            InformationCard {
                SwitchPreference(
                    title = "Tự động",
                    summary = "Theo kích thước cửa sổ · $automatic%",
                    checked = auto,
                    onCheckedChange = { auto = it },
                )
            }
            InformationCard {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Xem trước", style = MiuixTheme.textStyles.footnote1)
                        Text("$preview%", color = colors.primary, style = MiuixTheme.textStyles.footnote1)
                    }
                    CompositionLocalProvider(
                        LocalDensity provides Density(density.density * preview / percent, density.fontScale),
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(ReaderIcons.ThemeCategories, null, Modifier.size(26.dp), tint = colors.primary)
                            Column(Modifier.weight(1f)) {
                                Text("NovelBook", style = MiuixTheme.textStyles.body1)
                                Text(summary, style = MiuixTheme.textStyles.footnote2, color = colors.onSurfaceSecondary)
                            }
                        }
                    }
                }
            }
            if (!auto) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    scalePresets.forEach { preset ->
                        TextButton(
                            text = "$preset%",
                            colors = readerModalTextButtonColors(
                                if (preview == preset) GlassDialogButtonRole.Primary else GlassDialogButtonRole.Normal,
                            ),
                            onClick = { input.setTextAndPlaceCursorAtEnd(preset.toString()) },
                        )
                    }
                }
                Slider(
                    value = preview.toFloat(),
                    onValueChange = { input.setTextAndPlaceCursorAtEnd(it.roundToInt().toString()) },
                    valueRange = range.first.toFloat()..range.last.toFloat(),
                    keyPoints = scaleKeyPoints,
                    showKeyPoints = true,
                    magnetThreshold = 0.01f,
                    modifier = Modifier.fillMaxWidth(),
                )
                TextField(
                    state = input, label = fieldLabel, inputTransformation = filter,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    lineLimits = TextFieldLineLimits.SingleLine, modifier = Modifier.fillMaxWidth(),
                )
            }
            TextButton(
                text = "Lưu", enabled = auto || entered != null, modifier = Modifier.fillMaxWidth(),
                colors = readerModalTextButtonColors(GlassDialogButtonRole.Primary),
                onClick = {
                    editing = false
                    onChange(auto, if (auto) appearance.scalePercent else preview)
                },
            )
            TextButton(
                text = "Hủy", modifier = Modifier.fillMaxWidth(), colors = readerModalTextButtonColors(),
                onClick = { editing = false },
            )
            TextButton(
                text = "Đặt lại về 100%", modifier = Modifier.fillMaxWidth(), colors = readerModalTextButtonColors(),
                onClick = { editing = false; onChange(false, 100) },
            )
        }
    }
}
