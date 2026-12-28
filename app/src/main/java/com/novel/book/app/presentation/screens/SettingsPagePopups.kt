package com.novel.book.app.presentation.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.novel.book.app.presentation.LocalHeaderBackdrop
import com.novel.book.app.presentation.LocalOverlayBackdrop
import com.novel.book.app.presentation.ReaderGlassHeaderButton
import com.novel.book.app.presentation.useMiuixGlass
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassPopupAnchor
import top.yukonga.miuix.kmp.glass.GlassPopupSizing
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.glass.GlassTransformPopup
import top.yukonga.miuix.kmp.glass.glassPopupAnchor
import top.yukonga.miuix.kmp.glass.glassPopupAnchorContent
import top.yukonga.miuix.kmp.glass.rememberGlassPopupAnchor

/** A native transform anchor is owned by the page, not registered by the
 * Scaffold top-bar subcomposition into a distant root popup map. */
@Composable
internal fun rememberSettingsPagePopupAnchor(): GlassPopupAnchor? =
    if (useMiuixGlass()) rememberGlassPopupAnchor() else null

@Composable
internal fun SettingsPagePopupTrigger(
    anchor: GlassPopupAnchor,
    enabled: Boolean,
    onClick: () -> Unit,
    headerButton: Boolean = false,
    icon: @Composable () -> Unit,
) {
    val size = GlassTopAppBarDefaults.ButtonSize
    val modifier = Modifier.glassPopupAnchor(anchor, cornerRadius = size / 2, floating = true)
    val anchoredIcon: @Composable () -> Unit = {
        Box(Modifier.glassPopupAnchorContent(anchor)) { icon() }
    }
    if (headerButton) {
        ReaderGlassHeaderButton(onClick = onClick, enabled = enabled, modifier = modifier, content = anchoredIcon)
    } else {
        GlassIconButton(
            onClick = { if (enabled) onClick() },
            modifier = modifier.then(if (enabled) Modifier else Modifier.clearAndSetSemantics { disabled() }),
            size = size,
            content = anchoredIcon,
        )
    }
}

/** Same native transform and material as the header wrappers. The full-size
 * page sibling and real anchor both use window coordinates; the native
 * GlassPopupSurface converts to host coordinates and handles insets/back. */
@Composable
internal fun BoxScope.SettingsPageTransformPopup(
    anchor: GlassPopupAnchor,
    show: Boolean,
    onDismissRequest: () -> Unit,
    icon: @Composable () -> Unit,
    minWidth: Dp? = null,
    maxHeight: Dp = 240.dp,
    content: @Composable () -> Unit,
) {
    val backdrop = LocalHeaderBackdrop.current ?: LocalOverlayBackdrop.current
    val sizing = if (minWidth == null) GlassPopupSizing(maxHeight = maxHeight)
        else GlassPopupSizing(minWidth = minWidth, maxWidth = maxOf(minWidth, 288.dp), maxHeight = maxHeight)
    GlassTransformPopup(
        show = show,
        onDismissRequest = onDismissRequest,
        anchor = anchor,
        anchorContent = icon,
        backdrop = backdrop,
        sizing = sizing,
    ) {
        content()
    }
}
