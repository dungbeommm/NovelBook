package com.novel.book.app.presentation

// Adapted from Melox AlbumLibraryScreen.kt / ArtistListItem.kt at d19d5a1 (GPL-3.0).
// Use NovelBook's native Miuix materials, artwork loader and press behavior.
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novel.book.app.presentation.components.ReaderBasicComponent
import com.novel.book.app.presentation.components.ReaderIcons
import com.novel.book.app.presentation.components.WallpaperCard
import com.novel.book.app.presentation.theme.LocalMiuixAppearance
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.squircle.rememberSquircleShape

internal val MusicAlbumGridSpacing = 12.dp
internal val MusicMaterialCardCorner = 16.dp
private val MusicCompactAlbumCoverSize = 54.dp
private val MusicCompactAlbumCoverInset = 6.dp
internal val MusicSelectedSongCoverSize = 44.dp
internal val MusicSelectedSongCoverInset = 8.dp

/** Inset a child from the same tuned radius used by WallpaperCard/readerCardMaterial.
 * At extreme roundness, clamp to the child's half-size rather than overflowing its bounds.
 * The outer and inner radius are concentric at the equal leading/vertical inset.
 */
internal fun musicInsetArtworkCorner(
    outerBaseCorner: Dp,
    cornerPercent: Int,
    inset: Dp,
    artworkSize: Dp,
): Dp = (outerBaseCorner * (cornerPercent.coerceIn(0, 200) / 100f) - inset)
    .coerceIn(0.dp, artworkSize / 2)

@Composable
internal fun musicCardArtworkCorner(inset: Dp, artworkSize: Dp): Dp =
    musicInsetArtworkCorner(
        MusicMaterialCardCorner,
        LocalMiuixAppearance.current.tuning().corner,
        inset,
        artworkSize,
    )

/** The caller supplies viewport width before the 16dp gutters are added. */
internal fun musicAlbumGridColumns(
    gridStyle: MusicAlbumGridStyle,
    availableWidth: Dp,
    wide: Boolean,
): Int {
    val base = gridStyle.columns
    if (!wide) return base
    // Melox's compact-landscape cell sizes are the appropriate defaults for
    // the app's single wide-layout flag. They avoid changing column count in
    // the opposite direction as the viewport grows.
    val minimum = when (gridStyle) {
        MusicAlbumGridStyle.THREE -> 120.dp
        MusicAlbumGridStyle.TWO_SMALL -> 160.dp
    }
    val maximum = if (gridStyle == MusicAlbumGridStyle.THREE) 6 else 5
    val contentWidth = (availableWidth - 32.dp).coerceAtLeast(0.dp)
    return ((contentWidth + MusicAlbumGridSpacing) / (minimum + MusicAlbumGridSpacing))
        .toInt().coerceIn(base, maximum)
}

@Composable
internal fun MusicAlbumGridItem(
    album: MusicAlbumGroup,
    gridStyle: MusicAlbumGridStyle,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cover = remember(album.tracks) { musicGroupCover(album.tracks) }
    when (gridStyle) {
        MusicAlbumGridStyle.THREE -> WallpaperCard(
            modifier = modifier.fillMaxWidth(),
            cornerRadius = 0.dp,
            insideMargin = PaddingValues(0.dp),
            colors = CardDefaults.defaultColors(
                color = Color.Transparent,
                contentColor = MiuixTheme.colorScheme.onSurface,
            ),
            onClick = onClick,
        ) {
            MusicGroupArtwork(
                song = cover,
                modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                corner = 18.dp,
            )
            MusicAlbumGridLabels(album, Modifier.padding(top = 6.dp, start = 6.dp, end = 6.dp))
        }

        MusicAlbumGridStyle.TWO_SMALL -> WallpaperCard(
            modifier = modifier.fillMaxWidth(),
            cornerRadius = MusicMaterialCardCorner,
            insideMargin = PaddingValues(
                start = MusicCompactAlbumCoverInset, top = MusicCompactAlbumCoverInset,
                end = 12.dp, bottom = MusicCompactAlbumCoverInset,
            ),
            onClick = onClick,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MusicGroupArtwork(
                    cover,
                    Modifier.size(MusicCompactAlbumCoverSize),
                    musicCardArtworkCorner(MusicCompactAlbumCoverInset, MusicCompactAlbumCoverSize),
                    matchCardCorners = true,
                )
                MusicAlbumGridLabels(album, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun MusicAlbumGridLabels(album: MusicAlbumGroup, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(
            text = album.name.takeIf { it.isNotBlank() } ?: "Album không xác định",
            style = MiuixTheme.textStyles.body2,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        val count = "${album.tracks.size} bài hát"
        val year = album.year?.takeIf { it > 0 }
        Text(
            text = if (year == null) count else "$count · $year",
            modifier = Modifier.padding(top = 2.dp),
            style = MiuixTheme.textStyles.footnote1.copy(fontSize = 12.sp),
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun MusicArtistListItem(
    artist: MusicArtistGroup,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cover = remember(artist.tracks) { musicGroupCover(artist.tracks) }
    ReaderBasicComponent(
        modifier = modifier.fillMaxWidth(),
        startAction = {
            Row {
                MusicGroupArtwork(cover, Modifier.size(48.dp), 24.dp)
                // Native BasicComponent already gives startAction 8dp spacing.
                Spacer(Modifier.width(4.dp))
            }
        },
        endActions = {
            Icon(
                ReaderIcons.ChevronForward,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
            )
        },
        insideMargin = PaddingValues(start = 16.dp, top = 8.dp, end = 28.dp, bottom = 8.dp),
        onClick = onClick,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = artist.name.takeIf { it.isNotBlank() } ?: "Nghệ sĩ không xác định",
                style = MiuixTheme.textStyles.headline2,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${artist.albumCount} album · ${artist.tracks.size} bài hát",
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun musicGroupCover(tracks: List<Song>): Song? =
    tracks.firstOrNull { it.artwork.isNotBlank() } ?: tracks.firstOrNull()

@Composable
private fun MusicGroupArtwork(song: Song?, modifier: Modifier, corner: Dp, matchCardCorners: Boolean = false) {
    if (song != null) AlbumArt(song = song, modifier = modifier, corner = corner, matchCardCorners = matchCardCorners)
    else {
        val shape = if (matchCardCorners) rememberSquircleShape(RoundedCornerShape(corner)) else RoundedCornerShape(corner)
        Box(
            modifier.clip(shape).background(MiuixTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(ReaderIcons.Audio, null, Modifier.fillMaxSize(.42f), tint = MiuixTheme.colorScheme.primary)
        }
    }
}
