package com.novel.book.app

import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.ViewTreeObserver
import android.view.Window
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.suspendCancellableCoroutine
import top.yukonga.miuix.kmp.blur.Backdrop
import kotlin.coroutines.resume
import kotlin.math.roundToInt

/** Supplies pixels from the browser window to Miuix glass in a separate overlay window. */
@Stable
internal class BrowserWindowBackdrop(private val fallback: Color) : Backdrop {
    private data class Sample(val image: ImageBitmap, val bounds: Rect, val windowOrigin: IntOffset)

    private var sample by mutableStateOf<Sample?>(null)
    internal var coordinates: LayoutCoordinates? by mutableStateOf(null)
    private val draws = Channel<Unit>(Channel.CONFLATED)
    private val handler = Handler(Looper.getMainLooper())

    override val isCoordinatesDependent: Boolean = true

    override fun DrawScope.drawBackdrop(
        density: Density,
        coordinates: LayoutCoordinates?,
        layerBlock: (GraphicsLayerScope.() -> Unit)?,
        downscaleFactor: Float,
    ) {
        drawRect(fallback)
        val (image, bounds, windowOrigin) = sample ?: return
        val origin = coordinates?.takeIf { it.isAttached }?.positionOnScreen() ?: return
        if (origin == Offset.Unspecified) return
        drawImage(
            image = image,
            dstOffset = IntOffset(
                ((bounds.left + windowOrigin.x - origin.x) / downscaleFactor).roundToInt(),
                ((bounds.top + windowOrigin.y - origin.y) / downscaleFactor).roundToInt(),
            ),
            dstSize = IntSize(
                (bounds.width() / downscaleFactor).roundToInt().coerceAtLeast(1),
                (bounds.height() / downscaleFactor).roundToInt().coerceAtLeast(1),
            ),
        )
    }

    fun invalidate() { draws.trySend(Unit) }

    /**
     * Freeze the page before a same-window modal opens. Unlike the continuous
     * dock capture, this never reads back the sheet/popup on subsequent frames.
     * A failed sample uses the theme fallback rather than stale page pixels.
     */
    suspend fun captureBeforeOverlay(window: Window) {
        sample = null
        val decor = window.decorView
        if (!decor.isShown || decor.width <= 0 || decor.height <= 0) return
        val screen = IntArray(2)
        decor.getLocationOnScreen(screen)
        val bounds = Rect(0, 0, decor.width, decor.height)
        val captured = copy(window, bounds) ?: return
        sample = Sample(captured, bounds, IntOffset(screen[0], screen[1]))
    }

    @Composable
    fun SampleWindow(window: Window, enabled: Boolean) {
        val decor = window.decorView
        DisposableEffect(decor, enabled) {
            val observer = decor.viewTreeObserver
            val listener = ViewTreeObserver.OnDrawListener { invalidate() }
            if (enabled) observer.addOnDrawListener(listener)
            onDispose { if (enabled && observer.isAlive) observer.removeOnDrawListener(listener) }
        }
        LaunchedEffect(window, enabled) {
            if (!enabled) return@LaunchedEffect
            invalidate()
            val screen = IntArray(2)
            for (ignored in draws) {
                withFrameNanos { }
                val target = coordinates?.takeIf { it.isAttached } ?: continue
                val position = target.positionOnScreen()
                if (!decor.isShown || position == Offset.Unspecified) continue
                decor.getLocationOnScreen(screen)
                val x = position.x.roundToInt() - screen[0]
                val y = position.y.roundToInt() - screen[1]
                val bounds = Rect(x, y, x + target.size.width, y + target.size.height)
                // Refraction and blur sample beyond the visible outline.
                bounds.inset(-64, -64)
                if (!bounds.intersect(0, 0, decor.width, decor.height)) continue
                copy(window, bounds)?.let { sample = Sample(it, bounds, IntOffset(screen[0], screen[1])) }
            }
        }
    }

    private suspend fun copy(window: Window, bounds: Rect): ImageBitmap? =
        suspendCancellableCoroutine { continuation ->
            val image = Bitmap.createBitmap(
                (bounds.width() / 3).coerceAtLeast(1),
                (bounds.height() / 3).coerceAtLeast(1),
                Bitmap.Config.ARGB_8888,
            )
            try {
                PixelCopy.request(window, bounds, image, { result ->
                    if (result == PixelCopy.SUCCESS && continuation.isActive) {
                        continuation.resume(image.asImageBitmap())
                    } else {
                        image.recycle()
                        if (continuation.isActive) continuation.resume(null)
                    }
                }, handler)
            } catch (_: IllegalArgumentException) {
                image.recycle()
                continuation.resume(null)
            }
        }
}

internal fun Modifier.browserBackdropBounds(backdrop: BrowserWindowBackdrop): Modifier =
    onGloballyPositioned {
        backdrop.coordinates = it
        backdrop.invalidate()
    }
