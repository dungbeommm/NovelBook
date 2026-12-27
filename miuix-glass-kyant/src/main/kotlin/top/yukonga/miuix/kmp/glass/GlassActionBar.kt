// Copyright 2026, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0

// Adapted from Miuix 853eaa33cd23378ad3e1857cedb794f1c841fb89 GlassActionBar.
@file:OptIn(InternalGraphicsResourceApi::class, InternalNavigationBarApi::class)

package top.yukonga.miuix.kmp.glass

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.graphics.LayerOutsets
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.BadgedBox
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.internal.InternalNavigationBarApi
import top.yukonga.miuix.kmp.internal.navigationBarBottomPadding
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.material.EdgeStroke
import top.yukonga.miuix.kmp.material.GlassDefaults
import top.yukonga.miuix.kmp.material.GlassMaterial
import top.yukonga.miuix.kmp.material.GlassShadow
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.material.GlassStyle
import top.yukonga.miuix.kmp.material.internal.InternalGraphicsResourceApi
import top.yukonga.miuix.kmp.material.internal.rememberGraphicsResourceGeneration
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * A centered glass bar for contextual actions. Place it in a page's bottom bar slot, including
 * pages whose primary navigation is elsewhere. It shares the capsule and item styling of
 * [GlassNavigationBar] and gives each action a momentary capsule highlight on press.
 *
 * @param items The actions in display order. Use a label or content description for each action.
 * @param onAction Invoked with the index of the activated action.
 * @param backdrop The backdrop behind the bar, or null for a solid surface.
 * @param modifier Modifier applied to the outer container.
 * @param visible Whether the action bar is visible.
 * @param defaultWindowInsetsPadding Apply horizontal window insets and the floating bottom gap.
 * @param enterDelayMillis Delay before entering, for example 100 when replacing a navigation bar.
 * @param style Glass rendering style.
 * @param alpha Opacity multiplier for the glass surface.
 * @param stroke Capsule stroke.
 * @param material Optional glass body material.
 * @param shadow Shadow outside the capsule.
 * @param height Minimum action height.
 * @param contentColor Icon and label tint.
 * @param indicatorColor Pressed capsule tint.
 */
