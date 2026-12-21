package com.novel.book.app.presentation.screens

import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.novel.book.app.engine.update.AppUpdate
import com.novel.book.app.presentation.LocalBottomBarInset
import com.novel.book.app.presentation.ReaderDialog
import com.novel.book.app.presentation.ReaderDropdownPreference
import com.novel.book.app.presentation.components.ReaderIcons
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

private const val PAGE_NOTES_LIMIT = 3
private val RELEASE_DATE_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")
private val FULL_CHANGELOG_LABEL_REGEX = Regex("^Full Changelog\\s*:", RegexOption.IGNORE_CASE)
private val MARKDOWN_LINK_REGEX = Regex("""\[([^\]]+)]\([^)]+\)""")
private val MARKDOWN_BULLET_REGEX = Regex("""^[-*]\s+""")

@Composable
internal fun SettingsUpdatePage() {
    val state = LocalAppUpdateState.current
    val context = LocalContext.current
    val update = state.update
    val frequencyLabels = remember { UpdateFrequency.entries.map { it.label } }
    LaunchedEffect(state) {
        if (state.update == null) state.check()
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = SettingsOuterPadding,
            end = SettingsOuterPadding,
            top = LocalSettingsHeaderInset.current + 4.dp,
            bottom = 28.dp + LocalBottomBarInset.current,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(key = "update_settings", contentType = "update_settings") {
            Column {
                SettingsSubHeader("Cập nhật")
                InformationCard {
                    BasicComponent(
                        title = "Phiên bản hiện tại",
                        summary = state.versionSummary,
                    )
                    UpdatePreference(
                        title = "Kiểm tra cập nhật",
                        summary = if (state.checking) {
                            "Đang kiểm tra…"
                        } else {
                            state.resultSummary.takeUnless { update != null && it == "Có phiên bản ${update.tag}" }
                        },
                        icon = ReaderIcons.Refresh,
                        enabled = !state.busy,
                        onClick = { state.check(force = true) },
                    )
                    if (update == null) {
                        UpdatePreference(
                            title = "Mở trang phát hành",
                            icon = ReaderIcons.OpenWithOtherApp,
                            onClick = { state.openGitHub(state.releasePage) },
                        )
                    }
                    ReaderDropdownPreference(
                        title = "Kiểm tra tự động",
                        summary = when (state.frequency) {
                            UpdateFrequency.OFF -> "Chỉ kiểm tra khi bấm Kiểm tra cập nhật"
                            UpdateFrequency.ON_OPEN -> "Kiểm tra khi mở hoặc quay lại ứng dụng"
                            else -> "Kiểm tra khi mở ứng dụng nếu đã đến kỳ"
                        },
                        items = frequencyLabels,
                        selectedIndex = state.frequency.ordinal,
                        onSelectedIndexChange = { state.changeFrequency(UpdateFrequency.entries[it]) },
                    )
                }
            }
        }
        if (update != null) {
            item(key = "available_version", contentType = "update_available") {
                var fullNotes by rememberSaveable(update.versionCode) { mutableStateOf(false) }
                val noteLines = remember(update.notes) { update.notes.lines().count { it.isNotBlank() } }
                Column {
                    SettingsSubHeader("Phiên bản mới")
                    InformationCard {
                        Column(
                            Modifier.fillMaxWidth().padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(update.tag, style = MiuixTheme.textStyles.headline1)
                            UpdateReleaseDetails(update)
                            UpdateNotes(update, lineLimit = if (fullNotes) Int.MAX_VALUE else PAGE_NOTES_LIMIT)
                            UpdateDownloadButton(state, update)
                        }
                        if (noteLines > PAGE_NOTES_LIMIT) {
                            UpdatePreference(
                                title = if (fullNotes) "Thu gọn ghi chú" else "Xem thêm ghi chú",
                                icon = if (fullNotes) ReaderIcons.ExpandLess else ReaderIcons.ExpandMore1,
                                onClick = { fullNotes = !fullNotes },
                            )
                        }
                        update.releaseUrl?.takeIf { state.canInstallUpdates }?.let { url ->
                            UpdatePreference(
                                title = "Xem bản phát hành",
                                icon = ReaderIcons.OpenWithOtherApp,
                                onClick = { state.openGitHub(url) },
                            )
                        }
                    }
                }
            }
        }
        item(key = "update_storage", contentType = "update_storage") {
            Column {
                SettingsSubHeader("Bộ nhớ")
                InformationCard {
                    val hasApks = state.storedBytes > 0
                    UpdatePreference(
                        title = "Xóa gói cập nhật đã tải",
                        summary = if (hasApks) Formatter.formatFileSize(context, state.storedBytes)
                            else "Chưa có gói cập nhật đã tải",
                        icon = ReaderIcons.Delete,
                        enabled = hasApks && !state.busy,
                        onClick = state::clearStorage,
                    )
                    if (state.storageStatus.isNotBlank()) BasicComponent(summary = state.storageStatus)
                }
            }
        }
    }
}

