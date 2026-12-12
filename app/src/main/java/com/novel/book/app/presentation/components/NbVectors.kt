package com.novel.book.app.presentation.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlin.math.min
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator as MiuixProgressIndicator
import top.yukonga.miuix.kmp.basic.ProgressIndicatorDefaults
import top.yukonga.miuix.kmp.basic.Surface as MiuixSurface
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme

private fun parseSvgPath(pathData: String, evenOdd: Boolean = false): Path =
    PathParser().parsePathString(pathData).toPath().apply {
        if (evenOdd) fillType = PathFillType.EvenOdd
    }

private fun Modifier.defaultCanvasSize(defaultSize: Dp): Modifier = layout { measurable, constraints ->
    val defaultPx = defaultSize.roundToPx()
    val w = constraints.constrainWidth(defaultPx)
    val h = constraints.constrainHeight(defaultPx)
    val placeable = measurable.measure(Constraints.fixed(w, h))
    layout(w, h) { placeable.place(0, 0) }
}

private inline fun DrawScope.drawInViewport(
    viewportWidth: Float,
    viewportHeight: Float,
    block: DrawScope.() -> Unit,
) {
    val s = min(size.width / viewportWidth, size.height / viewportHeight)
    val dx = (size.width - viewportWidth * s) / 2f
    val dy = (size.height - viewportHeight * s) / 2f
    translate(left = dx, top = dy) {
        scale(scaleX = s, scaleY = s, pivot = Offset.Zero) {
            block()
        }
    }
}

// ---- AppLogo paths (108x108 viewport matching AppLogo.tsx & ic_logo.xml) ----
private val AppLogoLeftPagePath by lazy {
    parseSvgPath(
        "M54,34 C46,29 36,27 24,29 L24,73 C36,71 46,73 54,78 Z M35,44.5 L48,51.5 L35,58.5 Z",
        evenOdd = true,
    )
}
private val AppLogoRightPagePath by lazy {
    parseSvgPath("M54,34 C62,29 72,27 84,29 L84,73 C72,71 62,73 54,78")
}
private val AppLogoWavePath by lazy {
    parseSvgPath("M60,52 L63.5,52 L66.5,42 L70,61 L73.5,46 L76.5,54 L80,54")
}

