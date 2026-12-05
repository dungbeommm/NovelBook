@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
)
package com.novel.book.app.presentation.components
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.statusBarsPadding

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Timelapse
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VolumeDown
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.novel.book.app.engine.ReadingEngine
import com.novel.book.app.engine.UrlPolicy
import com.novel.book.app.model.ChapterFilter
import com.novel.book.app.model.ChapterListenStatus
import com.novel.book.app.model.ChapterUiModel
import com.novel.book.app.model.PASTE_STEPS
import com.novel.book.app.model.ReaderFontFamily
import com.novel.book.app.model.SleepMode
import com.novel.book.app.model.Story
import com.novel.book.app.model.StoryIds
import com.novel.book.app.model.StorySourceType
import com.novel.book.app.model.Tab
import com.novel.book.app.model.UiStyle
import com.novel.book.app.model.chapTitle
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.ui.platform.LocalContext
import com.novel.book.app.SourceBrowserActivity
import com.novel.book.app.presentation.PlayerViewModel
import com.novel.book.app.presentation.openSettingsRoute
import com.novel.book.app.presentation.showVoiceActionStatus
import com.novel.book.app.presentation.UiState
import com.novel.book.app.presentation.collectAsStateSafe
import com.novel.book.app.presentation.motion.Motion
import com.novel.book.app.presentation.motion.rememberHaptics
import com.novel.book.app.presentation.openStoryDetail
import com.novel.book.app.presentation.setKaraokeAutoScroll
import com.novel.book.app.presentation.setPitch
import com.novel.book.app.presentation.setReaderFontFamily
import com.novel.book.app.presentation.theme.LocalUiStyleConfig
import com.novel.book.app.presentation.theme.UiStyleConfig
import com.novel.book.app.presentation.theme.nbCardShape
import com.novel.book.app.presentation.theme.nbCardSurface
import com.novel.book.app.presentation.theme.nbControlShape
import com.novel.book.app.presentation.theme.nbPillButtonSurface
import com.novel.book.app.presentation.theme.rememberCoverCornerDp
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
private fun sheetContainerColor(config: UiStyleConfig, cs: ColorScheme): Color = when {
    config.amoledDark && config.isDark -> Color(0xFF0A0A0D)
    config.style == UiStyle.MORNYE -> if (config.isDark) Color(0xFF15171E) else Color(0xFFF8F9FC)
    config.style == UiStyle.MINIMALIST -> if (config.isDark) Color(0xFF141613) else Color(0xFFFFFFFF)
    else -> cs.surfaceContainerLow
}

@Composable
private fun SheetDragHandle(cs: ColorScheme) {
    Box(
        Modifier
            .padding(top = 10.dp, bottom = 4.dp)
            .size(width = 36.dp, height = 4.dp)
            .clip(CircleShape)
            .background(cs.outlineVariant),
    )
}

private fun snapIncrement(value: Float, step: Float, min: Float, max: Float): Float =
    (((value / step).roundToInt()) * step).coerceIn(min, max)

/**
 * Player bottom sheet host handling `"chapters"`, `"speed"`, `"voice"`, `"sleep"`,
 * and `"audio"` / `"more"` / `"reading"` sheets.
 */
@Composable
fun PlayerSheetModal(vm: PlayerViewModel, ui: UiState) {
    val sheet = ui.sheet ?: return
    if (!ui.isPlayerOpen) return

    val cs = MaterialTheme.colorScheme
    val styleConfig = LocalUiStyleConfig.current

    ModalBottomSheet(
        onDismissRequest = vm::closeSheet,
        modifier = Modifier.statusBarsPadding().displayCutoutPadding(),
        containerColor = sheetContainerColor(styleConfig, cs),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = { SheetDragHandle(cs) },
    ) {
        when (sheet) {
            "chapters" -> ChapterListSheetContent(vm, ui)
            "speed" -> SpeedPitchSheetContent(vm, ui)
            "voice" -> VoicePickerSheetContent(vm, ui)
            "sleep" -> SleepTimerSheetContent(vm, ui)
            "audio", "more", "reading" -> ReadingControlsSheetContent(vm, ui)
        }
    }
}

