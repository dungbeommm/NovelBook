package com.novel.book.app.presentation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.novel.book.app.presentation.components.readerSheetBackground
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.layout.BottomSheetDefaults
import top.yukonga.miuix.kmp.basic.ListPopupColumn
import top.yukonga.miuix.kmp.basic.ListPopupDefaults
import top.yukonga.miuix.kmp.basic.PopupPositionProvider
import top.yukonga.miuix.kmp.preference.WindowDropdownPreference
import top.yukonga.miuix.kmp.window.WindowDialog
import top.yukonga.miuix.kmp.window.WindowBottomSheet
import top.yukonga.miuix.kmp.window.WindowListPopup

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
    WindowDropdownPreference(
        title = title,
        items = items,
        selectedIndex = selectedIndex,
        onSelectedIndexChange = onSelectedIndexChange,
        modifier = modifier,
        enabled = enabled,
        showValue = showValue,
        summary = summary,
        insideMargin = insideMargin,
    )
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
    maxHeight: Dp,
    minWidth: Dp = ListPopupDefaults.MinWidth,
    content: @Composable () -> Unit,
) {
    WindowListPopup(
        show = show,
        onDismissRequest = onDismissRequest,
        alignment = PopupPositionProvider.Align.End,
        enableWindowDim = false,
        maxHeight = maxHeight,
        minWidth = minWidth,
    ) {
        // WindowListPopup measures its surface separately from the list inside it.
        Box(Modifier.widthIn(min = minWidth), propagateMinConstraints = true) {
            ListPopupColumn(content = content)
        }
    }
}
