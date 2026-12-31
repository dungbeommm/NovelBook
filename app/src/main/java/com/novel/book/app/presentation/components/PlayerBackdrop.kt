package com.novel.book.app.presentation.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.PorterDuff
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.BitmapDrawable
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.unit.IntSize
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.novel.book.app.engine.Covers
import com.novel.book.app.model.PlayerBackdropStyle
import com.novel.book.app.model.Story
import com.novel.book.app.presentation.theme.LocalUiStyleConfig
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.random.Random

private const val BACKDROP_SIZE = 256
private const val BLURRED_SIZE = 128

@Composable
internal fun rememberPlayerBackdropArtwork(story: Story?, playerOpen: Boolean): Bitmap? {
    val coverUrl = story?.coverUrl
    val bookUrl = story?.storyUrl ?: story?.chapterUrl
    val referer = remember(coverUrl, bookUrl) {
        coverUrl?.let { Covers.coverReferer(it, bookUrl) }
    }
    return rememberPlayerBackdropArtwork(story?.id, coverUrl, referer, playerOpen)
}

@Composable
internal fun rememberPlayerBackdropArtwork(id: String?, coverUrl: String?, referer: String?, playerOpen: Boolean): Bitmap? {
    val context = LocalContext.current
    val request = remember(context, id, coverUrl, referer) {
        coverUrl?.takeIf { it.isNotBlank() }?.let { url ->
            val key = fastCoverCacheKey("$id|$url|${referer.orEmpty()}|player-backdrop-source-256")
            ImageRequest.Builder(context)
                .data(url)
                .coverHeaders(url, referer)
                .diskCacheKey(key)
                .memoryCacheKey(key)
                .size(BACKDROP_SIZE, BACKDROP_SIZE)
                .allowHardware(false)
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
    if (com.novel.book.app.engine.RenderRecovery.restricted) {
        Box(modifier.background(if (LocalUiStyleConfig.current.isDark) Color.Black else Color.White))
        return
    }
    val dark = LocalUiStyleConfig.current.isDark
    val state = rememberDynamicFlowBackgroundState()
    if (style == PlayerBackdropStyle.DYNAMIC_FLOW) {
        val flowArtwork = remember(artwork) { artwork?.let(::DynamicFlowArtwork) }
        val backgroundColor = remember(artwork, dark) { dynamicFlowBackgroundColor(artwork, dark) }
        DynamicFlowBackground(
            state = state,
            artwork = flowArtwork,
            animate = animate && flowPlaying,
            backgroundColor = backgroundColor,
            modifier = modifier,
            dark = dark,
        )
    } else {
        val blurred = produceState<Bitmap?>(null, artwork) {
            value = withContext(Dispatchers.Default) { artwork?.let(::createPlayerBlurredArtwork) }
        }.value
        // Retain one frame across style changes, without keeping both renderers active.
        val outgoing = remember(state, artwork) { state.displayedFrame?.takeIf { artwork != null } }
        val latest by rememberUpdatedState(blurred)
        DisposableEffect(state) {
            onDispose { latest?.let { state.publishFrame(it) } }
        }
        Box(modifier.background(Color(0xFF242424)).clipToBounds()) {
            Crossfade(
                targetState = blurred,
                modifier = Modifier.matchParentSize(),
                animationSpec = if (animate) tween(400, easing = FastOutSlowInEasing) else snap(),
                label = "blurredArtwork",
            ) { frame ->
                if (frame != null) MovingBlurredPlayerArtwork(frame, animate && flowPlaying)
                else if (outgoing != null) Image(outgoing.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
        }
    }
}

internal data class BannerArtwork(val bitmap: Bitmap?)

private data class BannerKey(
    val id: String, val cover: String?, val dark: Boolean,
    val size: IntSize, val dpi: Int,
)

internal data class BannerFrame(val bitmap: Bitmap, val shade: Float)

// The player downsamples by 16–20x. Keep enough samples for the mesh and blur on a short card.
internal fun renderBannerFrame(source: Bitmap, size: IntSize, dpi: Int, dark: Boolean): BannerFrame {
    val scale = dynamicFlowDownsampleFactor(dpi)
    val width = (size.width / scale).coerceIn(144f, 256f)
    val height = (width * size.height / size.width).coerceIn(48f, 256f)
    val viewport = IntSize((width * scale).roundToInt(), (height * scale).roundToInt())
    val image = DynamicFlowSource(DynamicFlowArtwork(source), dynamicFlowBackgroundColor(source, dark),
        dark, DynamicFlowFrameBufferPool()).render(viewport, dpi, 0L, null, resetHistory = true)
    return BannerFrame(image, if (image.isDarkFlowArtwork() == true) .24f else .49f)
}

// Only completed, downsampled frames survive LazyColumn and pager disposal.
private val bannerFrames = android.util.LruCache<BannerKey, BannerFrame>(8)

@Composable
internal fun PlayerBackdrop(
    id: String, cover: String?, artwork: BannerArtwork?,
    visible: Boolean, smooth: Boolean, modifier: Modifier,
    launchKey: Any, onReady: (Boolean) -> Unit,
) {
    if (com.novel.book.app.engine.RenderRecovery.restricted) {
        LaunchedEffect(launchKey, artwork) { onReady(artwork != null) }
        Box(modifier.background(Color(0xFF242424)))
        return
    }
    val dark = LocalUiStyleConfig.current.isDark
    val dpi = LocalContext.current.resources.displayMetrics.densityDpi
    BoxWithConstraints(modifier.clipToBounds()) {
        val size = IntSize(constraints.maxWidth, constraints.maxHeight)
        val cacheKey = remember(id, cover, dark, size, dpi) { BannerKey(id, cover, dark, size, dpi) }
        // Retain the last frame while a replacement is loading, but never count it
        // toward readiness for a different card, size, theme or pending cover.
        var frame by remember { mutableStateOf(bannerFrames.get(cacheKey)) }
        val report by rememberUpdatedState(onReady)
        LaunchedEffect(cacheKey, artwork, visible, launchKey) {
            if (artwork == null || size.width <= 0 || size.height <= 0) {
                report(false)
                return@LaunchedEffect
            }
            val source = artwork.bitmap
            if (source == null) {
                frame = null
                report(true)
                return@LaunchedEffect
            }
            val cached = bannerFrames.get(cacheKey)
            if (cached != null) {
                frame = cached
                report(true)
                return@LaunchedEffect
            }
            if (!visible) return@LaunchedEffect
            report(false)
            val next = withContext(Dispatchers.Default) {
                try {
                    renderBannerFrame(source, size, dpi, dark)
                } catch (cancelled: kotlinx.coroutines.CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    null // Stable theme surface when the image cannot be sampled.
                }
            }
            if (next != null) bannerFrames.put(cacheKey, next)
            frame = next
            report(true)
        }
        Crossfade(frame, Modifier.fillMaxSize(), animationSpec = if (smooth && visible) tween(220) else snap(),
            label = "bannerBackdrop") { ready ->
            Box(Modifier.fillMaxSize().background(MiuixTheme.colorScheme.surfaceContainer)) {
                if (ready != null) {
                    Image(ready.bitmap.asImageBitmap(), null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
                }
                Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = ready?.shade ?: if (dark) .25f else .62f)))
            }
        }
    }
}

// Melox crops a square, boosts saturation, then applies two neutral darkening passes before blur.
private fun createPlayerBlurredArtwork(source: Bitmap): Bitmap {
    val sample = Bitmap.createBitmap(BLURRED_SIZE, BLURRED_SIZE, Bitmap.Config.ARGB_8888)
    val side = minOf(source.width, source.height)
    val x = (source.width - side) / 2
    val y = (source.height - side) / 2
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(1.5f) })
    }
    Canvas(sample).apply {
        drawBitmap(source, Rect(x, y, x + side, y + side), RectF(0f, 0f, BLURRED_SIZE.toFloat(), BLURRED_SIZE.toFloat()), paint)
        drawColor(0x4D000000, PorterDuff.Mode.OVERLAY)
        drawColor(0x4D000000)
    }
    return try {
        blurBitmapWithBoxPasses(sample, radius = 25)
    } finally {
        sample.recycle()
    }
}