@Composable
fun AppLogo(
    modifier: Modifier = Modifier,
    tint: Color = MiuixTheme.colorScheme.onPrimaryContainer,
) {
    Canvas(modifier = modifier.defaultCanvasSize(28.dp)) {
        drawInViewport(108f, 108f) {
            translate(left = 0f, top = 1.5f) {
                scale(scaleX = 1.55f, scaleY = 1.55f, pivot = Offset(54f, 54f)) {
                    drawPath(AppLogoLeftPagePath, color = tint)
                    drawPath(
                        AppLogoRightPagePath,
                        color = tint,
                        style = Stroke(width = 4.6f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                    drawPath(
                        AppLogoWavePath,
                        color = tint,
                        style = Stroke(width = 3.2f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                }
            }
        }
    }
}

// ---- Google G Logo (48x48 viewport matching GoogleSignInButton.tsx) ----
private val GoogleRedPath by lazy {
    parseSvgPath("M24 9.5c3.54 0 6.71 1.22 9.21 3.6l6.85-6.85C35.9 2.38 30.47 0 24 0 14.62 0 6.51 5.38 2.56 13.22l7.98 6.19C12.43 13.72 17.74 9.5 24 9.5z")
}
private val GoogleBluePath by lazy {
    parseSvgPath("M46.98 24.55c0-1.57-.15-3.09-.38-4.55H24v9.02h12.94c-.58 2.96-2.26 5.48-4.78 7.18l7.73 6c4.51-4.18 7.09-10.36 7.09-17.65z")
}
private val GoogleYellowPath by lazy {
    parseSvgPath("M10.53 28.59c-.48-1.45-.76-2.99-.76-4.59s.27-3.14.76-4.59l-7.98-6.19C.92 16.46 0 20.12 0 24c0 3.88.92 7.54 2.56 10.78l7.97-6.19z")
}
private val GoogleGreenPath by lazy {
    parseSvgPath("M24 48c6.48 0 11.93-2.13 15.89-5.81l-7.73-6c-2.15 1.45-4.92 2.3-8.16 2.3-6.26 0-11.57-4.22-13.47-9.91l-7.98 6.19C6.51 42.62 14.62 48 24 48z")
}

@Composable
fun GoogleGLogo(
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        drawInViewport(48f, 48f) {
            drawPath(GoogleRedPath, color = Color(0xFFEA4335))
            drawPath(GoogleBluePath, color = Color(0xFF4285F4))
            drawPath(GoogleYellowPath, color = Color(0xFFFBBC05))
            drawPath(GoogleGreenPath, color = Color(0xFF34A853))
        }
    }
}

// ---- Google Drive Logo (87.3 x 78 viewport matching GoogleSignInButton.tsx) ----
private val DrivePaths by lazy {
    listOf(
        Color(0xFF0066DA) to parseSvgPath("m6.6 66.85 3.85 6.65c.8 1.4 1.95 2.5 3.3 3.3l13.75-23.8h-27.5c0 1.55.4 3.1 1.2 4.5z"),
        Color(0xFF00AC47) to parseSvgPath("m43.65 25-13.75-23.8c-1.35.8-2.5 1.9-3.3 3.3l-25.4 44a9.06 9.06 0 0 0-1.2 4.5h27.5z"),
        Color(0xFFEA4335) to parseSvgPath("m73.55 76.8c1.35-.8 2.5-1.9 3.3-3.3l1.6-2.75 7.65-13.25c.8-1.4 1.2-2.95 1.2-4.5h-27.502l5.852 11.5z"),
        Color(0xFF00832D) to parseSvgPath("m43.65 25 13.75-23.8c-1.35-.8-2.9-1.2-4.5-1.2h-18.5c-1.6 0-3.15.45-4.5 1.2z"),
        Color(0xFF2684FC) to parseSvgPath("m59.8 53h-32.3l-13.75 23.8c1.35.8 2.9 1.2 4.5 1.2h50.8c1.6 0 3.15-.45 4.5-1.2z"),
        Color(0xFFFFBA00) to parseSvgPath("m73.4 26.5-12.7-22c-.8-1.4-1.95-2.5-3.3-3.3l-13.75 23.8 16.15 28h27.45c0-1.55-.4-3.1-1.2-4.5z"),
    )
}

@Composable
fun GoogleDriveLogo(
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        drawInViewport(87.3f, 78f) {
            DrivePaths.forEach { (color, path) ->
                drawPath(path, color = color)
            }
        }
    }
}

// ---- GoogleAvatar ----
private val GoogleAvatarPalette = listOf(
    Color(0xFF3B5F95),
    Color(0xFF1A73E8),
    Color(0xFF137333),
    Color(0xFF8E24AA),
    Color(0xFFC5221F),
    Color(0xFF007B83),
    Color(0xFFC2185B),
    Color(0xFF3949AB),
)

private val AvatarShouldersWatermarkPath by lazy {
    parseSvgPath("M12 58c2-11 10-18 20-18s18 7 20 18z")
}

private val WhitespaceRegex = Regex("\\s+")

private fun avatarInitials(name: String, email: String): String {
    val source = name.trim().ifBlank { email.substringBefore('@').trim() }
    if (source.isEmpty()) return "G"
    val parts = source.split(WhitespaceRegex).filter { it.isNotEmpty() }
    return when {
        parts.isEmpty() -> "G"
        parts.size == 1 -> parts[0].take(2).uppercase()
        else -> "${parts[parts.size - 2].first()}${parts.last().first()}".uppercase()
    }
}

@Composable
fun GoogleAvatar(
    name: String,
    email: String,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier,
    photoUrl: String = "",
    showGoogleBadge: Boolean = false,
    badgeBorderColor: Color = MiuixTheme.colorScheme.surfaceVariant,
) {
    val cs = MiuixTheme.colorScheme
    val seed = email.trim().ifBlank { name.trim() }
    val bgColor = remember(seed, cs.primary) {
        if (seed.isEmpty() || (email.isBlank() && name.trim() == "Độc giả NovelBook")) {
            cs.primary
        } else {
            val hash = seed.sumOf { it.code }
            GoogleAvatarPalette[(hash and 0x7FFFFFFF) % GoogleAvatarPalette.size]
        }
    }
    val fgColor = Color.White
    val initials = remember(name, email) { avatarInitials(name, email) }
    val badgeSize = (size * 0.36f).coerceAtLeast(16.dp)

    Box(modifier = modifier.size(size)) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .clip(CircleShape)
                .background(bgColor),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val watermark = fgColor.copy(alpha = 0.20f)
                drawInViewport(64f, 64f) {
                    drawCircle(color = watermark, radius = 11f, center = Offset(32f, 23f))
                    drawPath(AvatarShouldersWatermarkPath, color = watermark)
                }
            }
            Text(
                text = initials,
                color = fgColor,
                fontSize = (size.value * 0.34f).coerceAtLeast(12f).sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp,
                maxLines = 1,
            )
            if (photoUrl.isNotBlank()) {
                val avatarCtx = androidx.compose.ui.platform.LocalContext.current
                val avatarReq = remember(avatarCtx, photoUrl) {
                    coil.request.ImageRequest.Builder(avatarCtx)
                        .data(photoUrl)
                        .size(256)
                        .precision(coil.size.Precision.INEXACT)
                        .allowHardware(true)
                        .crossfade(false)
                        .build()
                }
                AsyncImage(
                    model = avatarReq,
                    contentDescription = name.ifBlank { email },
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize(),
                )
            }
        }
        if (showGoogleBadge) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(badgeSize)
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(2.dp, badgeBorderColor, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                GoogleGLogo(size = badgeSize * 0.62f)
            }
        }
    }
}

