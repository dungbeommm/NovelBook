@file:OptIn(
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
)
package com.novel.book.app.presentation.components
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.novel.book.app.SourceBrowserActivity
import com.novel.book.app.engine.ReadingEngine
import com.novel.book.app.engine.UrlPolicy
import com.novel.book.app.model.ChapterFilter
import com.novel.book.app.model.ChapterListenStatus
import com.novel.book.app.model.ChapterUiModel
import com.novel.book.app.model.PASTE_STEPS
import com.novel.book.app.model.PlayerSeekStyle
import com.novel.book.app.model.ReaderFontFamily
import com.novel.book.app.model.SleepMode
import com.novel.book.app.model.StoryIds
import com.novel.book.app.model.StorySourceType
import com.novel.book.app.model.VoiceOption
import com.novel.book.app.model.chapTitle
import com.novel.book.app.presentation.PlayerViewModel
import com.novel.book.app.presentation.UiState
import com.novel.book.app.presentation.useReaderWideLayout
import com.novel.book.app.presentation.collectAsStateSafe
import com.novel.book.app.presentation.openStoryDetail
import com.novel.book.app.presentation.setKaraokeAutoScroll
import com.novel.book.app.presentation.setPitch
import com.novel.book.app.presentation.setPlayerSeekStyle
import com.novel.book.app.presentation.setReaderFontFamily
import com.novel.book.app.presentation.theme.nbCardShape
import com.novel.book.app.presentation.theme.nbCardSurface
import com.novel.book.app.presentation.theme.nbControlShape
import com.novel.book.app.presentation.theme.nbPillButtonSurface
import com.novel.book.app.presentation.theme.rememberCoverCornerDp
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.layout.BottomSheetDefaults
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.NumberPicker
import top.yukonga.miuix.kmp.basic.ProgressIndicatorDefaults
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.TextFieldDefaults
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import com.novel.book.app.presentation.ReaderDropdownPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.novel.book.app.presentation.ReaderBottomSheet
import com.novel.book.app.presentation.ReaderGlassHeaderButton
import com.novel.book.app.presentation.ReaderDialog

private fun snapIncrement(value: Float, step: Float, min: Float, max: Float): Float =
    (((value / step).roundToInt()) * step).coerceIn(min, max)

/**
 * Player bottom sheet host handling `"chapters"`, `"speed"`, `"voice"`, `"sleep"`,
 * plus playback, reading, and story options.
 */
@Composable
fun PlayerSheetModal(vm: PlayerViewModel, ui: UiState) {
    val sheet = ui.sheet ?: return
    if (!ui.isPlayerOpen && sheet != "chapters") return
    val title = when (sheet) {
        "chapters" -> "Danh sách chương"
        "speed", "audio" -> "Âm thanh"
        "voice" -> "Giọng đọc"
        "sleep" -> "Hẹn giờ ngủ"
        "reading" -> "Hiển thị truyện"
        "playback" -> "Cách phát"
        "story_actions" -> "Truyện và ngoại tuyến"
        "player_options", "more" -> "Tuỳ chọn trình phát"
        else -> return
    }

    val wide = useReaderWideLayout()
    ReaderBottomSheet(
        show = true,
        sheetMaxWidth = if (wide) 760.dp else BottomSheetDefaults.maxWidth,
        title = title,
        startAction = if (sheet in setOf("reading", "playback", "story_actions")) {
            {
                Box(Modifier.padding(start = 12.dp), contentAlignment = Alignment.Center) {
                    ReaderGlassHeaderButton(onClick = { vm.openSheet("player_options") }) {
                        Icon(ReaderIcons.Back, "Quay lại tuỳ chọn", Modifier.size(22.dp))
                    }
                }
            }
        } else null,
        onDismissRequest = vm::closeSheet,
        insideMargin = DpSize(0.dp, 8.dp),
        defaultWindowInsetsPadding = false,
    ) {
        when (sheet) {
            "chapters" -> ChapterListSheetContent(vm, ui)
            "speed", "audio" -> AudioSheetContent(vm, ui)
            "voice" -> VoicePickerSheetContent(vm, ui)
            "sleep" -> SleepTimerSheetContent(vm, ui)
            "reading" -> ReadingDisplaySheetContent(vm, ui)
            "playback" -> PlaybackOptionsSheetContent(vm, ui)
            "story_actions" -> StoryActionsSheetContent(vm, ui)
            "player_options", "more" -> PlayerOptionsSheetContent(vm, ui)
            else -> Unit
        }
    }
}

