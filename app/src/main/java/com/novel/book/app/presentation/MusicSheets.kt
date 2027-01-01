package com.novel.book.app.presentation

import android.content.Intent
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.layout.BottomSheetDefaults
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
    val list = rememberLazyListState(current.coerceAtLeast(0))
    var draft by remember(queue) { mutableStateOf<List<Song>?>(null) }
    val displayed = draft ?: queue
    val position = displayed.indexOfFirst { it.id == music.current?.id }
    val close = { music.queueVisible = false }
    val glass = useMiuixGlass()
    val header: @Composable () -> Unit = {
        Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
            val dismissIcon: @Composable () -> Unit = { Icon(ReaderIcons.Close1, "Đóng", Modifier.size(28.dp)) }
            if (glass) GlassIconButton(onClick = close, content = dismissIcon)
            else ReaderIconButton(onClick = close, content = dismissIcon)
            Column(Modifier.align(Alignment.Center).padding(horizontal = 86.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Hàng đợi", style = MiuixTheme.textStyles.title4, fontWeight = FontWeight.Medium, maxLines = 1)
                Text("${position + 1} / ${queue.size}", style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            }
            Row(Modifier.align(Alignment.TopEnd), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val locate: () -> Unit = {
                    if (position >= 0) scope.launch {
                        list.animateScrollToItem(position, -list.layoutInfo.viewportSize.height / 3)
                    }
                }
                val locateIcon: @Composable () -> Unit = {
                    Icon(painterResource(R.drawable.music_locate), "Đến bài đang phát", Modifier.size(28.dp))
                }
                val clearIcon: @Composable () -> Unit = { Icon(ReaderIcons.Delete, "Xóa hàng đợi", Modifier.size(28.dp)) }
                if (glass && position >= 0) GlassIconButton(onClick = locate, content = locateIcon)
                else ReaderIconButton(onClick = locate, enabled = position >= 0, content = locateIcon)
                if (glass && queue.isNotEmpty()) GlassIconButton(onClick = { confirm = true }, content = clearIcon)
                else ReaderIconButton(onClick = { confirm = true }, enabled = queue.isNotEmpty(), content = clearIcon)
            }
        }
    }
    val content: @Composable (PaddingValues) -> Unit = { padding ->
        val reorder = rememberReorderableLazyListState(list, scrollThresholdPadding = padding) { from, to ->
            val rows = draft ?: queue
            val a = rows.indexOfFirst { it.id == from.key }
            val b = rows.indexOfFirst { it.id == to.key }
            if (a >= 0 && b >= 0) draft = rows.toMutableList().apply { add(b, removeAt(a)) }
        }
        val bottom = with(LocalDensity.current) { WindowInsets.navigationBars.getBottom(this).toDp() }
        LazyColumn(Modifier.fillMaxWidth(), state = list, userScrollEnabled = !reorder.isAnyItemDragging,
            contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = bottom + 12.dp)) {
            itemsIndexed(draft ?: queue, key = { _, item -> item.id }) { index, item ->
                ReorderableItem(reorder, key = item.id) { dragging ->
                    val selected = item.id == music.current?.id
                    val target = nextQueueIndex(index, current, queue.size)
                    ReaderBasicComponent(
                        modifier = Modifier.heightIn(min = 64.dp).longPressDraggableHandle(onDragStopped = {
                            val rows = draft
                            if (rows != null && music.queue == queue) {
                                music.moveInQueue(queue.indexOf(item), rows.indexOf(item))
                            }
                            draft = null
                        }),
                        holdDownState = dragging || selected,
                        insideMargin = PaddingValues(start = 16.dp, top = 8.dp, end = 12.dp, bottom = 8.dp),
                        title = item.title, summary = item.artist,
                        startAction = { AlbumArt(item, Modifier.padding(end = 4.dp).size(48.dp)) },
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
    if (glass) {
        GlassBottomSheet(
            show = true, onDismissRequest = close, backdrop = LocalOverlayBackdrop.current,
            containerColor = readerSheetBackground(), insideMargin = DpSize.Zero,
            sheetMaxWidth = if (useReaderWideLayout()) 760.dp else BottomSheetDefaults.maxWidth,
            defaultWindowInsetsPadding = false, headerBottomContent = header,
            progressiveBlur = true, renderInRootScaffold = true,
            scrollOffset = { if (list.firstVisibleItemIndex > 0) Float.MAX_VALUE else list.firstVisibleItemScrollOffset.toFloat() },
            content = content,
        )
    } else {
        ReaderBottomSheet(show = true, onDismissRequest = close, insideMargin = DpSize.Zero,
            defaultWindowInsetsPadding = false) { Column { header(); content(PaddingValues(0.dp)) } }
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
    if (music.pane == "Thứ tự ưu tiên lời") {
        LyricPrioritySheet(music) { music.pane = "Lời bài hát" }
        return
    }
    PlayerBottomSheet(music.pane, ::dismiss) {
        key(music.pane) {
            if (music.pane == "Hẹn giờ") {
                SleepTimerCardContent(music.countdown, music::sleep)
            } else PlayerSheetColumn {
                when (music.pane) {
                    "Âm thanh" -> {
                        PlayerSheetCard {
                            PreciseSliderPreference(
                                title = "Âm lượng",
                                value = music.volume * 100f,
                                defaultValue = 100f,
                                inputUnit = "%",
                                valueText = { "${it.roundToInt()}%" },
                                valueRange = 0f..100f,
                                onValueChange = { music.changeVolume(it / 100f) },
                                sliderHeight = if (useReaderWideLayout()) 20.dp else 24.dp,
                                startAction = { Icon(ReaderIcons.VolumeHigh, null, Modifier.size(20.dp)) },
                            )
                        }
                        PlayerSheetCard {
                            PreciseSliderPreference(
                                title = "Tốc độ phát", value = music.speed, defaultValue = 1f,
                                valueRange = .5f..2f, steps = 14, decimalPlaces = 1, inputUnit = "×",
                                valueText = { "${(it * 10).roundToInt() / 10f}×" },
                                startAction = { Icon(ReaderIcons.PlaybackSpeedFill, null, Modifier.size(20.dp)) },
                                onValueChange = { music.changeSpeed((it * 10).roundToInt() / 10f) },
                            )
                        }
                        MusicSystemEffects(music)
                    }
                    "Lời bài hát" -> {
                        SettingsSubHeader("Hiển thị")
                        PlayerSheetCard {
                            SwitchPreference(title = "Căn trái tiêu đề trình phát", checked = music.optionEnabled("left"),
                                onCheckedChange = { music.setOption("left", if (it) 1 else 0) })
                            SwitchPreference(title = "Căn giữa lời bài hát", checked = music.lyricAlign == 2,
                                onCheckedChange = { music.changeLyricStyle(align = if (it) 2 else 0) })
                            PreciseSliderPreference(title = "Cỡ chữ", value = music.lyricSize.toFloat(), defaultValue = 24f,
                                valueRange = 16f..48f, steps = 31, inputUnit = "sp", valueText = { "${it.roundToInt()} sp" },
                                onValueChange = { music.resizeLyrics(it.roundToInt()) })
                            PreciseSliderPreference(title = "Độ đậm chữ", value = music.lyricWeight.toFloat(), defaultValue = 400f,
                                valueRange = 100f..900f, steps = 7, inputUnit = "", valueText = { it.roundToInt().toString() },
                                onValueChange = { music.lyricOptions(weight = (it / 100).roundToInt() * 100) })
                            SwitchPreference(title = "Làm mờ lời bài hát", checked = music.lyricBlur,
                                onCheckedChange = { music.changeLyricStyle(blur = it) })
                            ReaderDropdownPreference(title = "Hiệu ứng từng chữ",
                                items = listOf("Dòng có mốc từng từ", "Mở rộng cho cả bài", "Luôn bật", "Tắt"),
                                selectedIndex = music.wordMode, onSelectedIndexChange = { music.changeLyricStyle(motion = it) })
                            if (music.wordMode != 3) SwitchPreference(title = "Chuyển dòng sớm", checked = music.advanceLyrics,
                                onCheckedChange = { music.setOption("early", if (it) 1 else 0) })
                            SwitchPreference(title = "Ẩn nút điều khiển trên trang lời bài hát",
                                checked = music.hideControlsOnLyrics, onCheckedChange = music::hideLyricControls)
                            SwitchPreference(title = "Hiện lời dưới bìa",
                                checked = music.showArtworkLyrics, onCheckedChange = music::showLyricsUnderCover)
                            if (music.showArtworkLyrics) PreciseSliderPreference(
                                title = "Cỡ lời dưới bìa", value = music.previewSize.toFloat(), defaultValue = 16f,
                                valueRange = 12f..24f, steps = 11, inputUnit = "sp", valueText = { "${it.roundToInt()} sp" },
                                onValueChange = { music.lyricOptions(preview = it.roundToInt()) })
                            SwitchPreference(title = "Hiện lời trên trình phát thu nhỏ", checked = music.miniLyrics,
                                onCheckedChange = { music.lyricOptions(mini = it) })
                        }
                        SettingsSubHeader("Bản dịch và phiên âm")
                        PlayerSheetCard {
                            SwitchPreference(title = "Hiện bản dịch", checked = music.translations,
                                onCheckedChange = { music.setOption("translation", if (it) 1 else 0) })
                            if (music.translations) ReaderDropdownPreference(title = "Ngôn ngữ bản dịch",
                                items = listOf("Tự động", "Tất cả", "Tiếng Trung", "Tiếng Anh"), selectedIndex = music.option("language"),
                                onSelectedIndexChange = { music.setOption("language", it) })
                            SwitchPreference(title = "Hiện phiên âm", checked = music.showReadings,
                                onCheckedChange = { music.lyricOptions(readings = it) })
                            if (music.showReadings) {
                                SwitchPreference(title = "Tự động tạo cách đọc", checked = music.optionEnabled("autoReading", true),
                                    onCheckedChange = { music.setOption("autoReading", if (it) 1 else 0) })
                                if (music.optionEnabled("autoReading", true)) ReaderDropdownPreference(title = "Cách đọc tiếng Nhật",
                                    items = listOf("Romaji", "Romaji cho chữ Hán", "Furigana"), selectedIndex = music.option("reading"),
                                    onSelectedIndexChange = { music.setOption("reading", it) })
                            }
                        }
                        SettingsSubHeader("Đồng bộ")
                        PlayerSheetCard {
                            PreciseSliderPreference(
                                title = "Độ trễ", value = music.lyricDelay.toFloat(), defaultValue = 0f,
                                valueRange = -5000f..5000f, steps = 99, inputUnit = "ms",
                                valueText = { "${it.roundToInt()} ms" },
                                onValueChange = { music.lyricDelay = (it / 100).roundToInt() * 100 },
                                onValueChangeFinished = { music.saveDelay(song) },
                            )
                        }
                        SettingsSubHeader("Nguồn lời bài hát")
                        PlayerSheetCard {
                            val order = music.lyricOrder
                            val labels = listOf("Lời nhúng", "LRC / SPL", "TTML", "Định dạng khác")
                            ReaderBasicComponent(title = "Thứ tự ưu tiên lời",
                                summary = order.items.joinToString(" → ") { labels[it.ordinal] },
                                onClick = { music.pane = "Thứ tự ưu tiên lời" })
                            ReaderDropdownPreference(title = "Ưu tiên định dạng khác", items = order.otherFormats.map { it.name },
                                selectedIndex = 0, onSelectedIndexChange = { music.prioritize(order.copy(otherFirst = order.otherFormats[it])) })
                            ReaderBasicComponent(title = "Chọn tệp lời", summary = "LRC, SPL, TTML, YRC, KRC, QRC, LYS, SRT, VTT hoặc TXT",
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

// Melox LyricsPrioritySheet, d19d5a1. Reuse the queue's drag controller.
@Composable
private fun LyricPrioritySheet(music: LocalMusic, back: () -> Unit) {
    var order by remember { mutableStateOf(music.lyricOrder) }
    val list = rememberLazyListState()
    val reorder = rememberReorderableLazyListState(list) { from, to ->
        order = order.move(from.index, to.index)
    }
    val labels = listOf("Lời nhúng", "LRC / SPL", "TTML", "Định dạng khác")
    val done = { music.prioritize(order); back() }
    PlayerBottomSheet("Thứ tự ưu tiên lời", done, scrollBody = false) {
        LazyColumn(Modifier.fillMaxWidth(), state = list, userScrollEnabled = !reorder.isAnyItemDragging) {
            itemsIndexed(order.items, key = { _, row -> row.name }) { index, row ->
                ReorderableItem(reorder, key = row.name) { dragging ->
                    ReaderBasicComponent(title = labels[row.ordinal], holdDownState = dragging,
                        endActions = {
                            Icon(ReaderIcons.Sort1, "Kéo để sắp xếp", Modifier.size(44.dp).draggableHandle().padding(10.dp))
                        }, onClick = { order = order.move(index, 0) })
                }
            }
        }
        ReaderTextButton("Xong", done, Modifier.fillMaxWidth())
    }
}
