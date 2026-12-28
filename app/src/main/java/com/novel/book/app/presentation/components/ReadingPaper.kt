package com.novel.book.app.presentation.components

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.random.Random

// Persisted theme IDs are list indices. Keep the original five entries in order.
internal const val PHOTO_PAPER = 4
internal data class ReadingPaper(
    val label: String,
    val color: Color,
    val ink: Color,
    val grain: Int = 0,
    val fibers: Int = 0,
    val mottling: Int = 0,
)

internal val readingPapers = listOf(
    ReadingPaper("Sáng", Color(0xFFFAFAFA), Color(0xFF24262B)),
    ReadingPaper("Giấy", Color(0xFFF5EAD2), Color(0xFF403427)),
    ReadingPaper("Tối", Color(0xFF15171C), Color(0xFFD4D6DD)),
    ReadingPaper("Xanh dịu", Color(0xFFDCEBDE), Color(0xFF203C30)),
    ReadingPaper("Ảnh riêng", Color(0xFF191A20), Color.White),
    ReadingPaper("Giấy ngà", Color(0xFFF9F4E6), Color(0xFF322F26), 4, 95, 2),
    ReadingPaper("Giấy dó", Color(0xFFE8DFC6), Color(0xFF383020), 7, 480, 5),
    ReadingPaper("Giấy sách cũ", Color(0xFFE6CCA2), Color(0xFF392718), 8, 180, 12),
    ReadingPaper("Giấy xám tái chế", Color(0xFFD4D5CD), Color(0xFF242723), 9, 300, 4),
)

private fun makeTexture(paper: ReadingPaper): Bitmap {
    val side = 384
    val base = paper.color.toArgb()
    val random = Random(base)
    val tones = IntArray(side * side) { random.nextInt(-paper.grain, paper.grain + 1) }
    // Wrap fibers and diffuse spots at tile edges so no seams appear on wide screens.
    fun add(x: Int, y: Int, value: Int) {
        tones[((y + side) % side) * side + (x + side) % side] += value
    }
    repeat(90) {
        val x = random.nextInt(side)
        val y = random.nextInt(side)
        val radius = random.nextInt(4, 40)
        val shade = random.nextInt(-paper.mottling, paper.mottling + 1)
        val squared = radius * radius
        for (dy in -radius..radius) for (dx in -radius..radius) {
            val weight = squared - dx * dx - dy * dy
            if (weight > 0) add(x + dx, y + dy, shade * weight / squared)
        }
    }
    repeat(paper.fibers) {
        val x = random.nextInt(side)
        val y = random.nextInt(side)
        val width = random.nextInt(2, 16)
        val slope = random.nextInt(-6, 7)
        val shade = random.nextInt(-15, 12)
        repeat(width) { i -> add(x + i, y + slope * i / width, shade) }
    }
    for (i in tones.indices) {
        val delta = tones[i]
        fun channel(shift: Int) = (((base ushr shift) and 255) + delta).coerceIn(0, 255)
        tones[i] = android.graphics.Color.rgb(channel(16), channel(8), channel(0))
    }
    return Bitmap.createBitmap(tones, side, side, Bitmap.Config.ARGB_8888)
}

@Composable
internal fun PaperTexture(paper: ReadingPaper, modifier: Modifier) {
    var texture by remember(paper) { mutableStateOf<ShaderBrush?>(null) }
    LaunchedEffect(paper) {
        val bitmap = withContext(Dispatchers.Default) { makeTexture(paper) }
        texture = ShaderBrush(ImageShader(bitmap.asImageBitmap(), TileMode.Repeated, TileMode.Repeated))
    }
    Box(modifier.drawWithCache {
        val page = texture
        val edge = Color(0x18452F1C)
        val shadow = Brush.horizontalGradient(0f to edge, .06f to Color.Transparent,
            .94f to Color.Transparent, 1f to edge)
        onDrawBehind {
            drawRect(paper.color)
            if (page != null) drawRect(page)
            drawRect(shadow)
        }
    })
}
