package com.novel.book.app.presentation.theme

import android.os.Build
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.novel.book.app.model.CoverRadiusStyle
import com.novel.book.app.model.UiStyle

/**
 * Runtime theme & design-language configuration provided by [ReaderTheme] to all
 * screens, mini-player/dock, and modals.
 */
@Immutable
data class UiStyleConfig(
    val style: UiStyle = UiStyle.MD3,
    val isDark: Boolean = false,
    val amoledDark: Boolean = false,
    val coverRadius: CoverRadiusStyle = CoverRadiusStyle.SOFT,
    val smoothAnimations: Boolean = true,
    val appBlurDp: Int = 16,
) {
    /** Corner radius in [Dp] for story cover artwork across Home, Library, Search, and Player. */
    val coverCornerDp: Dp
        get() = coverRadius.cornerDp.dp

    /** Scales a transition duration to 0 when smooth animations are disabled. */
    fun durationMs(ms: Int): Int = if (smoothAnimations) ms else 0
}

/** CompositionLocal supplying the active [UiStyleConfig] throughout [ReaderTheme]. */
val LocalUiStyleConfig = staticCompositionLocalOf { UiStyleConfig() }

/**
 * Optional live [Backdrop] captured from the main content layer when Liquid Glass (removed) is active.
 * Floating overlays (taskbar, mini-player, CD disc, popups) use this to render real-time backdrop
 * blur, vibrancy, and SDF lens refraction via `io.github.kyant0:backdrop`.
 */
val LocalLiquidBackdrop = staticCompositionLocalOf<Backdrop?> { null }

/**
 * Applies real-time Liquid Glass backdrop blur + vibrancy + SDF lens refraction when
 * Liquid Glass (removed) is active and [LocalLiquidBackdrop] is provided.
 * Safe no-op for other styles or when no backdrop is supplied.
 */
@Composable
fun Modifier.nbLiquidGlassBackdrop(
    shape: Shape,
    tint: Color? = null,
    blurRadius: Dp? = null,
    lensHeight: Dp = 10.dp,
    lensAmount: Dp = 20.dp,
): Modifier {
    val config = LocalUiStyleConfig.current
    val backdrop = LocalLiquidBackdrop.current
    val activeBlurDp = blurRadius ?: config.appBlurDp.dp
    if (backdrop == null || activeBlurDp <= 0.dp || Build.VERSION.SDK_INT < 31) return this
    val resolvedTint = tint ?: if (config.isDark) {
        Color(0xFF141821).copy(alpha = 0.62f)
    } else {
        Color.White.copy(alpha = 0.68f)
    }
    return this.drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        effects = {
            vibrancy()
            blur(activeBlurDp.toPx())
        },
        onDrawSurface = {
            drawRect(resolvedTint)
        },
    )
}

/** Convenience accessor returning the active cover-art corner radius from [LocalUiStyleConfig]. */
@Composable
fun rememberCoverCornerDp(): Dp = LocalUiStyleConfig.current.coverCornerDp

/** Returns a card [Shape] adapted to the active [UiStyle]. */
@Composable
fun nbCardShape(defaultCorner: Dp = 20.dp): Shape {
    val style = LocalUiStyleConfig.current.style
    return RoundedCornerShape(cardCornerForStyle(style, defaultCorner))
}

/** Returns a button, pill, or chip [Shape] adapted to the active [UiStyle]. */
@Composable
fun nbControlShape(defaultCorner: Dp = 50.dp): Shape {
    val style = LocalUiStyleConfig.current.style
    return RoundedCornerShape(controlCornerForStyle(style, defaultCorner))
}

/**
 * Applies the global atmospheric backdrop for the active [UiStyle] (solid clean MD3/Flat/Minimalist
 * surface, multi-radial Liquid Glass gradient, soft pastel Claymorphism gradient, or serene
 * Aquamorphic mist), honoring pure black OLED mode when enabled.
 */
