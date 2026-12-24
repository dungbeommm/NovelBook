// Copyright 2026, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0

package top.yukonga.miuix.kmp.glass

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.draw.clip
import top.yukonga.miuix.kmp.material.GlassShape
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.background
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.layout.DialogSurfaceScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalWindowInfo
import top.yukonga.miuix.kmp.utils.getRoundedCorner
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.layout.DialogDefaults
import top.yukonga.miuix.kmp.layout.DialogMotion
import top.yukonga.miuix.kmp.material.EdgeStroke
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.material.GlassMaterial
import top.yukonga.miuix.kmp.overlay.OverlayDialog

/**
 * A Scaffold-hosted glass dialog with an animated scrim and predictive-back support.
 *
 * The centered panel scales and fades on entry and exit.
 *
 * The [backdrop] must include the page and bars but exclude the dialog host and its scrim.
 * A `null` backdrop or unavailable runtime shaders use [containerColor]. Use [GlassDialogButton]
 * for dialog actions.
 *
 * @param onDismissRequest Called on an outside tap or completed back gesture.
 * @param show Whether the dialog is shown.
 * @param backdrop Page backdrop; `null` uses an opaque fill.
 * @param modifier Modifier applied to the dialog panel.
 * @param enableWindowDim Whether to draw and sample the animated [dimColor].
 * @param defaultWindowInsetsPadding Whether the host applies default system/IME insets.
 * @param renderInRootScaffold Whether the outermost Scaffold hosts the dialog.
 * @param largeScreen Override for centered scale/fade presentation; null detects window size.
 * @param title Optional host-rendered title.
 * @param titleColor Title color.
 * @param summary Optional host-rendered summary.
 * @param summaryColor Summary color.
 * @param cornerRadius Optional radius override; null uses the host's presentation defaults.
 * @param maxWidth Maximum panel width.
 * @param outsideMargin Panel external margins.
 * @param insideMargin Panel content padding.
 * @param material Blur input and ordered color layers.
 * @param stroke Optional bloom stroke.
 * @param containerColor Opaque fallback fill.
 * @param dimColor Scrim color before the host applies animation progress.
 * @param onDismissFinished Called after the hide animation completes.
 * @param content Dialog content, drawn sharply above the material.
 */
@Composable
fun GlassDialog(
    onDismissRequest: () -> Unit,
    show: Boolean,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
    enableWindowDim: Boolean = true,
    defaultWindowInsetsPadding: Boolean = true,
    renderInRootScaffold: Boolean = true,
    largeScreen: Boolean? = null,
    title: String? = null,
    titleColor: Color = DialogDefaults.titleColor(),
    summary: String? = null,
    summaryColor: Color = DialogDefaults.summaryColor(),
    cornerRadius: Dp? = null,
    maxWidth: Dp = DialogDefaults.MaxWidth,
    outsideMargin: DpSize = DialogDefaults.outsideMargin,
    insideMargin: DpSize = DialogDefaults.insideMargin,
    material: GlassMaterial = GlassDialogDefaults.material(),
    stroke: EdgeStroke? = GlassDialogDefaults.stroke(),
    containerColor: Color = GlassDialogDefaults.containerColor(),
    dimColor: Color = GlassDialogDefaults.ScrimColor,
    onDismissFinished: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val windowSize = LocalWindowInfo.current.containerDpSize
    val centered = largeScreen ?: (windowSize.width >= 840.dp && windowSize.height >= 480.dp)
    val nativeCorner = cornerRadius ?: if (centered) DialogDefaults.CornerRadius
        else (getRoundedCorner() - outsideMargin.width).coerceIn(32.dp, 48.dp)
    val capture = rememberModalGlassCapture(backdrop)
    val panel = glassDialogSurface(backdrop, material, stroke, containerColor)
    val panelScope = remember { mutableStateOf<DialogSurfaceScope?>(null) }
    CompositionLocalProvider(LocalModalGlassContent provides false) {
    OverlayDialog(
        show = show,
        modifier = modifier,
        // Header belongs to the foreground sibling, with native typography and spacing.
        title = null,
        summary = null,
        backgroundColor = if (backdrop != null && isRuntimeShaderSupported()) Color.Transparent else containerColor,
        enableWindowDim = enableWindowDim,
        onDismissRequest = onDismissRequest,
        onDismissFinished = onDismissFinished,
        outsideMargin = outsideMargin,
        insideMargin = DpSize(0.dp, 0.dp),
        defaultWindowInsetsPadding = defaultWindowInsetsPadding,
        renderInRootScaffold = renderInRootScaffold,
        maxWidth = maxWidth,
        largeScreen = largeScreen,
        cornerRadius = tunedGlassCorner(nativeCorner),
        dimColor = dimColor,
        motion = DialogMotion.Glass,
        surface = {
            panelScope.value = this
            Modifier
        },
        content = {
            Box(Modifier.clip(GlassShape(tunedGlassCorner(nativeCorner)))) {
                // The native host retains its sizing, motion, scrim, predictive
                // Back and dismissal. The surface is a separate empty sibling,
                // so its recording cannot ever include body or header text.
                val scope = panelScope.value
                val actualSurface = if (scope != null) panel.invoke(scope)
                    else Modifier.background(containerColor)
                Box(Modifier.matchParentSize().then(capture?.captureBackground() ?: Modifier).then(actualSurface))
                Column(Modifier.padding(horizontal = insideMargin.width, vertical = insideMargin.height)) {
                    ModalGlassContent(capture) {
                        title?.let {
                            Text(
                                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                                text = it,
                                fontSize = MiuixTheme.textStyles.title4.fontSize,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.Center,
                                color = titleColor,
                            )
                        }
                        summary?.let {
                            Text(
                                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                                text = it,
                                fontSize = MiuixTheme.textStyles.body1.fontSize,
                                textAlign = TextAlign.Center,
                                color = summaryColor,
                            )
                        }
                        content()
                    }
                }
            }
        },
    )
    }
}
