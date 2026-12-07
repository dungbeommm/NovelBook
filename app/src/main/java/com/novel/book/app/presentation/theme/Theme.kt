package com.novel.book.app.presentation.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.materialkolor.PaletteStyle
import com.materialkolor.rememberDynamicColorScheme
import com.novel.book.app.model.ColorMode
import com.novel.book.app.model.CoverRadiusStyle
import com.novel.book.app.model.UiStyle
import com.novel.book.app.model.UiTheme
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.darkColorScheme
import top.yukonga.miuix.kmp.theme.lightColorScheme

@Composable
fun ReaderTheme(
    uiTheme: UiTheme,
    colorMode: ColorMode,
    seedColor: Color,
    /** Chỉ bật khi người dùng chọn chế độ “Màu ảnh bìa”. */
    followActiveCover: Boolean = false,
    coverImageUrl: String? = null,
    uiStyle: UiStyle = UiStyle.MD3,
    amoledDark: Boolean = false,
    coverRadius: CoverRadiusStyle = CoverRadiusStyle.SOFT,
    smoothAnimations: Boolean = true,
    appBlurDp: Int = 16,
    content: @Composable () -> Unit,
) {
    val dark = when (uiTheme) {
        UiTheme.DARK -> true
        UiTheme.LIGHT -> false
        UiTheme.SYSTEM -> isSystemInDarkTheme()
    }
    val useAmoled = amoledDark && dark
    val context = LocalContext.current

    val useCover = followActiveCover && colorMode == ColorMode.COVER_ART
    val coverSeed = rememberCoverSeedColor(
        imageUrl = if (useCover) coverImageUrl else null,
        fallback = seedColor,
    )
    val wallpaperSeed = remember(context, seedColor, colorMode) {
        if (colorMode == ColorMode.SYSTEM_WALLPAPER && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                Color(ContextCompat.getColor(context, android.R.color.system_accent1_500))
            }.getOrDefault(seedColor)
        } else {
            seedColor
        }
    }
    val activeSeed = when (colorMode) {
        ColorMode.SYSTEM_WALLPAPER -> wallpaperSeed
        ColorMode.CUSTOM_SEED -> seedColor
        ColorMode.COVER_ART -> coverSeed
    }
    val baseScheme: ColorScheme = rememberDynamicColorScheme(
        seedColor = activeSeed,
        isDark = dark,
        isAmoled = useAmoled,
        style = PaletteStyle.TonalSpot,
    )
    val colorScheme: ColorScheme = remember(baseScheme, useAmoled) {
        if (useAmoled) {
            baseScheme.copy(
                background = AmoledSurfacePalette.Background,
                surface = AmoledSurfacePalette.Surface,
                surfaceContainerLowest = AmoledSurfacePalette.SurfaceContainerLowest,
                surfaceContainerLow = AmoledSurfacePalette.SurfaceContainerLow,
                surfaceContainer = AmoledSurfacePalette.SurfaceContainer,
                surfaceContainerHigh = AmoledSurfacePalette.SurfaceContainerHigh,
                surfaceContainerHighest = AmoledSurfacePalette.SurfaceContainerHighest,
            )
        } else {
            baseScheme
        }
    }

    val styleConfig = remember(uiStyle, dark, amoledDark, coverRadius, smoothAnimations, appBlurDp) {
        UiStyleConfig(
            style = uiStyle,
            isDark = dark,
            amoledDark = amoledDark,
            coverRadius = coverRadius,
            smoothAnimations = smoothAnimations,
            appBlurDp = appBlurDp,
        )
    }

    val miuixColors = remember(colorScheme, dark, useAmoled) {
        val defaults = if (dark) darkColorScheme() else lightColorScheme()
        defaults.copy(
            primary = colorScheme.primary,
            onPrimary = colorScheme.onPrimary,
            primaryVariant = colorScheme.primary,
            onPrimaryVariant = colorScheme.onPrimary,
            background = if (useAmoled) colorScheme.background else defaults.background,
            surface = if (useAmoled) colorScheme.surface else defaults.surface,
            surfaceContainer = if (useAmoled) colorScheme.surfaceContainer else defaults.surfaceContainer,
        )
    }

    CompositionLocalProvider(LocalUiStyleConfig provides styleConfig) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = shapesForStyle(uiStyle),
        ) {
            MiuixTheme(colors = miuixColors, content = content)
        }
    }
}
