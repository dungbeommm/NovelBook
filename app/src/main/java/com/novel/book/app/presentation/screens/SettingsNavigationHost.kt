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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.LayoutDirection
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventDispatcherOwner
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import com.novel.book.app.model.BackPreviewStyle
import com.novel.book.app.presentation.motion.applyReaderBackPose
import top.yukonga.miuix.kmp.nav.core.NavCornerClipMode
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.nav.core.NavKey
import top.yukonga.miuix.kmp.nav.core.navBackStackOf
import top.yukonga.miuix.kmp.nav.core.rememberNavSystemCornerRadius
import top.yukonga.miuix.kmp.nav.transition.NavSettlePhase
import top.yukonga.miuix.kmp.nav.transition.NavSwipeEdge
import top.yukonga.miuix.kmp.nav.transition.NavTransitions
import top.yukonga.miuix.kmp.nav.transition.navGraphicsTransition

private data class SettingsPageKey(val route: String?) : NavKey

private val ReaderAospTransition = navGraphicsTransition { scope ->
    val gesture = scope.gesture
    val depth = scope.relativeDepth
    val rtl = scope.layoutDirection == LayoutDirection.Rtl
    if (gesture == null) {
        val direction = if (rtl) -1f else 1f
        translationX = direction * size.width *
            (if (depth <= 0f) (-depth).coerceIn(0f, 1f) else -0.25f * depth.coerceIn(0f, 1f))
    } else {
        val committing = scope.settle?.phase == NavSettlePhase.Commit
        if (committing && depth == 0f) return@navGraphicsTransition
        val covered = depth > 0f
        val travel = (if (covered) 1f - depth else -depth).coerceIn(0f, 1f)
        val settled = if (committing) {
            ((travel - gesture.progress) / (1f - gesture.progress).coerceAtLeast(0.001f)).coerceIn(0f, 1f)
        } else {
            0f
        }
        applyReaderBackPose(
            style = BackPreviewStyle.AOSP,
            progress = if (committing) gesture.progress else travel,
            rtl = rtl,
            fromRight = gesture.swipeEdge == NavSwipeEdge.Right,
            touchDeltaY = gesture.touchY - gesture.initialTouchY,
            covered = covered,
            settled = settled,
        )
    }
}

@Composable
internal fun SettingsNavigationHost(
    routes: List<String?>,
    previewStyle: BackPreviewStyle,
    backEnabled: Boolean,
    smooth: Boolean,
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
    SideEffect {
        navDispatcher.isEnabled = backEnabled && previewStyle != BackPreviewStyle.OFF
    }
    DisposableEffect(navDispatcher) {
        onDispose { navDispatcher.dispose() }
    }
    val currentContent = rememberUpdatedState(content)
    val aosp = previewStyle == BackPreviewStyle.AOSP
    val transition = when {
        aosp -> ReaderAospTransition
        !smooth && previewStyle == BackPreviewStyle.OFF -> NavTransitions.None
        else -> NavTransitions.MiuixDefault
    }
    CompositionLocalProvider(
        LocalNavigationEventDispatcherOwner provides navOwner,
    ) {
        NavDisplay(
            backStack = stack,
            modifier = modifier,
            onBack = {
                if (backEnabled && stack.size > 1 && stack.lastOrNull() == keys.lastOrNull()) {
                    stack.removeAt(stack.lastIndex)
                    onBack()
                }
            },
            transition = transition,
            effects = NavDisplayEffects(
                backdropColor = background,
                cornerClipRadius = rememberNavSystemCornerRadius(),
                cornerClipMode = if (aosp) NavCornerClipMode.All else NavCornerClipMode.Leading,
                dimAmount = if (aosp && background.luminance() >= 0.5f) 0.2f else 0.5f,
                blockInputDuringTransition = true,
            ),
        ) {
            entry<SettingsPageKey> { page ->
                CompositionLocalProvider(LocalNavigationEventDispatcherOwner provides (owner ?: navOwner)) {
                    currentContent.value(page.route)
                }
            }
        }
    }
}
