package com.novel.book.app.presentation

import android.content.Intent
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassBottomSheetDefaults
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
import androidx.compose.ui.unit.Dp
import com.novel.book.app.presentation.components.*
import top.yukonga.miuix.kmp.basic.Icon
import kotlin.math.roundToInt
import com.novel.book.app.presentation.melox.isDuetForMedia
import com.novel.book.app.presentation.melox.LyricsPriority
import top.yukonga.miuix.kmp.glass.LocalModalSurfaceBackdrop
import top.yukonga.miuix.kmp.glass.LocalModalGlassContent
import com.novel.book.app.presentation.screens.SettingsSubHeader
import com.novel.book.app.presentation.screens.SettingsPreferenceGroup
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
            scrollOffset = { list.firstVisibleItemScrollOffset.toFloat() + if (list.firstVisibleItemIndex > 0) 1f else 0f },
            content = content,
        )
    } else {
        ReaderBottomSheet(show = true, onDismissRequest = close, insideMargin = DpSize.Zero,
            defaultWindowInsetsPadding = false) { Column { header(); content(PaddingValues(0.dp)) } }
    }
    if (confirm) ReaderDeleteDialog("Xóa hàng đợi?", "Nhạc sẽ dừng. Các tệp vẫn còn trên thiết bị.", { confirm = false }) {
        confirm = false
        music.clearQueue()
    }
}

@Composable
internal fun MusicSheets(
    music: LocalMusic,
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
                        MediaVolumeCard()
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
                    LYRICS_SETTINGS -> {
                        music.current?.let { TrackLyricsPreferences(music, it) }
                        LyricsInterfacePreferences(music, inSheet = true)
                    }
                    LYRICS_TRANSLATION -> LyricsTranslationPreferences(music)
                }
            }
        }
    }
}

internal const val LYRICS_SETTINGS = "Cài đặt lời bài hát"
internal const val LYRICS_TRANSLATION = "Bản dịch và phiên âm"

// Melox LyricsInterfacePreferences / FullPlayerScreen.PlayerSettingsSheet, d19d5a1 (GPL-3.0).
// Keep the controls used while listening here, with the upstream three-card grouping.
@Composable
private fun LyricsInterfacePreferences(music: LocalMusic, inSheet: Boolean) {
    val group: @Composable (String, @Composable ColumnScope.() -> Unit) -> Unit = { title, preferences ->
        if (inSheet) PlayerSheetCard(content = preferences)
        else Column {
            SettingsSubHeader(title)
            SettingsPreferenceGroup(content = preferences)
        }
    }
    val duet = music.lyricState.isDuetForMedia(music.current?.id)
    group("Hiển thị") {
        SwitchPreference(title = "Căn trái tên bài hát", checked = music.optionEnabled("left"),
            onCheckedChange = { music.setOption("left", if (it) 1 else 0) })
        SwitchPreference(title = "Căn giữa lời bài hát", checked = music.lyricAlign == 2 && !duet, enabled = !duet,
            summary = if (duet) "Bài song ca căn lời theo từng giọng hát" else null,
            onCheckedChange = { music.changeLyricStyle(align = if (it) 2 else 0) })
        PreciseSliderPreference(title = "Cỡ chữ lời bài hát", value = music.lyricSize.toFloat(), defaultValue = 24f,
            valueRange = 16f..48f, showKeyPoints = true, keyPoints = listOf(24f), steps = 31,
            inputUnit = "sp", valueText = { "${it.roundToInt()} sp" },
            onValueChange = { music.resizeLyrics(it.roundToInt()) })
        PreciseSliderPreference(title = "Độ đậm chữ lời bài hát", value = music.lyricWeight.toFloat(), defaultValue = 400f,
            valueRange = 100f..900f, showKeyPoints = true, steps = 7,
            inputUnit = "", valueText = { it.roundToInt().toString() },
            onValueChange = { music.lyricOptions(weight = (it / 100).roundToInt() * 100) })
        SwitchPreference(title = "Làm mờ lời bài hát", summary = "Làm mờ các dòng lời chưa được phát hoặc đã phát",
            checked = music.lyricBlur, onCheckedChange = { music.changeLyricStyle(blur = it) })
    }
    group("Hiệu ứng") {
        ReaderDropdownPreference(title = "Hiệu ứng lời bài hát theo từng chữ",
            items = listOf("Dòng có mốc từng từ", "Mở rộng cho cả bài", "Luôn bật", "Tắt"),
            selectedIndex = music.wordMode, onSelectedIndexChange = { music.changeLyricStyle(motion = it) })
        AnimatedVisibility(visible = music.wordMode != 3) {
            SwitchPreference(title = "Chuyển dòng sớm",
                summary = "Hiển thị dòng lời tiếp theo sớm tối đa 2 giây với lời có mốc từng từ. Hiệu ứng từng từ giữ thời điểm gốc; không áp dụng cho bài song ca.",
                checked = music.advanceLyrics, onCheckedChange = { music.setOption("early", if (it) 1 else 0) })
        }
    }
    if (!useReaderWideLayout()) group("Điều khiển") {
        SwitchPreference(title = "Ẩn nút điều khiển trên trang lời bài hát",
            summary = "Chạm hai lần vào tên bài hát để phát hoặc tạm dừng; nhấn giữ để mở cài đặt.",
            checked = music.hideControlsOnLyrics, onCheckedChange = music::hideLyricControls)
    }
}

