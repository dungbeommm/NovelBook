package com.novel.book.app.presentation.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.Alignment
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.unit.dp
import com.novel.book.app.engine.extensions.NovelBookExtensionPolicy
import com.novel.book.app.engine.extensions.NovelBookExtensionStore
import com.novel.book.app.engine.extensions.NovelBookMahoaCodec
import com.novel.book.app.model.Tab
import com.novel.book.app.presentation.PlayerViewModel
import com.novel.book.app.presentation.UiState
import com.novel.book.app.presentation.components.AppLogo
import com.novel.book.app.presentation.components.ReaderIcons
import com.novel.book.app.presentation.components.abouteffect.BgEffectBackground
import com.novel.book.app.presentation.selectNovelBookCatalogRepo
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

private enum class QuickStartGoal(val label: String) {
    TEXT("Đọc truyện chữ"),
    COMIC("Đọc truyện tranh"),
    AUDIO("Nghe truyện"),
}

private enum class QuickStartStep(val title: String, val description: String) {
    WELCOME("Chào mừng đến với NovelBook", "Đọc truyện, nghe truyện và mở sách EPUB trong cùng một ứng dụng."),
    GOAL("Bạn muốn bắt đầu thế nào?", "Chọn cách dùng chính của bạn."),
    SOURCES("Thêm nguồn truyện", "Chọn nguồn trực tuyến từ Kho tiện ích hoặc mở sách EPUB trên thiết bị."),
    VOICE("Nghe thử giọng đọc", "Bạn có thể đổi giọng đọc sau trong Cài đặt."),
    GUIDE("Cách dùng NovelBook", "Tìm truyện, mở chương đầu tiên và tiếp tục từ chỗ đã dừng."),
}

@Composable
internal fun QuickStartPage(vm: PlayerViewModel, ui: UiState, onClose: () -> Unit) {
    var step by rememberSaveable { mutableStateOf(QuickStartStep.WELCOME) }
    var goal by rememberSaveable { mutableStateOf(QuickStartGoal.TEXT) }
    var catalogOpen by rememberSaveable { mutableStateOf(false) }
    var importExtensionOpen by rememberSaveable { mutableStateOf(false) }
    var previewRequested by rememberSaveable { mutableStateOf(false) }
    val epubPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            onClose()
            vm.setTab(Tab.LIBRARY)
            vm.importEpub(uri)
        }
    }
    fun openCatalog() {
        vm.selectNovelBookCatalogRepo(
            if (goal == QuickStartGoal.COMIC) NovelBookMahoaCodec.TRUYEN_TRANH_CATALOG_URL
            else NovelBookMahoaCodec.TRUYEN_CHU_CATALOG_URL,
        )
        catalogOpen = true
    }
    fun start() {
        if (goal == QuickStartGoal.AUDIO) {
            onClose()
            vm.setTab(Tab.HOME)
            return
        }
        val comic = goal == QuickStartGoal.COMIC
        val matchingSources = ui.novelbook.installed.asSequence()
            .filter { extension ->
                val type = extension.metadata.type
                extension.enabled && NovelBookExtensionPolicy.isComicType(type) == comic
            }
            .map(NovelBookExtensionStore::searchKeyFor)
            .filter { it in ui.webSearchSources }
            .toList()
        val source = ui.selectedWebSearchSource.takeIf { it in matchingSources } ?: matchingSources.firstOrNull()
        onClose()
        if (source == null) {
            vm.setTab(Tab.HOME)
        } else {
            vm.selectWebSearchSource(source)
            vm.setTab(Tab.SEARCH)
        }
    }

    val steps = QuickStartStep.entries
    fun goBack() {
        val previous = steps.getOrNull(step.ordinal - 1)
        if (previous == null) onClose() else step = previous
    }
    BackHandler(enabled = !catalogOpen && !importExtensionOpen, onBack = ::goBack)

    val colors = MiuixTheme.colorScheme
    BgEffectBackground(
        modifier = Modifier.fillMaxSize().background(colors.surface),
        dynamicBackground = ui.smoothAnimations && ui.standaloneSettingsRoute == SettingsRoute.QUICK_START,
        isFullSize = true,
    ) {
        Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.widthIn(max = 560.dp).fillMaxSize().padding(horizontal = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(Modifier.fillMaxWidth().height(48.dp)) {
                    if (step != QuickStartStep.WELCOME) {
                        IconButton(onClick = ::goBack) {
                            Icon(ReaderIcons.Back, contentDescription = "Quay lại")
                        }
                    }
                }
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    progress = (step.ordinal + 1f) / steps.size,
                )
                val stageModifier = Modifier.weight(1f).fillMaxWidth()
                if (ui.smoothAnimations) {
                    Crossfade(targetState = step, modifier = stageModifier, label = "quickStartStep") { current ->
                        QuickStartStepContent(
                            current, goal, { goal = it }, ::openCatalog,
                            { epubPicker.launch(arrayOf("application/epub+zip", "application/zip")) },
                            vm, ui, previewRequested, { previewRequested = true },
                        )
                    }
                } else {
                    Box(stageModifier) {
                        QuickStartStepContent(
                            step, goal, { goal = it }, ::openCatalog,
                            { epubPicker.launch(arrayOf("application/epub+zip", "application/zip")) },
                            vm, ui, previewRequested, { previewRequested = true },
                        )
                    }
                }
                Row(
                    Modifier.fillMaxWidth().padding(bottom = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    TextButton(text = "Bỏ qua", modifier = Modifier.weight(1f), onClick = onClose)
                    Button(
                        onClick = {
                            val next = steps.getOrNull(step.ordinal + 1)
                            if (next == null) start() else step = next
                        },
                        modifier = Modifier.weight(1.5f),
                        colors = ButtonDefaults.buttonColorsPrimary(),
                    ) { Text(if (step == steps.last()) "Bắt đầu" else "Tiếp tục") }
                }
            }
        }
    }

    if (catalogOpen) {
        NovelBookCatalogDownloadSheet(
            vm = vm,
            ui = ui,
            onOpenImport = { importExtensionOpen = true },
            onDismiss = { catalogOpen = false },
        )
    }
    NovelBookImportExtensionDialog(
        vm = vm,
        ui = ui,
        show = importExtensionOpen,
        onDismiss = { importExtensionOpen = false },
    )
}