@Composable
fun Modifier.nbAppBackground(): Modifier {
    val config = LocalUiStyleConfig.current
    val cs = MaterialTheme.colorScheme
    val spec = resolveBackgroundSpec(config, cs)
    return drawWithCache {
        val linearBrush = if (spec.linearColors.size >= 2 && size.width > 0f && size.height > 0f) {
            Brush.linearGradient(
                colors = spec.linearColors,
                start = Offset.Zero,
                end = Offset(size.width * 0.45f, size.height),
            )
        } else null

        val radialBrushes = if (size.width > 0f && size.height > 0f) {
            val maxDim = maxOf(size.width, size.height).coerceAtLeast(1f)
            spec.radialGlows.map { glow ->
                Brush.radialGradient(
                    colors = listOf(glow.color, glow.color.copy(alpha = 0f)),
                    center = Offset(size.width * glow.xFraction, size.height * glow.yFraction),
                    radius = (maxDim * glow.radiusFraction).coerceAtLeast(1f),
                )
            }
        } else emptyList()

        onDrawBehind {
            if (size.width <= 0f || size.height <= 0f) return@onDrawBehind
            if (linearBrush != null) {
                drawRect(linearBrush)
            } else {
                drawRect(spec.solidColor)
            }
            for (brush in radialBrushes) {
                drawRect(brush)
            }
        }
    }
}

/**
 * Applies the active [UiStyle]'s card surface fill, elevation shadow, inner specular/clay sheen,
 * and outline border directly for [shape]. Apply before any `.clip()` or `.padding()` so outer
 * shadows (Liquid Glass, Claymorphism, Aquamorphic) are not clipped.
 */
@Composable
fun Modifier.nbCardSurface(
    shape: Shape = RoundedCornerShape(20.dp),
    elevated: Boolean = false,
    containerColor: Color? = null,
    active: Boolean = false,
): Modifier {
    val config = LocalUiStyleConfig.current
    val cs = MaterialTheme.colorScheme
    val resolvedShape = if (shape == DefaultNbCardShape) {
        RoundedCornerShape(cardCornerForStyle(config.style, 20.dp))
    } else {
        shape
    }
    val spec = resolveCardSpec(config, cs, elevated, containerColor, active)
    val backdrop = LocalLiquidBackdrop.current
    if (elevated && config.appBlurDp > 0 && backdrop != null && Build.VERSION.SDK_INT >= 31) {
        val glassTint = (containerColor ?: spec.fillColor).copy(alpha = if (config.isDark) 0.72f else 0.76f)
        return this
            .nbLiquidGlassBackdrop(shape = resolvedShape, tint = glassTint)
            .nbStyledSurface(resolvedShape, spec.copy(fillColor = Color.Transparent))
    }
    return nbStyledSurface(resolvedShape, spec)
}

/**
 * Applies style-aware surface styling, borders, and subtle depth to buttons, pills, and chips.
 * Apply before `.clip()` or `.padding()` when using drop-shadowed styles.
 */
@Composable
fun Modifier.nbPillButtonSurface(
    containerColor: Color,
    borderColor: Color? = null,
    shape: Shape = nbControlShape(50.dp),
): Modifier {
    val config = LocalUiStyleConfig.current
    val cs = MaterialTheme.colorScheme
    val spec = resolvePillSpec(config, cs, containerColor, borderColor)
    return nbStyledSurface(shape, spec)
}

private val DefaultNbCardShape = RoundedCornerShape(20.dp)

@Immutable
private data class RadialGlowSpec(
    val color: Color,
    val xFraction: Float,
    val yFraction: Float,
    val radiusFraction: Float,
)

@Immutable
private data class BackgroundSpec(
    val solidColor: Color,
    val linearColors: List<Color> = emptyList(),
    val radialGlows: List<RadialGlowSpec> = emptyList(),
)

@Immutable
private data class SurfaceRenderSpec(
    val fillColor: Color,
    val borderTopColor: Color = Color.Transparent,
    val borderBottomColor: Color = Color.Transparent,
    val borderWidth: Dp = 0.dp,
    val shadowColor: Color = Color.Transparent,
    val shadowOffsetY: Dp = 0.dp,
    val shadowOffsetX: Dp = 0.dp,
    val shadowSpread: Dp = 0.dp,
    val topHighlightColor: Color = Color.Transparent,
    val topHighlightOffset: Dp = 0.dp,
    val topHighlightSpread: Dp = 0.dp,
    val topInsetColor: Color = Color.Transparent,
    val bottomInsetColor: Color = Color.Transparent,
)

