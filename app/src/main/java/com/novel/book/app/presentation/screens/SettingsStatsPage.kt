package com.novel.book.app.presentation.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.unit.dp
import com.novel.book.app.engine.Store
import com.novel.book.app.model.placeholderStory
import com.novel.book.app.presentation.LocalBottomBarInset
import com.novel.book.app.presentation.UiState
import com.novel.book.app.presentation.components.CoverArt
import com.novel.book.app.presentation.components.ReaderFilterTabs
import com.novel.book.app.presentation.components.ReaderIcons
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.time.DayOfWeek
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

private data class ChapterListeningRecord(val storyId: String, val lastListenedAt: Long)

private enum class ListeningPeriod(val label: String) {
    DAY("Ngày"), WEEK("Tuần"), MONTH("Tháng");

    fun start(date: LocalDate): LocalDate = when (this) {
        DAY -> date
        WEEK -> date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        MONTH -> date.withDayOfMonth(1)
    }

    fun shift(date: LocalDate, amount: Long): LocalDate = when (this) {
        DAY -> date.plusDays(amount)
        WEEK -> date.plusWeeks(amount)
        MONTH -> date.plusMonths(amount)
    }
}

@Composable
internal fun SettingsStatsPage(ui: UiState) {
    val records by produceState<List<ChapterListeningRecord>?>(null, ui.historyItems) {
        value = withContext(Dispatchers.IO) {
            Store.getAllChapterHistory().flatMap { (storyId, chapters) ->
                chapters.mapNotNull { chapter ->
                    (chapter["lastListenedAt"] as? JsonPrimitive)?.longOrNull
                        ?.takeIf { it > 0 }?.let { ChapterListeningRecord(storyId, it) }
                }
            }
        }
    }
    var periodIndex by rememberSaveable { mutableIntStateOf(0) }
    var offset by rememberSaveable { mutableIntStateOf(0) }
    val period = ListeningPeriod.entries[periodIndex]
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    val start = period.shift(period.start(today), offset.toLong())
    val end = period.shift(start, 1)
    val previous = period.shift(start, -1)
    val dateFormat = remember { DateTimeFormatter.ofPattern("dd/MM") }
    val monthFormat = remember { DateTimeFormatter.ofPattern("MM/yyyy") }
    val dayFormat = remember { DateTimeFormatter.ofPattern("dd/MM/yyyy") }
    val label = when (period) {
        ListeningPeriod.DAY -> if (offset == 0) "Hôm nay" else start.format(dayFormat)
        ListeningPeriod.WEEK -> "${start.format(dateFormat)} – ${end.minusDays(1).format(dateFormat)}"
        ListeningPeriod.MONTH -> "Tháng ${start.format(monthFormat)}"
    }

    val datedRecords = remember(records, zone) {
        records.orEmpty().map { record ->
            record to Instant.ofEpochMilli(record.lastListenedAt).atZone(zone)
        }
    }
    val current = remember(datedRecords, start, end) {
        datedRecords.filter { (_, date) -> date.toLocalDate() >= start && date.toLocalDate() < end }
    }
    val previousCount = remember(datedRecords, previous, start) {
        datedRecords.count { (_, date) -> date.toLocalDate() >= previous && date.toLocalDate() < start }
    }
    val counts = remember(current, period, start) {
        val buckets = when (period) {
            ListeningPeriod.DAY -> 24
            ListeningPeriod.WEEK -> 7
            ListeningPeriod.MONTH -> start.lengthOfMonth()
        }
        IntArray(buckets).apply {
            current.forEach { (_, date) ->
                val slot = when (period) {
                    ListeningPeriod.DAY -> date.hour
                    ListeningPeriod.WEEK -> date.dayOfWeek.value - 1
                    ListeningPeriod.MONTH -> date.dayOfMonth - 1
                }
                this[slot]++
            }
        }
    }
    val labels = when (period) {
        ListeningPeriod.DAY -> listOf("00:00", "06:00", "12:00", "18:00", "23:00")
        ListeningPeriod.WEEK -> listOf("T2", "T3", "T4", "T5", "T6", "T7", "CN")
        ListeningPeriod.MONTH -> listOf("1", "8", "15", "22", start.lengthOfMonth().toString())
    }
    val stories = remember(ui.historyItems, ui.libraryItems) {
        (ui.libraryItems + ui.historyItems).filterNot { it.id == placeholderStory.id }.associateBy { it.id }
    }
    val ranked = remember(current, stories) {
        current.groupingBy { it.first.storyId }.eachCount().entries
            .sortedByDescending { it.value }
            .mapNotNull { (id, count) -> stories[id]?.let { it to count } }
    }
    val cs = MiuixTheme.colorScheme
    val delta = current.size - previousCount

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = SettingsOuterPadding,
            top = LocalSettingsHeaderInset.current + 4.dp,
            end = SettingsOuterPadding,
            bottom = 28.dp + LocalBottomBarInset.current,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item("periods") {
            ReaderFilterTabs(
                tabs = ListeningPeriod.entries.map { it.label },
                selectedTabIndex = periodIndex,
                onTabSelected = {
                    periodIndex = it
                    offset = 0
                },
            )
        }
        item("chart") {
            Card(Modifier.fillMaxWidth(), insideMargin = PaddingValues(16.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { offset-- }) { Icon(ReaderIcons.Back, "Kỳ trước") }
                        Text(label, style = MiuixTheme.textStyles.body2)
                        IconButton(onClick = { offset++ }, enabled = offset < 0) {
                            Icon(ReaderIcons.Forward, "Kỳ sau", tint = if (offset < 0) cs.onSurface else cs.disabledOnSurface)
                        }
                    }
                    Text(
                        if (records == null) "Đang tải…" else "${current.size} chương",
                        style = MiuixTheme.textStyles.title2,
                    )
                    if (records != null) {
                        Text(
                            when {
                                delta > 0 -> "Tăng $delta chương so với kỳ trước"
                                delta < 0 -> "Giảm ${-delta} chương so với kỳ trước"
                                else -> "Bằng kỳ trước"
                            },
                            style = MiuixTheme.textStyles.body2,
                            color = cs.onSurfaceVariantSummary,
                        )
                    }
                    ChapterListeningChart(counts, labels)
                    Text(
                        "Tính theo lần nghe gần nhất được lưu của mỗi chương.",
                        style = MiuixTheme.textStyles.footnote1,
                        color = cs.onSurfaceVariantSummary,
                    )
                }
            }
        }
        if (records != null) {
            item("story_rankings") {
                Column {
                    SettingsSubHeader("Theo truyện")
                    SettingsPreferenceGroup {
                        if (ranked.isEmpty()) {
                            BasicComponent(title = "Chưa có truyện trong kỳ này")
                        }
                        ranked.take(10).forEach { (story, count) ->
                            BasicComponent(
                                title = story.title,
                                summary = story.author.takeIf { it.isNotBlank() },
                                startAction = {
                                    CoverArt(story, modifier = Modifier.size(width = 40.dp, height = 50.dp), corner = 8.dp)
                                },
                                endActions = {
                                    Text("$count chương", color = cs.onSurfaceVariantActions, style = MiuixTheme.textStyles.body2)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChapterListeningChart(counts: IntArray, labels: List<String>) {
    val cs = MiuixTheme.colorScheme
    val max = (((counts.maxOrNull() ?: 0) + 1) / 2 * 2).coerceAtLeast(2)
    val axisColor = cs.onSurface.copy(alpha = 0.14f)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f)) {
            Canvas(Modifier.fillMaxWidth().height(184.dp)) {
                val strokeWidth = 0.75.dp.toPx()
                repeat(3) { line ->
                    val y = size.height * line / 2f
                    drawLine(axisColor, Offset(0f, y), Offset(size.width, y), strokeWidth)
                }
                val dashed = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx()))
                labels.indices.forEach { index ->
                    val x = size.width * index / labels.lastIndex
                    drawLine(axisColor, Offset(x, 0f), Offset(x, size.height), strokeWidth, pathEffect = dashed)
                }
                val slotWidth = size.width / counts.size
                val barWidth = (slotWidth * 0.62f).coerceAtMost(22.dp.toPx())
                counts.forEachIndexed { index, count ->
                    if (count == 0) return@forEachIndexed
                    val height = size.height * count / max.toFloat()
                    drawRoundRect(
                        color = cs.primary,
                        topLeft = Offset(slotWidth * index + (slotWidth - barWidth) / 2f, size.height - height),
                        size = Size(barWidth, height),
                        cornerRadius = CornerRadius(minOf(5.dp.toPx(), barWidth / 2f, height / 2f)),
                    )
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                labels.forEach { Text(it, style = MiuixTheme.textStyles.footnote2, color = cs.onSurfaceVariantSummary) }
            }
        }
        Column(Modifier.height(184.dp), verticalArrangement = Arrangement.SpaceBetween) {
            listOf(max, max / 2, 0).forEach {
                Text(it.toString(), style = MiuixTheme.textStyles.footnote2, color = cs.onSurfaceVariantSummary)
            }
        }
    }
}