@Composable
private fun QuickStartStepContent(
    step: QuickStartStep,
    goal: QuickStartGoal,
    onGoalChange: (QuickStartGoal) -> Unit,
    onOpenCatalog: () -> Unit,
    onPickEpub: () -> Unit,
    vm: PlayerViewModel,
    ui: UiState,
    previewRequested: Boolean,
    onPreviewRequested: () -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    val listState = key(step) { rememberLazyListState() }
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 20.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item("heading") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (step == QuickStartStep.WELCOME) {
                    AppLogo(Modifier.size(92.dp), tint = colors.primary)
                }
                Text(step.title, style = MiuixTheme.textStyles.headline1)
                Text(
                    step.description,
                    style = MiuixTheme.textStyles.body1,
                    color = colors.onSurfaceVariantSummary,
                )
            }
        }
        when (step) {
            QuickStartStep.WELCOME -> Unit
            QuickStartStep.GOAL -> item("goal") {
                SettingsPreferenceGroup {
                    QuickStartGoal.entries.forEach { option ->
                        SettingsRadioTile(
                            title = option.label,
                            selected = goal == option,
                            onClick = { onGoalChange(option) },
                            shape = RectangleShape,
                        )
                    }
                }
            }
            QuickStartStep.SOURCES -> item("sources") {
                SettingsPreferenceGroup {
                    ArrowPreference(
                        title = "Mở kho tiện ích",
                        summary = "Cài nguồn để tìm truyện trực tuyến",
                        startAction = { Icon(ReaderIcons.Download, null, Modifier.size(24.dp)) },
                        onClick = onOpenCatalog,
                    )
                    ArrowPreference(
                        title = "Nhập EPUB",
                        summary = "Đưa sách trên thiết bị vào Thư viện",
                        startAction = { Icon(ReaderIcons.Import, null, Modifier.size(24.dp)) },
                        onClick = onPickEpub,
                    )
                }
            }
            QuickStartStep.VOICE -> item("voice") {
                val voiceName = ui.voiceGroups.asSequence().flatMap { it.voices.asSequence() }
                    .firstOrNull { it.id == ui.selectedVoice }?.label ?: "Giọng đọc Android mặc định"
                SettingsPreferenceGroup {
                    BasicComponent(
                        title = "Nghe thử",
                        summary = voiceName,
                        startAction = { Icon(ReaderIcons.Play, null, Modifier.size(24.dp)) },
                        onClick = {
                            onPreviewRequested()
                            vm.previewVoice(ui.selectedVoice)
                        },
                    )
                }
                if (previewRequested) ui.voiceActionStatus?.let {
                    Text(
                        it,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        style = MiuixTheme.textStyles.footnote1,
                        color = colors.error,
                    )
                }
            }
            QuickStartStep.GUIDE -> item("guide") {
                SettingsPreferenceGroup {
                    BasicComponent(
                        title = "Tìm hoặc mở truyện",
                        summary = "Vào Tìm kiếm, chọn nguồn rồi nhập tên truyện. Có sẵn liên kết thì bấm biểu tượng liên kết ở Trang chủ để dán.",
                        startAction = { Icon(ReaderIcons.Search, null, Modifier.size(24.dp)) },
                    )
                    val comic = goal == QuickStartGoal.COMIC
                    BasicComponent(
                        title = if (comic) "Mở chương để đọc" else "Mở chương để nghe",
                        summary = if (comic) {
                            "Từ Chi tiết truyện, bấm Đọc từ đầu hoặc chọn chương trong Mục lục."
                        } else {
                            "Từ Chi tiết truyện, bấm Nghe từ đầu hoặc chọn chương trong Mục lục. Chạm thanh phát thu nhỏ để mở trình phát."
                        },
                        startAction = { Icon(if (comic) ReaderIcons.Book else ReaderIcons.Play, null, Modifier.size(24.dp)) },
                    )
                    BasicComponent(
                        title = "Lưu và xem tiếp",
                        summary = "Bấm Lưu trong Chi tiết truyện. Truyện đã lưu ở Thư viện; mục Đọc và nghe tiếp trên Trang chủ giúp mở lại nhanh.",
                        startAction = { Icon(ReaderIcons.AddBookmark, null, Modifier.size(24.dp)) },
                    )
                }
            }
        }
    }
}
