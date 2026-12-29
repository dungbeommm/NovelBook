package com.novel.book.app.presentation.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import com.novel.book.app.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// Persisted theme IDs are list indices. Keep the original entries in order.
internal const val PHOTO_PAPER = 4
internal data class ReadingPaper(
    val label: String,
    val color: Color,
    val ink: Color,
    val textureRes: Int = 0,
) {
    // Keep the existing reader's textured-paper detection and independent capture.
    val grain: Int get() = if (textureRes != 0) 1 else 0
}

internal val readingPapers = listOf(
    ReadingPaper("Sáng", Color(0xFFFAFAFA), Color(0xFF24262B)),
    ReadingPaper("Giấy", Color(0xFFF5EAD2), Color(0xFF403427)),
    ReadingPaper("Tối", Color(0xFF15171C), Color(0xFFD4D6DD)),
    ReadingPaper("Xanh dịu", Color(0xFFDCEBDE), Color(0xFF203C30)),
    ReadingPaper("Ảnh riêng", Color(0xFF191A20), Color.White),
    ReadingPaper("Giấy ngà", Color(0xFFF9F4E6), Color(0xFF322F26), R.drawable.reading_paper_ivory),
    ReadingPaper("Giấy sợi", Color(0xFFE8DFC6), Color(0xFF383020), R.drawable.reading_paper_fiber),
    ReadingPaper("Giấy sách cũ", Color(0xFFE6CCA2), Color(0xFF392718), R.drawable.reading_paper_old),
    ReadingPaper("Giấy xám tái chế", Color(0xFFD4D5CD), Color(0xFF242723), R.drawable.reading_paper_recycled),
)

@Composable
internal fun PaperTexture(paper: ReadingPaper, modifier: Modifier) {
    val resources = LocalContext.current.resources
    var texture by remember(paper.textureRes) { mutableStateOf<ShaderBrush?>(null) }
    LaunchedEffect(resources, paper.textureRes) {
        if (paper.textureRes != 0) {
            val bitmap = withContext(Dispatchers.Default) {
                BitmapFactory.decodeResource(resources, paper.textureRes,
                    BitmapFactory.Options().apply { inScaled = false })
            }
            texture = bitmap?.let { ShaderBrush(ImageShader(it.asImageBitmap(), TileMode.Repeated, TileMode.Repeated)) }
        }
    }
    Box(modifier.drawWithCache {
        val page = texture
        onDrawBehind {
            drawRect(paper.color)
            if (page != null) drawRect(page)
        }
    })
}
