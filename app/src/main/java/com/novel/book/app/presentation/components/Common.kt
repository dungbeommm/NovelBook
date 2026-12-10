package com.novel.book.app.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import coil.size.Scale
import com.novel.book.app.model.Story
import com.novel.book.app.presentation.motion.UiPerformancePolicy
import com.novel.book.app.presentation.motion.rememberHaptics
import com.novel.book.app.presentation.theme.hex
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.theme.MiuixTheme

object Radii {
    val xs = 8.dp; val sm = 12.dp; val md = 16.dp; val lg = 20.dp; val xl = 28.dp
}

/**
 * Fast render-cache identity. Coil hashes disk keys internally, so a SHA-256
 * plus byte/hex allocations on every newly visible cell only wastes UI time.
 */
internal fun fastCoverCacheKey(identity: String): String {
    var hash = -3750763034362895579L // FNV-1a 64-bit offset basis.
    identity.forEach { char ->
        hash = hash xor char.code.toLong()
        hash *= 1099511628211L
    }
    return "cover:${hash.toULong().toString(16)}"
}

fun coverBrush(colorHex: String): Brush {
    val base = hex(colorHex, Color(0xFF9575CD))
    val top = lerp(base, Color.White, 0.14f)
    val bottom = lerp(base, Color.Black, 0.30f)
    return Brush.linearGradient(listOf(top, bottom))
}

/**
 * Cover art with local gradient fallback + sized Coil request (no full-res decode).
 * @param sizeHintPx approximate pixel size for decode (e.g. 128 / 256 / 512).
 */
@Composable
fun CoverArt(
    colorHex: String,
    imageUrl: String?,
    modifier: Modifier = Modifier,
    corner: Dp = Radii.md,
    label: String? = null,
    sizeHintPx: Int = 256,
    fallbackKey: String = label.orEmpty(),
    // Optional shape override (e.g. a playful tucked-corner silhouette for hero art).
    shape: Shape = RoundedCornerShape(corner),
    progress: Float? = null,
    refererUrl: String? = null,
) {
    val context = LocalContext.current
    val normalizedImageUrl = remember(imageUrl) {
        val raw = imageUrl?.trim().orEmpty()
        when {
            raw.isEmpty() -> null
            raw.startsWith("//") -> "https:$raw".replace(" ", "%20")
            else -> raw.replace(" ", "%20")
        }
    }
    val resolvedReferer = remember(refererUrl, normalizedImageUrl) {
        val candidate = refererUrl?.trim()?.takeIf {
            it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true)
        } ?: normalizedImageUrl?.takeIf {
            it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true)
        }
        candidate?.let { src ->
            runCatching {
                val uri = java.net.URI(src)
                val scheme = uri.scheme?.takeIf { it.isNotBlank() } ?: "https"
                val host = uri.host?.takeIf { it.isNotBlank() } ?: return@runCatching null
                "$scheme://$host/"
            }.getOrNull()
        }
    }
    val backgroundBrush = remember(colorHex) { coverBrush(colorHex) }
    // Some sources reuse one URL for different novels (or return cover images
    // personalized by request headers). Include the story identity so a recycled
    // search row cannot display another story's cached artwork.
    val coverCacheKey = remember(fallbackKey, normalizedImageUrl, sizeHintPx) {
        normalizedImageUrl?.let { url ->
            val identity = "${fallbackKey.ifBlank { url }}|$url|$sizeHintPx"
            fastCoverCacheKey(identity)
        }
    }
    val labelScrim = remember {
        Brush.verticalGradient(
            0.45f to Color.Transparent,
            1f to Color(0x99000000),
        )
    }
    val imageRequest = remember(context, normalizedImageUrl, resolvedReferer, sizeHintPx, coverCacheKey) {
        normalizedImageUrl?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .apply {
                    if (url.startsWith("http://", ignoreCase = true) ||
                        url.startsWith("https://", ignoreCase = true)
                    ) {
                        addHeader(
                            "User-Agent",
                            "Mozilla/5.0 (Linux; Android 14; Pixel 8) " +
                                "AppleWebKit/537.36 (KHTML, like Gecko) " +
                                "Chrome/126.0.0.0 Mobile Safari/537.36"
                        )
                        addHeader("Accept", "image/avif,image/webp,image/apng,image/*,*/*;q=0.8")
                        if (!resolvedReferer.isNullOrBlank()) {
                            addHeader("Referer", resolvedReferer)
                        }
                    }
                }
                .apply {
                    coverCacheKey?.let { key ->
                        memoryCacheKey(key)
                        diskCacheKey(key)
                    }
                }
                // Cell LazyColumn/LazyGrid không chạy transition ảnh riêng: nhiều
                // crossfade đồng thời trong lúc fling làm tăng layer blending.
                // Chỉ ảnh hero lớn mới cần fade nhẹ khi tải xong.
                .apply {
                    val duration = UiPerformancePolicy.coverCrossfadeMs(sizeHintPx)
                    if (duration > 0) crossfade(duration) else crossfade(false)
                }
                .size(sizeHintPx)
                .precision(Precision.INEXACT)
                .scale(Scale.FILL)
                .allowHardware(true)
                .build()
        }
    }
    val clampedProgress = progress?.takeIf { it > 0f }?.coerceIn(0f, 1f)
    Box(
        modifier
            .clip(shape)
            .background(backgroundBrush),
        contentAlignment = Alignment.BottomStart,
    ) {
        if (imageRequest == null) {
            if (label == null) {
                Icon(
                    imageVector = ReaderIcons.Book,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.55f),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(28.dp),
                )
            }
        } else {
            AsyncImage(
                model = imageRequest,
                contentDescription = label,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
        }
        if (label != null) {
            Box(
                Modifier
                    .matchParentSize()
                    .background(labelScrim)
            )
            Text(
                label,
                color = Color.White,
                style = MiuixTheme.textStyles.title3,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(
                    start = 12.dp,
                    end = 12.dp,
                    top = 12.dp,
                    bottom = if (clampedProgress != null) 18.dp else 12.dp,
                ),
            )
        }
        if (clampedProgress != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 7.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.42f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(clampedProgress.coerceAtLeast(0.04f))
                        .clip(CircleShape)
                        .background(MiuixTheme.colorScheme.primary),
                )
            }
        }
    }
}

