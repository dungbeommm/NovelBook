package com.novel.book.app.presentation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.novel.book.app.presentation.components.readerSheetBackground
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.layout.BottomSheetDefaults
import top.yukonga.miuix.kmp.basic.ListPopupDefaults
import top.yukonga.miuix.kmp.basic.PopupPositionProvider
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.DropdownArrowEndAction
import top.yukonga.miuix.kmp.basic.DropdownImpl
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowDialog
import top.yukonga.miuix.kmp.window.WindowBottomSheet

@Composable
internal fun ReaderOverlayHost(blurEnabled: Boolean = true, content: @Composable () -> Unit) {
    if (useMiuixGlass()) {
        GlassReaderOverlayHost(blurEnabled, content)
        return
    }
    content()
}

@Composable
internal fun ReaderDropdownPreference(
    title: String,
    items: List<String>,
    selectedIndex: Int,
    onSelectedIndexChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    showValue: Boolean = true,
    summary: String? = null,
    insideMargin: PaddingValues = BasicComponentDefaults.InsideMargin,
) {
    if (useMiuixGlass()) {
        GlassReaderDropdownPreference(
            title,
            items,
            selectedIndex,
            onSelectedIndexChange,
            modifier,
            enabled,
            showValue,
            summary,
            insideMargin,
        )
        return
    }
    var expanded by remember { mutableStateOf(false) }
    val active = enabled && items.isNotEmpty()
    val colors = MiuixTheme.colorScheme
    val actionColor = if (active) colors.onSurfaceVariantActions else colors.disabledOnSecondaryVariant
    Box(modifier) {
        BasicComponent(
            title = title,
            summary = summary,
            insideMargin = insideMargin,
            enabled = active,
            onClick = { expanded = true },
            endActions = {
                if (showValue) {
                    items.getOrNull(selectedIndex)?.let { value ->
                        Text(
                            value,
                            modifier = Modifier.align(Alignment.CenterVertically).weight(1f, fill = false),
                            color = actionColor,
                            fontSize = MiuixTheme.textStyles.body2.fontSize,
                        )
                    }
                }
                DropdownArrowEndAction(actionColor = actionColor)
            },
        )
        StandardReaderListPopup(show = expanded && active, onDismissRequest = { expanded = false }) {
            items.forEachIndexed { index, text ->
                DropdownImpl(
                    item = DropdownItem(text = text),
                    optionSize = items.size,
                    isSelected = index == selectedIndex,
                    index = index,
                    onSelectedIndexChange = {
                        expanded = false
                        onSelectedIndexChange(it)
                    },
                )
            }
        }
    }
}

@Composable
internal fun ReaderDialog(
    show: Boolean,
    title: String,
    onDismissRequest: () -> Unit,
    summary: String? = null,
    content: @Composable () -> Unit,
) {
    if (useMiuixGlass()) {
        GlassReaderDialog(show, title, onDismissRequest, summary, content)
        return
    }
    WindowDialog(show = show, title = title, summary = summary, onDismissRequest = onDismissRequest, content = content)
}

@Composable
internal fun ReaderBottomSheet(
    show: Boolean,
    onDismissRequest: () -> Unit,
    title: String? = null,
    startAction: @Composable (() -> Unit)? = null,
    insideMargin: DpSize = BottomSheetDefaults.insideMargin,
    defaultWindowInsetsPadding: Boolean = true,
    sheetMaxWidth: Dp = BottomSheetDefaults.maxWidth,
    content: @Composable () -> Unit,
) {
    if (useMiuixGlass()) {
        GlassReaderBottomSheet(
            show,
            onDismissRequest,
            title,
            startAction,
            insideMargin,
            defaultWindowInsetsPadding,
            sheetMaxWidth,
            content,
        )
        return
    }
    WindowBottomSheet(
        show = show,
        title = title,
        startAction = startAction,
        onDismissRequest = onDismissRequest,
        backgroundColor = readerSheetBackground(),
        insideMargin = insideMargin,
        defaultWindowInsetsPadding = defaultWindowInsetsPadding,
        sheetMaxWidth = sheetMaxWidth,
        content = content,
    )
}

@Composable
internal fun ReaderAnchoredPopup(
    show: Boolean,
    onDismissRequest: () -> Unit,
    maxHeight: Dp,
    minWidth: Dp = ListPopupDefaults.MinWidth,
    sampleBackdrop: Boolean = true,
    anchor: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    if (useMiuixGlass()) {
        GlassReaderAnchoredPopup(show, onDismissRequest, maxHeight, minWidth, sampleBackdrop, anchor, content)
        return
    }
    Box {
        anchor()
        StandardReaderListPopup(show, onDismissRequest, maxHeight, minWidth, content)
    }
}

@Composable
internal fun StandardReaderListPopup(
    show: Boolean,
    onDismissRequest: () -> Unit,
    maxHeight: Dp = 432.dp,
    minWidth: Dp = ListPopupDefaults.MinWidth,
    content: @Composable () -> Unit,
) {
    if (!show) return
    val density = LocalDensity.current
    val window = LocalWindowInfo.current.containerSize
    val availableHeight = with(density) { window.height.toDp() } - 24.dp
    val availableWidth = (with(density) { window.width.toDp() } - 24.dp).coerceAtLeast(0.dp)
    val upperWidth = minOf(maxOf(minWidth, 288.dp), availableWidth)
    val positionProvider = remember(density) {
        val provider = ListPopupDefaults.DropdownPositionProvider
        val margin = with(density) { 8.dp.roundToPx() }
        object : androidx.compose.ui.window.PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect,
                windowSize: IntSize,
                layoutDirection: LayoutDirection,
                popupContentSize: IntSize,
            ): IntOffset = provider.calculatePosition(
                anchorBounds,
                IntRect(0, 0, windowSize.width, windowSize.height),
                layoutDirection,
                popupContentSize,
                IntRect(margin, margin, margin, margin),
                PopupPositionProvider.Align.End,
            )
        }
    }
    Popup(
        popupPositionProvider = positionProvider,
        onDismissRequest = onDismissRequest,
        properties = PopupProperties(focusable = true),
    ) {
        Card(
            modifier = Modifier.widthIn(min = minOf(minWidth, upperWidth), max = upperWidth)
                .width(IntrinsicSize.Max)
                .heightIn(max = minOf(maxHeight, availableHeight).coerceAtLeast(0.dp)),
            cornerRadius = 16.dp,
            insideMargin = PaddingValues(0.dp),
            colors = CardDefaults.defaultColors(color = MiuixTheme.colorScheme.surfaceContainer),
        ) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) { content() }
        }
    }
}