@Composable
private fun PlayerOptionsSheetContent(vm: PlayerViewModel, ui: UiState) {
    val wide = useReaderWideLayout()
    val playback: @Composable () -> Unit = {
        ArrowPreference(
            title = "Cách phát",
            summary = "Chuyển chương, lặp và nghe lại",
            startAction = { Icon(ReaderIcons.Refresh, null, Modifier.padding(end = 12.dp)) },
            onClick = { vm.openSheet("playback") },
        )
    }
    val display: @Composable () -> Unit = {
        ArrowPreference(
            title = "Hiển thị truyện",
            summary = "Bìa, phông chữ và cuộn lời",
            startAction = { Icon(ReaderIcons.Notes, null, Modifier.padding(end = 12.dp)) },
            onClick = { vm.openSheet("reading") },
        )
    }
    val offline: @Composable () -> Unit = {
        ArrowPreference(
            title = "Truyện và ngoại tuyến",
            summary = "Lưu truyện, tải chương và liên kết",
            startAction = { Icon(ReaderIcons.Book, null, Modifier.padding(end = 12.dp)) },
            onClick = { vm.openSheet("story_actions") },
        )
    }
    PlayerSheetColumn {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            if (wide && maxWidth >= 500.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Card(Modifier.weight(1f), insideMargin = PaddingValues(0.dp)) { playback() }
                        Card(Modifier.weight(1f), insideMargin = PaddingValues(0.dp)) { display() }
                    }
                    if (ui.activeStory != null) {
                        Card(Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) { offline() }
                    }
                }
            } else {
                Card(Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                    playback()
                    ReaderDivider()
                    display()
                    if (ui.activeStory != null) {
                        ReaderDivider()
                        offline()
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerSheetColumn(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}

@Composable
private fun ChapterListSheetContent(vm: PlayerViewModel, ui: UiState) {
    val cs = MiuixTheme.colorScheme
    var searchQuery by remember { mutableStateOf("") }
    val allItems = remember(ui.chapterItems, ui.chapterFilter, ui.tocTitles, ui.chapterNumber) {
        if (ui.chapterItems.isNotEmpty() || ui.chapterFilter != ChapterFilter.ALL) {
            vm.filteredChapterItems()
        } else {
            if (ui.tocTitles.isNotEmpty()) {
                ui.tocTitles.mapIndexed { i, t ->
                    ChapterUiModel(
                        index = i + 1,
                        title = t.ifBlank { chapTitle(i + 1) },
                        url = ui.tocUrls.getOrNull(i) ?: "",
                        chapterId = StoryIds.chapterId(ui.tocUrls.getOrNull(i), i + 1),
                        isCurrent = i + 1 == ui.chapterNumber,
                    )
                }
            } else {
                val start = (ui.chapterNumber - 3).coerceAtLeast(1)
                (start until start + 8).map { n ->
                    ChapterUiModel(
                        index = n,
                        title = chapTitle(n),
                        url = "",
                        chapterId = "ch:idx:$n",
                        isCurrent = n == ui.chapterNumber,
                    )
                }
            }
        }
    }
    val items = remember(allItems, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) {
            allItems
        } else {
            allItems.filter { item ->
                item.title.lowercase().contains(q) ||
                    "chương ${item.index}".contains(q) ||
                    item.index.toString().contains(q)
            }
        }
    }
    val listState = rememberLazyListState()
    val currentIdx = items.indexOfFirst { it.isCurrent }.coerceAtLeast(0)

    LaunchedEffect(ui.chapterFilter, allItems.size, searchQuery) {
        if (items.isNotEmpty()) {
            listState.scrollToItem(if (searchQuery.isBlank()) currentIdx else 0)
        }
    }

    val wide = useReaderWideLayout()
    val controls: @Composable (Boolean) -> Unit = { sidePane ->
        val filters = ChapterFilter.entries
        ReaderSearchField(
            query = searchQuery,
            onQueryChange = { searchQuery = it },
            label = "Tên hoặc số chương",
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        )
        val labels = listOf("Tất cả", "Đang nghe", "Đã nghe")
        if (sidePane) {
            FlowRow(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                filters.forEachIndexed { index, filter ->
                    SelectableChipPill(labels[index], ui.chapterFilter == filter) { vm.setChapterFilter(filter) }
                }
            }
        } else {
            ReaderFilterTabs(
                tabs = labels,
                selectedTabIndex = filters.indexOf(ui.chapterFilter),
                onTabSelected = { vm.setChapterFilter(filters[it]) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
    }
    val chapters: @Composable () -> Unit = {
        SmallTitle(
            text = if (searchQuery.isBlank()) "${items.size} chương" else "Kết quả (${items.size})",
            insideMargin = PaddingValues(horizontal = 24.dp, vertical = 6.dp),
        )

        if (items.isEmpty()) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "Không tìm thấy chương phù hợp",
                    style = MiuixTheme.textStyles.body1,
                    color = cs.onSurfaceVariantSummary,
                )
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            ) {
                items(items, key = { it.chapterId + it.index }, contentType = { "chapter" }) { item ->
                    val displayTitle = item.title.trim().ifBlank { chapTitle(item.index) }
                    val isHeard = item.status == ChapterListenStatus.COMPLETED && !item.isCurrent
                    val rowBg = if (item.isCurrent) cs.surfaceContainer else Color.Transparent
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(nbControlShape(12.dp))
                            .background(rowBg)
                            .clickable { vm.setChapter(item.index) },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier.width(34.dp),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                if (item.isCurrent) {
                                    Icon(
                                        ReaderIcons.Play,
                                        contentDescription = "Đang phát",
                                        tint = cs.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                } else {
                                    Text(
                                        text = item.index.toString(),
                                        style = MiuixTheme.textStyles.footnote1,
                                        color = cs.onSurfaceVariantSummary.copy(alpha = 0.72f),
                                        maxLines = 1,
                                    )
                                }
                            }
                            Text(
                                text = displayTitle,
                                style = MiuixTheme.textStyles.body1,
                                fontWeight = if (item.isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                color = when {
                                    item.isCurrent -> cs.onSurfaceContainer
                                    isHeard -> cs.onSurfaceVariantSummary
                                    else -> cs.onSurface
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(8.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (item.locked) {
                                    Icon(
                                        ReaderIcons.Lock,
                                        contentDescription = "Chương có khoá",
                                        tint = cs.primary,
                                        modifier = Modifier.size(15.dp),
                                    )
                                }
                                when {
                                    item.isCurrent -> {
                                        Text(
                                            text = if (ui.isPlaying) "Đang phát" else "Hiện tại",
                                            style = MiuixTheme.textStyles.footnote2,
                                            fontWeight = FontWeight.Medium,
                                            color = cs.primary,
                                            maxLines = 1,
                                        )
                                    }
                                    item.status == ChapterListenStatus.IN_PROGRESS && item.progress > 0f -> {
                                        Text(
                                            text = "${(item.progress * 100).toInt()}%",
                                            style = MiuixTheme.textStyles.footnote2,
                                            color = cs.primary,
                                            maxLines = 1,
                                        )
                                    }
                                    item.status == ChapterListenStatus.COMPLETED -> {
                                        Icon(
                                            ReaderIcons.Ok,
                                            contentDescription = "Đã nghe",
                                            tint = cs.primary.copy(alpha = 0.65f),
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                            }
                        }
                        if (!item.isCurrent) {
                            ReaderDivider(Modifier.padding(start = 46.dp, end = 12.dp))
                        }
                    }
                }
            }
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(bottom = 12.dp)) {
        if (wide && maxWidth >= 500.dp) {
            Row(Modifier.fillMaxWidth()) {
                Column(Modifier.weight(0.36f).verticalScroll(rememberScrollState())) { controls(true) }
                Column(Modifier.weight(0.64f)) { chapters() }
            }
        } else {
            Column(Modifier.fillMaxWidth()) {
                controls(false)
                chapters()
            }
        }
    }
}

@Composable
private fun ChapterRowProgress(vm: PlayerViewModel, live: Boolean, savedProgress: Float) {
    val value = if (live) {
        val progress by vm.progressUi.collectAsStateSafe()
        progress.progress.coerceIn(0f, 1f)
    } else {
        savedProgress.coerceIn(0f, 1f)
    }
    LinearProgressIndicator(
        progress = { value },
        modifier = Modifier
            .width(48.dp)
            .height(4.dp)
            .clip(CircleShape),
    )
}

@Composable
private fun AudioSheetContent(vm: PlayerViewModel, ui: UiState) {
    val wide = useReaderWideLayout()
    val speedControl: @Composable () -> Unit = {
        VoiceAdjustment(
            title = "Tốc độ đọc",
            icon = ReaderIcons.SpeedConversion,
            value = ui.speed.coerceIn(0.5f, 3f),
            max = 3f,
            increment = 0.1f,
            valueSuffix = "×",
            onValueChange = { vm.setSpeed(it, closeSheet = false) },
        )
    }
    val pitchControl: @Composable () -> Unit = {
        VoiceAdjustment(
            title = "Độ cao giọng",
            icon = ReaderIcons.SoundWave,
            value = ui.pitch.coerceIn(0.5f, 2f),
            max = 2f,
            increment = 0.05f,
            valueSuffix = "",
            onValueChange = vm::setPitch,
        )
    }
    PlayerSheetColumn {
        Card(Modifier.fillMaxWidth(), insideMargin = PaddingValues(horizontal = 16.dp, vertical = if (wide) 10.dp else 16.dp)) {
            AudioControlHeader(
                title = "Âm lượng",
                icon = ReaderIcons.VolumeUp,
                value = "${(ui.playerVolume * 100).roundToInt()}%",
            )
            Slider(
                value = ui.playerVolume,
                onValueChange = vm::setPlayerVolume,
                valueRange = 0f..1f,
                height = if (wide) 20.dp else 24.dp,
                modifier = Modifier.fillMaxWidth().padding(top = if (wide) 6.dp else 12.dp),
            )
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val margin = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
            if (wide && maxWidth >= 500.dp) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Card(Modifier.weight(1f), insideMargin = margin) { speedControl() }
                    Card(Modifier.weight(1f), insideMargin = margin) { pitchControl() }
                }
            } else {
                Card(Modifier.fillMaxWidth(), insideMargin = margin) {
                    speedControl()
                    ReaderDivider(Modifier.padding(vertical = 6.dp))
                    pitchControl()
                }
            }
        }
    }
}

@Composable
private fun AudioControlHeader(
    title: String,
    icon: ImageVector,
    value: String,
    trailingContent: @Composable () -> Unit = {},
) {
    val colors = MiuixTheme.colorScheme
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(icon, null, Modifier.size(22.dp), tint = colors.onSurfaceVariantSummary)
        Text(
            title,
            modifier = Modifier.weight(1f),
            style = MiuixTheme.textStyles.body1,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            value,
            modifier = Modifier.clip(CircleShape).background(colors.secondaryContainer)
                .padding(horizontal = 10.dp, vertical = 5.dp),
            style = MiuixTheme.textStyles.body2,
            color = colors.onSurface,
            maxLines = 1,
        )
        trailingContent()
    }
}

@Composable
private fun VoiceAdjustment(
    title: String,
    icon: ImageVector,
    value: Float,
    max: Float,
    increment: Float,
    valueSuffix: String,
    onValueChange: (Float) -> Unit,
) {
    val min = 0.5f
    val locale = Locale.getDefault()
    val formatter = remember(locale) {
        java.text.NumberFormat.getNumberInstance(locale).apply { maximumFractionDigits = 2 }
    }
    val colors = MiuixTheme.colorScheme
    val controlName = title.lowercase(locale)
    AudioControlHeader(title, icon, formatter.format(value.toDouble()) + valueSuffix) {
        IconButton(onClick = { onValueChange(1f) }, enabled = abs(value - 1f) >= 0.01f) {
            Icon(ReaderIcons.Refresh, "Đặt lại $controlName", Modifier.size(19.dp))
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        IconButton(
            onClick = { onValueChange(snapIncrement(value - increment, 0.05f, min, max)) },
            enabled = value > min,
            minWidth = 44.dp,
            minHeight = 44.dp,
        ) {
            Icon(ReaderIcons.Minus, "Giảm $controlName", Modifier.size(18.dp))
        }
        Slider(
            value = value,
            onValueChange = { onValueChange(snapIncrement(it, 0.05f, min, max)) },
            valueRange = min..max,
            height = 24.dp,
            modifier = Modifier.weight(1f),
        )
        IconButton(
            onClick = { onValueChange(snapIncrement(value + increment, 0.05f, min, max)) },
            enabled = value < max,
            minWidth = 44.dp,
            minHeight = 44.dp,
        ) {
            Icon(ReaderIcons.Add, "Tăng $controlName", Modifier.size(18.dp))
        }
    }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 52.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(formatter.format(min.toDouble()) + valueSuffix, style = MiuixTheme.textStyles.footnote2, color = colors.onSurfaceVariantSummary)
        Text(formatter.format(max.toDouble()) + valueSuffix, style = MiuixTheme.textStyles.footnote2, color = colors.onSurfaceVariantSummary)
    }
}

@Composable
private fun VoicePickerSheetContent(vm: PlayerViewModel, ui: UiState) {
    val cs = MiuixTheme.colorScheme
    val groups = ui.voiceGroups
    val currentGroupIndex = groups.indexOfFirst { group -> group.voices.any { it.id == ui.selectedVoice } }
    var selectedGroupIndex by remember(groups, currentGroupIndex) {
        mutableIntStateOf(currentGroupIndex.coerceAtLeast(0))
    }

    if (groups.isEmpty()) {
        PlayerSheetColumn {
            Text(
                "Chưa có giọng đọc. Bạn có thể bật giọng trong Quản lý giọng AI.",
                style = MiuixTheme.textStyles.body1,
                color = cs.onSurfaceVariantSummary,
                modifier = Modifier.padding(12.dp),
            )
        }
        return
    }
    val wide = useReaderWideLayout()
    val group = groups[selectedGroupIndex.coerceIn(groups.indices)]
    val controls: @Composable () -> Unit = {
        Card(Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
            ReaderDropdownPreference(
                title = "Nguồn giọng",
                summary = group.name,
                items = groups.map { "${it.name} (${it.voices.size})" },
                selectedIndex = selectedGroupIndex,
                showValue = false,
                onSelectedIndexChange = { selectedGroupIndex = it },
            )
            ReaderDivider()
            SwitchPreference(
                title = "Nhớ giọng theo truyện",
                checked = ui.voiceProfileEnabled,
                onCheckedChange = { vm.toggleVoiceProfile() },
            )
        }
    }
    val voiceRow: @Composable (VoiceOption) -> Unit = { voice ->
        val selected = voice.id == ui.selectedVoice
        val cardColors = if (selected) CardDefaults.defaultColors(
            color = cs.primaryContainer,
            contentColor = cs.onPrimaryContainer,
        ) else CardDefaults.defaultColors()
        Card(
            modifier = Modifier.fillMaxWidth(),
            insideMargin = PaddingValues(0.dp),
            colors = cardColors,
        ) {
            BasicComponent(
                title = voice.label,
                summary = voice.sub.takeIf { it.isNotBlank() },
                startAction = {
                    Box(Modifier.padding(end = 12.dp)) {
                        SpeakerAvatar(name = voice.label, gender = voice.gender, size = if (wide) 32.dp else 36.dp)
                    }
                },
                endActions = {
                    if (selected) Icon(ReaderIcons.Ok, "Đang dùng", tint = cs.primary)
                },
                onClick = { vm.setVoice(voice.id) },
            )
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (wide && maxWidth >= 500.dp) {
            Row(
                Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(Modifier.weight(0.38f).verticalScroll(rememberScrollState())) { controls() }
                Column(Modifier.weight(0.62f)) {
                    SmallTitle("${group.voices.size} giọng đọc", insideMargin = PaddingValues(horizontal = 8.dp))
                    key(group.name) {
                        val currentVoiceIndex = group.voices.indexOfFirst { it.id == ui.selectedVoice }
                        LazyColumn(
                            state = rememberLazyListState(initialFirstVisibleItemIndex = currentVoiceIndex.coerceAtLeast(0)),
                            modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            contentPadding = PaddingValues(top = 4.dp, bottom = 4.dp),
                        ) {
                            itemsIndexed(group.voices, key = { index, voice -> "${voice.id}:$index" }) { _, voice ->
                                voiceRow(voice)
                            }
                        }
                    }
                }
            }
        } else {
            PlayerSheetColumn {
                controls()
                SmallTitle("${group.voices.size} giọng đọc", insideMargin = PaddingValues(horizontal = 12.dp))
                group.voices.forEach { voiceRow(it) }
            }
        }
    }
}

@Composable
private fun SleepTimerSheetContent(vm: PlayerViewModel, ui: UiState) {
    PlayerSheetColumn {
        SleepTimerCardContent(vm, ui)
    }
}

@Composable
private fun ReadingDisplaySheetContent(vm: PlayerViewModel, ui: UiState) {
    PlayerSheetColumn {
        Card(Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
            val styles = PlayerSeekStyle.entries
            ReaderDropdownPreference(
                title = "Bìa trình phát",
                items = styles.map { it.label },
                selectedIndex = ui.playerSeekStyle.ordinal,
                onSelectedIndexChange = { vm.setPlayerSeekStyle(styles[it]) },
            )
        }
        SheetSectionCard("Lời truyện") {
            val fonts = ReaderFontFamily.entries
            ReaderDropdownPreference(
                title = "Phông chữ",
                items = fonts.map { it.label },
                selectedIndex = ui.readerFontFamily.ordinal,
                onSelectedIndexChange = { vm.setReaderFontFamily(fonts[it]) },
                insideMargin = PaddingValues(vertical = 8.dp),
            )
            ReaderDivider(Modifier)
            Text(
                "Cỡ chữ · ${ui.karaokeFontSize} sp",
                modifier = Modifier.padding(top = 12.dp),
                style = MiuixTheme.textStyles.body2,
            )
            Slider(
                value = ui.karaokeFontSize.toFloat().coerceIn(14f, 34f),
                onValueChange = { vm.setKaraokeFont(it.roundToInt().coerceIn(14, 34)) },
                valueRange = 14f..34f,
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            )
            ReaderDivider(Modifier)
            SwitchPreference(
                title = "Cuộn theo lời đọc",
                summary = "Tự động cuộn tới câu đang phát",
                insideMargin = PaddingValues(vertical = 10.dp),
                checked = ui.karaokeAutoScroll,
                onCheckedChange = vm::setKaraokeAutoScroll,
            )
        }
    }
}

@Composable
private fun PlaybackOptionsSheetContent(vm: PlayerViewModel, ui: UiState) {
    PlayerSheetColumn {
        Card(Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
            SwitchPreference(
                title = "Tự động chuyển chương",
                summary = "Phát tiếp khi hết chương",
                checked = ui.autoNextChapter,
                onCheckedChange = { vm.toggleAutoNext() },
            )
            ReaderDivider()
            SwitchPreference(
                title = "Lặp chương",
                summary = "Phát lại từ đầu khi kết thúc",
                checked = ui.loop,
                onCheckedChange = { vm.toggleLoop() },
            )
        }

        SheetSectionCard("Vị trí đọc") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QuickSentencePill(ReaderIcons.PreviousPlayback, "Câu trước", Modifier.weight(1f)) { vm.skipSentence(-1) }
                QuickSentencePill(ReaderIcons.NextPlayback, "Câu sau", Modifier.weight(1f)) { vm.skipSentence(1) }
            }
            TextButton(
                text = "Nghe lại từ đầu chương",
                textStyle = MiuixTheme.textStyles.body2,
                onClick = {
                    vm.closeSheet()
                    vm.replay()
                },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
        }
    }
}

@Composable
private fun StoryActionsSheetContent(vm: PlayerViewModel, ui: UiState) {
    val cs = MiuixTheme.colorScheme
    val story = ui.activeStory ?: return
    val scope = rememberCoroutineScope()
    var offlineStatus by remember(story.chapterUrl) {
        mutableStateOf(
            if (story.sourceType == StorySourceType.EPUB) "Đã sẵn sàng ngoại tuyến (EPUB)" else null,
        )
    }
    var downloadingChapter by remember { mutableStateOf(false) }

    val savedInLibrary = remember(ui.libraryItems, story.id) {
        ui.libraryItems.any { it.id == story.id }
    }

    PlayerSheetColumn {
        SheetSectionCard("Thư viện và ngoại tuyến") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = { vm.saveToLibrary(story) },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    insideMargin = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                ) {
                    Icon(
                        if (savedInLibrary) ReaderIcons.Ok else ReaderIcons.AddBookmark,
                        null,
                        Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (savedInLibrary) "Đã lưu tủ" else "Lưu thư viện",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Button(
                    enabled = !downloadingChapter && story.chapterUrl != null,
                    onClick = {
                        val chapterUrl = story.chapterUrl ?: return@Button
                        if (story.sourceType == StorySourceType.EPUB) {
                            offlineStatus = "Chương EPUB đã có sẵn ngoại tuyến"
                            return@Button
                        }
                        downloadingChapter = true
                        offlineStatus = "Đang tải chương ${ui.chapterNumber}…"
                        scope.launch {
                            val result = withContext(Dispatchers.IO) {
                                runCatching { ReadingEngine.chapter(chapterUrl) }
                            }
                            downloadingChapter = false
                            offlineStatus = result.fold(
                                onSuccess = { "Đã lưu bộ nhớ đệm ngoại tuyến chương ${ui.chapterNumber}" },
                                onFailure = { err -> err.message ?: "Không tải được chương ngoại tuyến" },
                            )
                        }
                    },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    insideMargin = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    colors = ButtonDefaults.buttonColorsPrimary(),
                ) {
                    if (downloadingChapter) {
                        CircularProgressIndicator(
                            Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            colors = ProgressIndicatorDefaults.progressIndicatorColors(foregroundColor = cs.onPrimary),
                        )
                    } else {
                        Icon(ReaderIcons.Download, null, Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(6.dp))
                    Text("Tải chương", style = MiuixTheme.textStyles.body2)
                }
            }
            offlineStatus?.let { msg ->
                Spacer(Modifier.height(8.dp))
                Text(
                    text = msg,
                    style = MiuixTheme.textStyles.body2,
                    color = cs.primary,
                )
            }
        }

        SheetSectionCard("Thông tin và liên kết") {
            val context = LocalContext.current
            fun copyText(value: String, label: String) {
                if (value.isBlank()) return
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText(label, value))
                Toast.makeText(context, "Đã sao chép $label", Toast.LENGTH_SHORT).show()
            }
            fun openBrowser(url: String) {
                if (url.isBlank()) return
                context.startActivity(
                    Intent(context, SourceBrowserActivity::class.java)
                        .putExtra(SourceBrowserActivity.EXTRA_URL, url),
                )
            }

            val activeChapterUrl = story.chapterUrl.orEmpty()
            val activeStoryUrl = story.storyUrl.orEmpty()

            if (activeStoryUrl.isNotBlank()) {
                PlayerLinkInfoRow(
                    label = "URL nguồn",
                    url = activeStoryUrl,
                    onCopy = { copyText(activeStoryUrl, "URL nguồn") },
                    onOpen = if (activeStoryUrl.startsWith("http")) {
                        { openBrowser(activeStoryUrl) }
                    } else null,
                )
                Spacer(Modifier.height(8.dp))
            }
            if (activeChapterUrl.isNotBlank()) {
                PlayerLinkInfoRow(
                    label = "Liên kết chương đang nghe",
                    url = activeChapterUrl,
                    onCopy = { copyText(activeChapterUrl, "liên kết chương") },
                    onOpen = if (activeChapterUrl.startsWith("http")) {
                        { openBrowser(activeChapterUrl) }
                    } else null,
                )
                Spacer(Modifier.height(10.dp))
            }
            Button(
                onClick = {
                    vm.closeSheet()
                    vm.openStoryDetail(story)
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp),
            ) {
                Icon(ReaderIcons.Read, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    "Xem trang thông tin truyện",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun PlayerLinkInfoRow(
    label: String,
    url: String,
    onCopy: () -> Unit,
    onOpen: (() -> Unit)? = null,
) {
    val cs = MiuixTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(nbControlShape(12.dp))
            .background(cs.surfaceVariant)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MiuixTheme.textStyles.footnote2, color = cs.primary)
            Text(
                text = url,
                style = MiuixTheme.textStyles.body2,
                color = cs.onSurfaceVariantSummary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = onCopy, modifier = Modifier.size(44.dp)) {
            Icon(ReaderIcons.Copy, "Sao chép $label", modifier = Modifier.size(17.dp))
        }
        if (onOpen != null) {
            IconButton(onClick = onOpen, modifier = Modifier.size(44.dp)) {
                Icon(ReaderIcons.HtmlViewer, "Mở trình duyệt", modifier = Modifier.size(17.dp))
            }
        }
    }
}

@Composable
private fun SleepTimerCardContent(vm: PlayerViewModel, ui: UiState) {
    val cs = MiuixTheme.colorScheme
    val wide = useReaderWideLayout()
    var customMinutes by remember {
        mutableIntStateOf((ui.sleepTimer ?: 30).coerceIn(5, 180))
    }

    val timerActive = ui.sleepMode != SleepMode.OFF || ui.sleepTimer != null
    val presets: @Composable () -> Unit = {
        SheetSectionCard("Dừng phát") {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(15, 30, 45, 60).forEach { minutes ->
                    SelectableChipPill(
                        label = "$minutes phút",
                        selected = ui.sleepMode == SleepMode.MINUTES && ui.sleepTimer == minutes,
                        onClick = {
                            customMinutes = minutes
                            vm.setSleepTimer(minutes)
                        },
                    )
                }
                SelectableChipPill(
                    label = "Hết câu",
                    selected = ui.sleepMode == SleepMode.END_SENTENCE,
                    onClick = { vm.setSmartSleep(SleepMode.END_SENTENCE) },
                )
                SelectableChipPill(
                    label = "Hết chương",
                    selected = ui.sleepMode == SleepMode.END_CHAPTER,
                    onClick = { vm.setSmartSleep(SleepMode.END_CHAPTER) },
                )
            }
            if (timerActive) {
                val remaining = when (ui.sleepMode) {
                    SleepMode.END_SENTENCE -> "Dừng khi hết câu"
                    SleepMode.END_CHAPTER -> "Dừng khi hết chương"
                    else -> ui.sleepTimer?.let { "Còn khoảng $it phút" }.orEmpty()
                }
                Row(
                    Modifier.fillMaxWidth().padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(remaining, Modifier.weight(1f), color = cs.primary, style = MiuixTheme.textStyles.body2)
                    TextButton(
                        text = "Tắt hẹn giờ",
                        onClick = { vm.setSleepTimer(null) },
                        textStyle = MiuixTheme.textStyles.body2,
                        insideMargin = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }
    val custom: @Composable () -> Unit = {
        SheetSectionCard("Hẹn giờ tuỳ chỉnh") {
            val hours = customMinutes / 60
            val minutes = customMinutes % 60
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                NumberPicker(
                    value = hours,
                    onValueChange = { customMinutes = (it * 60 + minutes).coerceAtMost(180) },
                    modifier = Modifier.weight(1f),
                    range = 0..3,
                    visibleItemCount = 3,
                    itemHeight = if (wide) 36.dp else 44.dp,
                    label = { "$it giờ" },
                    textStyle = MiuixTheme.textStyles.title3,
                )
                NumberPicker(
                    value = minutes,
                    onValueChange = { customMinutes = (hours * 60 + it).coerceAtMost(180) },
                    modifier = Modifier.weight(1f),
                    range = 0..59,
                    visibleItemCount = 3,
                    itemHeight = if (wide) 36.dp else 44.dp,
                    enabled = hours < 3,
                    label = { "${it.toString().padStart(2, '0')} phút" },
                    textStyle = MiuixTheme.textStyles.title3,
                )
            }

            if (customMinutes < 5) {
                Text(
                    "Tối thiểu 5 phút",
                    style = MiuixTheme.textStyles.body2,
                    color = cs.onSurfaceVariantSummary,
                )
            }
            TextButton(
                text = "Bắt đầu hẹn giờ",
                onClick = { vm.setSleepTimer(customMinutes.coerceIn(5, 180)) },
                enabled = customMinutes >= 5,
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                textStyle = MiuixTheme.textStyles.body2,
                colors = ButtonDefaults.textButtonColorsPrimary(),
            )
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (wide && maxWidth >= 500.dp) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) { presets() }
                Column(Modifier.weight(1f)) { custom() }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                presets()
                custom()
            }
        }
    }
}

/**
 * Link-paste bottom sheet for analyzing and opening online stories.
 */
@Composable
fun PasteLinkDialog(vm: PlayerViewModel, ui: UiState) {
    val cs = MiuixTheme.colorScheme
    val coverCorner = rememberCoverCornerDp().coerceAtMost(18.dp)
    val p = ui.paste
    val clipboard = LocalClipboardManager.current
    val focusManager = LocalFocusManager.current
    val controlFill = cs.onSurface.copy(alpha = 0.10f)
    val url = p.url.trim()
    val validUrl = UrlPolicy.isHttpOrHttpsAllowed(url)
    val host = url.substringAfter("://", "").substringBefore('/').removePrefix("www.")

    fun pasteFromClipboard() {
        val clip = clipboard.getText()?.text?.trim().orEmpty()
        if (UrlPolicy.isHttpOrHttpsAllowed(clip)) vm.setPasteUrl(clip)
        else vm.markClipboardEmpty()
    }

    fun submitLink() {
        if (!validUrl) return
        focusManager.clearFocus()
        vm.analyzeLink(url)
    }

    ReaderDialog(
        show = ui.pasteOpen,
        title = "Mở từ liên kết",
        onDismissRequest = vm::closePaste,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().imePadding().heightIn(max = 320.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when {
                p.result != null -> {
                    val result = p.result
                    Box(
                        Modifier.fillMaxWidth().clip(nbControlShape(18.dp)).background(controlFill).padding(12.dp),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CoverArt(
                                result.story,
                                modifier = Modifier.size(56.dp, 76.dp),
                                corner = coverCorner,
                                sizeHintPx = 192,
                            )
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(result.story.title, style = MiuixTheme.textStyles.title4, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(
                                    result.story.author.ifBlank { result.source },
                                    style = MiuixTheme.textStyles.body2,
                                    color = cs.onSurfaceSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    TextButton(
                        text = "Nghe ngay",
                        onClick = {
                            vm.closePaste()
                            vm.openPlayer(result.story)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                            text = "Liên kết khác",
                            onClick = vm::clearPasteResult,
                            modifier = Modifier.weight(1f),
                            insideMargin = PaddingValues(8.dp),
                            textStyle = MiuixTheme.textStyles.body2,
                        )
                        val saved = ui.libraryItems.any { it.id == result.story.id }
                        TextButton(
                            text = if (saved) "Đã lưu" else "Lưu truyện",
                            onClick = { vm.saveToLibrary(result.story) },
                            enabled = !saved,
                            modifier = Modifier.weight(1f),
                            insideMargin = PaddingValues(8.dp),
                            textStyle = MiuixTheme.textStyles.body2,
                        )
                    }
                }
                p.analyzing -> {
                    Column(
                        Modifier.fillMaxWidth().clip(nbControlShape(18.dp)).background(controlFill).padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            PASTE_STEPS.getOrNull(p.step - 1) ?: "Đang tìm nội dung truyện",
                            style = MiuixTheme.textStyles.body1,
                        )
                        if (host.isNotBlank()) {
                            Text(host, style = MiuixTheme.textStyles.body2, color = cs.onSurfaceSecondary)
                        }
                        LinearProgressIndicator(
                            progress = { (p.step.toFloat() / PASTE_STEPS.size.coerceAtLeast(1)).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                        )
                    }
                }
                else -> {
                    TextField(
                        value = p.url,
                        onValueChange = vm::setPasteUrl,
                        leadingIcon = {
                            Icon(ReaderIcons.Link, null, Modifier.padding(start = 14.dp, end = 8.dp).size(20.dp))
                        },
                        trailingIcon = {
                            IconButton(onClick = ::pasteFromClipboard, modifier = Modifier.padding(end = 4.dp)) {
                                Icon(ReaderIcons.Paste, "Dán liên kết", Modifier.size(20.dp))
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 24.dp,
                        insideMargin = DpSize(10.dp, 10.dp),
                        textStyle = MiuixTheme.textStyles.body2,
                        colors = TextFieldDefaults.textFieldColors(
                            backgroundColor = controlFill,
                            labelColor = cs.onSurfaceSecondary,
                        ),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go, keyboardType = KeyboardType.Uri),
                        keyboardActions = KeyboardActions(onGo = { submitLink() }),
                        label = "Nhập hoặc dán liên kết",
                        useLabelAsPlaceholder = true,
                    )
                    val message = when {
                        p.error != null -> p.error
                        p.clipErr -> "Bộ nhớ tạm chưa có liên kết hợp lệ"
                        url.isNotEmpty() && !validUrl -> "Nhập liên kết HTTP hoặc HTTPS hợp lệ"
                        else -> null
                    }
                    if (message != null) {
                        Text(message, Modifier.padding(horizontal = 8.dp), color = cs.error, style = MiuixTheme.textStyles.body2)
                    }
                    TextButton(
                        text = "Mở truyện",
                        onClick = ::submitLink,
                        enabled = validUrl,
                        modifier = Modifier.fillMaxWidth(),
                        minHeight = 48.dp,
                        insideMargin = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        colors = ButtonDefaults.textButtonColorsPrimary(
                            disabledColor = controlFill,
                            disabledTextColor = cs.onSurface.copy(alpha = 0.62f),
                        ),
                    )
                }
            }
            TextButton(
                text = "Đóng",
                onClick = vm::closePaste,
                modifier = Modifier.fillMaxWidth(),
                minHeight = 44.dp,
                insideMargin = PaddingValues(vertical = 8.dp),
            )
        }
    }
}

/**
 * Bottom sheet displaying EPUB import progress, errors, or the imported book summary.
 */
@Composable
fun EpubImportModal(vm: PlayerViewModel, ui: UiState) {
    val e = ui.epubImport
    if (!e.importing && e.result == null && e.error == null) return

    val cs = MiuixTheme.colorScheme
    val coverCorner = rememberCoverCornerDp().coerceAtMost(18.dp)

    ReaderBottomSheet(
        show = true,
        insideMargin = DpSize.Zero,
        onDismissRequest = { if (!e.importing) vm.clearEpubImport() },
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 22.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(46.dp)
                        .clip(nbControlShape(16.dp))
                        .background(if (e.error != null) cs.errorContainer else cs.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    if (e.importing) {
                        CircularProgressIndicator(
                            Modifier.size(24.dp),
                            strokeWidth = 2.5.dp,
                        )
                    } else {
                        Icon(
                            if (e.error != null) ReaderIcons.Error1 else ReaderIcons.Read,
                            null,
                            tint = if (e.error != null) cs.onErrorContainer else cs.onPrimaryContainer,
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = when {
                            e.importing -> "Đang nhập EPUB"
                            e.error != null -> "Không thể nhập EPUB"
                            else -> "Sách đã sẵn sàng"
                        },
                        style = MiuixTheme.textStyles.title2,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        e.fileName.ifBlank { "Sách ngoại tuyến" },
                        style = MiuixTheme.textStyles.body1,
                        color = cs.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.height(18.dp))

            when {
                e.importing -> {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .nbCardSurface(shape = nbCardShape(24.dp), elevated = true)
                            .padding(horizontal = 22.dp, vertical = 26.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(CircleShape),
                            colors = ProgressIndicatorDefaults.progressIndicatorColors(backgroundColor = cs.surfaceVariant),
                        )
                        Spacer(Modifier.height(16.dp))
                        Text(
                            "Đang đọc mục lục và trích ảnh bìa…",
                            style = MiuixTheme.textStyles.title3,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(5.dp))
                        Text(
                            "Tệp được kiểm tra an toàn trước khi thêm vào thư viện.",
                            style = MiuixTheme.textStyles.body1,
                            color = cs.onSurfaceVariantSummary,
                        )
                    }
                }

                e.error != null -> {
                    Surface(
                        shape = nbCardShape(22.dp),
                        color = cs.errorContainer,
                        contentColor = cs.onErrorContainer,
                    ) {
                        Text(
                            e.error,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            style = MiuixTheme.textStyles.main,
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = vm::clearEpubImport,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp),
                        colors = ButtonDefaults.buttonColorsPrimary(),
                    ) {
                        Text("Đóng")
                    }
                }

                e.result != null -> {
                    val story = e.result.story
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .nbCardSurface(shape = nbCardShape(24.dp), elevated = true)
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CoverArt(
                            story.color,
                            story.coverUrl,
                            Modifier.size(width = 92.dp, height = 132.dp),
                            corner = coverCorner,
                            sizeHintPx = 300,
                            label = story.title,
                            fallbackKey = story.id,
                            shape = RoundedCornerShape(coverCorner),
                        )
                        Spacer(Modifier.width(15.dp))
                        Column(Modifier.weight(1f)) {
                            Surface(
                                shape = nbControlShape(9.dp),
                                color = cs.primaryContainer,
                                contentColor = cs.onPrimaryContainer,
                            ) {
                                Row(
                                    Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(ReaderIcons.AuthenticityCheck, null, Modifier.size(14.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("EPUB ngoại tuyến", style = MiuixTheme.textStyles.footnote1)
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(
                                story.title,
                                style = MiuixTheme.textStyles.title3,
                                fontWeight = FontWeight.Bold,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(5.dp))
                            Text(
                                story.author.ifBlank { "Không rõ tác giả" },
                                style = MiuixTheme.textStyles.body1,
                                color = cs.onSurfaceVariantSummary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                "${story.totalChapters} chương",
                                style = MiuixTheme.textStyles.subtitle,
                                color = cs.primary,
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = vm::listenImportedEpub,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp),
                        colors = ButtonDefaults.buttonColorsPrimary(),
                    ) {
                        Icon(ReaderIcons.Play, null, Modifier.size(23.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Nghe ngay", style = MiuixTheme.textStyles.title4)
                    }
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { vm.saveImportedEpub(true) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp),
                    ) {
                        Icon(ReaderIcons.AddBookmark, null, Modifier.size(19.dp))
                        Spacer(Modifier.width(7.dp))
                        Text("Lưu vào thư viện")
                    }
                }
            }
        }
    }
}

/**
 * Confirmation dialog for deleting all data associated with [UiState.storyToDelete].
 */
@Composable
fun DeleteDialogModal(vm: PlayerViewModel, ui: UiState) {
    val story = ui.storyToDelete
    val cs = MiuixTheme.colorScheme
    val storyToDelete = story ?: return
    ReaderDialog(
        show = true,
        title = "Xoá toàn bộ dữ liệu truyện?",
        summary = "Bạn có chắc chắn muốn xóa truyện “${storyToDelete.title}”? Thao tác sẽ xoá lịch sử, tiến độ, lịch sử chương, dữ liệu tải trước, cache và tệp EPUB trong app. Không thể hoàn tác.",
        onDismissRequest = { vm.askDelete(null) },
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        ) {
            TextButton(
                text = "Hủy",
                onClick = { vm.askDelete(null) },
            )
            TextButton(
                text = "Xóa",
                onClick = { vm.deleteFromLibrary(storyToDelete.id) },
                colors = readerDestructiveTextButtonColors(),
            )
        }
    }
}

@Composable
private fun SheetSectionCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        SmallTitle(title, insideMargin = PaddingValues(horizontal = 12.dp, vertical = 8.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            insideMargin = PaddingValues(14.dp),
            content = content,
        )
    }
}

@Composable
private fun SheetResetPill(
    label: String,
    isDefault: Boolean,
    onClick: () -> Unit,
) {
    val cs = MiuixTheme.colorScheme
    val shape = CircleShape
    Box(
        modifier = Modifier
            .nbPillButtonSurface(
                containerColor = if (isDefault) cs.secondaryContainer.copy(alpha = 0.55f) else Color.Transparent,
                borderColor = cs.dividerLine,
                shape = shape,
            )
            .clip(shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MiuixTheme.textStyles.footnote2,
            fontWeight = FontWeight.Medium,
            color = cs.onSurfaceVariantSummary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SelectableChipPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    TextButton(
        text = label,
        onClick = onClick,
        cornerRadius = 20.dp,
        minWidth = 0.dp,
        minHeight = 36.dp,
        insideMargin = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        textStyle = MiuixTheme.textStyles.footnote1,
        colors = if (selected) ButtonDefaults.textButtonColorsPrimary() else ButtonDefaults.textButtonColors(),
    )
}

@Composable
private fun QuickSentencePill(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        modifier = modifier,
        minWidth = 0.dp,
        minHeight = 42.dp,
        insideMargin = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
    ) {
        Icon(icon, null, Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text(label, style = MiuixTheme.textStyles.footnote1, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
