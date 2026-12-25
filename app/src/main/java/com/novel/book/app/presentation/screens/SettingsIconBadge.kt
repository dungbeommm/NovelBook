package com.novel.book.app.presentation.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.squircle.squircleBackground
import top.yukonga.miuix.kmp.squircle.squircleBorder
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** Shared About/settings category badge, retaining each row's own accent or Monet tint. */
@Composable
internal fun SettingsIconBadge(
    icon: ImageVector,
    light: Color,
    dark: Color = lerp(light, Color.White, 0.45f),
) {
    val isDark = MiuixTheme.colorScheme.surface.luminance() < 0.5f
    val tint = when {
        MiuixTheme.isDynamicColor -> MiuixTheme.colorScheme.primary
        isDark -> dark
        else -> light
    }
    Box(
        Modifier.padding(end = 8.dp).size(32.dp)
            .squircleBackground(tint.copy(alpha = if (isDark) 0.18f else 0.11f), 9.dp)
            .squircleBorder(0.5.dp, tint.copy(alpha = if (isDark) 0.14f else 0.20f), 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, Modifier.size(17.dp), tint = tint)
    }
}