private fun resolveBackgroundSpec(config: UiStyleConfig, cs: ColorScheme): BackgroundSpec {
    val amoled = config.amoledDark && config.isDark
    return when (config.style) {
        UiStyle.MD3 -> BackgroundSpec(
            solidColor = if (amoled) Color.Black else cs.surface,
        )

        UiStyle.AQUAMORPHIC -> if (!config.isDark) {
            BackgroundSpec(
                solidColor = UiStyleColors.Aquamorphic.LightBgMid,
                linearColors = listOf(
                    UiStyleColors.Aquamorphic.LightBgTop,
                    UiStyleColors.Aquamorphic.LightBgMid,
                    UiStyleColors.Aquamorphic.LightBgEnd,
                ),
                radialGlows = listOf(
                    RadialGlowSpec(UiStyleColors.Aquamorphic.LightGlow.copy(alpha = 0.16f), 0.50f, 0.06f, 0.65f),
                ),
            )
        } else if (amoled) {
            BackgroundSpec(
                solidColor = Color.Black,
                radialGlows = listOf(
                    RadialGlowSpec(UiStyleColors.Aquamorphic.DarkGlow.copy(alpha = 0.08f), 0.50f, 0.08f, 0.55f),
                ),
            )
        } else {
            BackgroundSpec(
                solidColor = UiStyleColors.Aquamorphic.DarkBgTop,
                linearColors = listOf(
                    UiStyleColors.Aquamorphic.DarkBgTop,
                    UiStyleColors.Aquamorphic.DarkBgEnd,
                ),
                radialGlows = listOf(
                    RadialGlowSpec(UiStyleColors.Aquamorphic.DarkGlow.copy(alpha = 0.14f), 0.50f, 0.08f, 0.60f),
                ),
            )
        }

        UiStyle.MINIMALIST -> BackgroundSpec(
            solidColor = when {
                !config.isDark -> UiStyleColors.Minimalist.LightBg
                amoled -> Color.Black
                else -> UiStyleColors.Minimalist.DarkBg
            },
        )
    }
}

private fun resolveCardSpec(
    config: UiStyleConfig,
    cs: ColorScheme,
    elevated: Boolean,
    containerColor: Color?,
    active: Boolean,
): SurfaceRenderSpec {
    val isDark = config.isDark
    val amoled = config.amoledDark && isDark

    return when (config.style) {
        UiStyle.MD3 -> {
            val fill = when {
                containerColor == Color.Transparent -> Color.Transparent
                containerColor != null && active -> lerp(containerColor, cs.secondaryContainer, 0.35f)
                containerColor != null -> containerColor
                active -> cs.secondaryContainer
                elevated -> cs.surfaceContainerHigh
                else -> cs.surfaceContainerLow
            }
            val border = if (active) cs.primary.copy(alpha = 0.55f) else Color.Transparent
            SurfaceRenderSpec(
                fillColor = fill,
                borderTopColor = border,
                borderBottomColor = border,
                borderWidth = if (active) 1.dp else 0.dp,
            )
        }

        UiStyle.AQUAMORPHIC -> {
            val baseCard = when {
                !isDark -> Color.White.copy(alpha = if (elevated) 0.96f else 0.90f)
                amoled -> UiStyleColors.Aquamorphic.AmoledCard.copy(alpha = if (elevated) 0.96f else 0.92f)
                else -> UiStyleColors.Aquamorphic.DarkCard.copy(alpha = if (elevated) 0.95f else 0.90f)
            }
            val fill = when {
                containerColor == Color.Transparent -> Color.Transparent
                containerColor != null -> lerp(
                    containerColor,
                    if (isDark) UiStyleColors.Aquamorphic.DarkCard else Color.White,
                    0.42f,
                ).copy(alpha = 0.92f)
                active -> lerp(
                    cs.secondaryContainer,
                    if (isDark) UiStyleColors.Aquamorphic.DarkCard else Color.White,
                    0.35f,
                ).copy(alpha = 0.94f)
                else -> baseCard
            }
            val border = when {
                active -> cs.primary.copy(alpha = 0.55f)
                isDark -> Color.White.copy(alpha = 0.09f)
                else -> UiStyleColors.Aquamorphic.LightBorder.copy(alpha = 0.06f)
            }
            SurfaceRenderSpec(
                fillColor = fill,
                borderTopColor = border,
                borderBottomColor = border,
                borderWidth = 1.dp,
                shadowColor = if (isDark) Color.Black.copy(alpha = 0.44f) else UiStyleColors.Aquamorphic.LightShadow.copy(alpha = 0.16f),
                shadowOffsetY = if (elevated) 4.dp else 2.5.dp,
                shadowSpread = if (elevated) 9.dp else 6.5.dp,
            )
        }

        UiStyle.MINIMALIST -> {
            val baseCard = when {
                !isDark -> UiStyleColors.Minimalist.LightCard
                amoled -> UiStyleColors.Minimalist.AmoledCard
                else -> UiStyleColors.Minimalist.DarkCard
            }
            val fill = when {
                containerColor == Color.Transparent -> Color.Transparent
                active && containerColor != null -> containerColor
                active -> cs.secondaryContainer
                containerColor != null -> lerp(containerColor, baseCard, 0.72f)
                else -> baseCard
            }
            val border = when {
                active -> cs.primary
                isDark -> UiStyleColors.Minimalist.DarkInk.copy(alpha = 0.30f)
                else -> UiStyleColors.Minimalist.LightInk
            }
            SurfaceRenderSpec(
                fillColor = fill,
                borderTopColor = border,
                borderBottomColor = border,
                borderWidth = if (active) 1.5.dp else 1.dp,
            )
        }
    }
}

