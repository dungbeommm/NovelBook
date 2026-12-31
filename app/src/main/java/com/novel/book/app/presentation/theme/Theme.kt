package com.novel.book.app.presentation.theme

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.content.res.Resources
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
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.core.content.ContextCompat
import androidx.compose.ui.unit.Density
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.novel.book.app.model.ColorMode
import com.novel.book.app.model.CoverRadiusStyle
import com.novel.book.app.model.UiStyle
import com.novel.book.app.model.UiTheme
import com.novel.book.app.presentation.MiuixAppearance
import com.novel.book.app.presentation.ReaderInterfaceMode
import top.yukonga.miuix.kmp.glass.LocalGlassRenderer
import top.yukonga.miuix.kmp.glass.LocalGlassTuning
import top.yukonga.miuix.kmp.glass.LocalFrostedMaterialTuning
import top.yukonga.miuix.kmp.glass.FrostedMaterialTuning
import top.yukonga.miuix.kmp.glass.GlassRenderer
import com.novel.book.app.presentation.MiuixDarkStyle
import top.yukonga.miuix.kmp.squircle.LocalSquircleEnabled
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.Colors
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController
import top.yukonga.miuix.kmp.theme.TextStyles
import top.yukonga.miuix.kmp.theme.defaultTextStyles

internal val LocalAutomaticScale = staticCompositionLocalOf { 100 }
internal val LocalMiuixAppearance = staticCompositionLocalOf { MiuixAppearance() }
private val LocalReaderThemeSeed = staticCompositionLocalOf<Color?> { null }

@Composable
private fun rememberReaderThemeController(
    dark: Boolean,
    colorMode: ColorMode,
    seed: Color?,
    appearance: MiuixAppearance,
): ThemeController {
    val monet = colorMode != ColorMode.MIUIX_DEFAULT
    val mode = when {
        monet && dark -> ColorSchemeMode.MonetDark
        monet -> ColorSchemeMode.MonetLight
        dark -> ColorSchemeMode.Dark
        else -> ColorSchemeMode.Light
    }
    return remember(mode, seed, appearance.colorSpec, appearance.paletteStyle) {
        ThemeController(mode, keyColor = seed, colorSpec = appearance.colorSpec, paletteStyle = appearance.paletteStyle)
    }
}

@Composable
internal fun readerThemePreviewColors(dark: Boolean, colorMode: ColorMode): Colors {
    val appearance = LocalMiuixAppearance.current
    val controller = rememberReaderThemeController(dark, colorMode, LocalReaderThemeSeed.current, appearance)
    val colors = controller.currentColors()
    return if (dark) colors.withReaderDarkStyle(appearance.darkStyle, LocalUiStyleConfig.current.amoledDark) else colors
}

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
    val safe = com.novel.book.app.engine.RenderRecovery.restricted
    val appearance = if (safe) appearance.withInterfaceMode(ReaderInterfaceMode.MIUIX)
        .copy(backdropBlur = com.novel.book.app.presentation.MiuixBackdropBlur.OFF) else appearance
    val dark = when (uiTheme) {
        UiTheme.DARK -> true
        UiTheme.LIGHT -> false
        UiTheme.SYSTEM -> rememberSystemNightMode()
    }

    val coverSeed = rememberCoverSeedColor(
        imageUrl = coverImageUrl.takeIf { followActiveCover && colorMode == ColorMode.COVER_ART },
        fallback = seedColor,
    )
    val themeSeed = when (colorMode) {
        ColorMode.MIUIX_DEFAULT, ColorMode.SYSTEM_WALLPAPER -> null
        ColorMode.CUSTOM_SEED -> seedColor
        ColorMode.COVER_ART -> coverSeed
    }
    val controller = rememberReaderThemeController(dark, colorMode, themeSeed, appearance)

    val styleConfig = remember(uiStyle, dark, amoledDark, coverRadius, smoothAnimations, appBlurDp, safe) {
        UiStyleConfig(
            style = uiStyle,
            isDark = dark,
            amoledDark = amoledDark,
            coverRadius = coverRadius,
            smoothAnimations = smoothAnimations,
            appBlurDp = if (safe) 0 else appBlurDp,
        )
    }

    val fontFamily = rememberAppFontFamily()
    val textStyles = remember(fontFamily) { fontFamily?.let { defaultTextStyles().withFontFamily(it) } }
        ?: MiuixTheme.textStyles
    val deviceDensity = LocalDensity.current
    // Read the host window before overriding density. IME and system bars remain insets.
    val window = LocalWindowInfo.current.containerSize
    val automatic = MiuixAppearance.automaticScale(window.width, window.height, deviceDensity.density)
    val percent = if (appearance.autoScale) automatic else appearance.scalePercent
    val scaledDensity = remember(deviceDensity, percent) {
        Density(deviceDensity.density * percent / 100f, deviceDensity.fontScale)
    }
    CompositionLocalProvider(
        LocalUiStyleConfig provides styleConfig,
        LocalMiuixAppearance provides appearance,
        LocalAutomaticScale provides automatic,
        LocalGlassTuning provides appearance.tuning(),
        LocalFrostedMaterialTuning provides FrostedMaterialTuning(appearance.frostedCardBlur, appearance.frostedCardOpacity),
        LocalGlassRenderer provides when (appearance.effectiveInterfaceMode) {
            ReaderInterfaceMode.KYANT_GLASS -> GlassRenderer.Kyant
            ReaderInterfaceMode.FROSTED_GLASS -> GlassRenderer.Frosted
            else -> GlassRenderer.Miuix
        },
        LocalReaderThemeSeed provides themeSeed,
        LocalSquircleEnabled provides appearance.squircle,
        LocalDensity provides scaledDensity,
    ) {
        MiuixTheme(controller = controller, textStyles = textStyles) {
            val colors = MiuixTheme.colorScheme
            val styledColors = if (dark) colors.withReaderDarkStyle(appearance.darkStyle, amoledDark) else colors
            MiuixTheme(colors = styledColors, content = content)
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
        val controller = rememberReaderThemeController(dark, colorMode, LocalReaderThemeSeed.current, appearance)
        val flowColors = controller.currentColors()
        if (dark) flowColors.withReaderDarkStyle(appearance.darkStyle, appStyle.amoledDark) else flowColors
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

private fun Colors.withReaderDarkStyle(style: MiuixDarkStyle, amoled: Boolean): Colors {
    if (amoled) return withAmoledSurfaces()
    val strength = when (style) {
        MiuixDarkStyle.ENHANCED -> return this
        MiuixDarkStyle.MEDIUM -> 0.09f
        MiuixDarkStyle.GENTLE -> 0.18f
    }
    fun lift(color: Color): Color = lerp(color, Color(0xFFAAAAAA).copy(alpha = color.alpha), strength)
    return copy(
        background = lift(background),
        surface = lift(surface),
        surfaceVariant = lift(surfaceVariant),
        surfaceContainer = lift(surfaceContainer),
        surfaceContainerHigh = lift(surfaceContainerHigh),
        surfaceContainerHighest = lift(surfaceContainerHighest),
    )
}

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
