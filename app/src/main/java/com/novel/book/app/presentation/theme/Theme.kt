package com.novel.book.app.presentation.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import com.novel.book.app.model.ColorMode
import com.novel.book.app.model.CoverRadiusStyle
import com.novel.book.app.model.UiStyle
import com.novel.book.app.model.UiTheme
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController

@Composable
fun ReaderTheme(
    uiTheme: UiTheme,
    colorMode: ColorMode,
    seedColor: Color,
    /** Chỉ bật khi người dùng chọn chế độ “Màu ảnh bìa”. */
    followActiveCover: Boolean = false,
    coverImageUrl: String? = null,
    uiStyle: UiStyle = UiStyle.MIUIX,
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

    val coverSeed = rememberCoverSeedColor(
        imageUrl = coverImageUrl.takeIf { followActiveCover && colorMode == ColorMode.COVER_ART },
        fallback = seedColor,
    )
    val mode = when (colorMode) {
        ColorMode.MIUIX_DEFAULT -> if (dark) ColorSchemeMode.Dark else ColorSchemeMode.Light
        else -> if (dark) ColorSchemeMode.MonetDark else ColorSchemeMode.MonetLight
    }
    val themeSeed = when (colorMode) {
        ColorMode.MIUIX_DEFAULT, ColorMode.SYSTEM_WALLPAPER -> null
        ColorMode.CUSTOM_SEED -> seedColor
        ColorMode.COVER_ART -> coverSeed
    }
    val controller = remember(mode, themeSeed) {
        ThemeController(colorSchemeMode = mode, keyColor = themeSeed)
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

    CompositionLocalProvider(LocalUiStyleConfig provides styleConfig) {
        MiuixTheme(controller = controller) {
            if (useAmoled) {
                val colors = MiuixTheme.colorScheme
                MiuixTheme(
                    colors = colors.copy(
                        background = AmoledSurfacePalette.Background,
                        surface = AmoledSurfacePalette.Surface,
                        surfaceVariant = AmoledSurfacePalette.SurfaceContainerLow,
                        surfaceContainer = AmoledSurfacePalette.SurfaceContainer,
                        surfaceContainerHigh = AmoledSurfacePalette.SurfaceContainerHigh,
                        surfaceContainerHighest = AmoledSurfacePalette.SurfaceContainerHighest,
                    ),
                    content = content,
                )
            } else {
                content()
            }
        }
    }
}
