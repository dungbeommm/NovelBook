package com.novel.book.app.presentation

import android.content.Intent
import android.content.Context
import androidx.core.net.toUri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.ui.res.painterResource
import com.novel.book.app.R
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import android.media.audiofx.AudioEffect
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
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
    val queue = music.queue.ifEmpty { listOfNotNull(music.current) }
    val current = queue.indexOfFirst { it.id == music.current?.id }
    val scope = rememberCoroutineScope()
    var confirm by remember { mutableStateOf(false) }
    PlayerBottomSheet("Hàng đợi · ${queue.size}", { music.queueVisible = false }) {
        val list = rememberLazyListState(current.coerceAtLeast(0))
        var draft by remember(queue) { mutableStateOf<List<Song>?>(null) }
        val reorder = rememberReorderableLazyListState(list) { from, to ->
            val rows = draft ?: queue
            val a = rows.indexOfFirst { it.id == from.key }
            val b = rows.indexOfFirst { it.id == to.key }
            if (a >= 0 && b >= 0) draft = rows.toMutableList().apply { add(b, removeAt(a)) }
        }
        Column(Modifier.navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Giữ và kéo để sắp xếp", Modifier.weight(1f), style = MiuixTheme.textStyles.footnote2)
                ReaderIconButton(enabled = current >= 0, onClick = {
                    scope.launch { list.animateScrollToItem(current.coerceAtLeast(0)) }
                }) { Icon(painterResource(R.drawable.music_locate), "Đến bài đang phát", Modifier.size(22.dp)) }
                ReaderIconButton(onClick = { confirm = true }) { Icon(ReaderIcons.Delete, "Xóa hàng đợi") }
            }
            PlayerSheetCard {
                LazyColumn(Modifier.heightIn(max = 480.dp), state = list, userScrollEnabled = !reorder.isAnyItemDragging) {
                    itemsIndexed(draft ?: queue, key = { _, item -> item.id }) { index, item ->
                        ReorderableItem(reorder, key = item.id) { dragging ->
                            val selected = item.id == music.current?.id
                            val target = nextQueueIndex(index, current, queue.size)
                            val highlight = if (selected) Modifier.readerCardMaterial(MiuixTheme.colorScheme.surfaceContainerHigh, 16.dp) else Modifier
                            ReaderBasicComponent(
                                modifier = Modifier.then(highlight).longPressDraggableHandle(onDragStopped = {
                                    val rows = draft
                                    if (rows != null && music.queue == queue) {
                                        music.moveInQueue(queue.indexOf(item), rows.indexOf(item))
                                    }
                                    draft = null
                                }),
                                holdDownState = dragging || selected,
                                insideMargin = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                title = item.title, summary = item.artist,
                                startAction = { AlbumArt(item, Modifier.padding(end = 10.dp).size(42.dp)) },
                                endActions = {
                                    AnimatedVisibility(target != null && draft == null) {
                                        ReaderIconButton(onClick = { target?.let { music.moveInQueue(index, it) } }) {
                                            val icon = if (index < current) R.drawable.melox_queue_play_next_end
                                                else R.drawable.melox_queue_play_next_start
                                            Icon(painterResource(icon), "Đưa lên phát tiếp", Modifier.size(24.dp))
                                        }
                                    }
                                    ReaderIconButton(onClick = { music.removeQueued(item) }) {
                                        Icon(ReaderIcons.Remove2, "Bỏ khỏi hàng đợi", Modifier.size(20.dp))
                                    }
                                },
                                onClick = {
                                    music.jumpTo(item)
                                    music.queueVisible = false
                                },
                            )
                        }
                    }
                }
            }
        }
    }
    if (confirm) ReaderDialog(true, "Xóa hàng đợi?", { confirm = false },
        summary = "Nhạc sẽ dừng. Các tệp vẫn còn trên thiết bị.") {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ReaderTextButton("Hủy", { confirm = false }, Modifier.weight(1f))
            ReaderTextButton("Xóa hàng đợi", { confirm = false; music.clearQueue() }, Modifier.weight(1f))
        }
    }
}

