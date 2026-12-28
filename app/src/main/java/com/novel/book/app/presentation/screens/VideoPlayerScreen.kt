@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package com.novel.book.app.presentation.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.novel.book.app.presentation.PlayerViewModel
import com.novel.book.app.presentation.UiState
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Text

/**
 * Full-screen video episode player for `type: "video"` extensions.
 * The stream was already resolved by chap.js (servers) + track.js in the
 * engine; this screen only plays it and offers server / episode switching.
 */
@android.annotation.SuppressLint("UnsafeOptInUsageError")
@Composable
internal fun VideoPlayerScreen(vm: PlayerViewModel, ui: UiState) {
    val context = LocalContext.current
    val stream = ui.videoStream
    val story = ui.activeStory
    var error by remember(stream?.url) { mutableStateOf<String?>(null) }
    var buffering by remember(stream?.url) { mutableStateOf(true) }

    val player = remember(stream?.url, stream?.headers) {
        if (stream == null) null else {
            val dataSourceFactory = DefaultHttpDataSource.Factory()
                .setAllowCrossProtocolRedirects(true)
                .apply {
                    if (stream.headers.isNotEmpty()) {
                        setDefaultRequestProperties(stream.headers)
                    }
                    stream.headers.entries.firstOrNull {
                        it.key.equals("User-Agent", ignoreCase = true)
                    }?.let { setUserAgent(it.value) }
                }
            ExoPlayer.Builder(context)
                .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
                .build()
                .apply {
                    val mimeType = when {
                        stream.mimeType.contains("mpegURL", ignoreCase = true) -> MimeTypes.APPLICATION_M3U8
                        stream.mimeType.contains("mp4", ignoreCase = true) -> MimeTypes.VIDEO_MP4
                        else -> null
                    }
                    val item = MediaItem.Builder()
                        .setUri(stream.url)
                        .apply { if (mimeType != null) setMimeType(mimeType) }
                        .build()
                    setMediaItem(item)
                    playWhenReady = true
                    prepare()
                }
        }
    }

    DisposableEffect(player) {
        if (player == null) return@DisposableEffect onDispose { }
        val listener = object : Player.Listener {
            override fun onPlayerError(e: PlaybackException) {
                error = e.message ?: "Không phát được video"
                buffering = false
            }

            override fun onPlaybackStateChanged(state: Int) {
                buffering = state == Player.STATE_BUFFERING
                if (state == Player.STATE_READY) error = null
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, player) {
        if (player == null) return@DisposableEffect onDispose { }
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) player.pause()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Column(
        Modifier.fillMaxSize().background(Color.Black).statusBarsPadding(),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
            Text(
                text = story?.title.orEmpty().ifBlank { "Video" },
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = ui.chapterTitle.ifBlank { "Tập ${ui.chapterNumber}" },
                color = Color.White.copy(alpha = 0.75f),
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Box(
            Modifier.fillMaxWidth().weight(1f).background(Color.Black),
            contentAlignment = Alignment.Center,
        ) {
            if (player != null) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            this.player = player
                            useController = true
                            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                            keepScreenOn = true
                            setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                        }
                    },
                    update = { view -> if (view.player !== player) view.player = player },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            when {
                ui.isBuffering || (buffering && error == null) -> CircularProgressIndicator()
                error != null -> Column(
                    Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "Không phát được tập này",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = error.orEmpty(),
                        color = Color.White.copy(alpha = 0.75f),
                        fontSize = 13.sp,
                    )
                    if (ui.videoServers.size > 1) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Hãy thử đổi server bên dưới.",
                            color = Color.White.copy(alpha = 0.75f),
                            fontSize = 13.sp,
                        )
                    }
                }
                stream == null -> Text(
                    text = "Đang tải nguồn phát…",
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 15.sp,
                )
            }
        }

        if (ui.videoServers.size > 1) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ui.videoServers.forEach { server ->
                    val selected = stream?.serverTitle == server.title
                    Box(
                        Modifier.clip(RoundedCornerShape(16.dp))
                            .background(if (selected) Color(0xFF7C4DFF) else Color.White.copy(alpha = 0.14f))
                            .clickable { vm.selectVideoServer(server) }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Text(server.title, color = Color.White, fontSize = 14.sp)
                    }
                }
            }
        }

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "‹ Tập trước",
                color = Color.White,
                fontSize = 15.sp,
                modifier = Modifier.clickable { vm.prevChapter() }.padding(8.dp),
            )
            Text(
                text = "Đóng",
                color = Color.White.copy(alpha = 0.8f),
                fontSize = 15.sp,
                modifier = Modifier.clickable { vm.closePlayer() }.padding(8.dp),
            )
            Text(
                text = "Tập sau ›",
                color = Color.White,
                fontSize = 15.sp,
                modifier = Modifier.clickable { vm.nextChapter() }.padding(8.dp),
            )
        }
    }
}
