package com.novel.book.app.presentation.theme

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.content.res.Resources
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.core.content.ContextCompat
import androidx.compose.ui.unit.Density
import androidx.compose.ui.graphics.Color
import com.novel.book.app.model.ColorMode
import com.novel.book.app.model.CoverRadiusStyle
import com.novel.book.app.model.UiStyle
import com.novel.book.app.model.UiTheme
import com.novel.book.app.presentation.MiuixAppearance
import top.yukonga.miuix.kmp.squircle.LocalSquircleEnabled
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.Colors
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController
import top.yukonga.miuix.kmp.theme.TextStyles
import top.yukonga.miuix.kmp.theme.defaultTextStyles

internal val LocalMiuixAppearance = staticCompositionLocalOf { MiuixAppearance() }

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
    appearance: MiuixAppearance = MiuixAppearance(),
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
    val controller = remember(mode, themeSeed, appearance.colorSpec, appearance.paletteStyle) {
        ThemeController(
            colorSchemeMode = mode,
            keyColor = themeSeed,
            colorSpec = appearance.colorSpec,
            paletteStyle = appearance.paletteStyle,
        )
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

    val fontFamily = rememberAppFontFamily()
    val textStyles = remember(fontFamily) { fontFamily?.let { defaultTextStyles().withFontFamily(it) } }
        ?: MiuixTheme.textStyles
    val deviceDensity = LocalDensity.current
    val scaledDensity = remember(deviceDensity, appearance.scalePercent) {
        Density(deviceDensity.density * appearance.scalePercent / 100f, deviceDensity.fontScale)
    }
    CompositionLocalProvider(
        LocalUiStyleConfig provides styleConfig,
        LocalMiuixAppearance provides appearance,
        LocalSquircleEnabled provides appearance.squircle,
        LocalDensity provides scaledDensity,
    ) {
        MiuixTheme(controller = controller, textStyles = textStyles) {
            if (useAmoled) {
                MiuixTheme(colors = MiuixTheme.colorScheme.withAmoledSurfaces(), content = content)
            } else {
                content()
            }
        }
    }
}

/** Apply the flow tone only to the player and its sheets. */
@Composable
internal fun PlayerFlowTheme(colorMode: ColorMode, flowDark: Boolean?, content: @Composable () -> Unit) {
    val appStyle = LocalUiStyleConfig.current
    val appColors = MiuixTheme.colorScheme
    val dark = flowDark ?: appStyle.isDark
    val colors = if (dark == appStyle.isDark) appColors else {
        val appearance = LocalMiuixAppearance.current
        val monet = colorMode != ColorMode.MIUIX_DEFAULT
        val mode = when {
            monet && dark -> ColorSchemeMode.MonetDark
            monet -> ColorSchemeMode.MonetLight
            dark -> ColorSchemeMode.Dark
            else -> ColorSchemeMode.Light
        }
        val seed = appColors.primary.takeIf { colorMode == ColorMode.CUSTOM_SEED || colorMode == ColorMode.COVER_ART }
        val controller = remember(mode, seed, appearance.colorSpec, appearance.paletteStyle) {
            ThemeController(mode, keyColor = seed, colorSpec = appearance.colorSpec, paletteStyle = appearance.paletteStyle)
        }
        val flowColors = controller.currentColors()
        if (dark && appStyle.amoledDark) flowColors.withAmoledSurfaces() else flowColors
    }
    val playerStyle = remember(appStyle, dark) { appStyle.copy(isDark = dark) }
    CompositionLocalProvider(
        LocalUiStyleConfig provides playerStyle,
        LocalContentColor provides if (flowDark == null) LocalContentColor.current else colors.onBackground,
    ) {
        MiuixTheme(colors = colors, content = content)
    }
}

private fun TextStyles.withFontFamily(family: FontFamily): TextStyles = copy(
    main = main.copy(fontFamily = family),
    paragraph = paragraph.copy(fontFamily = family),
    body1 = body1.copy(fontFamily = family),
    body2 = body2.copy(fontFamily = family),
    button = button.copy(fontFamily = family),
    footnote1 = footnote1.copy(fontFamily = family),
    footnote2 = footnote2.copy(fontFamily = family),
    headline1 = headline1.copy(fontFamily = family),
    headline2 = headline2.copy(fontFamily = family),
    subtitle = subtitle.copy(fontFamily = family),
    title1 = title1.copy(fontFamily = family),
    title2 = title2.copy(fontFamily = family),
    title3 = title3.copy(fontFamily = family),
    title4 = title4.copy(fontFamily = family),
)

private fun Colors.withAmoledSurfaces() = copy(
    background = AmoledSurfacePalette.Background,
    surface = AmoledSurfacePalette.Surface,
    surfaceVariant = AmoledSurfacePalette.SurfaceContainerLow,
    surfaceContainer = AmoledSurfacePalette.SurfaceContainer,
    surfaceContainerHigh = AmoledSurfacePalette.SurfaceContainerHigh,
    surfaceContainerHighest = AmoledSurfacePalette.SurfaceContainerHighest,
)

/** System resources bypass the per-app night mode configured on Android 12 and later. */
@Composable
internal fun rememberSystemNightMode(): Boolean {
    val context = LocalContext.current
    var dark by remember { mutableStateOf(systemNightMode()) }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                dark = systemNightMode()
            }
        }
        ContextCompat.registerReceiver(
            context, receiver, IntentFilter(Intent.ACTION_CONFIGURATION_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        dark = systemNightMode()
        onDispose { context.unregisterReceiver(receiver) }
    }
    return dark
}

private fun systemNightMode(): Boolean =
    (Resources.getSystem().configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
        Configuration.UI_MODE_NIGHT_YES
