package com.novel.book.app.presentation.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** Shared solid-color category glyph with explicitly paired light/dark accents. */
@Composable
internal fun SettingsIconBadge(
    icon: ImageVector,
    light: Color,
    dark: Color,
) {
    val isDark = MiuixTheme.colorScheme.surface.luminance() < 0.5f
    val tint = when {
        MiuixTheme.isDynamicColor -> MiuixTheme.colorScheme.primary
        isDark -> dark
        else -> light
    }
    Box(
        Modifier.padding(end = 8.dp).size(32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, Modifier.size(24.dp), tint = tint.copy(alpha = 1f))
    }
}
