package com.novel.book.app.presentation.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Constraints
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.novel.book.app.presentation.components.abouteffect.BgEffectBackground
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.material.RuntimeShader
import top.yukonga.miuix.kmp.material.asBrush
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.roundToInt

internal enum class WallpaperKind(val label: String, val asset: String? = null) {
    IMAGE("Ảnh"),
    MIUIX("Sắc màu Miuix"),
    MILKY_WAY("Dải Ngân Hà", "milky-way.agsl"),
    AURORA("Cực quang", "dreamy-aurora.agsl"),
    BLACK_HOLE("Hố đen", "black-hole.agsl"),
    JADE("Xanh ngọc", "jade-glow.agsl"),
}

internal enum class WallpaperColorSlot(val label: String, val uniform: String? = null) {
    STARS("Màu sao", "uStarsTint"),
    GLOW("Màu quầng sáng", "uGlowTint"),
    CORE("Màu lõi", "uCoreTint"),
    JADE_BLUE("Màu quầng xanh lam", "uBlueTint"),
    MIUIX_FIRST("Màu chuyển thứ nhất"),
    MIUIX_SECOND("Màu chuyển thứ hai"),
    MIUIX_THIRD("Màu chuyển thứ ba"),
    MIUIX_FOURTH("Màu chuyển thứ tư"),
}

internal val WallpaperKind.colorSlots: List<WallpaperColorSlot>
    get() = when (this) {
        WallpaperKind.IMAGE -> emptyList()
        WallpaperKind.MIUIX -> miuixWallpaperColorSlots
        WallpaperKind.AURORA -> auroraColorSlots
        WallpaperKind.JADE -> jadeColorSlots
        WallpaperKind.MILKY_WAY, WallpaperKind.BLACK_HOLE -> galaxyColorSlots
    }

private val miuixWallpaperColorSlots = listOf(
    WallpaperColorSlot.MIUIX_FIRST, WallpaperColorSlot.MIUIX_SECOND,
    WallpaperColorSlot.MIUIX_THIRD, WallpaperColorSlot.MIUIX_FOURTH,
)
private val jadeColorSlots = listOf(WallpaperColorSlot.GLOW, WallpaperColorSlot.JADE_BLUE)
private val auroraColorSlots = listOf(WallpaperColorSlot.STARS, WallpaperColorSlot.GLOW)
private val galaxyColorSlots = auroraColorSlots + WallpaperColorSlot.CORE

private const val WALLPAPER_FPS = 24
private const val MAX_EFFECT_PIXELS = 540

internal fun staticWallpaper(kind: WallpaperKind, surface: Color, accent: Color): Bitmap {
    val dark = surface.luminance() < 0.5f
    val tones = when (kind) {
        WallpaperKind.MILKY_WAY -> intArrayOf(0xFF788ED0.toInt(), 0xFFC2BBEC.toInt(), 0xFF181F41.toInt())
        WallpaperKind.AURORA -> intArrayOf(0xFF45889A.toInt(), 0xFFA7DCD9.toInt(), 0xFF12283B.toInt())
        WallpaperKind.BLACK_HOLE -> intArrayOf(0xFFB27D61.toInt(), 0xFFF3BC95.toInt(), 0xFF2F2330.toInt())
        WallpaperKind.JADE -> intArrayOf(
            if (dark) 0xFF24605C.toInt() else 0xFF95D7CE.toInt(),
            0xFFA4CBE9.toInt(), 0xFF193747.toInt(),
        )
        else -> intArrayOf(accent.toArgb(), surface.toArgb(), surface.toArgb())
    }
    val bitmap = Bitmap.createBitmap(240, 360, Bitmap.Config.ARGB_8888)
    val paint = Paint().apply {
        shader = LinearGradient(
            0f, 0f, bitmap.width.toFloat(), bitmap.height.toFloat(),
            intArrayOf(tones[0], if (dark) tones[2] else tones[1], surface.toArgb()),
            null, Shader.TileMode.CLAMP,
        )
    }
    Canvas(bitmap).drawRect(0f, 0f, bitmap.width.toFloat(), bitmap.height.toFloat(), paint)
    return bitmap
}

