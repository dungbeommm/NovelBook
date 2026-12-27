package com.novel.book.app.presentation.screens

import com.novel.book.app.presentation.components.ReaderTip
import com.novel.book.app.presentation.components.ReaderRichTooltip
import android.content.Intent
import android.os.SystemClock
import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.novel.book.app.engine.AppLogStore
import com.novel.book.app.presentation.LocalBottomBarInset
import com.novel.book.app.presentation.ReaderDialog
import com.novel.book.app.presentation.ReaderDropdownPreference
import com.novel.book.app.presentation.components.readerModalTextButtonColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.novel.book.app.presentation.components.WallpaperCard as Card
import top.yukonga.miuix.kmp.basic.Text
import com.novel.book.app.presentation.components.ReaderTextButton as TextButton
import com.novel.book.app.presentation.components.ReaderThemedTextField as TextField
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import com.novel.book.app.presentation.components.ReaderArrowPreference as ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val logRanges = listOf("3 giờ qua", "6 giờ qua", "12 giờ qua", "24 giờ qua", "Tuỳ chỉnh")
private val logLevels = listOf("Chi tiết", "Gỡ lỗi", "Thông tin", "Cảnh báo", "Lỗi", "Tắt")

private data class LogWindow(val hours: Long, val end: Long = System.currentTimeMillis()) {
    val start: Long get() = end - hours * 3_600_000L
}

