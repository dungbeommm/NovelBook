package com.novel.book.app.presentation.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.novel.book.app.engine.Store
import com.novel.book.app.model.StoryCategory
import com.novel.book.app.model.Story
import com.novel.book.app.model.placeholderStory
import com.novel.book.app.presentation.ChapterActivity
import com.novel.book.app.presentation.chapterActivity
import com.novel.book.app.presentation.LocalBottomBarInset
import com.novel.book.app.presentation.ListeningTimeTracker
import com.novel.book.app.presentation.ReaderOverflowMenu
import com.novel.book.app.presentation.UiState
import com.novel.book.app.presentation.components.CoverArt
import com.novel.book.app.presentation.components.ReaderFilterTabs
import com.novel.book.app.presentation.components.ReaderIcons
import com.novel.book.app.presentation.components.ReaderMenuAction
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import com.novel.book.app.presentation.components.ReaderBasicComponent as BasicComponent
import com.novel.book.app.presentation.components.WallpaperCard as Card
import top.yukonga.miuix.kmp.basic.Icon
import com.novel.book.app.presentation.components.ReaderIconButton as IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

private data class ListeningRecord(val storyId: String, val timeMs: Long, val value: Long)

internal enum class ListeningMetric(val label: String) {
    CHAPTERS("Số chương"), TIME("Thời gian nghe");

    fun format(value: Long): String {
        if (this == CHAPTERS) return "$value chương"
        if (value == 0L) return "0 phút"
        if (value < 60_000L) return "${(value / 1_000L).coerceAtLeast(1L)} giây"
        val minutes = value / 60_000L
        val hours = minutes / 60L
        val remaining = minutes % 60L
        return when {
            hours == 0L -> "$minutes phút"
            remaining == 0L -> "$hours giờ"
            else -> "$hours giờ $remaining phút"
        }
    }
}

@Composable
internal fun ListeningMetricMenu(metric: ListeningMetric, onChange: (ListeningMetric) -> Unit) {
    var open by remember { mutableStateOf(false) }
    ReaderOverflowMenu(
        description = "Chọn chỉ số thống kê",
        show = open,
        onShowChange = { open = it },
        triggerIcon = ReaderIcons.DigitalStatistics,
        actions = ListeningMetric.entries.map { option ->
            ReaderMenuAction(title = option.label, selected = option == metric) {
                onChange(option)
            }
        },
    )
}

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
internal fun StatsFilterMenu(
    comic: Boolean,
    onCategoryChange: (StoryCategory) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val category = if (comic) StoryCategory.COMICS else StoryCategory.TEXT
    ReaderOverflowMenu(
        description = "Loại truyện thống kê · ${category.label}",
        show = open,
        onShowChange = { open = it },
        triggerIcon = ReaderIcons.Tune,
        actions = listOf(
            ReaderMenuAction(StoryCategory.TEXT.label, selected = !comic) {
                onCategoryChange(StoryCategory.TEXT)
            },
            ReaderMenuAction(StoryCategory.COMICS.label, selected = comic) {
                onCategoryChange(StoryCategory.COMICS)
            },
        ),
    )
}

private data class ListeningPeriodData(
    val counts: LongArray,
    val previousTotal: Long,
    val ranked: List<Pair<Story, Long>>,
)

