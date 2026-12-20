package com.novel.book.app.presentation.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import com.novel.book.app.engine.AppLogger
import com.novel.book.app.engine.CrashReport
import com.novel.book.app.engine.CrashReportKind
import com.novel.book.app.presentation.LocalBottomBarInset
import com.novel.book.app.presentation.ReaderDialog
import com.novel.book.app.presentation.ReaderDropdownPreference
import com.novel.book.app.presentation.ReaderForegroundArtwork
import com.novel.book.app.presentation.useMiuixGlass
import com.novel.book.app.NovelBookLogo
import com.novel.book.app.presentation.components.LocalReaderWallpaper
import com.novel.book.app.presentation.components.ReaderFilterTabs
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun SettingsAboutPage(listState: LazyListState) {
    AboutInformationPage(listState, LocalAppUpdateState.current.versionSummary)
}

@Composable
private fun AboutInformationPage(listState: LazyListState, versionSummary: String) {
    val uri = LocalUriHandler.current
    InformationPageList(listState = listState) {
        item("about_brand") {
            Column(
                modifier = Modifier.fillMaxWidth().padding(top = 32.dp, bottom = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Card(
                    modifier = Modifier.size(88.dp),
                    cornerRadius = 24.dp,
                    insideMargin = PaddingValues(0.dp),
                ) {
                    val logoTint = Color(0xFFFAF8F1)
                    ReaderForegroundArtwork(
                        modifier = Modifier.fillMaxSize(),
                        background = Brush.linearGradient(
                            listOf(Color(0xFF187F75), Color(0xFF154760)),
                        ),
                        tint = logoTint,
                    ) { foreground ->
                        NovelBookLogo(foreground.size(60.dp), tint = logoTint)
                    }
                }
                Text("NovelBook Android", style = MiuixTheme.textStyles.title1, textAlign = TextAlign.Center)
                Text(
                    versionSummary,
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    textAlign = TextAlign.Center,
                )
                Text(
                    "Đọc truyện tranh, nghe truyện chữ và mở sách EPUB.",
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    textAlign = TextAlign.Center,
                )
            }
        }
        item("about_source") {
            InformationCard {
                ArrowPreference(
                    title = "Mã nguồn NovelBook",
                    summary = "dungbeommm/NovelBook",
                    onClick = { uri.openUri("https://github.com/dungbeommm/NovelBook") },
                )
            }
        }
        item("about_credits") {
            Column {
                SettingsSubHeader("Ghi công")
                InformationCard {
                    ArrowPreference(
                        title = "vBook",
                        summary = "Darkrai9x · Định dạng tiện ích và danh mục giọng đọc",
                        onClick = { uri.openUri("https://github.com/Darkrai9x/vbook-settings") },
                    )
                    ArrowPreference(
                        title = "Miuix",
                        summary = "compose-miuix-ui · Thư viện giao diện Compose Multiplatform",
                        onClick = { uri.openUri("https://github.com/compose-miuix-ui/miuix") },
                    )
                    ArrowPreference(
                        title = "Melox",
                        summary = "Inefy-03 và các cộng tác viên · Biểu tượng trình phát",
                        onClick = { uri.openUri("https://github.com/Inefy-03/Melox") },
                    )
                    BasicComponent(
                        title = "Các dự án mã nguồn mở",
                        summary = "Jetpack Compose, QuickJS, Piper, ViFast, VieNeu và Korva",
                    )
                }
            }
        }
    }
}

@Composable
internal fun InformationCard(content: @Composable ColumnScope.() -> Unit) {
    if (useMiuixGlass() && LocalReaderWallpaper.current?.background == null) {
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            insideMargin = PaddingValues(0.dp),
            content = content,
        )
    } else {
        SettingsPreferenceGroup(content)
    }
}

private val feedbackCategories = listOf("Giọng đọc", "Tải chương", "Giao diện")