@Composable
fun GoogleSignInButton(
    onClick: () -> Unit,
    isLoading: Boolean = false,
    label: String = "Tiếp tục với Google",
    modifier: Modifier = Modifier,
) {
    val isDark = MiuixTheme.colorScheme.surface.luminance() < 0.5f
    val containerColor = if (isDark) Color(0xFF131314) else Color.White
    val contentColor = if (isDark) Color(0xFFE3E3E3) else Color(0xFF1F1F1F)
    val borderColor = if (isDark) Color(0xFF8E918F) else Color(0xFF747775)

    MiuixSurface(
        onClick = onClick,
        enabled = !isLoading,
        shape = CircleShape,
        color = containerColor,
        contentColor = contentColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier.defaultMinSize(minHeight = 42.dp),
    ) {
        Row(
            modifier = Modifier.padding(PaddingValues(horizontal = 16.dp, vertical = 10.dp)),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (isLoading) {
                MiuixProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    colors = ProgressIndicatorDefaults.progressIndicatorColors(foregroundColor = contentColor),
                )
            } else {
                GoogleGLogo(size = 18.dp)
            }
            Spacer(Modifier.width(10.dp))
            MiuixText(
                text = if (isLoading) "Đang kết nối Google…" else label,
                style = MiuixTheme.textStyles.subtitle.copy(
                    fontWeight = FontWeight.Medium,
                    fontSize = 14.sp,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

// ---- SpeakerAvatar (48x48 viewport matching VoiceManagerPage.tsx) ----
private data class SpeakerPalette(
    val bg: Color,
    val shirt: Color,
    val hair: Color,
    val skin: Color,
)

private val SpeakerPalettes = listOf(
    SpeakerPalette(Color(0xFFE0E7FF), Color(0xFF64748B), Color(0xFF475569), Color(0xFFFCD5B5)),
    SpeakerPalette(Color(0xFFF3E8FF), Color(0xFF334155), Color(0xFF3B2F2F), Color(0xFFF5C6A5)),
    SpeakerPalette(Color(0xFFFCE7F3), Color(0xFFF472B6), Color(0xFF5C3A21), Color(0xFFD4956A)),
    SpeakerPalette(Color(0xFFFEF3C7), Color(0xFFA3B18A), Color(0xFF2D2A32), Color(0xFFF8D4B4)),
    SpeakerPalette(Color(0xFFDCFCE7), Color(0xFF4B5563), Color(0xFF1F2937), Color(0xFFC68B59)),
    SpeakerPalette(Color(0xFFE0F2FE), Color(0xFF94A3B8), Color(0xFF4A3728), Color(0xFFFDE0C8)),
)

private val SpeakerShirtPath by lazy {
    parseSvgPath("M10 44c2-8 7-12 14-12s12 4 14 12L38 48L10 48Z")
}
private val SpeakerFemaleHairBackPath by lazy {
    parseSvgPath("M13 22c0-7 5-12 11-12s11 5 11 12v11c-2 2-5 3-11 3s-9-1-11-3V22z")
}
private val SpeakerFemaleHairTopPath by lazy {
    parseSvgPath("M15 20c1-6 4.5-9 9-9s8 3 9 9c-2-2.5-5-3.5-9-3.5S17 17.5 15 20z")
}
private val SpeakerMaleHairTopPath by lazy {
    parseSvgPath("M15.5 20c0-6 3.5-9.5 8.5-9.5s8.5 3.5 8.5 9.5c-1.5-3-4.5-4.5-8.5-4.5s-7 1.5-8.5 4.5z")
}
private val SpeakerSmilePath by lazy {
    parseSvgPath("M21 25.5c1.5 1.8 4.5 1.8 6 0")
}

@Composable
fun SpeakerAvatar(
    name: String,
    gender: String,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier,
) {
    val palette = remember(name) {
        val hash = name.sumOf { it.code }
        SpeakerPalettes[(hash and 0x7FFFFFFF) % SpeakerPalettes.size]
    }
    val isFemale = remember(gender) {
        gender.trim().uppercase() in setOf("FEMALE", "NỮ", "NU", "F")
    }

    Canvas(
        modifier = modifier
            .size(size)
            .clip(CircleShape),
    ) {
        drawInViewport(48f, 48f) {
            // Pastel circle backdrop
            drawCircle(color = palette.bg, radius = 24f, center = Offset(24f, 24f))
            // Shoulders / shirt
            drawPath(SpeakerShirtPath, color = palette.shirt)
            // Long back hair for female voices
            if (isFemale) {
                drawPath(SpeakerFemaleHairBackPath, color = palette.hair)
            }
            // Neck
            drawRoundRect(
                color = palette.skin,
                topLeft = Offset(20.5f, 28f),
                size = Size(7f, 6f),
                cornerRadius = CornerRadius(3f),
            )
            // Face
            drawOval(
                color = palette.skin,
                topLeft = Offset(15.5f, 12.5f),
                size = Size(17f, 19f),
            )
            // Hair silhouette
            drawPath(
                if (isFemale) SpeakerFemaleHairTopPath else SpeakerMaleHairTopPath,
                color = palette.hair,
            )
            // Expressive eyes
            val eyeColor = Color(0xFF1F2937)
            drawCircle(color = eyeColor, radius = 1.1f, center = Offset(20.8f, 22f))
            drawCircle(color = eyeColor, radius = 1.1f, center = Offset(27.2f, 22f))
            // Crisp smile
            drawPath(
                SpeakerSmilePath,
                color = Color.White,
                style = Stroke(width = 1.6f, cap = StrokeCap.Round),
            )
        }
    }
}

// ---- SourceBadge (24x24 viewport matching SearchScreen.tsx) ----
private val SourceMeTruyenChuMainPath by lazy {
    parseSvgPath("M18 4H8a2 2 0 0 0-2 2v11a2 2 0 0 0 2 2h10a1 1 0 0 0 1-1V5a1 1 0 0 0-1-1Zm-1 13H8V6h9v11Z")
}
private val SourceMeTruyenChuBackPath by lazy {
    parseSvgPath("M5 7H4v11a2 2 0 0 0 2 2h11v-1H6a1 1 0 0 1-1-1V7Z")
}
private val SourceTruyenDichPath by lazy {
    parseSvgPath("M12 6.5c-2.2-1.4-5-1.5-7.5-.7-.6.2-1 .7-1 1.4v10.2c0 .9.9 1.6 1.8 1.3 2.2-.7 4.7-.6 6.7.6 2-.2 4.5-1.3 6.7-.6.9.3 1.8-.4 1.8-1.3V7.2c0-.7-.4-1.2-1-1.4-2.5-.8-5.3-.7-7.5.7Z")
}
private val SourceTruyenNetPaths by lazy {
    listOf(
        parseSvgPath("M6 5v10l9 4"),
        parseSvgPath("M10 4v9l8 3.5"),
        parseSvgPath("M14 4v7l5 2"),
    )
}

@Composable
fun SourceBadge(
    domain: String,
    label: String = "",
    size: Dp = 36.dp,
    modifier: Modifier = Modifier,
) {
    val cs = MiuixTheme.colorScheme
    val clean = remember(domain) {
        domain.trim()
            .removePrefix("https://")
            .removePrefix("http://")
            .removePrefix("www.")
            .substringBefore('/')
            .lowercase()
    }
    val initial = remember(clean, label) {
        (clean.firstOrNull() ?: label.trim().firstOrNull() ?: '?').uppercaseChar().toString()
    }
    val corner = (size.value * 0.305f).dp
    val shape = RoundedCornerShape(corner)

    val knownKind = when {
        clean.contains("metruyenchuvn") -> 1
        clean.contains("truyendich") -> 2
        clean.contains("truyennet") -> 3
        else -> 0
    }

    if (knownKind != 0) {
        Box(
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(cs.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.size(size * 0.58f)) {
                drawInViewport(24f, 24f) {
                    when (knownKind) {
                        1 -> {
                            drawPath(SourceMeTruyenChuMainPath, color = cs.primary)
                            drawPath(SourceMeTruyenChuBackPath, color = cs.primary)
                        }
                        2 -> {
                            drawPath(SourceTruyenDichPath, color = cs.primary)
                        }
                        3 -> {
                            val stroke = Stroke(width = 2.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                            SourceTruyenNetPaths.forEach { p ->
                                drawPath(p, color = cs.primary, style = stroke)
                            }
                        }
                    }
                }
            }
        }
    } else {
        // Double-ring initial monogram badge matching SearchScreen.tsx
        Box(
            modifier = modifier
                .size(size)
                .clip(shape)
                .border(1.75.dp, cs.primary, shape)
                .padding(2.5.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .border(1.5.dp, cs.primary, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = initial,
                    color = cs.primary,
                    fontSize = (size.value * 0.42f).coerceAtLeast(10f).sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    modifier = Modifier.wrapContentSize(unbounded = true),
                )
            }
        }
    }
}

// ---- WallpaperFrameIcon (24x24 viewport matching SettingsScreen.tsx) ----
private val WallpaperCornerPaths by lazy {
    listOf(
        parseSvgPath("M8 3H5a2 2 0 0 0-2 2v3"),
        parseSvgPath("M16 3h3a2 2 0 0 1 2 2v3"),
        parseSvgPath("M8 21H5a2 2 0 0 1-2-2v-3"),
        parseSvgPath("M16 21h3a2 2 0 0 0 2-2v-3"),
    )
}
private val WallpaperMountainPath by lazy {
    parseSvgPath("M7 17l4-4 2.5 2.5 2.5-3 2 4.5H7Z")
}

@Composable
fun WallpaperFrameIcon(
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
) {
    Canvas(modifier = modifier.defaultCanvasSize(22.dp)) {
        drawInViewport(24f, 24f) {
            val frameStroke = Stroke(width = 2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            WallpaperCornerPaths.forEach { corner ->
                drawPath(corner, color = tint, style = frameStroke)
            }
            drawCircle(color = tint, radius = 1.25f, center = Offset(9.5f, 9.5f))
            drawPath(WallpaperMountainPath, color = tint)
        }
    }
}
