package com.novel.book.app.presentation.components

import top.yukonga.miuix.kmp.glass.LocalModalGlassContent
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import com.novel.book.app.presentation.theme.LocalMiuixAppearance
import com.novel.book.app.presentation.useGlassCards
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.TextFieldColors
import top.yukonga.miuix.kmp.basic.TextFieldDefaults
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Keep Miuix's own input, label, focus border and IME behavior; replace only
 * the plain container with the current material. In modal content the
 * shared material samples the already rendered panel, not the page behind it.
 * Callers' semantic focus/error labels and border colors remain intact.
 */
@Composable
@Suppress("DEPRECATION")
internal fun ReaderThemedTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    insideMargin: DpSize = TextFieldDefaults.InsideMargin,
    colors: TextFieldColors = TextFieldDefaults.textFieldColors(),
    cornerRadius: Dp = TextFieldDefaults.CornerRadius,
    label: String = "",
    useLabelAsPlaceholder: Boolean = false,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    textStyle: TextStyle = MiuixTheme.textStyles.main,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    singleLine: Boolean = false,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    minLines: Int = 1,
    visualTransformation: VisualTransformation = VisualTransformation.None,
) {
    val glass = useGlassCards()
    val cs = MiuixTheme.colorScheme
    TextField(
        value = value,
        onValueChange = onValueChange,
        modifier = if (glass) modifier.readerCardMaterial(MiuixTheme.colorScheme.surfaceContainerHigh, cornerRadius) else modifier,
        insideMargin = insideMargin,
        colors = if (glass) colors.copy(
            backgroundColor = Color.Transparent,
            labelColor = if (colors.labelColor == cs.onSecondaryContainer) {
                if (LocalModalGlassContent.current) cs.onSurfaceVariantActions else cs.onSurfaceSecondary
            } else colors.labelColor,
        ) else colors,
        cornerRadius = cornerRadius * (LocalMiuixAppearance.current.tuning().corner / 100f),
        label = label,
        useLabelAsPlaceholder = useLabelAsPlaceholder,
        enabled = enabled,
        readOnly = readOnly,
        textStyle = if (glass && textStyle.color == Color.Unspecified) textStyle.copy(color = cs.onSurface) else textStyle,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        singleLine = singleLine,
        maxLines = maxLines,
        minLines = minLines,
        visualTransformation = visualTransformation,
    )
}

@Composable
internal fun ReaderThemedTextField(
    state: TextFieldState,
    modifier: Modifier = Modifier,
    insideMargin: DpSize = TextFieldDefaults.InsideMargin,
    colors: TextFieldColors = TextFieldDefaults.textFieldColors(),
    cornerRadius: Dp = TextFieldDefaults.CornerRadius,
    label: String = "",
    useLabelAsPlaceholder: Boolean = false,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    inputTransformation: InputTransformation? = null,
    textStyle: TextStyle = MiuixTheme.textStyles.main,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    lineLimits: TextFieldLineLimits = TextFieldLineLimits.Default,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
) {
    val glass = useGlassCards()
    val cs = MiuixTheme.colorScheme
    TextField(
        state = state,
        modifier = if (glass) modifier.readerCardMaterial(MiuixTheme.colorScheme.surfaceContainerHigh, cornerRadius) else modifier,
        insideMargin = insideMargin,
        colors = if (glass) colors.copy(
            backgroundColor = Color.Transparent,
            labelColor = if (colors.labelColor == cs.onSecondaryContainer) {
                if (LocalModalGlassContent.current) cs.onSurfaceVariantActions else cs.onSurfaceSecondary
            } else colors.labelColor,
        ) else colors,
        cornerRadius = cornerRadius * (LocalMiuixAppearance.current.tuning().corner / 100f),
        label = label,
        useLabelAsPlaceholder = useLabelAsPlaceholder,
        enabled = enabled,
        readOnly = readOnly,
        inputTransformation = inputTransformation,
        textStyle = if (glass && textStyle.color == Color.Unspecified) textStyle.copy(color = cs.onSurface) else textStyle,
        keyboardOptions = keyboardOptions,
        lineLimits = lineLimits,
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
    )
}