@Composable
internal fun MusicSheets(
    music: LocalMusic, song: Song, pick: () -> Unit, chooseFolder: () -> Unit, restore: () -> Unit,
) {
    if (music.pane.isEmpty()) return
    fun dismiss() { music.pane = "" }
    PlayerBottomSheet(music.pane, ::dismiss) {
        key(music.pane) {
            if (music.pane == "Hẹn giờ") {
                SleepTimerCardContent(music.countdown, music::sleep)
            } else PlayerSheetColumn {
                when (music.pane) {
                    "Âm thanh" -> {
                        PlayerSheetCard {
                            ReaderBasicComponent(title = "Tốc độ phát · ${music.speed}×",
                                endActions = {
                                    ReaderIconButton(onClick = { music.changeSpeed(1f) }) {
                                        Icon(ReaderIcons.Reset, "Đặt lại tốc độ")
                                    }
                                }, bottomAction = {
                                    HapticSlider(music.speed, { music.changeSpeed((it * 20).roundToInt() / 20f, false) },
                                        Modifier.fillMaxWidth(), valueRange = .5f..2f, steps = 29,
                                        onValueChangeFinished = { music.changeSpeed(music.speed) })
                                })
                        }
                        MusicSystemEffects(music)
                    }
                    "Lời bài hát" -> {
                        SettingsSubHeader("Hiển thị")
                        PlayerSheetCard {
                            SwitchPreference(title = "Ẩn các nút trên trang lời bài hát",
                                checked = music.hideControlsOnLyrics, onCheckedChange = music::hideLyricControls)
                            SwitchPreference(title = "Hiện lời bên dưới ảnh bìa",
                                checked = music.showArtworkLyrics, onCheckedChange = music::showLyricsUnderCover)
                        }
                        PlayerSheetCard {
                            ReaderDropdownPreference(title = "Căn lời bài hát",
                                items = listOf("Tự động", "Trái", "Giữa", "Phải"), selectedIndex = music.lyricAlign,
                                onSelectedIndexChange = { music.changeLyricStyle(align = it) })
                            SwitchPreference(title = "Hiện phiên âm có trong TTML", checked = music.showReadings,
                                onCheckedChange = { music.lyricOptions(readings = it) })
                            SwitchPreference(title = "Làm mờ dòng ở xa", checked = music.lyricBlur,
                                onCheckedChange = { music.changeLyricStyle(blur = it) })
                            ReaderDropdownPreference(title = "Hiệu ứng từng từ",
                                items = listOf("Dòng có mốc từng từ", "Mở rộng cho cả bài", "Luôn bật", "Tắt"),
                                selectedIndex = music.wordMode,
                                onSelectedIndexChange = { music.changeLyricStyle(motion = it) })
                            SwitchPreference(title = "Hiện lời trên trình phát thu nhỏ", checked = music.miniLyrics,
                                onCheckedChange = { music.lyricOptions(mini = it) })
                        }
                        SettingsSubHeader("Cỡ chữ và đồng bộ")
                        PlayerSheetCard {
                            ReaderDropdownPreference(title = "Độ đậm chữ",
                                items = listOf("Thường", "Vừa", "Đậm vừa", "Đậm"),
                                selectedIndex = music.lyricWeight / 100 - 4,
                                onSelectedIndexChange = { music.lyricOptions(weight = 400 + it * 100) })
                            ReaderBasicComponent(title = "Cỡ chữ · ${music.lyricSize}", bottomAction = {
                                HapticSlider(music.lyricSize.toFloat(), { music.resizeLyrics(it.roundToInt()) },
                                    Modifier.fillMaxWidth(), valueRange = 16f..38f, steps = 21)
                            })
                            if (music.showArtworkLyrics) ReaderBasicComponent(title = "Cỡ lời dưới bìa · ${music.previewSize}", bottomAction = {
                                HapticSlider(music.previewSize.toFloat(), { music.lyricOptions(preview = it.roundToInt()) },
                                    Modifier.fillMaxWidth(), valueRange = 12f..24f, steps = 11)
                            })
                            ReaderBasicComponent(title = "Độ trễ · ${music.lyricDelay} ms", bottomAction = {
                                HapticSlider(music.lyricDelay.toFloat(), { music.lyricDelay = (it / 100).roundToInt() * 100 },
                                    Modifier.fillMaxWidth(), valueRange = -5000f..5000f, steps = 99,
                                    onValueChangeFinished = { music.saveDelay(song) })
                            })
                        }
                        SettingsSubHeader("Nguồn lời bài hát")
                        PlayerSheetCard {
                            SwitchPreference(title = "Ưu tiên thư mục lời thay vì lời nhúng", checked = music.preferFolder,
                                onCheckedChange = { music.lyricOptions(folder = it) })
                            SwitchPreference(title = "Ưu tiên TTML thay vì LRC", checked = music.preferTtml,
                                onCheckedChange = { music.lyricOptions(ttml = it) })
                            ReaderBasicComponent(title = "Chọn tệp lời", summary = "LRC, TTML, SRT, VTT hoặc TXT",
                                onClick = { dismiss(); pick() })
                            ReaderBasicComponent(title = "Chọn thư mục lời tự động",
                                summary = "Tìm tệp cùng tên với bài hát trong thư mục được cấp quyền",
                                onClick = { dismiss(); chooseFolder() })
                            ReaderBasicComponent(title = "Dùng lại lời tự động",
                                summary = "Bỏ bản lời nhập thủ công của bài này", onClick = { restore(); dismiss() })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MusicSystemEffects(music: LocalMusic) {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {}
    val miSound = remember(context) {
        Intent().setClassName("com.miui.misound", "com.miui.misound.HeadsetSettingsActivity")
            .takeIf { intent -> intent.resolveActivityInfo(context.packageManager, 0)?.let { it.enabled && it.exported } == true }
    }
    fun open(intent: Intent) {
        try {
            launcher.launch(intent)
        } catch (_: android.content.ActivityNotFoundException) {
            music.error = "Máy không có bộ chỉnh âm hệ thống"
        } catch (_: SecurityException) {
            music.error = "Máy không cho mở bộ chỉnh âm"
        }
    }
    PlayerSheetCard {
        ReaderArrowPreference(title = "Bộ chỉnh âm hệ thống", onClick = {
            open(Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL).apply {
                putExtra(AudioEffect.EXTRA_PACKAGE_NAME, context.packageName)
                putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
                val session = LocalMusicService.activeAudioSession
                if (session > 0) putExtra(AudioEffect.EXTRA_AUDIO_SESSION, session)
            })
        })
        if (miSound != null) ReaderArrowPreference(title = "Mi Sound", onClick = { open(miSound) })
    }
}
