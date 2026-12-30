package com.novel.book.app.presentation

import android.content.Intent
import android.content.Context
import androidx.core.net.toUri
import android.media.audiofx.Equalizer
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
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
import com.novel.book.app.presentation.screens.SettingsSubHeader
import top.yukonga.miuix.kmp.preference.SwitchPreference

internal fun shareMusic(context: Context, music: LocalMusic, song: Song) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "audio/*"
        putExtra(Intent.EXTRA_STREAM, song.id.toUri())
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching { context.startActivity(Intent.createChooser(intent, song.title)) }
        .onFailure { music.error = "Không chia sẻ được tệp này" }
}

@Composable
internal fun MusicQueueSheet(music: LocalMusic) {
    val song = music.current
    val queue = music.queue.ifEmpty { listOfNotNull(song) }
    PlayerBottomSheet("Hàng đợi", { music.queueVisible = false }) {
        val list = rememberLazyListState(queue.indexOfFirst { it.id == song?.id }.coerceAtLeast(0))
        PlayerSheetCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
            LazyColumn(Modifier.heightIn(max = 480.dp), state = list) {
                itemsIndexed(queue, key = { _, item -> item.id }) { _, item ->
                    var rowHeight by remember { mutableIntStateOf(1) }
                    ReaderBasicComponent(modifier = Modifier.onSizeChanged { rowHeight = it.height.coerceAtLeast(1) },
                        title = item.title,
                        summary = if (item.id == song?.id) "Đang chọn · " + item.artist else item.artist,
                        startAction = { AlbumArt(item, Modifier.padding(end = 10.dp).size(42.dp)) },
                        endActions = {
                            if (queue.size > 1) Box(Modifier.size(44.dp).pointerInput(item.id) {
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
                                Icon(ReaderIcons.DrawerListHandle, "Giữ và kéo để đổi thứ tự")
                            }
                        }, onClick = {
                            music.play(item, queue, open = false)
                            music.queueVisible = false
                        })
                }
            }
        }
    }
}

@Composable
internal fun MusicSheets(
    music: LocalMusic, song: Song, pick: () -> Unit, chooseFolder: () -> Unit, restore: () -> Unit,
) {
    if (music.pane.isEmpty()) return
    val context = LocalContext.current
    fun dismiss() { music.pane = "" }
    PlayerBottomSheet(music.pane, ::dismiss) {
        key(music.pane) {
            PlayerSheetColumn {
                when (music.pane) {
                    "Hẹn giờ" -> {
                        SettingsSubHeader("Thời điểm dừng nghe")
                        PlayerSheetCard {
                            val minutes = listOf(0, 15, 30, 45, 60, 90)
                            ReaderDropdownPreference(
                                title = "Dừng phát sau",
                                items = minutes.map { if (it == 0) "Không hẹn giờ" else "$it phút" },
                                selectedIndex = minutes.indexOf(music.timerMinutes),
                                onSelectedIndexChange = { music.sleep(minutes[it]) },
                            )
                        }
                    }
                    "Equalizer" -> MusicEqualizer(LocalMusicService.equalizer) {
                        music.error = "Thiết bị không cho chỉnh Equalizer"
                    }
                    "Lời bài hát" -> {
                        SettingsSubHeader("Hiển thị và đồng bộ")
                        PlayerSheetCard {
                            ReaderBasicComponent(title = "Cỡ chữ · ${music.lyricSize}", bottomAction = {
                                HapticSlider(music.lyricSize.toFloat(), { music.resizeLyrics(it.roundToInt()) },
                                    Modifier.fillMaxWidth(), valueRange = 16f..38f, steps = 21)
                            })
                            ReaderBasicComponent(title = "Độ trễ · ${music.lyricDelay} ms", bottomAction = {
                                HapticSlider(music.lyricDelay.toFloat(), { music.lyricDelay = (it / 100).roundToInt() * 100 },
                                    Modifier.fillMaxWidth(), valueRange = -5000f..5000f, steps = 99,
                                    onValueChangeFinished = { music.saveDelay(song) })
                            })
                        }
                        SettingsSubHeader("Nguồn lời bài hát")
                        PlayerSheetCard {
                            ReaderBasicComponent(title = "Chọn tệp lời", summary = "LRC, TTML, SRT, VTT hoặc TXT",
                                onClick = { dismiss(); pick() })
                            ReaderBasicComponent(title = "Chọn thư mục lời tự động",
                                summary = "Tìm tệp cùng tên với bài hát trong thư mục được cấp quyền",
                                onClick = { dismiss(); chooseFolder() })
                            ReaderBasicComponent(title = "Dùng lại lời tự động",
                                summary = "Bỏ bản lời nhập thủ công của bài này", onClick = { restore(); dismiss() })
                        }
                    }
                    "Tùy chọn" -> {
                        PlayerSheetCard {
                            ReaderBasicComponent(title = song.title, summary = song.artist,
                                startAction = { AlbumArt(song, Modifier.padding(end = 12.dp).size(52.dp)) })
                            ReaderBasicComponent(title = "Thông tin tệp", summary = listOfNotNull(song.filename,
                                song.album, musicTime(song.duration),
                                song.bitrate.takeIf { it > 0 }?.let { "${it / 1000} kbps" },
                                song.sizeBytes.takeIf { it > 0 }?.let { android.text.format.Formatter.formatFileSize(context, it) }
                            ).joinToString(" · "))
                        }
                        PlayerSheetCard {
                            ReaderArrowPreference(title = "Lời bài hát", onClick = { music.pane = "Lời bài hát" })
                            ReaderBasicComponent(title = "Chia sẻ", onClick = { shareMusic(context, music, song) })
                        }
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
        PlayerSheetCard {
            ReaderBasicComponent(title = "Bộ cân bằng chưa khả dụng", summary = "Hãy phát nhạc trên thiết bị hỗ trợ Equalizer.")
        }
        return
    }
    var enabled by remember(effect) { mutableStateOf(runCatching { effect.enabled }.getOrDefault(false)) }
    PlayerSheetCard {
        SwitchPreference(title = "Bật Equalizer", checked = enabled, onCheckedChange = {
            try { effect.enabled = it; enabled = effect.enabled } catch (_: RuntimeException) { onError() }
        })
    }
    val range = remember(effect) { runCatching { effect.bandLevelRange }.getOrNull() } ?: return
    SettingsSubHeader("Dải tần")
    PlayerSheetCard {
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
}
