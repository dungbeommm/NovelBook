package com.novel.book.app.presentation

import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.media.MediaMetadataRetriever
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import coil.imageLoader
import coil.request.ImageRequest
import com.novel.book.app.presentation.melox.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class MusicArt(val blend: ArtworkBlend, val circle: Boolean)

// Publish only completed requests. Coil and the embedded fallback share one decoded bitmap
// between the full-resolution face and the background, including across track changes.
internal data class LoadedMusicArt(val mediaId: String, val bitmap: Bitmap?)

@Composable
internal fun rememberMusicArtwork(song: Song?, open: Boolean): LoadedMusicArt? {
    val context = LocalContext.current
    var published by remember { mutableStateOf<LoadedMusicArt?>(null) }
    LaunchedEffect(song?.id, song?.artwork, song?.metadataRevision, open) {
        if (song == null) {
            published = null
            return@LaunchedEffect
        }
        if (!open) return@LaunchedEffect
        val bitmap = withContext(Dispatchers.IO) {
            suspend fun decode(data: Any): Bitmap? {
                val request = ImageRequest.Builder(context).data(data).size(1024)
                    .allowHardware(false).apply {
                        if (song.metadataRevision > 0) memoryCacheKey("music-full-edit:${song.id}:${song.metadataRevision}:1024")
                    }.build()
                return (context.imageLoader.execute(request).drawable as? BitmapDrawable)?.bitmap
            }
            suspend fun embedded(): Bitmap? = runCatching {
                val reader = MediaMetadataRetriever()
                try {
                    reader.setDataSource(context, song.id.toUri())
                    reader.embeddedPicture
                } finally {
                    reader.release()
                }
            }.getOrNull()?.let { decode(it) }
            if (song.metadataRevision > 0) embedded()
                ?: song.artwork.takeIf { it.isNotBlank() }?.let { decode(it) }
            else song.artwork.takeIf { it.isNotBlank() }?.let { decode(it) } ?: embedded()
        }
        published = LoadedMusicArt(song.id, bitmap)
    }
    return published
}

@Composable
internal fun MusicCoverFace(song: Song, art: MusicArt, modifier: Modifier) {
    val blend = art.blend
    Box(modifier) {
        if (blend.currentBitmap == null) AlbumArt(song, Modifier.fillMaxSize(), 0.dp)
        else if (blend.flipState != null) {
            ArtworkFlipLayer(blend.flipState, Modifier.fillMaxSize(), ContentScale.Crop) { bitmap, blur ->
                Image(bitmap.asImageBitmap(), null, Modifier.fillMaxSize().then(blur), contentScale = ContentScale.Crop)
            }
        } else {
            val frames = blend.frames()
            val alpha = sourceOverAlphas(frames) { it.alpha }
            frames.forEachIndexed { index, frame ->
                Image(frame.value.asImageBitmap(), null, Modifier.fillMaxSize().graphicsLayer { this.alpha = alpha[index] },
                    contentScale = ContentScale.Crop)
            }
        }
    }
}

@Composable
internal fun rememberMusicArtworkDark(bitmap: Bitmap?, look: MusicAppearance): Boolean? =
    remember(bitmap, look.cover, look.immersiveRectangular) {
        bitmap?.let {
            val crop = look.cover != MusicCover.IMMERSIVE || !look.immersiveRectangular
            withPlaybackArtworkSample(it, crop) { sample ->
                val colors = sample.samplePlaybackArtworkColors()
                playbackArtworkBackgroundIsDark(colors?.edgeColor ?: sample.extractArtworkColor(), colors?.lightCoverage)
            }
        }
    }