private data class BlurMotionFrame(val scale: Float, val horizontal: Float, val vertical: Float)

private fun blurMotionFrame(key: Int, segment: Int): BlurMotionFrame {
    val random = Random(key.toLong() xor (segment.toLong() * -7046029254386353131L))
    return BlurMotionFrame(1.08f + random.nextFloat() * 0.12f, random.nextFloat() * 2f - 1f, random.nextFloat() * 2f - 1f)
}

@Composable
private fun MovingBlurredPlayerArtwork(bitmap: Bitmap, animate: Boolean) {
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    val active = animate && lifecycle.isAtLeast(Lifecycle.State.RESUMED)
    val phase = remember(bitmap) { Animatable(0f) }
    var segment by remember(bitmap) { mutableIntStateOf(0) }
    val key = remember(bitmap) { bitmap.getPixel(bitmap.width / 2, bitmap.height / 2) }
    val start = remember(key, segment) { blurMotionFrame(key, segment) }
    val end = remember(key, segment) { blurMotionFrame(key, segment + 1) }
    LaunchedEffect(active, phase) {
        if (!active) return@LaunchedEffect
        while (true) {
            val remaining = (12_000 * (1f - phase.value)).roundToInt().coerceAtLeast(1)
            phase.animateTo(1f, tween(remaining, easing = LinearEasing))
            segment++
            phase.snapTo(0f)
        }
    }
    Image(
        painter = remember(bitmap) { BitmapPainter(bitmap.asImageBitmap(), filterQuality = FilterQuality.Low) },
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize().graphicsLayer {
            val progress = (cos((phase.value + 1f) * PI) / 2.0 + 0.5).toFloat()
            val scale = start.scale + (end.scale - start.scale) * progress
            scaleX = scale
            scaleY = scale
            translationX = (start.horizontal + (end.horizontal - start.horizontal) * progress) * size.width * (scale - 1f) / 2f
            translationY = (start.vertical + (end.vertical - start.vertical) * progress) * size.height * (scale - 1f) / 2f
        },
    )
}