@Composable
fun GlassActionBar(
    items: List<GlassNavigationItem>,
    onAction: (Int) -> Unit,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
    visible: Boolean = true,
    defaultWindowInsetsPadding: Boolean = true,
    enterDelayMillis: Long = 0L,
    style: GlassStyle = GlassDefaults.Style,
    alpha: Float = 1f,
    stroke: EdgeStroke? = GlassNavigationBarDefaults.stroke(),
    material: GlassMaterial? = GlassNavigationBarDefaults.material(),
    shadow: GlassShadow? = GlassShadows.Float,
    height: Dp = GlassNavigationBarDefaults.Height,
    contentColor: Color = MiuixTheme.colorScheme.onBackground,
    indicatorColor: Color = GlassNavigationBarDefaults.indicatorPressedColor(),
    enabledItems: List<Boolean> = emptyList(),
    shading: Boolean = false,
) {
    if (items.isEmpty()) return
    val presented = remember { MutableTransitionState(visible && enterDelayMillis == 0L) }
    LaunchedEffect(visible, enterDelayMillis) {
        if (visible && presented.isIdle && !presented.currentState) delay(enterDelayMillis)
        presented.targetState = visible
    }
    val pressGuard = rememberActionBarVisibilityPressGuard(visible)
    val horizontalInsets = if (defaultWindowInsetsPadding) {
        val cutout = WindowInsets.displayCutout
        val bars = WindowInsets.navigationBars
        Modifier.windowInsetsPadding(remember(cutout, bars) { cutout.union(bars).only(WindowInsetsSides.Horizontal) })
    } else {
        Modifier
    }

    AnimatedVisibility(
        visibleState = presented,
        modifier = modifier.then(if (visible) Modifier else Modifier.clearAndSetSemantics { }),
        enter = EnterTransition.None,
        exit = ExitTransition.None,
    ) {
        val opacity by transition.animateFloat(
            transitionSpec = { tween(150, easing = LinearEasing) },
            label = "actionBarOpacity",
        ) { if (it == EnterExitState.Visible) 1f else 0f }
        val offset by transition.animateFloat(
            transitionSpec = { GlassMotion.springOf<Float>(0.82f, 0.3f) },
            label = "actionBarOffset",
        ) { if (it == EnterExitState.Visible) 0f else 15f }
        val density = LocalDensity.current
        val shadowOutsets = remember(density, shadow) { with(density) { actionBarTransitionOutsets(shadow) } }
        if (!visible && opacity <= 0f) return@AnimatedVisibility
        val iconGeneration = rememberGraphicsResourceGeneration()
        val labelSize = with(density) {
            if (fontScale >= 1.6f) GlassNavigationBarDefaults.LargeLabelSize.toSp() else GlassNavigationBarDefaults.LabelSize.toSp()
        }
        val tint = remember(contentColor) { ColorProducer { contentColor } }
        val shape = GlassShape(CornerSize(50), CornerSize(50), CornerSize(50), CornerSize(50))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(horizontalInsets)
                .then(navigationBarBottomPadding(defaultWindowInsetsPadding)),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Box(
                modifier = Modifier
                    .widthIn(max = minOf(344.dp, GlassNavigationBarDefaults.ContentPaddingHorizontal * 2 + 82.dp * items.size))
                    .fillMaxWidth()
                    .then(pressGuard)
                    .graphicsLayer {
                        outsets = if (opacity < 1f) shadowOutsets else LayerOutsets.Zero
                        this.alpha = opacity
                        translationY = offset.dp.toPx()
                        val blur = ((1f - opacity) * GlassMotion.NAV_HIDE_BLUR_DP).dp.toPx()
                        renderEffect = if (blur > 0.5f) BlurEffect(blur, blur, TileMode.Decal) else null
                    }
                    .glassPanel(
                        backdrop = backdrop,
                        shape = shape,
                        style = style,
                        material = material,
                        alpha = alpha,
                        stroke = stroke,
                        shadow = shadow,
                        shading = shading,
                        fallback = if (backdrop == null || !isRuntimeShaderSupported()) {
                            Modifier.clip(shape).background(MiuixTheme.colorScheme.surfaceContainer)
                        } else {
                            null
                        },
                    ),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = GlassNavigationBarDefaults.ContentPaddingHorizontal),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    items.forEachIndexed { index, item ->
                        key(item) {
                            val actionEnabled = enabledItems.getOrNull(index) ?: true
                            val interactionSource = remember { MutableInteractionSource() }
                            val pressed by interactionSource.collectIsPressedAsState()
                            val pressAlpha = animateFloatAsState(
                                if (pressed) GlassNavigationBarDefaults.PressedAlpha else 1f,
                                animationSpec = GlassMotion.navContentFloat(),
                                label = "actionPress",
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = height)
                                    .clickable(
                                        interactionSource = interactionSource,
                                        indication = null,
                                        enabled = visible && actionEnabled,
                                        role = Role.Button,
                                        onClick = { onAction(index) },
                                    )
                                    .semantics {
                                        item.contentDescription?.let { contentDescription = it }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                GlassNavigationIndicator(
                                    pressed = pressed,
                                    height = height - GlassNavigationBarDefaults.IndicatorPaddingVertical * 2,
                                    color = Color.Transparent,
                                    pressedColor = indicatorColor,
                                    scaleOnPress = false,
                                    modifier = Modifier
                                        .matchParentSize()
                                        .padding(vertical = GlassNavigationBarDefaults.IndicatorPaddingVertical)
                                        .layout { measurable, constraints ->
                                            val overhang = GlassNavigationBarDefaults.IndicatorOverhang.roundToPx()
                                            val placeable = measurable.measure(constraints.offset(horizontal = overhang * 2))
                                            layout(constraints.maxWidth, placeable.height) { placeable.placeRelative(-overhang, 0) }
                                        },
                                )
                                Box(
                                    modifier = Modifier.graphicsLayer { this.alpha = if (actionEnabled) pressAlpha.value else 0.38f }.padding(
                                        horizontal = GlassNavigationBarDefaults.IndicatorOverhang,
                                        vertical = GlassNavigationBarDefaults.ContentPaddingVertical,
                                    ),
                                ) {
                                    GlassActionBarItemContent(item, tint, labelSize, iconGeneration)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GlassActionBarItemContent(
    item: GlassNavigationItem,
    tintProducer: ColorProducer,
    labelSize: androidx.compose.ui.unit.TextUnit,
    iconGeneration: Any?,
) {
    androidx.compose.foundation.layout.Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(GlassNavigationBarDefaults.LabelSpacing),
    ) {
        BadgedBox(badge = { item.badge?.invoke() }) {
            // Recreate the icon's draw cache and its tint layer after resume.
            key(iconGeneration) {
                Icon(
                    painter = rememberVectorPainter(item.icon),
                    tint = tintProducer,
                    contentDescription = null,
                    modifier = Modifier.size(GlassNavigationBarDefaults.IconSize),
                )
            }
        }
        if (item.label != null) {
            val baseLabelStyle = MiuixTheme.textStyles.footnote2
            val labelTextStyle = remember(baseLabelStyle, labelSize) {
                baseLabelStyle.copy(fontSize = labelSize)
            }
            Text(
                text = item.label,
                color = tintProducer,
                style = labelTextStyle,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}


// From upstream GlassPressGuard.kt: hidden/old presses must never trigger actions.
@Composable
private fun rememberActionBarVisibilityPressGuard(visible: Boolean): Modifier {
    val visibleSession by rememberUpdatedState(remember(visible) { if (visible) Any() else null })
    return remember {
        Modifier.pointerInput(Unit) {
            awaitPointerEventScope {
                var pressSession: Any? = null
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    if (event.changes.none { it.previousPressed }) pressSession = visibleSession
                    if (pressSession == null || pressSession !== visibleSession) {
                        event.changes.forEach { it.consume() }
                    }
                }
            }
        }
    }
}

// From upstream GlassPopupSurface.kt, reusing the pinned shadow bounds helper.
private fun Density.actionBarTransitionOutsets(shadow: GlassShadow?): LayerOutsets {
    val bounds = popupShadowOutsets(shadow)
    val blur = GlassMotion.NAV_HIDE_BLUR_DP.dp
    return LayerOutsets(
        left = bounds.left + blur,
        top = bounds.top + blur,
        right = bounds.right + blur,
        bottom = bounds.bottom + blur,
    )
}