// Melox LyricsTranslationPreferences: its separate translation and reading cards.
@Composable
private fun LyricsTranslationPreferences(music: LocalMusic) {
    PlayerSheetCard {
        SwitchPreference(title = "Hiện bản dịch", checked = music.translations,
            onCheckedChange = { music.setOption("translation", if (it) 1 else 0) })
        ReaderDropdownPreference(title = "Ngôn ngữ bản dịch", enabled = music.translations,
            summary = "Chọn ngôn ngữ bản dịch ưu tiên khi bài hát có nhiều bản dịch",
            items = listOf("Tự động", "Tất cả", "Tiếng Việt", "Tiếng Anh"),
            selectedIndex = music.option("language"), onSelectedIndexChange = { music.setOption("language", it) })
    }
    PlayerSheetCard {
        // NovelBook controls both authored and generated readings with this existing state.
        SwitchPreference(title = "Hiện phiên âm", checked = music.showReadings,
            onCheckedChange = { music.lyricOptions(readings = it) })
        SwitchPreference(title = "Tự động tạo cách đọc", summary = "Tự tạo cách đọc cho lời bài hát được hỗ trợ",
            enabled = music.showReadings, checked = music.optionEnabled("autoReading", true),
            onCheckedChange = { music.setOption("autoReading", if (it) 1 else 0) })
        AnimatedVisibility(visible = music.optionEnabled("autoReading", true)) {
            ReaderDropdownPreference(title = "Cách đọc tiếng Nhật", enabled = music.showReadings,
                items = listOf("Romaji", "Romaji cho chữ Hán", "Furigana"),
                selectedIndex = music.option("reading"), onSelectedIndexChange = { music.setOption("reading", it) })
        }
    }
}

// Melox LyricsSettingsScreen: global preferences only.
@Composable
internal fun LyricsLongTermPreferences(music: LocalMusic) {
    var sorting by remember { mutableStateOf(false) }
    val folder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) music.selectLyricsFolder(uri)
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        LyricsInterfacePreferences(music, inSheet = false)
        SettingsPreferenceGroup {
            SwitchPreference(title = "Hiện lời dưới bìa",
                checked = music.showArtworkLyrics, onCheckedChange = music::showLyricsUnderCover)
            if (music.showArtworkLyrics) PreciseSliderPreference(
                title = "Cỡ lời dưới bìa", value = music.previewSize.toFloat(), defaultValue = 16f,
                valueRange = 12f..24f, steps = 11, inputUnit = "sp", valueText = { "${it.roundToInt()} sp" },
                onValueChange = { music.lyricOptions(preview = it.roundToInt()) })
            SwitchPreference(title = "Hiện lời trên trình phát thu nhỏ", checked = music.miniLyrics,
                onCheckedChange = { music.lyricOptions(mini = it) })
        }
        SettingsSubHeader("Nguồn lời bài hát")
        SettingsPreferenceGroup {
            val order = music.lyricOrder
            ReaderArrowPreference(title = "Thứ tự ưu tiên lời",
                summary = order.items.joinToString(" → ") { lyricPriorityLabel(it) },
                onClick = { sorting = true })
            ReaderDropdownPreference(title = "Ưu tiên định dạng khác", items = order.otherFormats.map { it.name },
                selectedIndex = 0, onSelectedIndexChange = { music.prioritize(order.copy(otherFirst = order.otherFormats[it])) })
            ReaderArrowPreference(title = "Chọn thư mục lời tự động",
                summary = "Tìm tệp cùng tên với bài hát trong thư mục được cấp quyền",
                onClick = { folder.launch(null) })
        }
    }
    if (sorting) LyricPrioritySheet(music) { sorting = false }
}

