package com.novel.book.app.presentation

import com.novel.book.app.presentation.components.ReaderControlSink
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.novel.book.app.applyReaderEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.novel.book.app.presentation.components.readerSheetBackground
import com.novel.book.app.presentation.theme.LocalMiuixAppearance
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.glass.GlassPopupSizing
import com.novel.book.app.presentation.components.ReaderMenuAction
import top.yukonga.miuix.kmp.basic.ListPopupDefaults
import top.yukonga.miuix.kmp.basic.PopupPositionProvider
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.layout.BottomSheetDefaults
import top.yukonga.miuix.kmp.layout.DialogDefaults
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.preference.WindowDropdownPreference
import top.yukonga.miuix.kmp.utils.MiuixPopupUtils.Companion.MiuixPopupHost
import top.yukonga.miuix.kmp.utils.getRoundedCorner
import top.yukonga.miuix.kmp.window.WindowBottomSheet
import top.yukonga.miuix.kmp.window.WindowDialog
import top.yukonga.miuix.kmp.window.WindowListPopup
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val LocalInsideReaderWindow = staticCompositionLocalOf { false }

@Composable
internal fun ReaderOverlayHost(
    blurEnabled: Boolean = true,
    overlayTheme: @Composable (@Composable () -> Unit) -> Unit = { content -> content() },
    externalBackdrop: Backdrop? = null,
    content: @Composable () -> Unit,
) {
    if (useMiuixGlass()) {
        GlassReaderOverlayHost(blurEnabled, overlayTheme, externalBackdrop, content)
        return
    }
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        popupHost = { overlayTheme { MiuixPopupHost() } },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) {
        content()
    }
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
    ReaderControlSink {
        if (LocalInsideReaderWindow.current) {
            // Dialogs and sheets are separate windows above the screen's overlay host.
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
                maxHeight = 432.dp,
            )
        } else {
            OverlayDropdownPreference(
                title = title,
                items = items,
                selectedIndex = selectedIndex,
                onSelectedIndexChange = onSelectedIndexChange,
                modifier = modifier,
                enabled = enabled,
                showValue = showValue,
                summary = summary,
                insideMargin = insideMargin,
                maxHeight = 432.dp,
            )
        }
    }
}

/** Melox OverlayDropdownMenu: a real preference hosted above the current sheet,
 *  not the page's anchored-popup map behind the modal.
 */
@Composable
internal fun ReaderSheetActionDropdown(
    title: String,
    entry: DropdownEntry,
    startAction: (@Composable () -> Unit)? = null,
    summary: String? = null,
    enabled: Boolean = true,
) {
    if (useMiuixGlass() && !LocalInsideReaderWindow.current) {
        GlassDropdownPreference(
            title = title,
            entry = entry,
            backdrop = rememberDropdownBackdrop(),
            modifier = Modifier.fillMaxWidth(),
            enabled = enabled,
            showValue = false,
            startAction = startAction,
            summary = summary,
            sizing = GlassPopupSizing(maxHeight = 320.dp),
            renderInRootScaffold = true,
        )
    } else {
        ReaderControlSink {
            WindowDropdownPreference(
                title = title,
                entry = entry,
                modifier = Modifier.fillMaxWidth(),
                enabled = enabled,
                showValue = false,
                startAction = startAction,
                summary = summary,
                maxHeight = 320.dp,
            )
        }
    }
}

