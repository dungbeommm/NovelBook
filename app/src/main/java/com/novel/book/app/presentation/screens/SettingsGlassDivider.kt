package com.novel.book.app.presentation.screens

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.novel.book.app.presentation.useGlassCards
import com.novel.book.app.presentation.theme.LocalUiStyleConfig
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** Keep native divider geometry and palette; soften the line on translucent cards only. */
@Composable
internal fun SettingsGlassDivider(modifier: Modifier = Modifier) {
    val color = MiuixTheme.colorScheme.dividerLine
    val dark = LocalUiStyleConfig.current.isDark
    val alpha = if (dark) 0.55f else 0.40f
    HorizontalDivider(
        modifier = modifier,
        color = if (useGlassCards()) color.copy(alpha = color.alpha * alpha) else color,
    )
}