@Composable
internal fun SettingsStatsPage(
    ui: UiState,
    tracker: ListeningTimeTracker,
    metric: ListeningMetric,
    comic: Boolean,
) {
    val revision by tracker.revision.collectAsState()
    val comicIds = remember(ui.historyItems, ui.libraryItems, ui.activeStory) {
        (ui.historyItems.asSequence() + ui.libraryItems.asSequence() + sequenceOf(ui.activeStory))
            .filterNotNull()
            .filter { it.isComic }
            .map { it.id }
            .toSet()
    }
    val chapterHistory by produceState<List<ChapterActivity>?>(null, ui.historyItems, ui.libraryItems, comicIds) {
        value = withContext(Dispatchers.IO) {
            chapterActivity(Store.getAllChapterHistory(), comicIds)
        }
    }
    val chapters = remember(chapterHistory, comic) {
        chapterHistory?.asSequence()
            ?.filter { it.isComic == comic }
            ?.map { ListeningRecord(it.storyId, it.timeMs, 1L) }
            ?.toList()
    }
    val time by produceState<List<ListeningRecord>?>(null, revision, metric, comicIds) {
        if (metric == ListeningMetric.TIME) {
            value = withContext(Dispatchers.IO) {
                tracker.read().filterNot { it.storyId in comicIds }
                    .map { ListeningRecord(it.storyId, it.hourStartMs, it.durationMs) }
            }
        }
    }
    val records = if (metric == ListeningMetric.TIME) time else chapters
    var period by rememberSaveable { mutableStateOf(ListeningPeriod.DAY) }
    var offset by rememberSaveable(period) { mutableIntStateOf(0) }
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

    val bucketCount = when (period) {
        ListeningPeriod.DAY -> 24
        ListeningPeriod.WEEK -> 7
        ListeningPeriod.MONTH -> start.lengthOfMonth()
    }
    val periodData by produceState<ListeningPeriodData?>(
        null, records, zone, start, end, previous, period, ui.historyItems, ui.libraryItems,
    ) {
        value = null
        val entries = records ?: return@produceState
        value = withContext(Dispatchers.Default) {
            val counts = LongArray(bucketCount)
            val totalsByStory = mutableMapOf<String, Long>()
            var previousTotal = 0L
            for (record in entries) {
                val date = Instant.ofEpochMilli(record.timeMs).atZone(zone)
                val day = date.toLocalDate()
                if (day >= start && day < end) {
                    val slot = when (period) {
                        ListeningPeriod.DAY -> date.hour
                        ListeningPeriod.WEEK -> date.dayOfWeek.value - 1
                        ListeningPeriod.MONTH -> date.dayOfMonth - 1
                    }
                    counts[slot] += record.value
                    totalsByStory[record.storyId] = (totalsByStory[record.storyId] ?: 0) + record.value
                } else if (day >= previous && day < start) {
                    previousTotal += record.value
                }
            }
            val stories = (ui.libraryItems + ui.historyItems)
                .filterNot { it.id == placeholderStory.id }.associateBy { it.id }
            val ranked = totalsByStory.entries.sortedByDescending { it.value }
                .mapNotNull { (id, count) -> stories[id]?.let { it to count } }
                .take(10)
            ListeningPeriodData(counts, previousTotal, ranked)
        }
    }
    val counts = periodData?.counts ?: remember(bucketCount) { LongArray(bucketCount) }
    val previousTotal = periodData?.previousTotal ?: 0L
    val ranked = periodData?.ranked.orEmpty()
    val cs = MiuixTheme.colorScheme
    val total = counts.sum()
    val delta = total - previousTotal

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
                selectedTabIndex = period.ordinal,
                onTabSelected = {
                    period = ListeningPeriod.entries[it]
                    offset = 0
                },
            )
        }
        item("chart") {
            Card(Modifier.fillMaxWidth(), insideMargin = PaddingValues(16.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.border(1.dp, cs.onSurface.copy(alpha = 0.08f), CircleShape),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = { offset-- }, modifier = Modifier.size(36.dp)) {
                            Icon(ReaderIcons.ChevronBackward, "Kỳ trước", Modifier.size(16.dp))
                        }
                        Text(
                            "$label · ${metric.label}",
                            modifier = Modifier.weight(1f, fill = false),
                            style = MiuixTheme.textStyles.body2,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        IconButton(onClick = { offset++ }, enabled = offset < 0, modifier = Modifier.size(36.dp)) {
                            Icon(
                                ReaderIcons.ChevronForward,
                                "Kỳ sau",
                                Modifier.size(16.dp),
                                tint = if (offset < 0) cs.onSurface else cs.disabledOnSurface,
                            )
                        }
                    }
                    Text(
                        if (periodData == null) "Đang tải…" else metric.format(total),
                        style = MiuixTheme.textStyles.title2,
                        fontWeight = FontWeight.Bold,
                    )
                    if (records != null) {
                        Text(
                            when {
                                delta > 0 -> "Tăng ${metric.format(delta)} so với kỳ trước"
                                delta < 0 -> "Giảm ${metric.format(-delta)} so với kỳ trước"
                                else -> "Bằng kỳ trước"
                            },
                            style = MiuixTheme.textStyles.body2,
                            color = cs.onSurfaceVariantSummary,
                        )
                    }
                    ChapterListeningChart(counts, period, start, dateFormat, metric)
                    Text(
                        when {
                            metric == ListeningMetric.TIME -> "Thời gian phát truyện chữ được ghi trên thiết bị này."
                            comic -> "Tính theo lần đọc gần nhất được lưu của mỗi chương."
                            else -> "Tính theo lần nghe gần nhất được lưu của mỗi chương."
                        },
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
                        ranked.forEach { (story, count) ->
                            BasicComponent(
                                startAction = {
                                    CoverArt(story, modifier = Modifier.size(width = 40.dp, height = 50.dp), corner = 8.dp)
                                },
                                endActions = {
                                    Text(metric.format(count), color = cs.onSurfaceVariantActions, style = MiuixTheme.textStyles.body2)
                                },
                            ) {
                                Text(
                                    story.title,
                                    fontSize = MiuixTheme.textStyles.headline1.fontSize,
                                    fontWeight = FontWeight.Medium,
                                    color = cs.onBackground,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (story.author.isNotBlank()) {
                                    Text(
                                        story.author,
                                        fontSize = MiuixTheme.textStyles.body2.fontSize,
                                        color = cs.onSurfaceVariantSummary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChapterListeningChart(
    counts: LongArray,
    period: ListeningPeriod,
    start: LocalDate,
    dateFormat: DateTimeFormatter,
    metric: ListeningMetric,
) {
    val cs = MiuixTheme.colorScheme
    val floor = if (metric == ListeningMetric.TIME) 2_000L else 2L
    val max = maxOf(floor, counts.maxOrNull() ?: 0L)
    val activeDays = counts.count { it > 0L }
    val average = if (period != ListeningPeriod.DAY && activeDays > 1) counts.sum().toFloat() / activeDays else null
    val axisDivisor = when (period) {
        ListeningPeriod.DAY -> 6
        ListeningPeriod.WEEK -> 1
        ListeningPeriod.MONTH -> 7
    }
    val measurer = rememberTextMeasurer()
    val axisStyle = MiuixTheme.textStyles.footnote2
    val xTicks = remember(period, start, counts.size, measurer, axisStyle) {
        val labels = when (period) {
            ListeningPeriod.DAY -> listOf(0f to "00:00", 6f to "06:00", 12f to "12:00", 18f to "18:00", 24f to "23:00")
            ListeningPeriod.WEEK -> listOf("T2", "T3", "T4", "T5", "T6", "T7", "CN").mapIndexed { index, label ->
                (index + 0.5f) to label
            }
            ListeningPeriod.MONTH -> (counts.indices step axisDivisor).map { index ->
                index.toFloat() to start.plusDays(index.toLong()).format(dateFormat)
            }
        }
        labels.map { (slot, label) -> slot to measurer.measure(label, axisStyle) }
    }
    val yTicks = remember(max, metric, measurer, axisStyle) {
        listOf(max, max / 2, 0L).map {
            val title = if (metric == ListeningMetric.TIME) metric.format(it) else it.toString()
            it to measurer.measure(title, axisStyle)
        }
    }
    val averageLabel = remember(average, measurer, axisStyle) {
        if (average != null) measurer.measure("TB", axisStyle) else null
    }
    val gutter = maxOf(yTicks.maxOf { it.second.size.width }, averageLabel?.size?.width ?: 0) +
        with(LocalDensity.current) { 8.dp.toPx() }
    var selected by remember(counts, period, start, metric) { mutableIntStateOf(-1) }
    var pressed by remember(counts, period, start, metric) { mutableStateOf(false) }
    LaunchedEffect(selected, pressed) {
        if (selected >= 0 && !pressed) {
            delay(1_600L)
            selected = -1
        }
    }
    val prompt = counts.getOrNull(selected)?.let { value ->
        val label = when (period) {
            ListeningPeriod.DAY -> {
                val hour = selected.toString().padStart(2, '0')
                val next = ((selected + 1) % 24).toString().padStart(2, '0')
                "$hour:00 – $next:00"
            }
            else -> start.plusDays(selected.toLong()).format(dateFormat)
        }
        "$label · ${metric.format(value)}"
    }
    val promptStyle = MiuixTheme.textStyles.footnote1.copy(fontWeight = FontWeight.SemiBold)
    val promptTextHeight = remember(measurer, promptStyle) { measurer.measure("00:00", promptStyle).size.height }
    Canvas(
        Modifier.fillMaxWidth().height(228.dp)
            .semantics {
                contentDescription = prompt ?: "Biểu đồ ${metric.label} theo ${period.label}"
                customActions = listOf(
                    CustomAccessibilityAction("Cột trước") {
                        selected = if (selected <= 0) counts.lastIndex else selected - 1
                        true
                    },
                    CustomAccessibilityAction("Cột sau") {
                        selected = (selected + 1) % counts.size
                        true
                    },
                )
            }
            .pointerInput(counts, period, start, metric, gutter) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val width = size.width - gutter
                    if (width <= 0f || down.position.x !in 0f..width) return@awaitEachGesture
                    fun indexAt(x: Float) = (x / width * counts.size).toInt().coerceIn(counts.indices)
                    pressed = true
                    selected = indexAt(down.position.x)
                    var scrubbing = false
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (change.isConsumed || event.changes.any { it.id != down.id && it.pressed }) {
                                selected = -1
                                break
                            }
                            val delta = change.position - down.position
                            if (!scrubbing && delta.getDistance() > viewConfiguration.touchSlop) {
                                // Let the enclosing LazyColumn take vertical drags.
                                if (abs(delta.y) > abs(delta.x)) {
                                    selected = -1
                                    break
                                }
                                scrubbing = true
                            }
                            if (scrubbing || !change.pressed) {
                                selected = indexAt(change.position.x)
                                change.consume()
                            }
                            if (!change.pressed) break
                        }
                    } finally {
                        pressed = false
                    }
                }
            },
    ) {
        val right = size.width - gutter
        val promptHeight = promptTextHeight + 8.dp.toPx()
        val top = promptHeight + 4.dp.toPx() + yTicks.first().second.size.height / 2f
        val bottom = size.height - xTicks.maxOf { it.second.size.height } - 6.dp.toPx()
        if (right <= 0 || bottom <= top) return@Canvas
        val slotWidth = right / counts.size
        val barWidth = slotWidth * 0.61f
        val stroke = 0.5.dp.toPx()
        val dash = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 2.dp.toPx()))
        fun y(value: Float) = bottom - (bottom - top) * (value / max)

        for (boundary in 0..counts.size) {
            if (boundary % axisDivisor != 0 && boundary != counts.size) continue
            val x = boundary * slotWidth
            drawLine(cs.onSurface.copy(alpha = 0.30f), Offset(x, top), Offset(x, size.height), stroke, pathEffect = dash)
        }
        val averageY = average?.let(::y)
        for ((value, label) in yTicks) {
            val tickY = y(value.toFloat())
            drawLine(cs.onSurface.copy(alpha = 0.12f), Offset(0f, tickY), Offset(right, tickY), stroke)
            if (averageY == null || averageLabel == null ||
                abs(tickY - averageY) >= (label.size.height + averageLabel.size.height) / 2f
            ) {
                drawText(label, color = cs.onSurfaceVariantActions, topLeft = Offset(right + 8.dp.toPx(), tickY - label.size.height / 2f))
            }
        }
        if (prompt != null) {
            val center = (selected + 0.5f) * slotWidth
            drawRect(
                cs.primary.copy(alpha = 0.12f),
                topLeft = Offset(selected * slotWidth, top),
                size = Size(slotWidth, bottom - top),
            )
            drawLine(cs.primary, Offset(center, promptHeight), Offset(center, bottom), 1.dp.toPx())
            val padding = 10.dp.toPx()
            val text = measurer.measure(
                prompt, promptStyle, overflow = TextOverflow.Ellipsis, maxLines = 1,
                constraints = Constraints(maxWidth = (size.width - 2f * padding).toInt().coerceAtLeast(1)),
            )
            val width = (text.size.width + 2f * padding).coerceAtMost(size.width)
            val left = (center - width / 2f).coerceIn(0f, size.width - width)
            drawRoundRect(
                cs.primary, Offset(left, 0f), Size(width, promptHeight),
                CornerRadius(promptHeight / 2f),
            )
            drawText(text, color = cs.onPrimary, topLeft = Offset(left + padding, (promptHeight - text.size.height) / 2f))
        }
        val bar = Path()
        counts.forEachIndexed { index, count ->
            if (count == 0L) return@forEachIndexed
            val center = (index + 0.5f) * slotWidth
            val barTop = y(count.toFloat())
            val radius = CornerRadius(minOf(4.dp.toPx(), barWidth / 2f, bottom - barTop))
            bar.rewind()
            bar.addRoundRect(
                RoundRect(
                    rect = Rect(center - barWidth / 2f, barTop, center + barWidth / 2f, bottom),
                    topLeft = radius,
                    topRight = radius,
                ),
            )
            drawPath(bar, cs.primary, alpha = if (selected < 0 || index == selected) 1f else 0.42f)
        }
        if (averageY != null && averageLabel != null) {
            drawLine(cs.primary.copy(alpha = 0.7f), Offset(0f, averageY), Offset(right, averageY), 2.dp.toPx())
            drawText(averageLabel, color = cs.onSurface, topLeft = Offset(right + 8.dp.toPx(), averageY - averageLabel.size.height / 2f))
        }
        val labelGap = 3.dp.toPx()
        var labelEnd = -labelGap
        for ((slot, label) in xTicks) {
            if (label.size.width > right) continue
            val anchor = slot * slotWidth
            val x = (if (period == ListeningPeriod.WEEK) anchor - label.size.width / 2f else anchor + labelGap)
                .coerceIn(0f, right - label.size.width)
            if (x >= labelEnd + labelGap) {
                drawText(label, color = cs.onSurfaceVariantActions, topLeft = Offset(x, bottom + 6.dp.toPx()))
                labelEnd = x + label.size.width
            }
        }
    }
}
