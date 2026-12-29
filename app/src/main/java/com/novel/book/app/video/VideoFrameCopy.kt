package com.novel.book.app.video

import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.Surface
import android.view.SurfaceView
import android.view.TextureView
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlin.coroutines.resume
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

internal suspend fun copyVideoFrame(surface: SurfaceView, maxEdge: Int = 384): ImageBitmap? {
    val source = surface.holder.surface
    if (surface.width <= 0 || surface.height <= 0 || !source.isValid) return null
    return copyFrame(source, surface.width, surface.height, maxEdge)
}

internal suspend fun copyMiniFrame(texture: TextureView): ImageBitmap? {
    if (!texture.isAvailable || texture.width <= 0 || texture.height <= 0) return null
    val buffer = texture.surfaceTexture ?: return null
    val source = try {
        Surface(buffer)
    } catch (_: Surface.OutOfResourcesException) {
        return null
    } catch (_: IllegalArgumentException) {
        return null
    }
    // Release only our temporary wrapper. Media3 owns the actual video output.
    return try {
        copyFrame(source, texture.width, texture.height, 216)
    } finally {
        source.release()
    }
}

private suspend fun copyFrame(
    source: Surface, width: Int, height: Int, maxEdge: Int,
): ImageBitmap? = withContext(Dispatchers.Default) {
    val scale = (maxEdge.toFloat() / maxOf(width, height)).coerceAtMost(1f)
    val bitmap = Bitmap.createBitmap(
        (width * scale).roundToInt().coerceAtLeast(1),
        (height * scale).roundToInt().coerceAtLeast(1),
        Bitmap.Config.ARGB_8888,
    )
    suspendCancellableCoroutine<ImageBitmap?> { continuation ->
        try {
            PixelCopy.request(source, bitmap, { result ->
                if (result == PixelCopy.SUCCESS && continuation.isActive) {
                    continuation.resume(bitmap.asImageBitmap())
                } else {
                    bitmap.recycle()
                    if (continuation.isActive) continuation.resume(null)
                }
            }, Handler(Looper.getMainLooper()))
        } catch (_: RuntimeException) {
            bitmap.recycle()
            if (continuation.isActive) continuation.resume(null)
        }
    }
}