@Composable
internal fun ReaderSourceDropdownPreference(title: String, options: List<ReaderMenuAction>, enabled: Boolean) {
    if (useMiuixGlass()) {
        GlassReaderSourceDropdownPreference(title, options, enabled)
        return
    }
    val entry = DropdownEntry(options.map { it.toDropdownItem {} })
    ReaderControlSink {
        if (LocalInsideReaderWindow.current) {
            WindowDropdownPreference(title = title, entry = entry, enabled = enabled, maxHeight = 432.dp)
        } else {
            OverlayDropdownPreference(title = title, entry = entry, enabled = enabled, maxHeight = 432.dp)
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
    val window = LocalWindowInfo.current.containerSize
    // Android dialog roots install the device density again. Forward the exact
    // ReaderTheme value across this boundary, without applying the scale twice.
    val density = LocalDensity.current
    val largeScreen = with(density) { window.width.toDp() >= 840.dp && window.height.toDp() >= 480.dp }
    val baseCorner = if (largeScreen) DialogDefaults.CornerRadius
        else (getRoundedCorner() - DialogDefaults.outsideMargin.width).coerceIn(32.dp, 48.dp)
    val corner = baseCorner * (LocalMiuixAppearance.current.tuning().corner / 100f)
    WindowDialog(
        show = show,
        modifier = Modifier.standardWindowShadow(corner),
        title = title,
        summary = summary,
        onDismissRequest = onDismissRequest,
        largeScreen = largeScreen,
        cornerRadius = corner,
    ) {
        ReaderDialogSystemBars()
        CompositionLocalProvider(LocalDensity provides density, LocalInsideReaderWindow provides true, content = content)
    }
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
    modifier: Modifier = Modifier,
    enableNestedScroll: Boolean = true,
    scrollBody: Boolean = false,
    progressiveHeader: Boolean = true,
    endAction: @Composable (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val bottomInsets = WindowInsets.navigationBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Bottom)
    val safeMargin = DpSize(insideMargin.width, maxOf(insideMargin.height, 12.dp))
    // Consume the inset once here so a sheet's own footer can still request it safely.
    val safeContent: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth().windowInsetsPadding(bottomInsets)) { content() }
    }
    if (useMiuixGlass() && top.yukonga.miuix.kmp.material.isRuntimeShaderSupported()) {
        GlassReaderBottomSheet(
            scrollBody = scrollBody,
            progressiveHeader = progressiveHeader,
            show = show,
            onDismissRequest = onDismissRequest,
            title = title,
            startAction = startAction,
            insideMargin = safeMargin,
            defaultWindowInsetsPadding = defaultWindowInsetsPadding,
            sheetMaxWidth = sheetMaxWidth,
            modifier = modifier,
            enableNestedScroll = enableNestedScroll,
            endAction = endAction,
            content = safeContent,
        )
        return
    }
    val corner = BottomSheetDefaults.cornerRadius * (LocalMiuixAppearance.current.tuning().corner / 100f)
    val density = LocalDensity.current
    WindowBottomSheet(
        show = show,
        enableNestedScroll = enableNestedScroll,
        modifier = modifier.standardWindowShadow(corner),
        cornerRadius = corner,
        title = title,
        startAction = startAction?.let { action -> { CompositionLocalProvider(LocalDensity provides density, content = action) } },
        endAction = endAction?.let { action -> { CompositionLocalProvider(LocalDensity provides density, content = action) } },
        onDismissRequest = onDismissRequest,
        backgroundColor = readerSheetBackground(),
        insideMargin = safeMargin,
        defaultWindowInsetsPadding = defaultWindowInsetsPadding,
        sheetMaxWidth = sheetMaxWidth,
    ) {
        ReaderDialogSystemBars()
        CompositionLocalProvider(LocalDensity provides density, LocalInsideReaderWindow provides true, content = safeContent)
    }
}

@Composable
private fun ReaderDialogSystemBars() {
    val window = (LocalView.current.parent as? DialogWindowProvider)?.window ?: return
    val orientation = LocalConfiguration.current.orientation
    val light = MiuixTheme.colorScheme.surface.luminance() > 0.5f
    LaunchedEffect(window, orientation, light) {
        window.applyReaderEdgeToEdge()
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightNavigationBars = light
    }
}

@Composable
internal fun ReaderHeaderPopup(
    show: Boolean,
    onShowChange: (Boolean) -> Unit,
    maxHeight: Dp,
    minWidth: Dp = ListPopupDefaults.MinWidth,
    enabled: Boolean = true,
    icon: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    if (useMiuixGlass()) {
        GlassReaderHeaderPopup(show, onShowChange, maxHeight, minWidth, enabled, icon, content)
        return
    }
    ReaderAnchoredPopup(
        show = show,
        onDismissRequest = { onShowChange(false) },
        maxHeight = maxHeight,
        minWidth = minWidth,
        anchor = {
            ReaderGlassHeaderButton(
                onClick = { onShowChange(!show) },
                enabled = enabled,
                content = icon,
            )
        },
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
    dimBehind: Boolean = false,
    anchor: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    if (useMiuixGlass()) {
        GlassReaderAnchoredPopup(show, onDismissRequest, maxHeight, minWidth, sampleBackdrop, anchor, content)
        return
    }
    Box {
        anchor()
        val density = LocalDensity.current
        WindowListPopup(
            show = show,
            onDismissRequest = onDismissRequest,
            alignment = PopupPositionProvider.Align.End,
            enableWindowDim = dimBehind,
            maxHeight = maxHeight,
            minWidth = minWidth,
        ) {
            ReaderDialogSystemBars()
            CompositionLocalProvider(LocalDensity provides density) {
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
}

private fun Modifier.standardWindowShadow(corner: Dp): Modifier = dropShadow(
    shape = RoundedCornerShape(corner),
    // Match the solid window menu shadow from Miuix CascadingMorphContent.
    shadow = Shadow(radius = 24.dp, color = Color.Black.copy(alpha = 0.18f), offset = DpOffset(0.dp, 6.dp)),
)
