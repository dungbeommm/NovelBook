package com.novel.book.app.presentation.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.novel.book.app.R
import com.novel.book.app.presentation.motion.Motion
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.ProgressIndicatorDefaults

@Composable
internal fun ReaderPlayPauseButton(
    playing: Boolean,
    buffering: Boolean,
    smooth: Boolean,
    size: Dp,
    iconSize: Dp,
    tint: Color,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    TransportButton(size, smooth, enabled = enabled, onClick = onClick) {
        ReaderPlayPauseIcon(playing, buffering, smooth, iconSize, tint, describeAction = true)
    }
}

@Composable
internal fun ReaderPlayPauseIcon(
    playing: Boolean,
    buffering: Boolean,
    smooth: Boolean,
    iconSize: Dp,
    tint: Color,
    describeAction: Boolean = false,
) {
    if (buffering) {
        CircularProgressIndicator(
            modifier = Modifier.size((iconSize * 0.75f).coerceAtMost(28.dp)),
            strokeWidth = 2.dp,
            colors = ProgressIndicatorDefaults.progressIndicatorColors(foregroundColor = tint),
        )
    } else {
        AnimatedContent(
            targetState = playing,
            transitionSpec = { Motion.playPauseIconTransition(smooth) },
            label = "playerPlayPause",
        ) { isPlaying ->
            Icon(
                painterResource(if (isPlaying) R.drawable.melox_player_pause else R.drawable.melox_player_play),
                if (describeAction) if (isPlaying) "Tạm dừng" else "Phát" else null,
                tint = tint,
                modifier = Modifier.size(iconSize),
            )
        }
    }
}

@Composable
internal fun ReaderChapterSkipIcon(
    previous: Boolean,
    size: Dp,
    tint: Color,
    contentDescription: String? = null,
) {
    val bar = if (previous) R.drawable.melox_player_previous_bar else R.drawable.melox_player_next_bar
    val triangle = if (previous) R.drawable.melox_player_previous_triangle else R.drawable.melox_player_next_triangle
    Box(Modifier.size(size)) {
        Icon(painterResource(bar), null, Modifier.fillMaxSize(), tint)
        Icon(painterResource(triangle), contentDescription, Modifier.fillMaxSize(), tint)
    }
}

@Composable
internal fun TransportButton(
    size: Dp,
    smooth: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (smooth && enabled && pressed) 0.94f else 1f,
        animationSpec = if (smooth) Motion.PressSpring else snap(),
        label = "playerTransportPress",
    )
    Box(
        Modifier.size(size).clip(CircleShape).clickable(
            interactionSource = interaction,
            indication = null,
            enabled = enabled,
            role = Role.Button,
            onClick = onClick,
        ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
            contentAlignment = Alignment.Center,
        ) {
            content()
        }
    }
}
