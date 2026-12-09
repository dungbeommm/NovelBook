package com.novel.book.app.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
@ReadOnlyComposable
internal fun readerSheetBackground(): Color {
    val colors = MiuixTheme.colorScheme
    // Miuix default light uses the same color for background and surfaceContainer.
    return if (colors.surface == colors.surfaceContainer) {
        lerp(colors.surface, colors.onSurface, 0.06f)
    } else {
        colors.surface
    }
}

@Composable
internal fun readerDestructiveButtonColors() = ButtonDefaults.buttonColors(
    color = MiuixTheme.colorScheme.error,
    contentColor = MiuixTheme.colorScheme.onError,
)

@Composable
internal fun readerDestructiveTextButtonColors() = ButtonDefaults.textButtonColors(
    color = MiuixTheme.colorScheme.error,
    textColor = MiuixTheme.colorScheme.onError,
)