private fun lyricPriorityLabel(priority: LyricsPriority): String = when (priority) {
    LyricsPriority.EMBEDDED -> "Lời nhúng"
    LyricsPriority.LRC -> "LRC / SPL"
    LyricsPriority.TTML -> "TTML"
    LyricsPriority.OTHER -> "Định dạng khác"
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

// Melox LyricsPrioritySheet, d19d5a1. Keep draft order private until the header check is tapped.
@Composable
private fun LyricPrioritySheet(music: LocalMusic, back: () -> Unit) {
    var order by remember { mutableStateOf(music.lyricOrder) }
    val list = rememberLazyListState()
    val haptics = LocalHapticFeedback.current
    val done = {
        if (order != music.lyricOrder) music.prioritize(order)
        back()
    }
    val glass = useMiuixGlass() && top.yukonga.miuix.kmp.material.isRuntimeShaderSupported()
    val closeButton: @Composable () -> Unit = {
        val icon: @Composable () -> Unit = { Icon(ReaderIcons.Close1, "Hủy", Modifier.size(28.dp)) }
        if (glass) GlassIconButton(onClick = back, content = icon)
        else ReaderIconButton(onClick = back,
            minWidth = GlassBottomSheetDefaults.ButtonSize, minHeight = GlassBottomSheetDefaults.ButtonSize, content = icon)
    }
    val confirmButton: @Composable () -> Unit = {
        val icon: @Composable () -> Unit = { Icon(ReaderIcons.Ok, "Lưu thứ tự ưu tiên", Modifier.size(28.dp)) }
        if (glass) GlassIconButton(onClick = done, content = icon)
        else ReaderIconButton(onClick = done,
            minWidth = GlassBottomSheetDefaults.ButtonSize, minHeight = GlassBottomSheetDefaults.ButtonSize, content = icon)
    }
    val body: @Composable (PaddingValues, Dp) -> Unit = { header, bottom ->
        val padding = PaddingValues(top = header.calculateTopPadding(),
            bottom = header.calculateBottomPadding() + bottom + 16.dp)
        fun move(item: LyricsPriority, target: LyricsPriority) {
            val from = order.items.indexOf(item)
            val to = order.items.indexOf(target)
            if (from < 0 || to < 0 || from == to) return
            order = order.move(from, to)
            haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
        }
        val reorder = rememberReorderableLazyListState(list, scrollThresholdPadding = padding) { from, to ->
            move(from.key as LyricsPriority, to.key as LyricsPriority)
        }
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            state = list,
            contentPadding = padding,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            userScrollEnabled = !reorder.isAnyItemDragging,
        ) {
            itemsIndexed(order.items, key = { _, item -> item }) { index, item ->
                ReorderableItem(reorder, key = item) { dragging ->
                    Box(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {
                        customActions = buildList {
                            order.items.getOrNull(index - 1)?.let { previous ->
                                add(CustomAccessibilityAction("Chuyển lên") { move(item, previous); true })
                            }
                            order.items.getOrNull(index + 1)?.let { next ->
                                add(CustomAccessibilityAction("Chuyển xuống") { move(item, next); true })
                            }
                        }
                    }) {
                        PlayerSheetCard(modifier = Modifier.fillMaxWidth().longPressDraggableHandle(
                            onDragStarted = { haptics.performHapticFeedback(HapticFeedbackType.LongPress) },
                        )) {
                            ReaderBasicComponent(
                                title = lyricPriorityLabel(item),
                                summary = if (item == LyricsPriority.OTHER) order.otherFormats.joinToString(", ") { it.name } else null,
                                startAction = {
                                    Text("${index + 1}", modifier = Modifier.width(24.dp),
                                        textAlign = TextAlign.Center, style = MiuixTheme.textStyles.headline1,
                                        color = MiuixTheme.colorScheme.onSurface)
                                },
                                endActions = {
                                    Icon(ReaderIcons.DrawerListHandle, "Kéo để sắp xếp", Modifier.size(24.dp),
                                        tint = MiuixTheme.colorScheme.onSurfaceVariantActions)
                                },
                                insideMargin = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                holdDownState = dragging,
                            )
                        }
                        Box(Modifier.align(Alignment.CenterEnd).size(56.dp).draggableHandle(
                            onDragStarted = { haptics.performHapticFeedback(HapticFeedbackType.LongPress) },
                        ))
                    }
                }
            }
        }
    }
    if (glass) {
        GlassBottomSheet(
            show = true, title = "Thứ tự ưu tiên lời", onDismissRequest = back,
            startAction = closeButton, endAction = confirmButton,
            progressiveBlur = true, renderInRootScaffold = true,
            backdrop = if (LocalModalGlassContent.current) LocalModalSurfaceBackdrop.current else LocalOverlayBackdrop.current,
            containerColor = readerSheetBackground(), insideMargin = GlassBottomSheetDefaults.InsideMargin,
            defaultWindowInsetsPadding = false,
            sheetMaxWidth = if (useReaderWideLayout()) 760.dp else BottomSheetDefaults.maxWidth,
            scrollOffset = { if (list.firstVisibleItemIndex == 0) list.firstVisibleItemScrollOffset.toFloat() else Float.MAX_VALUE },
        ) { header ->
            val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            CompositionLocalProvider(LocalPageWallpaperBackdrop provides LocalModalSurfaceBackdrop.current) {
                body(header, bottom)
            }
        }
    } else {
        ReaderBottomSheet(show = true, title = "Thứ tự ưu tiên lời", onDismissRequest = back,
            startAction = closeButton, endAction = confirmButton, insideMargin = GlassBottomSheetDefaults.InsideMargin,
            sheetMaxWidth = if (useReaderWideLayout()) 760.dp else BottomSheetDefaults.maxWidth,
            defaultWindowInsetsPadding = false, progressiveHeader = false) {
            body(PaddingValues(0.dp), 0.dp)
        }
    }
}
