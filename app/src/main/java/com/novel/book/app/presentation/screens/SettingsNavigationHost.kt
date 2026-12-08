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
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventDispatcherOwner
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import com.novel.book.app.model.BackPreviewStyle
import com.novel.book.app.presentation.MiuixAppearance
import com.novel.book.app.presentation.MiuixTransition
import com.novel.book.app.presentation.motion.applyMiuixBackSlide
import top.yukonga.miuix.kmp.nav.core.NavCornerClipMode
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.nav.core.NavKey
import top.yukonga.miuix.kmp.nav.core.navBackStackOf
import top.yukonga.miuix.kmp.nav.core.rememberNavSystemCornerRadius
import top.yukonga.miuix.kmp.nav.transition.NavSwipeDirection
import top.yukonga.miuix.kmp.nav.transition.NavTransitions
import top.yukonga.miuix.kmp.nav.transition.navGraphicsTransition

private data class SettingsPageKey(val route: String?) : NavKey

private val ReaderMiuixBackTransition = navGraphicsTransition(
    motion = NavTransitions.MiuixDefault.motion,
) { scope ->
    applyMiuixBackSlide(scope.relativeDepth, scope.layoutDirection == LayoutDirection.Rtl)
}

@Composable
internal fun SettingsNavigationHost(
    routes: List<String?>,
    previewStyle: BackPreviewStyle,
    appearance: MiuixAppearance,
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
    val transition = if (previewStyle == BackPreviewStyle.MIUIX) ReaderMiuixBackTransition else when {
        !smooth || appearance.transition == MiuixTransition.NONE -> NavTransitions.None
        appearance.transition == MiuixTransition.EXPANSION -> NavTransitions.Expansion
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
                cornerClipRadius = if (appearance.cornerClip) rememberNavSystemCornerRadius() else 0.dp,
                cornerClipMode = NavCornerClipMode.Leading,
                dimAmount = if (appearance.dim) 0.5f else 0f,
                blockInputDuringTransition = appearance.blockInput,
            ),
        ) {
            entry<SettingsPageKey>(
                swipeDismiss = if (appearance.swipeBack && backEnabled) null else NavSwipeDirection.None,
            ) { page ->
                CompositionLocalProvider(LocalNavigationEventDispatcherOwner provides (owner ?: navOwner)) {
                    currentContent.value(page.route)
                }
            }
        }
    }
}