@Composable
internal fun SettingsFeedbackPage() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var categoryIndex by rememberSaveable { mutableIntStateOf(0) }
    var description by rememberSaveable { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }

    SettingsStatusToastEffect(message = status, onShown = { status = null })
    InformationPageList {
        item("crash_log") { CrashLogCard() }
        item("feedback_form") {
            SettingsPreferenceGroup {
                ReaderDropdownPreference(
                    title = "Chủ đề",
                    items = feedbackCategories,
                    selectedIndex = categoryIndex,
                    enabled = !saving,
                    onSelectedIndexChange = { categoryIndex = it },
                )
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    TextField(
                        value = description,
                        onValueChange = { description = it },
                        enabled = !saving,
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth(),
                        label = "Mô tả lỗi hoặc góp ý",
                        useLabelAsPlaceholder = true,
                    )
                    Button(
                        onClick = {
                            val content = description.trim()
                            val category = feedbackCategories[categoryIndex]
                            val mail = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:support@novelbook.app")).apply {
                                putExtra(Intent.EXTRA_SUBJECT, "[NovelBook] $category")
                                putExtra(Intent.EXTRA_TEXT, content)
                            }
                            saving = true
                            val openedMail = runCatching { context.startActivity(mail) }.isSuccess
                            scope.launch {
                                val saved = withContext(Dispatchers.IO) {
                                    runCatching {
                                        File(context.filesDir, "feedback_log.txt")
                                            .appendText("[${System.currentTimeMillis()}] [$category] $content\n")
                                    }.isSuccess
                                }
                                if (openedMail || saved) description = ""
                                status = when {
                                    openedMail -> "Đã mở ứng dụng email để gửi phản hồi."
                                    saved -> "Đã lưu phản hồi trên thiết bị."
                                    else -> "Không thể mở email hoặc lưu phản hồi. Nội dung vẫn còn trong biểu mẫu."
                                }
                                saving = false
                            }
                        },
                        enabled = description.isNotBlank() && !saving,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp),
                        colors = ButtonDefaults.buttonColorsPrimary(),
                    ) {
                        Text("Gửi phản hồi")
                    }
                }
            }
        }
    }
}

@Composable
private fun CrashLogCard() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showLog by rememberSaveable { mutableStateOf(false) }
    var reports by remember { mutableStateOf(emptyList<CrashReport>()) }
    var selectedKind by rememberSaveable { mutableStateOf<CrashReportKind?>(null) }
    var savingKind by rememberSaveable { mutableStateOf<CrashReportKind?>(null) }
    var status by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(showLog) {
        if (showLog) {
            reports = withContext(Dispatchers.IO) { AppLogger.readCrashReports(context) }
            selectedKind = reports.firstOrNull()?.kind
            if (reports.isEmpty()) {
                showLog = false
                status = "Chưa có log sự cố ứng dụng."
            }
        }
    }
    val saveLog = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        val kind = savingKind
        savingKind = null
        if (uri != null && kind != null) {
            val current = reports.firstOrNull { it.kind == kind }
            scope.launch {
                val saved = withContext(Dispatchers.IO) {
                    runCatching {
                        val report = current ?: AppLogger.readCrashReports(context).firstOrNull { it.kind == kind }
                            ?: return@runCatching false
                        val output = context.contentResolver.openOutputStream(uri) ?: return@runCatching false
                        output.bufferedWriter().use { it.write(report.text) }
                        true
                    }.getOrDefault(false)
                }
                status = if (saved) "Đã lưu log sự cố." else "Không lưu được log sự cố."
            }
        }
    }

    SettingsStatusToastEffect(message = status, onShown = { status = null })
    InformationCard {
        ArrowPreference(
            title = "Log sự cố ứng dụng",
            summary = "Xem hoặc lưu báo cáo Java/Kotlin, crash native và ANR gần nhất.",
            onClick = { showLog = true },
        )
    }
    val selected = reports.firstOrNull { it.kind == selectedKind } ?: reports.firstOrNull()
    if (selected != null) {
        ReaderDialog(show = showLog, title = "Log sự cố ứng dụng", onDismissRequest = { showLog = false }) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (reports.size > 1) {
                    ReaderFilterTabs(
                        tabs = reports.map { it.kind.label },
                        selectedTabIndex = reports.indexOf(selected),
                        onTabSelected = { selectedKind = reports[it].kind },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                key(selected.kind) {
                    SelectionContainer(Modifier.heightIn(max = 280.dp).verticalScroll(rememberScrollState())) {
                        Text(selected.text, style = MiuixTheme.textStyles.footnote1)
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        text = "Sao chép",
                        modifier = Modifier.weight(1f),
                        onClick = {
                            context.getSystemService(ClipboardManager::class.java)
                                ?.setPrimaryClip(ClipData.newPlainText("NovelBook ${selected.kind.label}", selected.text))
                            showLog = false
                            status = "Đã sao chép log sự cố."
                        },
                    )
                    TextButton(
                        text = "Lưu tệp",
                        modifier = Modifier.weight(1f),
                        onClick = {
                            savingKind = selected.kind
                            showLog = false
                            val suffix = selected.kind.name.lowercase()
                            saveLog.launch("novelbook-$suffix.txt")
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun InformationPageList(
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    content: LazyListScope.() -> Unit,
) {
    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = SettingsOuterPadding,
            top = LocalSettingsHeaderInset.current + 8.dp,
            end = SettingsOuterPadding,
            bottom = 28.dp + LocalBottomBarInset.current,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        content = content,
    )
}
