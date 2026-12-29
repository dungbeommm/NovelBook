package com.novel.book.app.presentation.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventDispatcherOwner
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import com.novel.book.app.model.BackPreviewStyle
import com.novel.book.app.presentation.MiuixAppearance
import com.novel.book.app.presentation.motion.applyReaderBackPose
import com.novel.book.app.presentation.motion.miuixBackTravel
import com.novel.book.app.presentation.motion.readerPageOffsetFraction
import com.novel.book.app.presentation.motion.readerSwipeBack
import top.yukonga.miuix.kmp.nav.core.LocalNavTransitionScope
import top.yukonga.miuix.kmp.nav.core.NavCornerClipMode
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.nav.core.NavKey
import top.yukonga.miuix.kmp.nav.core.NavController
import kotlinx.serialization.Serializable
import top.yukonga.miuix.kmp.nav.core.rememberNavSystemCornerRadius
import top.yukonga.miuix.kmp.nav.transition.NavMotion
import top.yukonga.miuix.kmp.nav.transition.NavSettlePhase
import top.yukonga.miuix.kmp.nav.transition.NavSettleSpec
import top.yukonga.miuix.kmp.nav.transition.NavSwipeDirection
import top.yukonga.miuix.kmp.nav.transition.NavSwipeEdge
import top.yukonga.miuix.kmp.nav.transition.NavTransitions
import top.yukonga.miuix.kmp.nav.transition.navGraphicsTransition
import kotlin.math.roundToInt

@Serializable
internal data class SettingsPageKey(val route: String?) : NavKey

// None has no transform, but still inherits miuix's 500 ms programmatic settle.
private val instantSettingsTransition = navGraphicsTransition(
    motion = NavMotion(programmatic = NavSettleSpec.Tween(0, LinearEasing)),
) {}

private fun settingsMiuixTransition(followPercent: Int) = navGraphicsTransition(
    motion = NavTransitions.MiuixDefault.motion,
) { scope ->
    val width = scope.layoutSize.width.toFloat()
    val direction = if (scope.layoutDirection == LayoutDirection.Rtl) -1f else 1f
    val depth = scope.relativeDepth
    if (depth <= 0f) {
        val travel = (-depth).coerceIn(0f, 1f)
        val visibleTravel = if (scope.gesture != null) miuixBackTravel(travel, followPercent) else travel
        translationX = (direction * width * visibleTravel).roundToInt().toFloat()
    } else {
        val covered = depth.coerceIn(0f, 1f)
        translationX = -direction * width * 0.25f * covered
        alpha = 1f - 0.1f * covered
    }
}

private fun settingsAospTransition(cornerClip: Boolean) = navGraphicsTransition(
    motion = NavTransitions.MiuixDefault.motion,
) { scope ->
    val gesture = scope.gesture
    val depth = scope.relativeDepth
    val rtl = scope.layoutDirection == LayoutDirection.Rtl
    if (gesture == null) {
        translationX = size.width * readerPageOffsetFraction(BackPreviewStyle.AOSP, depth, rtl)
    } else {
        val committing = scope.settle?.phase == NavSettlePhase.Commit
        if (committing && depth == 0f) return@navGraphicsTransition
        val covered = depth > 0f
        val travel = (if (covered) 1f - depth else -depth).coerceIn(0f, 1f)
        val aospCommit = committing
        val settled = if (aospCommit) {
            ((travel - gesture.progress) / (1f - gesture.progress).coerceAtLeast(0.001f)).coerceIn(0f, 1f)
        } else 0f
        applyReaderBackPose(
            style = BackPreviewStyle.AOSP,
            progress = if (aospCommit) gesture.progress else travel,
            rtl = rtl,
            fromRight = gesture.swipeEdge == NavSwipeEdge.Right,
            touchDeltaY = gesture.touchY - gesture.initialTouchY,
            covered = covered,
            settled = settled,
            cornerClip = cornerClip,
        )
    }
}

@Composable
internal fun SettingsNavigationHost(
    navigator: NavController,
    previewStyle: BackPreviewStyle,
    appearance: MiuixAppearance,
    backEnabled: Boolean,
    background: Color,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onRootDrawn: (() -> Unit)? = null,
    content: @Composable (String?) -> Unit,
) {
    val owner = LocalNavigationEventDispatcherOwner.current
    val navOwner = remember(owner) {
        object : NavigationEventDispatcherOwner {
            override val navigationEventDispatcher = (
                owner?.let { NavigationEventDispatcher(it.navigationEventDispatcher) }
                    ?: NavigationEventDispatcher()
                ).also { it.isEnabled = false }
        }
    }
    val navDispatcher = navOwner.navigationEventDispatcher
    val hasPreview = previewStyle != BackPreviewStyle.OFF
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val swipeEnabled = backEnabled && appearance.swipeBack
    val swipeDirection = when {
        !swipeEnabled || !hasPreview -> NavSwipeDirection.None
        rtl -> NavSwipeDirection.RightToLeft
        else -> NavSwipeDirection.LeftToRight
    }
    SideEffect {
        navDispatcher.isEnabled = backEnabled && hasPreview
    }
    DisposableEffect(navDispatcher) {
        onDispose { navDispatcher.dispose() }
    }
    val currentContent = rememberUpdatedState(content)
    val transition = remember(previewStyle, appearance.cornerClip, appearance.backFollowPercent) {
        when (previewStyle) {
            BackPreviewStyle.MIUIX -> if (appearance.backFollowPercent == 100) {
                NavTransitions.MiuixDefault
            } else {
                settingsMiuixTransition(appearance.backFollowPercent)
            }
            BackPreviewStyle.AOSP -> settingsAospTransition(appearance.cornerClip)
            BackPreviewStyle.OFF -> instantSettingsTransition
        }
    }
    CompositionLocalProvider(
        LocalNavigationEventDispatcherOwner provides navOwner,
    ) {
        NavDisplay(
            backStack = navigator.backStack,
            modifier = modifier.readerSwipeBack(
                enabled = swipeEnabled && !hasPreview,
                onBack = onBack,
            ),
            onBack = onBack,
            transition = transition,
            effects = NavDisplayEffects(
                backdropColor = background,
                cornerClipRadius = if (appearance.cornerClip) rememberNavSystemCornerRadius() else 0.dp,
                cornerClipMode = if (previewStyle == BackPreviewStyle.AOSP) NavCornerClipMode.All else NavCornerClipMode.Leading,
                dimAmount = if (appearance.dim) 0.5f else 0f,
                blockInputDuringTransition = appearance.blockInput,
            ),
        ) {
            entry<SettingsPageKey>(
                swipeDismiss = swipeDirection,
            ) { page ->
                CompositionLocalProvider(LocalNavigationEventDispatcherOwner provides (owner ?: navOwner)) {
                    if (page.route == null) {
                        val scope = LocalNavTransitionScope.current
                        val rootModifier = if (onRootDrawn == null) Modifier else Modifier.drawWithContent {
                            drawContent()
                            if (scope.relativeDepth == 0f) onRootDrawn()
                        }
                        Box(Modifier.fillMaxSize().then(rootModifier)) {
                            currentContent.value(page.route)
                        }
                    } else {
                        currentContent.value(page.route)
                    }
                }
            }
        }
    }
}
