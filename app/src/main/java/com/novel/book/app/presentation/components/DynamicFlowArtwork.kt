package com.novel.book.app.presentation.components

import android.graphics.Bitmap
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive

private const val MESH_CELLS = 5
private const val FLOW_FRAME_NANOS = 33_000_000L
private const val FLOW_CYCLE_NANOS = 26_000_000_000L

@Composable
internal fun rememberDynamicFlowPhase(playing: Boolean): FloatState {
    val phase = remember { mutableFloatStateOf(0f) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    LaunchedEffect(playing, lifecycle) {
        if (!playing) return@LaunchedEffect

        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            val motionScale = currentCoroutineContext()[MotionDurationScale]?.scaleFactor ?: 1f
            if (motionScale <= 0f) return@repeatOnLifecycle

            val startPhase = phase.floatValue
            val start = withFrameNanos { it }
            var lastFrame = start
            while (isActive) {
                val now = withFrameNanos { it }
                if (now - lastFrame >= FLOW_FRAME_NANOS) {
                    val cycles = (now - start).toDouble() / FLOW_CYCLE_NANOS / motionScale
                    phase.floatValue = ((startPhase + cycles) % 1.0).toFloat()
                    lastFrame = now
                }
            }
        }
    }
    return phase
}

@Composable
internal fun DynamicFlowArtwork(artwork: Bitmap, phase: FloatState, dark: Boolean, modifier: Modifier) {
    Spacer(modifier.graphicsLayer { clip = true }.drawWithCache {
        val gain = if (dark) 0.57f else 0.64f
        val lift = if (dark) 0f else 92f
        val tone = ColorMatrix(floatArrayOf(
            gain, 0f, 0f, 0f, lift,
            0f, gain, 0f, 0f, lift,
            0f, 0f, gain, 0f, lift,
            0f, 0f, 0f, 1f, 0f,
        ))
        val palette = ColorMatrix().apply {
            setSaturation(1.5f)
            postConcat(tone)
        }
        val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(palette)
        }
        val mesh = FlowMesh(size.width, size.height)

        onDrawBehind {
            mesh.move(phase.floatValue)
            drawContext.canvas.nativeCanvas.drawBitmapMesh(
                artwork, MESH_CELLS, MESH_CELLS, mesh.vertices, 0, null, 0, paint,
            )
        }
    })
}

private class FlowMesh(width: Float, height: Float) {
    // Stretch the already blurred texture across the viewport so portrait layouts
    // keep the artwork's outer colors. Overscan gives the whole mesh room to drift.
    private val meshWidth = width * 1.20f
    private val meshHeight = height * 1.20f
    private val left = (width - meshWidth) / 2f
    private val top = (height - meshHeight) / 2f
    private val verticesPerSide = MESH_CELLS + 1
    val vertices = FloatArray(verticesPerSide * verticesPerSide * 2)

    fun move(phase: Float) {
        val angle = phase * (2.0 * PI)
        val driftX = 0.075 * sin(angle)
        val driftY = 0.075 * cos(angle)
        for (row in 0..MESH_CELLS) {
            val y = row.toFloat() / MESH_CELLS
            for (column in 0..MESH_CELLS) {
                val x = column.toFloat() / MESH_CELLS
                // Anchor the perimeter so the warped cover always fills the viewport.
                val envelope = sin(PI * x) * sin(PI * y)
                val dx = envelope * (0.13 * sin(angle * 2 + y * 5) + 0.05 * cos(angle * 3 - x * 6))
                val dy = envelope * (0.13 * cos(angle * 2 - x * 5) + 0.05 * sin(angle * 3 + y * 6))
                val index = (row * verticesPerSide + column) * 2
                vertices[index] = left + meshWidth * (x + dx + driftX).toFloat()
                vertices[index + 1] = top + meshHeight * (y + dy + driftY).toFloat()
            }
        }
    }
}