private fun resolvePillSpec(
    config: UiStyleConfig,
    cs: ColorScheme,
    containerColor: Color,
    borderColor: Color?,
): SurfaceRenderSpec {
    val isDark = config.isDark
    val transparent = containerColor == Color.Transparent
    val isVividAction = !transparent && (
        (!isDark && containerColor.luminance() < 0.45f) ||
            (isDark && containerColor.luminance() > 0.45f)
        )

    return when (config.style) {
        UiStyle.MD3 -> SurfaceRenderSpec(
            fillColor = containerColor,
            borderTopColor = borderColor ?: Color.Transparent,
            borderBottomColor = borderColor ?: Color.Transparent,
            borderWidth = if (borderColor != null) 1.dp else 0.dp,
        )

        UiStyle.AQUAMORPHIC -> {
            val fill = when {
                transparent -> Color.Transparent
                isVividAction -> containerColor
                else -> lerp(containerColor, if (isDark) UiStyleColors.Aquamorphic.DarkCard else Color.White, 0.36f)
                    .copy(alpha = 0.94f)
            }
            val defaultBorder = if (isDark) Color.White.copy(alpha = 0.10f) else UiStyleColors.Aquamorphic.LightBorder.copy(alpha = 0.06f)
            val border = borderColor ?: if (transparent) Color.Transparent else defaultBorder
            SurfaceRenderSpec(
                fillColor = fill,
                borderTopColor = border,
                borderBottomColor = border,
                borderWidth = if (border == Color.Transparent) 0.dp else 1.dp,
                shadowColor = if (transparent) Color.Transparent else if (isDark) Color.Black.copy(alpha = 0.35f) else UiStyleColors.Aquamorphic.LightShadow.copy(alpha = 0.14f),
                shadowOffsetY = if (transparent) 0.dp else 2.dp,
                shadowSpread = if (transparent) 0.dp else 5.dp,
            )
        }

        UiStyle.MINIMALIST -> {
            val inkBorder = borderColor ?: when {
                transparent -> Color.Transparent
                isDark -> UiStyleColors.Minimalist.DarkInk.copy(alpha = 0.34f)
                else -> UiStyleColors.Minimalist.LightInk
            }
            SurfaceRenderSpec(
                fillColor = containerColor,
                borderTopColor = inkBorder,
                borderBottomColor = inkBorder,
                borderWidth = if (inkBorder == Color.Transparent) 0.dp else 1.dp,
            )
        }
    }
}

