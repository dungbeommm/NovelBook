package com.novel.book.app.presentation.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.NavigationEvent
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventDispatcherOwner
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import com.novel.book.app.model.BackPreviewStyle
import com.novel.book.app.presentation.MiuixAppearance
import com.novel.book.app.presentation.motion.applyReaderBackPose
import com.novel.book.app.presentation.motion.readerPageOffsetFraction
import com.novel.book.app.presentation.motion.readerSwipeBack
import top.yukonga.miuix.kmp.nav.core.NavCornerClipMode
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.nav.core.NavKey
import top.yukonga.miuix.kmp.nav.core.navBackStackOf
import top.yukonga.miuix.kmp.nav.core.rememberNavSystemCornerRadius
import top.yukonga.miuix.kmp.nav.transition.NavSettlePhase
import top.yukonga.miuix.kmp.nav.transition.NavSwipeDirection
import top.yukonga.miuix.kmp.nav.transition.NavSwipeEdge
import top.yukonga.miuix.kmp.nav.transition.NavTransitions
import top.yukonga.miuix.kmp.nav.transition.navGraphicsTransition

private data class SettingsPageKey(val route: String?) : NavKey

private fun readerPageTransition(style: BackPreviewStyle, cornerClip: Boolean) = navGraphicsTransition(
    motion = NavTransitions.MiuixDefault.motion,
) { scope ->
    val gesture = scope.gesture
    val depth = scope.relativeDepth
    val rtl = scope.layoutDirection == LayoutDirection.Rtl
    if (gesture == null) {
        translationX = size.width * readerPageOffsetFraction(style, depth, rtl)
    } else {
        val committing = scope.settle?.phase == NavSettlePhase.Commit
        if (committing && depth == 0f) return@navGraphicsTransition
        val covered = depth > 0f
        val travel = (if (covered) 1f - depth else -depth).coerceIn(0f, 1f)
        val aospCommit = style == BackPreviewStyle.AOSP && committing
        val settled = if (aospCommit) {
            ((travel - gesture.progress) / (1f - gesture.progress).coerceAtLeast(0.001f)).coerceIn(0f, 1f)
        } else 0f
        applyReaderBackPose(
            style = style,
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
    routes: List<String?>,
    previewStyle: BackPreviewStyle,
    appearance: MiuixAppearance,
    backEnabled: Boolean,
    background: Color,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (String?) -> Unit,
) {
    val keys = remember(routes) { routes.map(::SettingsPageKey) }
    val stack = remember { navBackStackOf(*keys.toTypedArray()) }
    SideEffect {
        if (stack.toList() != keys) {
            Snapshot.withMutableSnapshot {
                val common = stack.zip(keys).takeWhile { (current, next) -> current == next }.size
                while (stack.size > common) stack.removeAt(stack.lastIndex)
                stack.addAll(keys.drop(common))
            }
        }
    }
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
    val swipeInput = remember(navDispatcher) { DirectNavigationEventInput() }
    val swipeEdge = if (LocalLayoutDirection.current == LayoutDirection.Rtl) NavigationEvent.EDGE_RIGHT
        else NavigationEvent.EDGE_LEFT
    SideEffect {
        navDispatcher.isEnabled = backEnabled && hasPreview
    }
    DisposableEffect(navDispatcher, swipeInput) {
        navDispatcher.addInput(swipeInput)
        onDispose { navDispatcher.dispose() }
    }
    val currentContent = rememberUpdatedState(content)
    val transition = remember(previewStyle, appearance.cornerClip) {
        if (previewStyle == BackPreviewStyle.OFF) NavTransitions.None
        else readerPageTransition(previewStyle, appearance.cornerClip)
    }
    CompositionLocalProvider(
        LocalNavigationEventDispatcherOwner provides navOwner,
    ) {
        NavDisplay(
            backStack = stack,
            modifier = modifier.readerSwipeBack(
                enabled = backEnabled && appearance.swipeBack && stack.size > 1,
                onStart = { touch ->
                    if (hasPreview) swipeInput.backStarted(
                        NavigationEvent(touchX = touch.x, touchY = touch.y, progress = 0f, swipeEdge = swipeEdge),
                    )
                },
                onProgress = { progress, touch ->
                    if (hasPreview) swipeInput.backProgressed(
                        NavigationEvent(touchX = touch.x, touchY = touch.y, progress = progress, swipeEdge = swipeEdge),
                    )
                },
                onBack = {
                    if (hasPreview) swipeInput.backCompleted()
                    else if (stack.size > 1 && stack.lastOrNull() == keys.lastOrNull()) onBack()
                },
                onCancel = { if (hasPreview) swipeInput.backCancelled() },
            ),
            onBack = {
                if (backEnabled && stack.size > 1 && stack.lastOrNull() == keys.lastOrNull()) {
                    stack.removeAt(stack.lastIndex)
                    onBack()
                }
            },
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
                swipeDismiss = NavSwipeDirection.None,
            ) { page ->
                CompositionLocalProvider(LocalNavigationEventDispatcherOwner provides (owner ?: navOwner)) {
                    currentContent.value(page.route)
                }
            }
        }
    }
}
