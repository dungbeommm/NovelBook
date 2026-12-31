// Adapted from compose-miuix-ui/miuix v0.9.5-rc06:
// example/shared/src/commonMain/kotlin/component/ArrowSection.kt (Apache-2.0).
package com.novel.book.app.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.novel.book.app.presentation.ReaderDialog
import java.util.Locale
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.basic.SliderDefaults
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.preference.SliderPreference

private fun sliderInput(value: Float, decimalPlaces: Int): String =
    if (decimalPlaces == 0) value.roundToInt().toString()
    else String.format(Locale.ROOT, "%.${decimalPlaces}f", value).trimEnd('0').trimEnd('.')

/** The native Miuix Arrow/Volume slider, with NovelBook's regular/Glass dialog. */
@Composable
internal fun PreciseSliderPreference(
    value: Float,
    onValueChange: (Float) -> Unit,
    title: String,
    valueRange: ClosedFloatingPointRange<Float>,
    defaultValue: Float,
    steps: Int = 0,
    summary: String? = null,
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null,
    valueText: (Float) -> String = { sliderInput(it, 0) },
    decimalPlaces: Int = 0,
    inputUnit: String = "",
    showKeyPoints: Boolean = false,
    keyPoints: List<Float>? = null,
    modifier: Modifier = Modifier,
    onReset: (() -> Unit)? = null,
    defaultText: String? = null,
    bottomAction: (@Composable () -> Unit)? = null,
    sliderRow: (@Composable () -> Unit)? = null,
    endActions: (@Composable RowScope.() -> Unit)? = null,
    startAction: (@Composable () -> Unit)? = null,
    sliderHeight: Dp = SliderDefaults.MinHeight,
    insideMargin: PaddingValues = BasicComponentDefaults.InsideMargin,
) {
    var showDialog by rememberSaveable { mutableStateOf(false) }
    var resetSelected by rememberSaveable { mutableStateOf(false) }
    val input = rememberTextFieldState()
    val default = defaultValue.coerceIn(valueRange.start, valueRange.endInclusive)
    val rangeText = "${sliderInput(valueRange.start, decimalPlaces)}–${sliderInput(valueRange.endInclusive, decimalPlaces)}"
    val unitText = if (inputUnit.isEmpty()) "" else " $inputUnit"
    val resetLabel = defaultText ?: valueText(default)

    val editValue = {
        input.setTextAndPlaceCursorAtEnd(sliderInput(value.coerceIn(valueRange.start, valueRange.endInclusive), decimalPlaces))
        resetSelected = false
        showDialog = true
    }
    if (sliderRow != null) {
        ReaderArrowPreference(
            title = title, summary = summary, modifier = modifier, startAction = startAction,
            endActions = {
                Text(valueText(value), style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantActions)
            },
            bottomAction = sliderRow, enabled = enabled, insideMargin = insideMargin,
            onClick = editValue, holdDownState = showDialog,
        )
    } else SliderPreference(
        title = title,
        summary = summary,
        value = value,
        valueText = valueText(value),
        onValueChange = onValueChange,
        onValueChangeFinished = onValueChangeFinished,
        valueRange = valueRange,
        steps = steps,
        enabled = enabled,
        showKeyPoints = showKeyPoints,
        keyPoints = keyPoints,
        modifier = modifier,
        bottomAction = bottomAction,
        endActions = endActions,
        startAction = startAction,
        sliderHeight = sliderHeight,
        insideMargin = insideMargin,
        onClick = editValue,
        holdDownState = showDialog,
    )

    ReaderDialog(
        show = showDialog && enabled,
        title = title,
        summary = "Nhập giá trị: $rangeText$unitText",
        onDismissRequest = { showDialog = false },
    ) {
        val raw = input.text.toString()
        val specialReset = onReset != null && resetSelected && raw.isEmpty()
        val parsed = raw.replace(',', '.').toFloatOrNull()?.takeIf {
            it.isFinite() && it in valueRange
        }
        val sign = if (valueRange.start < 0f) "-?" else ""
        val decimal = if (decimalPlaces > 0) "(?:[.,]\\d{0,$decimalPlaces})?" else ""
        val pattern = Regex("$sign\\d*$decimal")
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ReaderThemedTextField(
                state = input,
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                label = if (specialReset) resetLabel else if (inputUnit.isEmpty()) "Giá trị" else "Giá trị ($inputUnit)",
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (decimalPlaces > 0 || valueRange.start < 0f) KeyboardType.Decimal else KeyboardType.Number,
                ),
                lineLimits = TextFieldLineLimits.SingleLine,
                inputTransformation = InputTransformation {
                    if (length > 12 || !pattern.matches(asCharSequence().toString())) revertAllChanges()
                },
            )
            ReaderTextButton(
                text = "Đặt lại mặc định ($resetLabel)",
                modifier = Modifier.fillMaxWidth(),
                colors = readerModalTextButtonColors(),
                onClick = {
                    resetSelected = true
                    input.setTextAndPlaceCursorAtEnd(if (onReset != null) "" else sliderInput(default, decimalPlaces))
                },
            )
            Row(horizontalArrangement = Arrangement.SpaceBetween) {
                ReaderTextButton(
                    text = "Hủy",
                    onClick = { showDialog = false },
                    modifier = Modifier.weight(1f),
                    colors = readerModalTextButtonColors(),
                )
                Spacer(Modifier.width(20.dp))
                ReaderTextButton(
                    text = "Xác nhận",
                    enabled = specialReset || parsed != null,
                    onClick = {
                        if (specialReset) {
                            onReset?.invoke()
                        } else {
                            val entered = parsed ?: return@ReaderTextButton
                            // The drag track retains its source steps. Numeric entry
                            // goes through the same existing preference callback and validation.
                            onValueChange(entered)
                            onValueChangeFinished?.invoke()
                        }
                        showDialog = false
                    },
                    modifier = Modifier.weight(1f),
                    colors = readerModalTextButtonColors(GlassDialogButtonRole.Primary),
                )
            }
        }
    }
}
