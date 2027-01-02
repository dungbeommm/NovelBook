// Adapted from Melox PlayerFeatures.kt and PlaybackDevice.kt (GPL-3.0).
package com.novel.book.app.presentation

import androidx.compose.animation.*
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.foundation.MarqueeSpacing
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novel.book.app.presentation.melox.OutputKind
import com.novel.book.app.presentation.melox.playbackDevices
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.*
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.glass.GlassMotion
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported

private val OutputKind.icon get() = when (this) {
    OutputKind.PHONE -> MiuixIcons.Symbol.MyDevice
    OutputKind.FOLD -> MiuixIcons.Symbol.FoldingScreenMyDevice
    OutputKind.PAD -> MiuixIcons.Symbol.PadMyDevice
    OutputKind.HEADPHONES -> MiuixIcons.Symbol.BluetoothHeadphones
    OutputKind.SPEAKER -> MiuixIcons.Symbol.StereoSpeaker
    OutputKind.CAR -> MiuixIcons.Symbol.Car
    OutputKind.BLUETOOTH -> MiuixIcons.Symbol.BluetoothMediaDevice
    OutputKind.WIRED -> MiuixIcons.Symbol.Earphones
    OutputKind.USB -> MiuixIcons.Symbol.Usb
    OutputKind.HDMI -> MiuixIcons.Symbol.WiredHdmi
    OutputKind.CAST -> MiuixIcons.Symbol.ScreenCasting
    OutputKind.WIRED_HEADSET -> MiuixIcons.Symbol.EarphonesWithMicrophone
    OutputKind.SOUNDBAR -> MiuixIcons.Symbol.TvSoundbar
    OutputKind.TV -> MiuixIcons.Symbol.Tv
    OutputKind.COMPUTER -> MiuixIcons.Symbol.Computer
    OutputKind.EXTERNAL_PHONE -> MiuixIcons.Symbol.PhoneBackupRestore
    OutputKind.WATCH -> MiuixIcons.Symbol.XiaomiWatchRound
    OutputKind.BAND -> MiuixIcons.Symbol.XiaomiSmartBand
    OutputKind.GLASSES -> MiuixIcons.Symbol.Glasses
    OutputKind.GAME_CONSOLE -> MiuixIcons.Symbol.GameConsole
    OutputKind.HEARING_AID -> MiuixIcons.Symbol.HearingAid
    OutputKind.OTHER -> MiuixIcons.Symbol.XiaoAiMemory
}

private data class ProgressLabel(val mode: Int, val text: String, val output: OutputKind? = null)

@Composable
internal fun ProgressInfoLabel(music: LocalMusic, song: Song, modifier: Modifier) {
    val context = LocalContext.current.applicationContext
    val mode = music.option("info", 1)
    val playerActive = music.expanded
    if (!playerActive || mode == 0) {
        Spacer(modifier)
        return
    }
    val color = MiuixTheme.colorScheme.onSurfaceVariantSummary
    val label = when (mode) {
        1 -> {
            val device by remember(context) { playbackDevices(context) }.collectAsState(null)
            device?.let { ProgressLabel(mode, it.name ?: it.kind.fallback, it.kind) }
        }
        2 -> musicQualityLabel(song)?.takeIf { it.isNotBlank() }?.let { ProgressLabel(mode, it) }
        3 -> (song.filename.substringAfterLast('.', "").trim().ifEmpty { song.mime.substringAfter('/', "").trim() })
            .takeIf { it.isNotEmpty() }?.let { ProgressLabel(mode, it.uppercase(java.util.Locale.ROOT)) }
        4 -> musicMetadata(song)["Tốc độ bit"]?.let { ProgressLabel(mode, it) }
        else -> musicMetadata(song)["Tần số lấy mẫu"]?.let { ProgressLabel(mode, it) }
    }
    Box(modifier, contentAlignment = Alignment.Center) {
    AnimatedContent(
        targetState = label,
        transitionSpec = { (EnterTransition.None togetherWith ExitTransition.None).using(null) },
        contentAlignment = Alignment.Center,
        label = "progressInfo",
    ) { current ->
        if (current == null) return@AnimatedContent
        val progress = transition.animateFloat(
            transitionSpec = { tween(400) },
            label = "progressInfoVisibility",
        ) { if (it == EnterExitState.Visible) 1f else 0f }
        val style = MiuixTheme.textStyles.footnote1
        val iconSize = with(LocalDensity.current) { style.fontSize.toDp() * 1.15f }
        Row(
            modifier = Modifier.glassBarVisibilityMotion(progress).padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val quality = current.text.takeIf { current.mode == 2 }
            val text = current.text
            val labelColor = quality?.let { musicQualityColors(it)?.first } ?: color
            if (quality != null) {
                val symbol = if (quality == "RAW" || quality == "Hi-Res") MiuixIcons.Symbol.VideoEffects
                    else MiuixIcons.Symbol.MagicClone
                Icon(
                    imageVector = symbol.toImageVector(),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = labelColor,
                )
                Spacer(Modifier.width(2.dp))
            } else if (current.output != null) {
                Icon(
                    imageVector = current.output.icon.toImageVector(),
                    contentDescription = null,
                    modifier = Modifier.size(iconSize),
                    tint = color,
                )
                Spacer(Modifier.width(4.dp))
            }
            Text(
                text,
                modifier = Modifier.weight(1f, fill = false)
                    .progressInfoMarquee(playerActive && !transition.isRunning),
                color = labelColor,
                style = style,
                fontSize = if (quality != null) 12.sp else style.fontSize,
                fontWeight = if (quality != null) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Clip,
            )
        }
    }
    }
}

@Composable
private fun Modifier.glassBarVisibilityMotion(buttonProgress: State<Float>): Modifier {
    val supported = !com.novel.book.app.engine.RenderRecovery.restricted && isRuntimeShaderSupported()
    return Modifier.graphicsLayer {
        val progress = buttonProgress.value.coerceIn(0f, 1f)
        scaleX = GlassMotion.NAV_HIDE_SCALE + (1f - GlassMotion.NAV_HIDE_SCALE) * progress
        scaleY = scaleX
        alpha = progress
        val blur = ((1f - progress) * GlassMotion.NAV_HIDE_BLUR_DP).dp.toPx()
        renderEffect = if (supported && blur > .5f) BlurEffect(blur, blur, TileMode.Decal) else null
    }.then(this)
}

// Extend the fade outside the resting text so neither end loses a glyph.
private fun Modifier.progressInfoMarquee(enabled: Boolean): Modifier = this
    .layout { measurable, constraints ->
        val edge = 4.dp.roundToPx()
        val child = measurable.measure(constraints.copy(maxWidth = constraints.maxWidth + 2 * edge))
        layout((child.width - 2 * edge).coerceAtLeast(0), child.height) {
            child.place(-edge, 0)
        }
    }
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithCache {
        val fraction = (4.dp.toPx() / size.width.coerceAtLeast(1f)).coerceAtMost(.5f)
        val mask = Brush.horizontalGradient(
            0f to Color.Transparent, fraction to Color.Black,
            1f - fraction to Color.Black, 1f to Color.Transparent,
        )
        onDrawWithContent {
            drawContent()
            drawRect(mask, blendMode = BlendMode.DstIn)
        }
    }
    .basicMarquee(
        iterations = if (enabled) 1 else 0,
        spacing = MarqueeSpacing.fractionOfContainer(0.15f),
    )
    .padding(horizontal = 4.dp)