@Composable
@RequiresApi(33)
internal fun BoxScope.ReaderWallpaperEffect(
    kind: WallpaperKind,
    animated: Boolean,
    palette: Map<WallpaperColorSlot, Int>,
) {
    val modifier = Modifier.matchParentSize().limitWallpaperResolution()
    if (kind == WallpaperKind.MIUIX) {
        BgEffectBackground(
            modifier = modifier,
            dynamicBackground = animated,
            isFullSize = true,
            maxFrameRate = WALLPAPER_FPS,
            colorOverrides = remember(palette) { kind.colorSlots.map { palette[it]?.let(::Color) } },
        ) {}
        return
    }
    val asset = checkNotNull(kind.asset)
    val context = LocalContext.current
    val colors = MiuixTheme.colorScheme
    val shaderText by produceState<String?>(null, asset) {
        value = withContext(Dispatchers.IO) {
            runCatching { context.assets.open("wallpaper/$asset").bufferedReader().use { it.readText() } }
                .onFailure { Log.w("ReaderWallpaper", "Could not read $asset", it) }
                .getOrNull()
        }
    }
    val shader = remember(shaderText, colors.surface, colors.primary) {
        shaderText?.let { source ->
            runCatching {
                RuntimeShader(source).apply {
                    setFloatUniform("uIsDark", if (colors.surface.luminance() < 0.5f) 1f else 0f)
                    setFloatUniform("uSurfaceColor", colors.surface.red, colors.surface.green, colors.surface.blue)
                    setFloatUniform("uPrimaryColor", colors.primary.red, colors.primary.green, colors.primary.blue)
                    setFloatUniform("uAlphaMulti", 1f)
                }
            }.onFailure { Log.w("ReaderWallpaper", "Could not compile $asset", it) }.getOrNull()
        }
    } ?: return
    val brush = remember(shader) { shader.asBrush() }
    var resumed by remember { androidx.compose.runtime.mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        resumed = true
        onPauseOrDispose { resumed = false }
    }
    var seconds by remember(kind) { mutableFloatStateOf(0f) }
    LaunchedEffect(shader, animated, resumed) {
        if (!animated || !resumed) return@LaunchedEffect
        val frameInterval = 1_000_000_000L / WALLPAPER_FPS
        val offset = seconds
        val start = withFrameNanos { it }
        var nextFrame = start + frameInterval
        while (isActive) {
            val frame = withFrameNanos { it }
            if (frame >= nextFrame) {
                seconds = offset + (frame - start) / 1_000_000_000f
                nextFrame += ((frame - nextFrame) / frameInterval + 1) * frameInterval
            }
        }
    }
    Box(modifier) {
        Box(Modifier.fillMaxSize().drawWithCache {
            shader.setFloatUniform("uResolution", size.width, size.height)
            for (slot in kind.colorSlots) {
                val uniform = checkNotNull(slot.uniform)
                val tint = palette[slot]?.let(::Color) ?: Color.Unspecified
                if (tint == Color.Unspecified) {
                    shader.setFloatUniform(uniform, 0f, 0f, 0f, 0f)
                } else {
                    shader.setFloatUniform(uniform, tint.red, tint.green, tint.blue, tint.alpha)
                }
            }
            onDrawBehind {
                shader.setFloatUniform("uAnimTime", seconds)
                drawRect(brush)
            }
        })
    }
}

private fun Modifier.limitWallpaperResolution(): Modifier = layout { measurable, constraints ->
    val width = constraints.maxWidth
    val height = constraints.maxHeight
    val pixels = minOf(width, height).coerceAtLeast(1)
    val scale = (MAX_EFFECT_PIXELS.toFloat() / pixels).coerceAtMost(1f)
    val renderWidth = (width * scale).roundToInt().coerceAtLeast(1)
    val renderHeight = (height * scale).roundToInt().coerceAtLeast(1)
    val layer = measurable.measure(Constraints.fixed(renderWidth, renderHeight))
    layout(width, height) {
        layer.placeWithLayer(0, 0) {
            transformOrigin = TransformOrigin(0f, 0f)
            scaleX = width.toFloat() / renderWidth
            scaleY = height.toFloat() / renderHeight
            compositingStrategy = CompositingStrategy.Offscreen
        }
    }
}