/**
 * Convenience [CoverArt] overload accepting a [Story] and optionally rendering
 * a rounded reading-progress pill along the bottom edge of the cover.
 */
@Composable
fun CoverArt(
    story: Story,
    corner: Dp = Radii.md,
    modifier: Modifier = Modifier,
    showProgressBar: Boolean = false,
    label: String? = null,
    sizeHintPx: Int = 256,
    shape: Shape = RoundedCornerShape(corner),
) {
    CoverArt(
        colorHex = story.color,
        imageUrl = story.coverUrl,
        modifier = modifier,
        corner = corner,
        label = label,
        sizeHintPx = sizeHintPx,
        fallbackKey = story.id,
        shape = shape,
        progress = if (showProgressBar && story.progress > 0f) story.progress else null,
        refererUrl = story.storyUrl?.takeIf { it.isNotBlank() } ?: story.chapterUrl,
    )
}

@Composable
fun SectionHeader(title: String, trailing: (@Composable () -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().padding(top = 22.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MiuixText(
            title,
            modifier = Modifier.weight(1f).padding(end = 8.dp),
            style = MiuixTheme.textStyles.headline1,
            color = MiuixTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        trailing?.invoke()
    }
}

@Composable
fun SectionLabel(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = MiuixTheme.textStyles.subtitle.copy(
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
        ),
        color = MiuixTheme.colorScheme.primary,
        modifier = modifier.padding(horizontal = 8.dp, vertical = 6.dp),
    )
}

@Composable
internal fun ReaderSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    val haptics = rememberHaptics()
    val switchHaptics = remember(haptics) {
        object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                haptics.tick()
            }
        }
    }
    CompositionLocalProvider(LocalHapticFeedback provides switchHaptics) {
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
        )
    }
}
