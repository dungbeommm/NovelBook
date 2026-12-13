package com.novel.book.app.presentation

import androidx.annotation.RequiresApi
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.novel.book.app.presentation.components.ReaderMenuAction
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassPopupAnchor
import top.yukonga.miuix.kmp.glass.GlassPopupDefaults
import top.yukonga.miuix.kmp.glass.GlassPopupItem
import top.yukonga.miuix.kmp.glass.GlassPopupSizing
import top.yukonga.miuix.kmp.glass.GlassSecondaryPopup
import top.yukonga.miuix.kmp.glass.GlassTransformPopup
import top.yukonga.miuix.kmp.layout.CascadingPopupDefaults

// GlassPopupItem accepts vectors only. Reserve the native icon slot for the source's image.
private val emptyPopupIcon = ImageVector.Builder("Source logo slot", 24.dp, 24.dp, 24f, 24f).build()

@Composable
@RequiresApi(33)
internal fun BoxScope.GlassSourcePopup(
    show: Boolean,
    onDismissRequest: () -> Unit,
    anchor: GlassPopupAnchor,
    anchorContent: @Composable () -> Unit,
    actions: List<ReaderMenuAction>,
    backdrop: Backdrop?,
) {
    var groupIndex by remember { mutableStateOf<Int?>(null) }
    var groupBounds by remember { mutableStateOf(Rect.Zero) }
    var submenuOpen by remember { mutableStateOf(false) }
    val activeGroup = groupIndex?.let(actions::getOrNull)
    val showSubmenu = show && submenuOpen && activeGroup != null
    val sizing = remember { GlassPopupSizing(maxHeight = 340.dp) }
    var primaryWidth by remember { mutableStateOf(sizing.minWidth) }
    val density = LocalDensity.current
    val turn = CascadingPopupDefaults.arrowRotation(LocalLayoutDirection.current)
    val arrow = animateFloatAsState(
        targetValue = if (showSubmenu) turn else 0f,
        animationSpec = CascadingPopupDefaults.arrowSpring(showSubmenu),
    )
    LaunchedEffect(show) { if (!show) submenuOpen = false }

    val primaryLayer = rememberLayerBackdrop()
    val secondaryBackdrop = remember(backdrop, primaryLayer) {
        backdrop?.let { scene ->
            object : Backdrop {
                override val isCoordinatesDependent = true
                override val offsetResidualX: Float get() = scene.offsetResidualX
                override val offsetResidualY: Float get() = scene.offsetResidualY

                override fun DrawScope.drawBackdrop(
                    density: Density,
                    coordinates: LayoutCoordinates?,
                    layerBlock: (GraphicsLayerScope.() -> Unit)?,
                    downscaleFactor: Float,
                ) {
                    with(scene) { drawBackdrop(density, coordinates, layerBlock, downscaleFactor) }
                    with(primaryLayer) { drawBackdrop(density, coordinates, layerBlock, downscaleFactor) }
                }
            }
        }
    }
    Box(Modifier.matchParentSize().then(if (activeGroup != null) Modifier.layerBackdrop(primaryLayer) else Modifier)) {
        GlassTransformPopup(
            show = show,
            onDismissRequest = onDismissRequest,
            anchor = anchor,
            anchorContent = anchorContent,
            backdrop = backdrop,
            stacked = showSubmenu,
            sizing = sizing,
            onMeasured = { primaryWidth = with(density) { it.width.toDp() } },
        ) {
            actions.forEachIndexed { index, group ->
                var bounds by remember(group.title) { mutableStateOf(Rect.Zero) }
                PopupSourceRow(
                    action = group,
                    modifier = Modifier.onGloballyPositioned {
                        if (groupIndex == null) bounds = it.boundsInWindow()
                    },
                    showArrow = group.children.isNotEmpty(),
                    arrowRotation = { if (groupIndex == index) arrow.value * (1f - anchor.secondaryBackProgress) else 0f },
                    onClick = {
                        if (group.children.isEmpty()) {
                            onDismissRequest()
                            group.onClick()
                        } else if (show && groupIndex == null && bounds != Rect.Zero) {
                            groupBounds = bounds
                            groupIndex = index
                            submenuOpen = true
                        }
                    },
                )
            }
        }
    }

    if (activeGroup != null) {
        GlassSecondaryPopup(
            show = showSubmenu,
            onDismissRequest = { submenuOpen = false },
            anchorBounds = groupBounds,
            backdrop = secondaryBackdrop,
            materialAnchor = anchor,
            sizing = sizing.copy(minWidth = primaryWidth),
            onDismissFinished = { groupIndex = null },
        ) {
            PopupSourceRow(
                action = activeGroup,
                showArrow = true,
                arrowRotation = { arrow.value * (1f - anchor.secondaryBackProgress) },
                onClick = { submenuOpen = false },
            )
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = GlassPopupDefaults.DividerPaddingHorizontal),
                thickness = GlassPopupDefaults.DividerThickness,
            )
            activeGroup.children.forEach { source ->
                PopupSourceRow(source, onClick = {
                    submenuOpen = false
                    onDismissRequest()
                    source.onClick()
                })
            }
        }
    }
}

@Composable
internal fun PopupSourceRow(
    action: ReaderMenuAction,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showArrow: Boolean = false,
    arrowRotation: () -> Float = { 0f },
) {
    val customIcon = action.customIcon
    Box(modifier) {
        GlassPopupItem(
            text = action.title,
            summary = action.summary,
            icon = if (customIcon != null) emptyPopupIcon else action.icon,
            selected = action.selected,
            showArrow = showArrow,
            arrowRotation = arrowRotation,
            onClick = onClick,
        )
        if (customIcon != null) {
            customIcon(
                Modifier.align(Alignment.CenterStart)
                    .padding(start = GlassPopupDefaults.ItemPaddingHorizontal)
                    .size(GlassPopupDefaults.ItemIconSize),
            )
        }
    }
}
