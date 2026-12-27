package com.novel.book.app.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.novel.book.app.presentation.LocalHeaderBackdrop
import com.novel.book.app.presentation.useGlassCards
import top.yukonga.miuix.kmp.glass.GlassActionBar
import top.yukonga.miuix.kmp.glass.GlassNavigationBarDefaults
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.glass.LocalModalGlassContent
import top.yukonga.miuix.kmp.glass.LocalModalSurfaceBackdrop
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Immutable
internal data class ReaderGlassAction(
    val icon: ImageVector,
    val label: String,
    val enabled: Boolean = true,
    val contentDescription: String = label,
)

/** Shared adapter to the upstream contextual capsule, not a navigation selector. */
@Composable
internal fun ReaderGlassActionBar(
    items: List<ReaderGlassAction>,
    onAction: (Int) -> Unit,
    modifier: Modifier = Modifier,
    visible: Boolean = true,
    enterDelayMillis: Long = 0L,
    defaultWindowInsetsPadding: Boolean = true,
) {
    val renderGlass = useGlassCards() && isRuntimeShaderSupported()
    val fallback = rememberSolidMaterialBackdrop(MiuixTheme.colorScheme.surface)
    val live = if (LocalModalGlassContent.current) LocalModalSurfaceBackdrop.current
        else LocalHeaderBackdrop.current ?: LocalPageWallpaperBackdrop.current ?: LocalFixedWallpaperBackdrop.current
    val navigationItems = remember(items) {
        items.map { GlassNavigationItem(icon = it.icon, label = it.label, contentDescription = it.contentDescription) }
    }
    GlassActionBar(
        items = navigationItems,
        onAction = { index -> if (visible && items.getOrNull(index)?.enabled == true) onAction(index) },
        backdrop = if (renderGlass) live ?: fallback else null,
        modifier = modifier,
        visible = visible,
        enterDelayMillis = enterDelayMillis,
        defaultWindowInsetsPadding = defaultWindowInsetsPadding,
        stroke = if (renderGlass) GlassNavigationBarDefaults.stroke() else null,
        material = if (renderGlass) GlassNavigationBarDefaults.material() else null,
        shadow = if (renderGlass) GlassShadows.Float else null,
        enabledItems = items.map { it.enabled },
    )
}