@Composable
private fun ChapterListSheetContent(vm: PlayerViewModel, ui: UiState) {
    val cs = MaterialTheme.colorScheme
    var searchQuery by remember { mutableStateOf("") }
    val allItems = remember(ui.chapterItems, ui.chapterFilter, ui.tocTitles, ui.chapterNumber) {
        vm.filteredChapterItems().ifEmpty {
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

    LaunchedEffect(ui.sheet, allItems.size) {
        if (ui.sheet == "chapters" && items.isNotEmpty() && searchQuery.isBlank()) {
            listState.scrollToItem(currentIdx.coerceIn(0, items.lastIndex))
        }
    }

    Column(Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(bottom = 12.dp)) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 12.dp, top = 2.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    "Danh sách chương",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurface,
                )
                Text(
                    "${allItems.size} chương",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                )
            }
            IconButton(onClick = vm::closeSheet) {
                Icon(Icons.Filled.Close, contentDescription = "Đóng")
            }
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Tìm theo tên hoặc số chương") },
            leadingIcon = { Icon(Icons.Filled.Search, null, Modifier.size(20.dp)) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Filled.Close, "Xoá tìm kiếm", Modifier.size(18.dp))
                    }
                }
            },
            singleLine = true,
            shape = nbControlShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 10.dp),
        )

        Row(
            Modifier
                .padding(horizontal = 16.dp)
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(
                ChapterFilter.ALL to "Tất cả",
                ChapterFilter.LISTENING to "Đang nghe",
                ChapterFilter.HEARD to "Đã nghe",
            ).forEach { (id, label) ->
                val selected = ui.chapterFilter == id
                FilterChip(
                    selected = selected,
                    onClick = { vm.setChapterFilter(id) },
                    label = { Text(label) },
                    leadingIcon = if (selected) {
                        { Icon(Icons.Filled.Check, null, Modifier.size(16.dp)) }
                    } else {
                        null
                    },
                )
            }
        }

        if (items.isEmpty()) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "Không tìm thấy chương phù hợp",
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant,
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
                    val rowBg = if (item.isCurrent) cs.primaryContainer.copy(alpha = 0.36f) else Color.Transparent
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
                                        Icons.Filled.PlayArrow,
                                        contentDescription = "Đang phát",
                                        tint = cs.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                } else {
                                    Text(
                                        text = item.index.toString(),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = cs.onSurfaceVariant.copy(alpha = 0.72f),
                                        maxLines = 1,
                                    )
                                }
                            }
                            Text(
                                text = displayTitle,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (item.isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                color = when {
                                    item.isCurrent -> cs.primary
                                    isHeard -> cs.onSurfaceVariant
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
                                        Icons.Outlined.Lock,
                                        contentDescription = "Chương có khoá",
                                        tint = cs.tertiary,
                                        modifier = Modifier.size(15.dp),
                                    )
                                }
                                when {
                                    item.isCurrent -> {
                                        Text(
                                            text = if (ui.isPlaying) "Đang phát" else "Hiện tại",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Medium,
                                            color = cs.primary,
                                            maxLines = 1,
                                        )
                                    }
                                    item.status == ChapterListenStatus.IN_PROGRESS && item.progress > 0f -> {
                                        Text(
                                            text = "${(item.progress * 100).toInt()}%",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = cs.tertiary,
                                            maxLines = 1,
                                        )
                                    }
                                    item.status == ChapterListenStatus.COMPLETED -> {
                                        Icon(
                                            Icons.Filled.Check,
                                            contentDescription = "Đã nghe",
                                            tint = cs.primary.copy(alpha = 0.65f),
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                            }
                        }
                        if (!item.isCurrent) {
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 46.dp, end = 12.dp),
                                color = cs.outlineVariant.copy(alpha = 0.25f),
                            )
                        }
                    }
                }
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
private fun SpeedPitchSheetContent(vm: PlayerViewModel, ui: UiState) {
    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 24.dp)
            .padding(top = 6.dp, bottom = 26.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        SimpleSliderSection(
            title = "Tốc độ",
            value = ui.speed.coerceIn(0.5f, 3.0f),
            min = 0.5f,
            max = 3.0f,
            minLabel = "0,5",
            maxLabel = "3,0",
            decreaseDescription = "Giảm tốc độ",
            increaseDescription = "Tăng tốc độ",
            resetDescription = "Đặt lại tốc độ mặc định",
            onDecrease = { vm.setSpeed(snapIncrement(ui.speed - 0.1f, 0.05f, 0.5f, 3.0f), closeSheet = false) },
            onIncrease = { vm.setSpeed(snapIncrement(ui.speed + 0.1f, 0.05f, 0.5f, 3.0f), closeSheet = false) },
            onValueChange = { raw -> vm.setSpeed(snapIncrement(raw, 0.05f, 0.5f, 3.0f), closeSheet = false) },
            onReset = { vm.setSpeed(1.0f, closeSheet = false) },
        )

        SimpleSliderSection(
            title = "Độ cao",
            value = ui.pitch.coerceIn(0.5f, 2.0f),
            min = 0.5f,
            max = 2.0f,
            minLabel = "0,5",
            maxLabel = "2,0",
            decreaseDescription = "Giảm độ cao",
            increaseDescription = "Tăng độ cao",
            resetDescription = "Đặt lại độ cao mặc định",
            onDecrease = { vm.setPitch(snapIncrement(ui.pitch - 0.05f, 0.05f, 0.5f, 2.0f)) },
            onIncrease = { vm.setPitch(snapIncrement(ui.pitch + 0.05f, 0.05f, 0.5f, 2.0f)) },
            onValueChange = { raw -> vm.setPitch(snapIncrement(raw, 0.05f, 0.5f, 2.0f)) },
            onReset = { vm.setPitch(1.0f) },
        )
    }
}

