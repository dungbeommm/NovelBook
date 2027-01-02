package com.novel.book.app.presentation

// ArtistListItem.kt and EmbeddedArtworkReader.kt, Inefy-03/Melox d19d5a1 (GPL-3.0).
import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import coil.imageLoader
import coil.request.ImageRequest
import com.kyant.taglib.TagLib
import kotlinx.coroutines.*
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val artistReads = Dispatchers.IO.limitedParallelism(2)
private val noPortrait = LruCache<String, Boolean>(512)

private suspend fun Context.artistPortrait(track: Song, pixels: Int): Bitmap? {
    val key = "artist:${track.id}:${track.metadataRevision}:${track.sizeBytes}:${track.added}"
    if (noPortrait.get(key) == true) return null
    val cacheKey = coil.memory.MemoryCache.Key("$key:$pixels")
    imageLoader.memoryCache?.get(cacheKey)?.let { return it.bitmap }
    val pictures = contentResolver.openFileDescriptor(track.id.toUri(), "r")?.use {
        TagLib.getPictures(it.dup().detachFd())
    } ?: return null
    val candidates = pictures.filter { it.pictureType == "Artist" && it.data.isNotEmpty() }
    if (candidates.isEmpty()) noPortrait.put(key, true)
    return candidates.firstNotNullOfOrNull { picture ->
        val request = ImageRequest.Builder(this).data(picture.data).size(pixels)
            .memoryCacheKey(cacheKey).allowHardware(false).build()
        (imageLoader.execute(request).drawable as? BitmapDrawable)?.bitmap
    }
}

@Composable
internal fun MusicArtistArtwork(artist: MusicArtistGroup, size: Dp) {
    val context = LocalContext.current.applicationContext
    val pixels = with(LocalDensity.current) { 72.dp.roundToPx() }
    val portrait by key(artist, pixels) {
        produceState<Bitmap?>(null) {
            if (artist.name != UnknownArtist) value = withContext(artistReads) {
                artist.tracks.firstNotNullOfOrNull { track ->
                    ensureActive()
                    try {
                        context.artistPortrait(track, pixels)
                    } catch (cancel: CancellationException) {
                        throw cancel
                    } catch (_: Exception) {
                        null
                    }
                }
            }
        }
    }
    val bitmap = portrait
    val cover = artist.coverTrack
    val modifier = Modifier.size(size).clip(CircleShape)
    when {
        bitmap != null -> Image(remember(bitmap) { bitmap.asImageBitmap() }, null, modifier, contentScale = ContentScale.Crop)
        cover != null -> AlbumArt(cover, modifier, size / 2)
        else -> Box(modifier.background(MiuixTheme.colorScheme.secondaryContainer))
    }
}
