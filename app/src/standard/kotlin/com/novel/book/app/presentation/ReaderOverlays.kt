package com.novel.book.app.presentation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.novel.book.app.presentation.components.readerSheetBackground
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.basic.DropdownArrowEndAction
import top.yukonga.miuix.kmp.basic.DropdownDefaults
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.ListPopupDefaults
import top.yukonga.miuix.kmp.basic.PopupPositionProvider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.layout.BottomSheetDefaults
import top.yukonga.miuix.kmp.layout.DialogDefaults
import top.yukonga.miuix.kmp.squircle.squircleBackground
import top.yukonga.miuix.kmp.squircle.squircleBorder
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.getRoundedCorner
import top.yukonga.miuix.kmp.window.WindowBottomSheet
import top.yukonga.miuix.kmp.window.WindowCascadingListPopup
import top.yukonga.miuix.kmp.window.WindowDialog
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
    var expanded by remember { mutableStateOf(false) }
    val active = enabled && items.isNotEmpty()
    val colors = MiuixTheme.colorScheme
    val actionColor = if (active) colors.onSurfaceVariantActions else colors.disabledOnSecondaryVariant
    BasicComponent(
        modifier = modifier,
        title = title,
        summary = summary,
        insideMargin = insideMargin,
        enabled = active,
        onClick = { expanded = !expanded },
        role = Role.DropdownList,
        endActions = {
            Box {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (showValue) {
                        items.getOrNull(selectedIndex)?.let { value ->
                            Text(
                                text = value,
                                modifier = Modifier.padding(end = 8.dp).weight(1f, fill = false),
                                color = actionColor,
                                fontSize = MiuixTheme.textStyles.body2.fontSize,
                                textAlign = TextAlign.End,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    DropdownArrowEndAction(actionColor = actionColor)
                }
                if (items.isNotEmpty()) {
                    StandardReaderMenu(
                        show = expanded && active,
                        entries = listOf(DropdownEntry(items.mapIndexed { index, text ->
                            DropdownItem(
                                text = text,
                                selected = index == selectedIndex,
                                onClick = { onSelectedIndexChange(index) },
                            )
                        })),
                        onDismissRequest = { expanded = false },
                        maxHeight = 432.dp,
                    )
                }
            }
        },
    )
}

@Composable
internal fun StandardReaderMenu(
    show: Boolean,
    entries: List<DropdownEntry>,
    onDismissRequest: () -> Unit,
    maxHeight: Dp,
) {
    val colors = MiuixTheme.colorScheme
    val corner = 16.dp // WindowCascadingListPopup's squircle radius in Miuix rc05.
    WindowCascadingListPopup(
        show = show,
        entries = entries,
        onDismissRequest = onDismissRequest,
        enableWindowDim = false,
        maxHeight = maxHeight,
        dropdownColors = DropdownDefaults.dropdownColors(
            contentColor = colors.onSurface,
            containerColor = Color.Transparent,
            selectedContainerColor = colors.primary.copy(alpha = 0.08f),
        ),
        surface = {
            Modifier.standardWindowShadow(corner)
                .squircleBackground(color = colors.surfaceContainerHigh, cornerRadius = corner)
                .squircleBorder(width = 1.dp, color = colors.onSurface.copy(alpha = 0.14f), cornerRadius = corner)
        },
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
    val window = LocalWindowInfo.current.containerSize
    val largeScreen = with(LocalDensity.current) { window.width.toDp() >= 840.dp && window.height.toDp() >= 480.dp }
    val corner = if (largeScreen) DialogDefaults.CornerRadius
        else (getRoundedCorner() - DialogDefaults.outsideMargin.width).coerceIn(32.dp, 48.dp)
    WindowDialog(
        show = show,
        modifier = Modifier.standardWindowShadow(corner),
        title = title,
        summary = summary,
        onDismissRequest = onDismissRequest,
        largeScreen = largeScreen,
        cornerRadius = corner,
        content = content,
    )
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
        modifier = Modifier.standardWindowShadow(BottomSheetDefaults.cornerRadius),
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
        WindowListPopup(
            show = show,
            onDismissRequest = onDismissRequest,
            alignment = PopupPositionProvider.Align.End,
            enableWindowDim = false,
            maxHeight = maxHeight,
            minWidth = minWidth,
        ) {
            Column(
                Modifier.widthIn(min = minWidth, max = maxOf(minWidth, 288.dp))
                    .width(IntrinsicSize.Max)
                    .verticalScroll(rememberScrollState()),
            ) {
                content()
            }
        }
    }
}

private fun Modifier.standardWindowShadow(corner: Dp): Modifier = dropShadow(
    shape = RoundedCornerShape(corner),
    // Match the solid window menu shadow from Miuix CascadingMorphContent.
    shadow = Shadow(radius = 24.dp, color = Color.Black.copy(alpha = 0.18f), offset = DpOffset(0.dp, 6.dp)),
)