@Composable
private fun Modifier.nbStyledSurface(
    shape: Shape,
    spec: SurfaceRenderSpec,
): Modifier = drawWithCache {
    if (size.width <= 0f || size.height <= 0f) {
        return@drawWithCache onDrawWithContent { drawContent() }
    }
    val outlinePath = shape.createOutline(size, layoutDirection, this).toPath()
    val borderWidthPx = spec.borderWidth.toPx()
    val hasBorder = borderWidthPx > 0f &&
        (spec.borderTopColor != Color.Transparent || spec.borderBottomColor != Color.Transparent)
    val borderBrush = if (hasBorder) {
        Brush.verticalGradient(listOf(spec.borderTopColor, spec.borderBottomColor))
    } else null

    val hasSurfaceShading = spec.topInsetColor != Color.Transparent || spec.bottomInsetColor != Color.Transparent
    val surfaceShadingBrush = if (hasSurfaceShading) {
        Brush.verticalGradient(
            0.0f to spec.topInsetColor,
            0.35f to Color.Transparent,
            0.70f to Color.Transparent,
            1.0f to spec.bottomInsetColor,
        )
    } else null

    val topSpecularHeight = 3.dp.toPx().coerceAtMost(size.height * 0.25f).coerceAtLeast(1f)
    val topSpecularBrush = if (spec.topInsetColor != Color.Transparent) {
        Brush.verticalGradient(
            colors = listOf(spec.topInsetColor, Color.Transparent),
            startY = 0f,
            endY = topSpecularHeight,
        )
    } else null

    val dropX = spec.shadowOffsetX.toPx()
    val dropY = spec.shadowOffsetY.toPx()
    val dropSpread = spec.shadowSpread.toPx()
    val highlightOffset = spec.topHighlightOffset.toPx()
    val highlightSpread = spec.topHighlightSpread.toPx()

    onDrawWithContent {
        if (spec.shadowColor != Color.Transparent || spec.topHighlightColor != Color.Transparent) {
            clipPath(outlinePath, ClipOp.Difference) {
                if (spec.topHighlightColor != Color.Transparent) {
                    drawShadowRings(
                        path = outlinePath,
                        color = spec.topHighlightColor,
                        offsetX = highlightOffset,
                        offsetY = highlightOffset,
                        spreadPx = highlightSpread,
                    )
                }
                if (spec.shadowColor != Color.Transparent) {
                    drawShadowRings(
                        path = outlinePath,
                        color = spec.shadowColor,
                        offsetX = dropX,
                        offsetY = dropY,
                        spreadPx = dropSpread,
                    )
                }
            }
        }

        if (spec.fillColor != Color.Transparent) {
            drawPath(outlinePath, spec.fillColor)
        }
        if (surfaceShadingBrush != null) {
            drawPath(outlinePath, surfaceShadingBrush)
        }

        drawContent()

        if (topSpecularBrush != null || borderBrush != null) {
            clipPath(outlinePath) {
                if (topSpecularBrush != null) {
                    drawPath(outlinePath, topSpecularBrush)
                }
                if (borderBrush != null) {
                    // Double stroke width inside clipPath yields an exact border-box inset border.
                    drawPath(outlinePath, borderBrush, style = Stroke(width = borderWidthPx * 2f))
                }
            }
        }
    }
}

private fun DrawScope.drawShadowRings(
    path: Path,
    color: Color,
    offsetX: Float,
    offsetY: Float,
    spreadPx: Float,
) {
    if (spreadPx <= 0f || color.alpha <= 0f) return
    val baseAlpha = color.alpha
    translate(left = offsetX, top = offsetY) {
        drawPath(
            path = path,
            color = color.copy(alpha = baseAlpha * 0.18f),
            style = Stroke(width = spreadPx * 1.9f, join = StrokeJoin.Round),
        )
        drawPath(
            path = path,
            color = color.copy(alpha = baseAlpha * 0.30f),
            style = Stroke(width = spreadPx * 1.05f, join = StrokeJoin.Round),
        )
        drawPath(
            path = path,
            color = color.copy(alpha = baseAlpha * 0.45f),
            style = Stroke(width = spreadPx * 0.45f, join = StrokeJoin.Round),
        )
        drawPath(path = path, color = color.copy(alpha = baseAlpha * 0.50f))
    }
}

private fun Outline.toPath(): Path = Path().apply {
    when (this@toPath) {
        is Outline.Rectangle -> addRect(rect)
        is Outline.Rounded -> addRoundRect(roundRect)
        is Outline.Generic -> addPath(path)
    }
}