@Composable
internal fun SettingsLogsPage() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var level by remember { mutableStateOf(AppLogStore.level(context)) }
    var rangeIndex by rememberSaveable { mutableIntStateOf(3) }
    var customHours by rememberSaveable { mutableStateOf("24") }
    var refresh by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var stats by remember { mutableStateOf<Pair<Long, Int>?>(null) }
    var clearWindow by remember { mutableStateOf<LogWindow?>(null) }
    var exportWindow by remember { mutableStateOf<LogWindow?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    val hours = when (rangeIndex) {
        0 -> 3L
        1 -> 6L
        2 -> 12L
        3 -> 24L
        else -> customHours.toLongOrNull()?.takeIf { it in 1L..168L }
    }
    val colors = MiuixTheme.colorScheme
    SettingsStatusToastEffect(message = message, onShown = { message = null })

    LaunchedEffect(hours, refresh) {
        loading = true
        stats = hours?.let {
            val window = LogWindow(it)
            withContext(Dispatchers.IO) { runCatching { AppLogStore.stats(context, window.start, window.end) }.getOrNull() }
        }
        loading = false
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = SettingsOuterPadding,
            end = SettingsOuterPadding,
            top = LocalSettingsHeaderInset.current + 4.dp,
            bottom = LocalBottomBarInset.current + 28.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item("log_summary") {
            Card(Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Dung lượng nhật ký", style = MiuixTheme.textStyles.body2)
                        Text(logLevels[level.ordinal], color = colors.primary, style = MiuixTheme.textStyles.footnote1)
                    }
                    Text(
                        when {
                            hours == null -> "Chọn từ 1 đến 168 giờ"
                            loading -> "Đang đo…"
                            else -> stats?.first?.let { Formatter.formatShortFileSize(context, it) } ?: "Không đọc được nhật ký"
                        },
                        style = MiuixTheme.textStyles.title2,
                    )
                    stats?.let {
                        Text("${it.second} dòng · ${logRanges[rangeIndex]}", color = colors.onSurfaceSecondary)
                    }
                }
            }
        }
        item("log_capture") {
            Column {
                SettingsSubHeader("Ghi nhật ký")
                Card(Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                    ReaderDropdownPreference(
                        title = "Mức ghi",
                        startAction = { ReaderRichTooltip(ReaderTip.Logs) },
                        items = logLevels,
                        selectedIndex = level.ordinal,
                        enabled = !busy,
                        onSelectedIndexChange = { index ->
                            if (!busy) {
                                busy = true
                                scope.launch {
                                    val next = AppLogStore.Level.entries[index]
                                    val saved = withContext(Dispatchers.IO) {
                                        runCatching { AppLogStore.setLevel(context, next) }.isSuccess
                                    }
                                    if (saved) {
                                        level = next
                                        refresh++
                                    } else message = "Không lưu được mức ghi nhật ký."
                                    busy = false
                                }
                            }
                        },
                    )
                    SettingsGlassDivider(Modifier.padding(horizontal = 16.dp))
                    ReaderDropdownPreference(
                        title = "Khoảng thời gian",
                        selectedIndex = rangeIndex,
                        items = logRanges,
                        onSelectedIndexChange = { rangeIndex = it },
                    )
                    if (rangeIndex == 4) {
                        TextField(
                            value = customHours,
                            onValueChange = { if (it.length <= 3 && it.all { digit -> digit in '0'..'9' }) customHours = it },
                            label = "Số giờ (1–168)",
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 12.dp),
                        )
                    }
                }
            }
        }
        item("log_storage") {
            Column {
                SettingsSubHeader("Quản lý nhật ký")
                Card(Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                    ArrowPreference(title = "Đo lại dung lượng", onClick = { refresh++ })
                    SettingsGlassDivider(Modifier.padding(horizontal = 16.dp))
                    ArrowPreference(
                        title = "Xoá nhật ký trong khoảng đã chọn",
                        enabled = hours != null && !busy,
                        onClick = { hours?.let { clearWindow = LogWindow(it) } },
                    )
                }
            }
        }
        item("log_export") {
            TextButton(
                text = if (busy) "Đang xử lý…" else "Xuất nhật ký ZIP",
                enabled = hours != null && !busy && exportWindow == null,
                modifier = Modifier.fillMaxWidth(),
                colors = readerModalTextButtonColors(GlassDialogButtonRole.Primary),
                onClick = { hours?.let { exportWindow = LogWindow(it) } },
            )
        }
    }

    clearWindow?.let { window ->
        LogActionDialog(
            title = "Xoá nhật ký",
            summary = "Xoá các dòng log trong ${window.hours} giờ đã chọn. Báo cáo crash và ANR được lưu riêng.",
            action = "Xoá",
            role = GlassDialogButtonRole.Destructive,
            onDismiss = { clearWindow = null },
            onAction = {
                clearWindow = null
                busy = true
                scope.launch {
                    val cleared = withContext(Dispatchers.IO) {
                        runCatching { AppLogStore.clear(context, window.start, window.end) }.getOrNull()
                    }
                    refresh++
                    busy = false
                    message = cleared?.let { "Đã xoá $it dòng nhật ký." } ?: "Không xoá được nhật ký."
                }
            },
        )
    }
    exportWindow?.let { window ->
        val deadline = remember(window) { SystemClock.elapsedRealtime() + 20_000L }
        var seconds by remember(window) { mutableIntStateOf(20) }
        LaunchedEffect(deadline) {
            while (true) {
                val remaining = (deadline - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
                seconds = ((remaining + 999L) / 1000L).toInt()
                if (remaining == 0L) break
                delay(remaining - (seconds - 1L) * 1000L)
            }
        }
        LogActionDialog(
            title = "Xuất nhật ký ứng dụng",
            summary = "Tệp ZIP có nhật ký trong ${window.hours} giờ đã chọn, thông tin thiết bị và báo cáo sự cố nếu có. Kiểm tra nội dung trước khi chia sẻ vì nhật ký có thể chứa dữ liệu cá nhân.",
            action = if (seconds > 0) "Xuất sau ${seconds}s" else "Xuất ZIP",
            role = GlassDialogButtonRole.Primary,
            enabled = seconds == 0 && !busy,
            onDismiss = { exportWindow = null },
            onAction = {
                if (exportWindow == window && !busy && SystemClock.elapsedRealtime() >= deadline) {
                    exportWindow = null
                    busy = true
                    scope.launch {
                        val share = withContext(Dispatchers.IO) {
                            runCatching {
                                val file = AppLogStore.export(context, window.start, window.end)
                                val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", file)
                                Intent(Intent.ACTION_SEND).apply {
                                    type = "application/zip"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                            }.getOrNull()
                        }
                        if (share == null || runCatching {
                                context.startActivity(Intent.createChooser(share, "Chia sẻ nhật ký NovelBook"))
                            }.isFailure
                        ) message = "Không xuất được nhật ký."
                        busy = false
                    }
                }
            },
        )
    }
}

@Composable
private fun LogActionDialog(
    title: String,
    summary: String,
    action: String,
    role: GlassDialogButtonRole,
    enabled: Boolean = true,
    onDismiss: () -> Unit,
    onAction: () -> Unit,
) {
    ReaderDialog(show = true, title = title, onDismissRequest = onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(summary, style = MiuixTheme.textStyles.body2, color = MiuixTheme.colorScheme.onSurfaceSecondary)
            TextButton(
                text = action, enabled = enabled, modifier = Modifier.fillMaxWidth(),
                colors = readerModalTextButtonColors(role), onClick = onAction,
            )
            TextButton(
                text = "Hủy", modifier = Modifier.fillMaxWidth(),
                colors = readerModalTextButtonColors(), onClick = onDismiss,
            )
        }
    }
}