@Composable
internal fun SettingsUpdateNotice(state: AppUpdateState) {
    val update = state.notice ?: return
    ReaderDialog(show = true, title = "Có phiên bản ${update.tag}", onDismissRequest = state::dismissNotice) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            UpdateReleaseDetails(update)
            Column(Modifier.heightIn(max = 170.dp).verticalScroll(rememberScrollState())) {
                UpdateNotes(update, lineLimit = Int.MAX_VALUE)
            }
            UpdateDownloadButton(state, update)
            Row(Modifier.fillMaxWidth()) {
                UpdateNoticeAction("Sao chép", "Sao chép liên kết APK", ReaderIcons.Link, Modifier.weight(1f)) {
                    state.copyApkLink(update)
                }
                update.releaseUrl?.takeIf { state.canInstallUpdates }?.let { url ->
                    UpdateNoticeAction("Phát hành", "Mở bản phát hành", ReaderIcons.OpenWithOtherApp, Modifier.weight(1f)) {
                        state.openGitHub(url)
                    }
                }
                UpdateNoticeAction(
                    "Bỏ qua", "Bỏ qua bản này", ReaderIcons.Hide, Modifier.weight(1f),
                    enabled = !state.busy,
                ) {
                    state.skip(update)
                }
                UpdateNoticeAction("Để sau", "Để sau", ReaderIcons.Close1, Modifier.weight(1f), onClick = state::dismissNotice)
            }
        }
    }
}

@Composable
private fun UpdateNoticeAction(
    label: String,
    description: String,
    icon: ImageVector,
    modifier: Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val color = if (enabled) MiuixTheme.colorScheme.onSurface else MiuixTheme.colorScheme.disabledOnSecondaryVariant
    IconButton(
        enabled = enabled,
        onClick = onClick,
        modifier = modifier.semantics { contentDescription = description },
        cornerRadius = 14.dp,
        minHeight = 52.dp,
        minWidth = 48.dp,
    ) {
        Column(
            modifier = Modifier.clearAndSetSemantics {}.padding(horizontal = 2.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(icon, null, Modifier.size(22.dp), tint = color)
            Text(label, color = color, style = MiuixTheme.textStyles.footnote1, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun UpdatePreference(
    title: String,
    summary: String? = null,
    icon: ImageVector,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    BasicComponent(
        title = title,
        summary = summary,
        endActions = { Icon(icon, null) },
        enabled = enabled,
        onClick = onClick,
    )
}

@Composable
private fun UpdateReleaseDetails(update: AppUpdate) {
    val context = LocalContext.current
    val detailsText = remember(update.versionCode, update.size, update.publishedAt) {
        val date = update.publishedAt?.let { stamp ->
            runCatching {
                Instant.parse(stamp).atZone(ZoneId.systemDefault()).format(RELEASE_DATE_FORMATTER)
            }.getOrNull()
        }
        listOfNotNull(
            "Bản dựng ${update.versionCode}",
            update.size?.let { Formatter.formatFileSize(context, it) },
            date,
        ).joinToString(" · ")
    }
    Text(detailsText, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
}

@Composable
private fun UpdateNotes(update: AppUpdate, lineLimit: Int) {
    if (update.notes.isBlank()) return
    val parsedLines = remember(update.notes, lineLimit) {
        update.notes.lineSequence()
            .map(String::trim)
            .filter(String::isNotBlank)
            .take(lineLimit)
            .map { line ->
                val heading = line.startsWith("#")
                val text = line.trimStart('#', ' ')
                    .replace(MARKDOWN_LINK_REGEX, "$1")
                    .replace("**", "")
                    .replace(FULL_CHANGELOG_LABEL_REGEX, "Nhật ký thay đổi:")
                    .replace(MARKDOWN_BULLET_REGEX, "• ")
                heading to text
            }
            .toList()
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Có gì mới", style = MiuixTheme.textStyles.title3)
        parsedLines.forEach { (heading, text) ->
            Text(
                text,
                style = if (heading) MiuixTheme.textStyles.title4 else MiuixTheme.textStyles.body2,
                color = if (heading) MiuixTheme.colorScheme.onSurface
                    else MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}

@Composable
private fun UpdateDownloadButton(state: AppUpdateState, update: AppUpdate) {
    if (!state.canInstallUpdates) {
        UpdatePreference(
            title = "Mở bản phát hành",
            summary = "Bản Debug chỉ kiểm tra bản phát hành chính thức",
            icon = ReaderIcons.OpenWithOtherApp,
            onClick = { state.openGitHub(update.releaseUrl ?: state.releasePage) },
        )
        return
    }
    val context = LocalContext.current
    val colors = MiuixTheme.colorScheme
    val enabled = !state.busy
    val progress = state.progress
    val actionColor = if (enabled) colors.onPrimary else colors.disabledOnSecondaryVariant
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (state.downloading && progress != null) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), progress = progress.fraction)
            val downloaded = Formatter.formatFileSize(context, progress.bytes)
            val total = progress.totalBytes?.let { Formatter.formatFileSize(context, it) }
            val size = if (total != null) "$downloaded / $total" else "Đã tải $downloaded"
            val speed = progress.bytesPerSecond?.let { "${Formatter.formatFileSize(context, it)}/s" }
            Text(
                listOfNotNull(size, speed, progress.phase).joinToString(" · "),
                color = colors.onSurfaceVariantSummary,
                style = MiuixTheme.textStyles.footnote1,
            )
        }
        Button(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 28.dp,
            enabled = enabled,
            colors = ButtonDefaults.buttonColorsPrimary(
                disabledColor = colors.disabledSecondaryVariant,
                disabledContentColor = colors.disabledOnSecondaryVariant,
            ),
            onClick = { state.downloadAndInstall(update) },
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(ReaderIcons.Download, null, tint = actionColor)
                Text(if (state.ready) "Cài đặt" else "Tải và cài đặt", color = actionColor)
            }
        }
        if (state.status.isNotBlank()) {
            Text(state.status, color = colors.onSurfaceVariantSummary)
        }
    }
}
