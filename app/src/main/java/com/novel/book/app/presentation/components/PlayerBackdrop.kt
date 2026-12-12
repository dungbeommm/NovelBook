package com.novel.book.app.presentation.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.BitmapDrawable
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import coil.size.Size
import coil.transform.Transformation
import com.novel.book.app.engine.Covers
import com.novel.book.app.model.PlayerBackdropStyle
import com.novel.book.app.model.Story
import com.novel.book.app.presentation.theme.LocalUiStyleConfig
import top.yukonga.miuix.kmp.theme.MiuixTheme

private const val BACKDROP_SIZE = 96
private const val BLUR_RADIUS = 8

@Composable
internal fun rememberPlayerBackdropArtwork(story: Story?, playerOpen: Boolean): Bitmap? {
    val context = LocalContext.current
    val coverUrl = story?.coverUrl
    val bookUrl = story?.storyUrl ?: story?.chapterUrl
    val referer = remember(coverUrl, bookUrl) {
        coverUrl?.let { Covers.coverReferer(it, bookUrl) }
    }
    val request = remember(context, story?.id, coverUrl, referer) {
        coverUrl?.takeIf { it.isNotBlank() }?.let { url ->
            val key = fastCoverCacheKey("${story?.id}|$url|${referer.orEmpty()}|player-backdrop")
            ImageRequest.Builder(context)
                .data(url)
                .coverHeaders(url, referer)
                .diskCacheKey(key)
                .memoryCacheKey(key)
                .size(BACKDROP_SIZE, BACKDROP_SIZE)
                .allowHardware(false)
                .transformations(ArtworkBlur)
                .build()
        }
    }
    // Keep the current artwork on screen while Coil fetches and blurs its replacement.
    return produceState<Bitmap?>(null, playerOpen, request) {
        if (!playerOpen) return@produceState
        val result = request?.let { context.imageLoader.execute(it) }
        value = ((result as? SuccessResult)?.drawable as? BitmapDrawable)?.bitmap
    }.value
}

internal fun Bitmap.isDarkFlowArtwork(): Boolean? {
    val step = minOf(width, height).coerceAtLeast(12) / 12
    var light = 0
    var total = 0
    var edgeLight = 0
    var edgeTotal = 0
    for (y in step / 2 until height step step) {
        for (x in step / 2 until width step step) {
            val color = Color(getPixel(x, y))
            if (color.alpha < 0.5f) continue
            val isLight = color.convert(ColorSpaces.Oklab).red >= 0.65f
            total++
            if (isLight) light++
            if (x < step || y < step || x >= width - step || y >= height - step) {
                edgeTotal++
                if (isLight) edgeLight++
            }
        }
    }
    if (total == 0) return null
    val coverage = light.toFloat() / total
    val weighted = if (edgeTotal == 0) coverage else coverage * 0.6f + edgeLight.toFloat() / edgeTotal * 0.4f
    return weighted < 0.5f
}

@Composable
internal fun PlayerBackdrop(
    artwork: Bitmap?,
    style: PlayerBackdropStyle,
    animate: Boolean,
    flowPlaying: Boolean,
    modifier: Modifier = Modifier,
) {
    val dark = LocalUiStyleConfig.current.isDark
    val colors = MiuixTheme.colorScheme
    val surface = colors.surface
    val dynamicFlow = style == PlayerBackdropStyle.DYNAMIC_FLOW
    val fallback = remember(surface, colors.primaryContainer, dynamicFlow, dark) {
        if (dynamicFlow) {
            Brush.verticalGradient(
                if (dark) listOf(Color(0xFF242424), Color(0xFF242424))
                else listOf(Color(0xFFF2F2F2), Color(0xFFF2F2F2)),
            )
        } else {
            Brush.verticalGradient(listOf(lerp(surface, colors.primaryContainer, 0.22f), surface))
        }
    }
    val phase = if (dynamicFlow) {
        rememberDynamicFlowPhase(animate && flowPlaying && artwork != null)
    } else null
    Box(modifier.background(fallback)) {
        Crossfade(
            targetState = artwork,
            modifier = Modifier.matchParentSize(),
            animationSpec = if (animate) tween(300) else snap(),
            label = "playerBackdrop",
        ) { image ->
            if (image != null && phase != null) {
                DynamicFlowArtwork(image, phase, dark, Modifier.fillMaxSize())
            } else if (image != null) {
                val bitmap = remember(image) { image.asImageBitmap() }
                Image(
                    bitmap = bitmap,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            }
        }
        if (!dynamicFlow) {
            val scrim = remember(surface) {
                Brush.verticalGradient(
                    0f to surface.copy(alpha = 0.72f),
                    0.52f to surface.copy(alpha = 0.78f),
                    1f to surface.copy(alpha = 0.94f),
                )
            }
            Box(Modifier.matchParentSize().background(scrim))
        }
    }
}

private object ArtworkBlur : Transformation {
    override val cacheKey = "novelbook.playerBackdrop.blur.v1"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        val output = Bitmap.createBitmap(BACKDROP_SIZE, BACKDROP_SIZE, Bitmap.Config.ARGB_8888)
        val side = minOf(input.width, input.height)
        val left = (input.width - side) / 2
        val top = (input.height - side) / 2
        Canvas(output).drawBitmap(
            input,
            Rect(left, top, left + side, top + side),
            RectF(0f, 0f, BACKDROP_SIZE.toFloat(), BACKDROP_SIZE.toFloat()),
            Paint(Paint.FILTER_BITMAP_FLAG),
        )

        val pixels = IntArray(BACKDROP_SIZE * BACKDROP_SIZE)
        val scratch = IntArray(pixels.size)
        output.getPixels(pixels, 0, BACKDROP_SIZE, 0, 0, BACKDROP_SIZE, BACKDROP_SIZE)
        repeat(2) {
            blurPass(pixels, scratch, stride = 1)
            blurPass(scratch, pixels, stride = BACKDROP_SIZE)
        }
        output.setPixels(pixels, 0, BACKDROP_SIZE, 0, 0, BACKDROP_SIZE, BACKDROP_SIZE)
        return output
    }

    private fun blurPass(source: IntArray, target: IntArray, stride: Int) {
        val diameter = BLUR_RADIUS * 2 + 1
        for (line in 0 until BACKDROP_SIZE) {
            val start = if (stride == 1) line * BACKDROP_SIZE else line
            for (position in 0 until BACKDROP_SIZE) {
                var alpha = 0
                var red = 0
                var green = 0
                var blue = 0
                for (offset in -BLUR_RADIUS..BLUR_RADIUS) {
                    val sample = (position + offset).coerceIn(0, BACKDROP_SIZE - 1)
                    val pixel = source[start + sample * stride]
                    alpha += pixel ushr 24
                    red += (pixel ushr 16) and 0xff
                    green += (pixel ushr 8) and 0xff
                    blue += pixel and 0xff
                }
                target[start + position * stride] =
                    (alpha / diameter shl 24) or (red / diameter shl 16) or
                        (green / diameter shl 8) or (blue / diameter)
            }
        }
    }
}
