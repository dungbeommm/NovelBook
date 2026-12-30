package com.novel.book.app.presentation

import android.content.Intent
import android.net.Uri
import android.media.audiofx.Equalizer
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.novel.book.app.presentation.components.*
import com.novel.book.app.presentation.motion.HapticSlider
import top.yukonga.miuix.kmp.basic.Icon
import kotlin.math.roundToInt

@Composable
internal fun MusicSheets(
    music: LocalMusic, song: Song, pick: () -> Unit, chooseFolder: () -> Unit, restore: () -> Unit,
) {
    val context = LocalContext.current
    fun dismiss() { music.pane = "" }
    ReaderBottomSheet(show = music.pane.isNotEmpty(), title = music.pane, onDismissRequest = ::dismiss) {
        if (music.pane == "Hàng đợi") {
            val list = rememberLazyListState(music.queue.indexOf(song).coerceAtLeast(0))
            LazyColumn(Modifier.heightIn(max = 480.dp), state = list) {
                itemsIndexed(music.queue, key = { _, item -> item.id }) { _, item ->
                    var rowHeight by remember { mutableIntStateOf(1) }
                    ReaderBasicComponent(modifier = Modifier.onSizeChanged { rowHeight = it.height.coerceAtLeast(1) },
                        title = item.title,
                        summary = if (item.id == song.id) "Đang chọn · " + item.artist else item.artist,
                        startAction = { AlbumArt(item, Modifier.padding(end = 10.dp).size(42.dp)) },
                        endActions = {
                            Box(Modifier.size(44.dp).pointerInput(item.id) {
                                var distance = 0f
                                detectDragGesturesAfterLongPress(onDragStart = { distance = 0f }) { change, delta ->
                                    change.consume()
                                    distance += delta.y
                                    if (kotlin.math.abs(distance) >= rowHeight) {
                                        val from = music.queue.indexOfFirst { it.id == item.id }
                                        music.moveInQueue(from, from + if (distance > 0) 1 else -1)
                                        distance = 0f
                                    }
                                }
                            }, contentAlignment = Alignment.Center) {
                                Icon(ReaderIcons.ListView, "Giữ và kéo để đổi thứ tự")
                            }
                        }, onClick = { music.play(item, music.queue) })
                }
            }
        } else key(music.pane) {
            Column(Modifier.heightIn(max = 500.dp).verticalScroll(rememberScrollState())) {
                when (music.pane) {
                    "Hẹn giờ" -> listOf(0, 15, 30, 45, 60, 90).forEach { minutes ->
                        ReaderBasicComponent(title = if (minutes == 0) "Tắt hẹn giờ" else "$minutes phút",
                            summary = if (music.timerMinutes == minutes) "Đang chọn" else null,
                            onClick = { music.sleep(minutes); dismiss() })
                    }
                    "Equalizer" -> MusicEqualizer(LocalMusicService.equalizer) { music.error = "Thiết bị không cho chỉnh Equalizer" }
                    "Lời bài hát" -> {
                        ReaderBasicComponent(title = "Cỡ chữ · ${music.lyricSize}", bottomAction = {
                            HapticSlider(music.lyricSize.toFloat(), { music.resizeLyrics(it.roundToInt()) },
                                Modifier.fillMaxWidth(), valueRange = 16f..38f, steps = 21)
                        })
                        ReaderBasicComponent(title = "Độ trễ · ${music.lyricDelay} ms", bottomAction = {
                            HapticSlider(music.lyricDelay.toFloat(), { music.lyricDelay = (it / 100).roundToInt() * 100 },
                                Modifier.fillMaxWidth(), valueRange = -5000f..5000f, steps = 99,
                                onValueChangeFinished = { music.saveDelay(song) })
                        })
                        ReaderBasicComponent(title = "Chọn tệp lời", summary = "LRC, TTML, SRT, VTT hoặc TXT",
                            onClick = { dismiss(); pick() })
                        ReaderBasicComponent(title = "Chọn thư mục lời tự động",
                            summary = "Tìm tệp cùng tên với bài hát trong thư mục được cấp quyền",
                            onClick = { dismiss(); chooseFolder() })
                        ReaderBasicComponent(title = "Dùng lại lời tự động",
                            summary = "Bỏ bản lời nhập thủ công của bài này", onClick = { restore(); dismiss() })
                    }
                    "Tùy chọn" -> {
                        ReaderBasicComponent(title = song.title, summary = song.artist,
                            startAction = { AlbumArt(song, Modifier.padding(end = 12.dp).size(52.dp)) })
                        ReaderBasicComponent(title = if (song.id in music.favorites) "Bỏ yêu thích" else "Yêu thích",
                            onClick = { music.toggleSaved(song, true) })
                        ReaderBasicComponent(title = if (song.id in music.playlist) "Xóa khỏi Playlist" else "Thêm vào Playlist",
                            onClick = { music.toggleSaved(song, false) })
                        ReaderBasicComponent(title = "Lời bài hát", onClick = { music.pane = "Lời bài hát" })
                        ReaderBasicComponent(title = "Thông tin tệp", summary = listOfNotNull(song.filename,
                            song.album, musicTime(song.duration),
                            song.bitrate.takeIf { it > 0 }?.let { "${it / 1000} kbps" },
                            song.sizeBytes.takeIf { it > 0 }?.let { android.text.format.Formatter.formatFileSize(context, it) }
                        ).joinToString(" · "))
                        ReaderBasicComponent(title = "Chia sẻ", onClick = {
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "audio/*"
                                putExtra(Intent.EXTRA_STREAM, Uri.parse(song.id))
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            runCatching { context.startActivity(Intent.createChooser(intent, song.title)) }
                                .onFailure { music.error = "Không chia sẻ được tệp này" }
                        })
                    }
                }
            }
        }
    }
}

@Composable
private fun MusicEqualizer(effect: Equalizer?, onError: () -> Unit) {
    val bands = remember(effect) { runCatching { effect?.numberOfBands?.toInt() }.getOrNull() }
    if (effect == null || bands == null || bands <= 0) {
        ReaderBasicComponent(title = "Bộ cân bằng chưa khả dụng", summary = "Hãy phát nhạc trên thiết bị hỗ trợ Equalizer.")
        return
    }
    var enabled by remember(effect) { mutableStateOf(runCatching { effect.enabled }.getOrDefault(false)) }
    ReaderBasicComponent(title = if (enabled) "Tắt Equalizer" else "Bật Equalizer", onClick = {
        try { effect.enabled = !enabled; enabled = effect.enabled } catch (_: RuntimeException) { onError() }
    })
    val range = remember(effect) { runCatching { effect.bandLevelRange }.getOrNull() } ?: return
    repeat(bands) { i ->
        val band = i.toShort()
        val hz = remember(effect) { runCatching { effect.getCenterFreq(band) / 1000 }.getOrNull() }
        var level by remember(effect) { mutableFloatStateOf(runCatching { effect.getBandLevel(band).toFloat() }.getOrDefault(0f)) }
        ReaderBasicComponent(title = "$hz Hz · ${level.roundToInt() / 100f} dB", bottomAction = {
            HapticSlider(level, { value ->
                try { effect.setBandLevel(band, value.roundToInt().toShort()); level = value }
                catch (_: RuntimeException) { onError() }
            }, Modifier.fillMaxWidth(), enabled = enabled, valueRange = range[0].toFloat()..range[1].toFloat())
        })
    }
}