@Composable
private fun SimpleSliderSection(
    title: String,
    value: Float,
    min: Float,
    max: Float,
    minLabel: String,
    maxLabel: String,
    decreaseDescription: String,
    increaseDescription: String,
    resetDescription: String,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
    onValueChange: (Float) -> Unit,
    onReset: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val displayValue = remember(value) {
        val rounded = (Math.round(value * 100f) / 100f)
        if (abs(rounded - rounded.toInt()) < 0.005f) {
            rounded.toInt().toString()
        } else {
            String.format(Locale.getDefault(), "%.2f", rounded)
                .trimEnd('0')
                .trimEnd(',', '.')
        }
    }

    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onDecrease, enabled = value > min) {
                Icon(Icons.Filled.Remove, decreaseDescription)
            }
            Text(
                displayValue,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            IconButton(onClick = onIncrease, enabled = value < max) {
                Icon(Icons.Filled.Add, increaseDescription)
            }
            IconButton(onClick = onReset, enabled = abs(value - 1.0f) >= 0.01f) {
                Icon(Icons.Filled.Refresh, resetDescription)
            }
        }

        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = min..max,
            modifier = Modifier.fillMaxWidth(),
        )

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(minLabel, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            Text(maxLabel, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
        }
    }
}

@Composable
private fun VoicePickerSheetContent(vm: PlayerViewModel, ui: UiState) {
    val cs = MaterialTheme.colorScheme

    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 26.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Giọng đọc",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = vm::closeSheet) {
                Icon(Icons.Filled.Close, "Đóng")
            }
        }

        Spacer(Modifier.height(6.dp))

        val customTabKey = "__custom__"
        val engineTabs = remember(ui.voiceGroups, ui.customVoices) {
            buildList {
                if (ui.customVoices.isNotEmpty()) {
                    add(customTabKey to "Nhân bản (${ui.customVoices.size})")
                }
                ui.voiceGroups.forEach { group ->
                    add(group.name to "${group.name} (${group.voices.size})")
                }
            }
        }
        val activeEngineKey = remember(ui.selectedVoice, ui.voiceGroups, ui.customVoices) {
            when {
                ui.customVoices.any { it.id == ui.selectedVoice } -> customTabKey
                else -> ui.voiceGroups.firstOrNull { group ->
                    group.voices.any { it.id == ui.selectedVoice }
                }?.name
            }
        }
        var selectedEngineKey by remember(engineTabs) {
            mutableStateOf(
                activeEngineKey?.takeIf { key -> engineTabs.any { it.first == key } }
                    ?: engineTabs.firstOrNull()?.first
            )
        }
        if (selectedEngineKey != null && engineTabs.none { it.first == selectedEngineKey }) {
            selectedEngineKey = activeEngineKey ?: engineTabs.firstOrNull()?.first
        }

        if (engineTabs.isEmpty()) {
            Text(
                "Không tìm thấy giọng đang bật. Vào Cài đặt → Quản lý giọng AI để bật hoặc cấu hình provider.",
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 12.dp),
            )
        } else {
            SectionLabel("Chọn nguồn giọng")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                engineTabs.forEach { (key, label) ->
                    val isSelectedTab = selectedEngineKey == key
                    val hasActiveVoice = activeEngineKey == key
                    FilterChip(
                        selected = isSelectedTab,
                        onClick = { selectedEngineKey = key },
                        shape = nbControlShape(14.dp),
                        label = {
                            Text(
                                text = label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        leadingIcon = if (hasActiveVoice) {
                            {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(if (isSelectedTab) cs.onSecondaryContainer else cs.primary)
                                )
                            }
                        } else null,
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            if (selectedEngineKey == customTabKey) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ui.customVoices.forEach { custom ->
                        val canSelectDirectly = custom.id.contains(':')
                        val selected = custom.id == ui.selectedVoice
                        val audioPath = custom.audioPath?.takeIf { it.isNotBlank() }
                        val localAudioFile by produceState<java.io.File?>(initialValue = null, key1 = audioPath) {
                            value = if (audioPath == null) {
                                null
                            } else {
                                withContext(Dispatchers.IO) {
                                    java.io.File(audioPath).takeIf { it.isFile }
                                }
                            }
                        }
                        val resolvedFile = localAudioFile
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .nbCardSurface(
                                    shape = nbControlShape(16.dp),
                                    containerColor = if (selected) cs.primaryContainer.copy(alpha = 0.4f) else null,
                                    active = selected,
                                )
                                .clip(nbControlShape(16.dp))
                                .clickable {
                                    if (canSelectDirectly) {
                                        vm.setVoice(custom.id)
                                    } else if (resolvedFile != null) {
                                        vm.previewVoiceModel(resolvedFile.absolutePath)
                                    } else if (!custom.audioPath.isNullOrBlank()) {
                                        vm.showVoiceActionStatus("Không tìm thấy tệp âm thanh cục bộ cho giọng \"${custom.name}\".")
                                    } else {
                                        vm.closeSheet()
                                        vm.closePlayer()
                                        vm.openSettingsRoute(com.novel.book.app.presentation.screens.SettingsRoute.VOICE_MODELS)
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SpeakerAvatar(name = custom.name, gender = custom.gender, size = 38.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    custom.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    "${custom.language.uppercase()} · ${custom.gender} · ${custom.durationSec}s",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (selected) {
                                Icon(Icons.Filled.Check, null, tint = cs.primary)
                            } else {
                                Surface(
                                    shape = CircleShape,
                                    color = cs.secondaryContainer,
                                    contentColor = cs.onSecondaryContainer,
                                ) {
                                    Text(
                                        if (resolvedFile != null && !canSelectDirectly) "Nghe thử" else "Tuỳ chỉnh",
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                val activeGroup = ui.voiceGroups.firstOrNull { it.name == selectedEngineKey }
                    ?: ui.voiceGroups.firstOrNull()
                if (activeGroup != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        activeGroup.voices.forEach { voice ->
                            val selected = voice.id == ui.selectedVoice
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .nbCardSurface(
                                        shape = nbControlShape(16.dp),
                                        containerColor = if (selected) cs.primaryContainer.copy(alpha = 0.42f) else null,
                                        active = selected,
                                    )
                                    .clip(nbControlShape(16.dp))
                                    .clickable { vm.setVoice(voice.id) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                SpeakerAvatar(name = voice.label, gender = voice.gender, size = 38.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        voice.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (voice.sub.isNotBlank()) {
                                        Text(
                                            voice.sub,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = cs.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                if (selected) {
                                    Icon(Icons.Filled.Check, null, tint = cs.primary)
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun SleepTimerSheetContent(vm: PlayerViewModel, ui: UiState) {
    val cs = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 26.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(46.dp)
                    .clip(nbControlShape(15.dp))
                    .background(cs.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Bedtime, null, tint = cs.onPrimaryContainer)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Hẹn giờ ngủ", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("Tự động giảm âm lượng và dừng phát", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            }
            IconButton(onClick = vm::closeSheet) {
                Icon(Icons.Filled.Close, "Đóng")
            }
        }

        SleepTimerCardContent(vm, ui)

        OutlinedButton(
            onClick = { vm.openSheet("audio") },
            shape = nbControlShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Filled.Tune, null, Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Mở đầy đủ điều khiển phát")
        }
    }
}

@Composable
private fun ReadingControlsSheetContent(vm: PlayerViewModel, ui: UiState) {
    val cs = MaterialTheme.colorScheme
    val story = ui.activeStory
    val scope = rememberCoroutineScope()
    var offlineStatus by remember(ui.sheet, story?.chapterUrl) {
        mutableStateOf(
            if (story?.sourceType == StorySourceType.EPUB) "Đã sẵn sàng ngoại tuyến (EPUB)" else null,
        )
    }
    var downloadingChapter by remember { mutableStateOf(false) }

    val savedInLibrary = remember(ui.libraryItems, story?.id) {
        story != null && ui.libraryItems.any { it.id == story.id }
    }

    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(48.dp)
                    .clip(nbControlShape(16.dp))
                    .background(cs.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Tune, null, tint = cs.onPrimaryContainer)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Điều khiển phát", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("Âm thanh, phông chữ, hẹn giờ & ngoại tuyến", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            }
            IconButton(onClick = vm::closeSheet) {
                Icon(Icons.Filled.Close, "Đóng")
            }
        }

        // Card 1: Volume, Font Size & Font Family
        SheetSectionCard(Icons.Filled.VolumeUp, "Âm thanh & chữ lời truyện") {
            Text("Âm lượng ${(ui.playerVolume * 100).roundToInt()}%", style = MaterialTheme.typography.labelLarge)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.VolumeDown, null, Modifier.size(20.dp), tint = cs.onSurfaceVariant)
                M3ExpressiveSlider(
                    value = ui.playerVolume,
                    onValueChange = vm::setPlayerVolume,
                    valueRange = 0f..1f,
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                )
                Icon(Icons.Filled.VolumeUp, null, Modifier.size(20.dp), tint = cs.onSurfaceVariant)
            }

            Spacer(Modifier.height(6.dp))
            Text("Cỡ chữ lời truyện ${ui.karaokeFontSize}px", style = MaterialTheme.typography.labelLarge)
            M3ExpressiveSlider(
                value = ui.karaokeFontSize.toFloat().coerceIn(14f, 34f),
                onValueChange = { vm.setKaraokeFont(it.roundToInt().coerceIn(14, 34)) },
                valueRange = 14f..34f,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(6.dp))
            Text("Phông chữ trình đọc", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ReaderFontFamily.entries.forEach { font ->
                    val selected = ui.readerFontFamily == font
                    val fontPreview = when (font) {
                        ReaderFontFamily.SYSTEM -> FontFamily.Default
                        ReaderFontFamily.SERIF -> FontFamily.Serif
                        ReaderFontFamily.SANS -> FontFamily.SansSerif
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 42.dp)
                            .nbPillButtonSurface(
                                containerColor = if (selected) cs.primaryContainer else cs.surface,
                                borderColor = if (selected) cs.primary else cs.outlineVariant,
                                shape = nbControlShape(14.dp),
                            )
                            .clip(nbControlShape(14.dp))
                            .clickable { vm.setReaderFontFamily(font) }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = font.label,
                            fontFamily = fontPreview,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) cs.onPrimaryContainer else cs.onSurface,
                        )
                    }
                }
            }
        }

        // Card 2: Quick Playback & Toggles
        SheetSectionCard(Icons.Filled.FastForward, "Thao tác & phát tự động") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QuickSentencePill(Icons.Filled.SkipPrevious, "Câu trước", Modifier.weight(1f)) { vm.skipSentence(-1) }
                QuickSentencePill(Icons.Filled.Replay, "Nghe lại", Modifier.weight(1f)) { vm.replay() }
                QuickSentencePill(Icons.Filled.SkipNext, "Câu sau", Modifier.weight(1f)) { vm.skipSentence(1) }
            }
            Spacer(Modifier.height(10.dp))
            ModalSwitchRow(
                title = "Tự động chuyển chương",
                subtitle = "Phát tiếp khi hết chương",
                checked = ui.autoNextChapter,
                onCheckedChange = { vm.toggleAutoNext() },
            )
            ModalSwitchRow(
                title = "Lặp chương",
                subtitle = "Phát lại từ đầu khi kết thúc",
                checked = ui.loop,
                onCheckedChange = { vm.toggleLoop() },
            )
            ModalSwitchRow(
                title = "Cuộn karaoke mượt",
                subtitle = "Tự động cuộn theo câu đang đọc",
                checked = ui.karaokeAutoScroll,
                onCheckedChange = vm::setKaraokeAutoScroll,
            )
            ModalSwitchRow(
                title = "Nhớ giọng theo truyện",
                checked = ui.voiceProfileEnabled,
                onCheckedChange = { vm.toggleVoiceProfile() },
            )
        }

        // Card 3: Sleep Timer
        SheetSectionCard(Icons.Filled.Bedtime, "Hẹn giờ ngủ") {
            SleepTimerCardContent(vm, ui)
        }

        // Card 4: Library & Offline Chapter
        if (story != null) {
            SheetSectionCard(Icons.Filled.BookmarkAdd, "Thư viện & ngoại tuyến") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilledTonalButton(
                        onClick = { vm.saveToLibrary(story) },
                        shape = nbControlShape(16.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) {
                        Icon(
                            if (savedInLibrary) Icons.Filled.Check else Icons.Filled.BookmarkAdd,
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
                        shape = nbControlShape(16.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) {
                        if (downloadingChapter) {
                            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = cs.onPrimary)
                        } else {
                            Icon(Icons.Outlined.CloudDownload, null, Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text("Tải chương", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                offlineStatus?.let { msg ->
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.primary,
                    )
                }
            }

            // Card 5: NovelBook-style Book & Active Chapter Link info ("URL nguồn" + "Liên kết chương")
            SheetSectionCard(Icons.Outlined.Info, "Thông tin truyện & liên kết chương") {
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
                OutlinedButton(
                    onClick = { vm.openStoryDetail(story) },
                    shape = nbControlShape(14.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp),
                ) {
                    Icon(Icons.Filled.MenuBook, null, Modifier.size(18.dp))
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
}

@Composable
private fun PlayerLinkInfoRow(
    label: String,
    url: String,
    onCopy: () -> Unit,
    onOpen: (() -> Unit)? = null,
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(nbControlShape(12.dp))
            .background(cs.surfaceContainerLow)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = cs.primary)
            Text(
                text = url,
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = onCopy, modifier = Modifier.size(44.dp)) {
            Icon(Icons.Outlined.ContentCopy, "Sao chép $label", modifier = Modifier.size(17.dp))
        }
        if (onOpen != null) {
            IconButton(onClick = onOpen, modifier = Modifier.size(44.dp)) {
                Icon(Icons.Outlined.Public, "Mở trình duyệt", modifier = Modifier.size(17.dp))
            }
        }
    }
}

@Composable
private fun SleepTimerCardContent(vm: PlayerViewModel, ui: UiState) {
    val cs = MaterialTheme.colorScheme
    var customMinutes by remember(ui.sheet, ui.sleepTimer) {
        mutableIntStateOf((ui.sleepTimer ?: 30).coerceIn(5, 180))
    }

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SelectableChipPill(
            label = "Tắt",
            selected = ui.sleepTimer == null && ui.sleepMode == SleepMode.OFF,
            onClick = { vm.setSleepTimer(null) },
        )
        listOf(15, 30, 45, 60).forEach { mins ->
            SelectableChipPill(
                label = "${mins}p",
                selected = ui.sleepMode == SleepMode.MINUTES && ui.sleepTimer == mins,
                onClick = {
                    customMinutes = mins
                    vm.setSleepTimer(mins)
                },
            )
        }
        SelectableChipPill(
            label = "Hết câu",
            selected = ui.sleepMode == SleepMode.END_SENTENCE,
            onClick = {
                vm.setSmartSleep(if (ui.sleepMode == SleepMode.END_SENTENCE) SleepMode.OFF else SleepMode.END_SENTENCE)
            },
        )
        SelectableChipPill(
            label = "Hết chương",
            selected = ui.sleepMode == SleepMode.END_CHAPTER,
            onClick = {
                vm.setSmartSleep(if (ui.sleepMode == SleepMode.END_CHAPTER) SleepMode.OFF else SleepMode.END_CHAPTER)
            },
        )
    }

    Spacer(Modifier.height(12.dp))
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        RoundStepperButton(
            icon = Icons.Filled.Remove,
            contentDescription = "Giảm phút",
            enabled = customMinutes > 5,
            onClick = { customMinutes = (customMinutes - 5).coerceAtLeast(5) },
        )
        Column(Modifier.width(116.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$customMinutes", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text("phút", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
        }
        RoundStepperButton(
            icon = Icons.Filled.Add,
            contentDescription = "Tăng phút",
            enabled = customMinutes < 180,
            onClick = { customMinutes = (customMinutes + 5).coerceAtMost(180) },
        )
    }

    M3ExpressiveSlider(
        value = customMinutes.toFloat(),
        onValueChange = { customMinutes = ((it / 5f).roundToInt() * 5).coerceIn(5, 180) },
        valueRange = 5f..180f,
        modifier = Modifier.fillMaxWidth(),
    )

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = { vm.setSleepTimer(null) },
            shape = nbControlShape(16.dp),
            modifier = Modifier.weight(1f),
        ) {
            Text("Tắt hẹn giờ", maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Button(
            onClick = { vm.setSleepTimer(customMinutes) },
            shape = nbControlShape(16.dp),
            modifier = Modifier.weight(1f),
        ) {
            Icon(Icons.Filled.Timer, null, Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Bắt đầu", maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }

    ui.sleepTimer?.let { left ->
        Spacer(Modifier.height(8.dp))
        Text(
            "Còn khoảng $left phút",
            style = MaterialTheme.typography.labelLarge,
            color = cs.primary,
        )
    }
}

/**
 * Link-paste bottom sheet for analyzing and opening online stories.
 */
@Composable
fun PasteSheetModal(vm: PlayerViewModel, ui: UiState) {
    if (!ui.pasteOpen) return
    val cs = MaterialTheme.colorScheme
    val styleConfig = LocalUiStyleConfig.current
    val coverCorner = rememberCoverCornerDp().coerceAtMost(18.dp)
    val p = ui.paste
    val clipboard = LocalClipboardManager.current
    val url = p.url.trim()
    val validUrl = UrlPolicy.isHttpOrHttpsAllowed(url)
    val host = url.substringAfter("://", "").substringBefore('/').removePrefix("www.")

    fun pasteFromClipboard() {
        val clip = clipboard.getText()?.text?.trim().orEmpty()
        if (UrlPolicy.isHttpOrHttpsAllowed(clip)) vm.setPasteUrl(clip)
        else vm.markClipboardEmpty()
    }

    ModalBottomSheet(
        onDismissRequest = vm::closePaste,
        modifier = Modifier.statusBarsPadding().displayCutoutPadding(),
        containerColor = sheetContainerColor(styleConfig, cs),
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
        dragHandle = { SheetDragHandle(cs) },
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .imePadding()
                .padding(bottom = 22.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(46.dp)
                        .clip(nbControlShape(16.dp))
                        .background(cs.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.Link, null, tint = cs.onPrimaryContainer, modifier = Modifier.size(23.dp))
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    text = when {
                        p.result != null -> "Truyện đã sẵn sàng"
                        p.analyzing -> "Đang mở liên kết"
                        else -> "Mở truyện từ liên kết"
                    },
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                IconButton(onClick = vm::closePaste) {
                    Icon(Icons.Filled.Close, "Đóng")
                }
            }
            Spacer(Modifier.height(18.dp))

            when {
                p.result != null -> {
                    val result = p.result
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .nbCardSurface(shape = nbCardShape(24.dp), elevated = true)
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CoverArt(
                            colorHex = result.story.color,
                            imageUrl = result.story.coverUrl,
                            modifier = Modifier.size(width = 82.dp, height = 112.dp),
                            corner = coverCorner,
                            sizeHintPx = 260,
                            fallbackKey = result.story.id,
                            shape = RoundedCornerShape(coverCorner),
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Surface(
                                shape = CircleShape,
                                color = cs.primaryContainer,
                                contentColor = cs.onPrimaryContainer,
                            ) {
                                Row(
                                    Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Filled.CheckCircle, null, Modifier.size(14.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("Đã nhận diện", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                            Spacer(Modifier.height(9.dp))
                            Text(
                                result.story.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                result.story.author.ifBlank { result.source },
                                style = MaterialTheme.typography.bodyMedium,
                                color = cs.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = {
                            vm.closePaste()
                            vm.openPlayer(result.story)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp),
                        shape = nbControlShape(18.dp),
                    ) {
                        Icon(Icons.Filled.PlayArrow, null, Modifier.size(23.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Nghe ngay", style = MaterialTheme.typography.titleSmall)
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(onClick = vm::clearPasteResult) {
                            Text("Liên kết khác")
                        }
                        TextButton(onClick = { vm.saveToLibrary(result.story) }) {
                            Icon(Icons.Filled.BookmarkAdd, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Lưu thư viện")
                        }
                    }
                }

                p.analyzing -> {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .nbCardSurface(shape = nbCardShape(24.dp), elevated = true)
                            .padding(horizontal = 20.dp, vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        CircularProgressIndicator(Modifier.size(32.dp), strokeWidth = 3.dp)
                        Spacer(Modifier.height(15.dp))
                        Text(
                            PASTE_STEPS.getOrNull(p.step - 1) ?: "Đang tìm nội dung truyện",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (host.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(host, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                        }
                        Spacer(Modifier.height(18.dp))
                        LinearProgressIndicator(
                            progress = { (p.step.toFloat() / PASTE_STEPS.size.coerceAtLeast(1)).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(CircleShape),
                            trackColor = cs.surfaceVariant,
                        )
                    }
                }

                else -> {
                    val hasError = p.error != null || p.clipErr || (url.isNotBlank() && !validUrl)
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .nbCardSurface(
                                shape = nbCardShape(24.dp),
                                elevated = true,
                            )
                            .padding(12.dp),
                    ) {
                        OutlinedTextField(
                            value = p.url,
                            onValueChange = vm::setPasteUrl,
                            placeholder = { Text("Dán liên kết truyện hoặc chương") },
                            leadingIcon = { Icon(Icons.Outlined.Link, null) },
                            trailingIcon = {
                                if (p.url.isNotBlank()) {
                                    IconButton(onClick = { vm.setPasteUrl("") }) {
                                        Icon(Icons.Filled.Close, "Xóa")
                                    }
                                } else {
                                    IconButton(onClick = ::pasteFromClipboard) {
                                        Icon(Icons.Outlined.ContentPaste, "Dán")
                                    }
                                }
                            },
                            supportingText = {
                                val message = when {
                                    p.error != null -> p.error
                                    p.clipErr -> "Bộ nhớ tạm không có liên kết hợp lệ"
                                    url.isNotBlank() && !validUrl -> "Chỉ hỗ trợ liên kết HTTPS hợp lệ"
                                    host.isNotBlank() -> host
                                    else -> "App tự nhận diện nguồn và chương đầu"
                                }
                                Text(
                                    message.orEmpty(),
                                    color = if (hasError) cs.error else cs.onSurfaceVariant,
                                )
                            },
                            isError = hasError,
                            singleLine = true,
                            shape = nbControlShape(18.dp),
                            modifier = Modifier.fillMaxWidth(),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                            keyboardActions = KeyboardActions(onGo = { if (validUrl) vm.analyzeLink(url) }),
                        )
                        if (p.url.isBlank()) {
                            Spacer(Modifier.height(6.dp))
                            TextButton(
                                onClick = ::pasteFromClipboard,
                                modifier = Modifier.align(Alignment.End),
                            ) {
                                Icon(Icons.Outlined.ContentPaste, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Dán từ bộ nhớ")
                            }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = { vm.analyzeLink(url) },
                        enabled = validUrl,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp),
                        shape = nbControlShape(18.dp),
                    ) {
                        Icon(Icons.Filled.AutoAwesome, null, Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Mở truyện", style = MaterialTheme.typography.titleSmall)
                    }
                }
            }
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

    val cs = MaterialTheme.colorScheme
    val styleConfig = LocalUiStyleConfig.current
    val coverCorner = rememberCoverCornerDp().coerceAtMost(18.dp)

    ModalBottomSheet(
        onDismissRequest = { if (!e.importing) vm.clearEpubImport() },
        modifier = Modifier.statusBarsPadding().displayCutoutPadding(),
        containerColor = sheetContainerColor(styleConfig, cs),
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
        dragHandle = { SheetDragHandle(cs) },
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
                        CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.5.dp)
                    } else {
                        Icon(
                            if (e.error != null) Icons.Filled.ErrorOutline else Icons.Filled.MenuBook,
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
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        e.fileName.ifBlank { "Sách ngoại tuyến" },
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (!e.importing) {
                    IconButton(onClick = vm::clearEpubImport) {
                        Icon(Icons.Filled.Close, "Đóng")
                    }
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
                            trackColor = cs.surfaceVariant,
                        )
                        Spacer(Modifier.height(16.dp))
                        Text(
                            "Đang đọc mục lục và trích ảnh bìa…",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(5.dp))
                        Text(
                            "Tệp được kiểm tra an toàn trước khi thêm vào thư viện.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = cs.onSurfaceVariant,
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
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = vm::clearEpubImport,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp),
                        shape = nbControlShape(17.dp),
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
                                    Icon(Icons.Filled.CheckCircle, null, Modifier.size(14.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("EPUB ngoại tuyến", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(
                                story.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(5.dp))
                            Text(
                                story.author.ifBlank { "Không rõ tác giả" },
                                style = MaterialTheme.typography.bodyMedium,
                                color = cs.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                "${story.totalChapters} chương",
                                style = MaterialTheme.typography.labelLarge,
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
                        shape = nbControlShape(18.dp),
                    ) {
                        Icon(Icons.Filled.PlayArrow, null, Modifier.size(23.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Nghe ngay", style = MaterialTheme.typography.titleSmall)
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { vm.saveImportedEpub(true) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp),
                        shape = nbControlShape(17.dp),
                    ) {
                        Icon(Icons.Filled.BookmarkAdd, null, Modifier.size(19.dp))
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
    val cs = MaterialTheme.colorScheme
    val styleConfig = LocalUiStyleConfig.current
    val haptics = rememberHaptics()
    var renderedStory by remember { mutableStateOf<Story?>(story) }
    val visibility = remember { MutableTransitionState(false) }

    LaunchedEffect(story) {
        if (story != null) {
            renderedStory = story
            visibility.targetState = true
        } else {
            visibility.targetState = false
        }
    }
    LaunchedEffect(visibility.isIdle, visibility.currentState, story) {
        if (visibility.isIdle && !visibility.currentState && story == null) {
            renderedStory = null
        }
    }

    val current = renderedStory ?: return
    Dialog(onDismissRequest = { vm.askDelete(null) }) {
        AnimatedVisibility(
            visibleState = visibility,
            enter = Motion.overlayScaleFadeEnter(styleConfig.smoothAnimations),
            exit = Motion.overlayScaleFadeExit(styleConfig.smoothAnimations),
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .nbCardSurface(
                        shape = nbCardShape(28.dp),
                        elevated = true,
                        containerColor = sheetContainerColor(styleConfig, cs),
                    )
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
            ) {
                Box(
                    Modifier
                        .size(52.dp)
                        .clip(nbControlShape(17.dp))
                        .background(cs.errorContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Warning, null, tint = cs.onErrorContainer)
                }
                Spacer(Modifier.height(18.dp))
                Text(
                    "Xoá toàn bộ dữ liệu truyện?",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "Bạn có chắc chắn muốn xóa truyện “${current.title}”? Thao tác sẽ xoá lịch sử, tiến độ, lịch sử chương, dữ liệu tải trước, cache và tệp EPUB trong app. Không thể hoàn tác.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant,
                )
                Spacer(Modifier.height(22.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                ) {
                    TextButton(onClick = {
                        haptics.tap()
                        vm.askDelete(null)
                    }) {
                        Text("Hủy")
                    }
                    Button(
                        onClick = {
                            haptics.snap()
                            vm.deleteFromLibrary(current.id)
                        },
                        shape = nbControlShape(50.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = cs.errorContainer,
                            contentColor = cs.onErrorContainer,
                        ),
                    ) {
                        Icon(Icons.Filled.Delete, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Xóa")
                    }
                }
            }
        }
    }
}

@Composable
private fun SheetSectionCard(
    icon: ImageVector,
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxWidth()
            .nbCardSurface(shape = nbCardShape(24.dp), elevated = true)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = cs.primary)
            Spacer(Modifier.width(9.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(12.dp))
        content()
    }
}

@Composable
private fun RoundStepperButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .size(40.dp)
            .nbPillButtonSurface(
                containerColor = if (enabled) cs.secondaryContainer else cs.secondaryContainer.copy(alpha = 0.45f),
                shape = CircleShape,
            )
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = contentDescription,
            tint = if (enabled) cs.onSecondaryContainer else cs.onSecondaryContainer.copy(alpha = 0.38f),
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun SheetResetPill(
    label: String,
    isDefault: Boolean,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val shape = CircleShape
    Box(
        modifier = Modifier
            .nbPillButtonSurface(
                containerColor = if (isDefault) cs.secondaryContainer.copy(alpha = 0.55f) else Color.Transparent,
                borderColor = cs.outlineVariant,
                shape = shape,
            )
            .clip(shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = cs.onSurfaceVariant,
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
    val cs = MaterialTheme.colorScheme
    val shape = nbControlShape(50.dp)
    Box(
        modifier = Modifier
            .nbPillButtonSurface(
                containerColor = if (selected) cs.primaryContainer else Color.Transparent,
                borderColor = if (selected) cs.primary else cs.outlineVariant,
                shape = shape,
            )
            .clip(shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) cs.onPrimaryContainer else cs.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun QuickSentencePill(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val shape = nbControlShape(15.dp)
    Row(
        modifier = modifier
            .heightIn(min = 44.dp)
            .nbPillButtonSurface(containerColor = cs.secondaryContainer, shape = shape)
            .clip(shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(18.dp), tint = cs.onSecondaryContainer)
        Spacer(Modifier.width(5.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = cs.onSecondaryContainer,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ModalSwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            }
        }
        M3ExpressiveSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            showCheck = true,
        )
    }
}
