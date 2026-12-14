package com.novel.book.app.presentation.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.Alignment
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.style.TextAlign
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
import com.novel.book.app.presentation.useMiuixGlass
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurBlendMode
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.RadioButtonPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

private enum class QuickStartGoal(val label: String, val description: String) {
    COMIC("Đọc truyện tranh", "Thêm nguồn truyện tranh, tìm truyện rồi mở chương để đọc."),
    AUDIO("Nghe truyện chữ", "Thêm nguồn truyện chữ hoặc mở tệp EPUB, rồi nghe bằng giọng đọc của ứng dụng."),
}

private enum class QuickStartStep(val title: String, val description: String) {
    WELCOME("NovelBook", "Chọn cách đọc hoặc nghe để thiết lập trong vài bước."),
    GOAL("Chọn cách bắt đầu", "Chọn việc bạn muốn làm trước. Sau khi vào app, bạn vẫn có thể đọc và nghe."),
    SOURCES("Thêm nguồn truyện", "Thêm nguồn để tìm truyện chữ trực tuyến, hoặc nhập tệp EPUB nếu bạn đã có sách."),
    VOICE("Thử giọng đọc", "Bấm Nghe thử để nghe một đoạn bằng giọng hiện tại. Bạn có thể đổi giọng trong tùy chọn trình phát."),
    READY("Đã sẵn sàng", "Bấm Bắt đầu để vào app. Bạn có thể mở lại hướng dẫn này từ Cài đặt > Bắt đầu nhanh."),
}

@Composable
internal fun QuickStartPage(vm: PlayerViewModel, ui: UiState, onClose: () -> Unit) {
    var step by rememberSaveable { mutableStateOf(QuickStartStep.WELCOME) }
    var goal by rememberSaveable { mutableStateOf(QuickStartGoal.AUDIO) }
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
        val matchingSources = ui.novelbook.installed.asSequence()
            .filter { it.enabled && NovelBookExtensionPolicy.isComicType(it.metadata.type) }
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

    val steps = QuickStartStep.entries.filter { goal == QuickStartGoal.AUDIO || it != QuickStartStep.VOICE }
    val stepIndex = steps.indexOf(step)
    fun goBack() {
        val previous = steps.getOrNull(stepIndex - 1)
        if (previous == null) onClose() else step = previous
    }
    fun goForward() {
        val next = steps.getOrNull(stepIndex + 1)
        if (next == null) start() else step = next
    }
    BackHandler(enabled = !catalogOpen && !importExtensionOpen, onBack = ::goBack)

    val logoBackdrop = if (useMiuixGlass()) rememberLayerBackdrop() else null
    Scaffold(modifier = Modifier.fillMaxSize()) { insets ->
        BgEffectBackground(
            modifier = Modifier.fillMaxSize(),
            bgModifier = if (logoBackdrop != null) Modifier.layerBackdrop(logoBackdrop) else Modifier,
            dynamicBackground = ui.smoothAnimations &&
                ui.standaloneSettingsRoute == SettingsRoute.QUICK_START,
            isFullSize = true,
        ) {
            Column(
                Modifier.align(Alignment.TopCenter)
                    .padding(insets)
                    .consumeWindowInsets(insets)
                    .widthIn(max = 560.dp)
                    .fillMaxSize()
                    .padding(horizontal = 24.dp),
            ) {
                val stageModifier = Modifier.weight(1f).fillMaxWidth()
                val stage: @Composable (QuickStartStep) -> Unit = { current ->
                    QuickStartStepContent(
                        current, goal, { goal = it }, ::openCatalog,
                        { epubPicker.launch(arrayOf("application/epub+zip", "application/zip")) },
                        vm, ui, previewRequested, { previewRequested = true }, logoBackdrop,
                    )
                }
                if (ui.smoothAnimations) {
                    AnimatedContent(
                        targetState = step,
                        modifier = stageModifier,
                        transitionSpec = {
                            val direction = if (targetState.ordinal > initialState.ordinal) {
                                AnimatedContentTransitionScope.SlideDirection.Start
                            } else {
                                AnimatedContentTransitionScope.SlideDirection.End
                            }
                            (slideIntoContainer(direction, initialOffset = { it / 5 }) + fadeIn())
                                .togetherWith(slideOutOfContainer(direction, targetOffset = { it / 5 }) + fadeOut())
                        },
                        label = "quickStartStep",
                        content = { current -> stage(current) },
                    )
                } else {
                    Box(stageModifier) { stage(step) }
                }
                Row(
                    Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (step != QuickStartStep.WELCOME) {
                        val canSkip = step == QuickStartStep.GOAL
                        TextButton(
                            text = if (canSkip) "Bỏ qua" else "Quay lại",
                            onClick = if (canSkip) onClose else ::goBack,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    TextButton(
                        text = if (step == QuickStartStep.READY) "Bắt đầu" else "Tiếp tục",
                        onClick = ::goForward,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                    )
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
    logoBackdrop: LayerBackdrop?,
) {
    val colors = MiuixTheme.colorScheme
    val hero = step == QuickStartStep.WELCOME || step == QuickStartStep.READY
    val listState = key(step) { rememberLazyListState() }
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 24.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp, if (hero) Alignment.CenterVertically else Alignment.Top),
    ) {
        item("heading") {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = if (hero) Alignment.CenterHorizontally else Alignment.Start,
            ) {
                when (step) {
                    QuickStartStep.WELCOME -> QuickStartWelcomeLogo(logoBackdrop)
                    QuickStartStep.READY -> Icon(
                        ReaderIcons.AuthenticityCheck,
                        contentDescription = null,
                        modifier = Modifier.size(64.dp),
                        tint = colors.primary,
                    )
                    else -> Unit
                }
                Text(
                    step.title,
                    style = MiuixTheme.textStyles.headline1,
                    textAlign = if (hero) TextAlign.Center else TextAlign.Start,
                )
                val description = if (step == QuickStartStep.SOURCES && goal == QuickStartGoal.COMIC) {
                    "Mở Kho tiện ích, cài một nguồn truyện tranh rồi quay lại đây để tiếp tục."
                } else {
                    step.description
                }
                Text(
                    description,
                    style = MiuixTheme.textStyles.body1,
                    color = colors.onSurfaceVariantSummary,
                    textAlign = if (hero) TextAlign.Center else TextAlign.Start,
                )
            }
        }
        when (step) {
            QuickStartStep.WELCOME -> item("welcome_features") {
                QuickStartCard {
                    BasicComponent(
                        title = "Đọc truyện tranh",
                        summary = "Thêm nguồn từ Kho tiện ích, tìm truyện rồi chọn chương để đọc.",
                        startAction = { Icon(ReaderIcons.Book, null, Modifier.size(24.dp)) },
                    )
                    BasicComponent(
                        title = "Nghe truyện chữ",
                        summary = "Chọn chương để nghe bằng giọng đọc tự động. Bạn có thể đổi giọng và tốc độ trong trình phát.",
                        startAction = { Icon(ReaderIcons.Earphones, null, Modifier.size(24.dp)) },
                    )
                    BasicComponent(
                        title = "Mở sách EPUB",
                        summary = "Nhập tệp .epub có sẵn trên máy để mở lại từ Thư viện.",
                        startAction = { Icon(ReaderIcons.Import, null, Modifier.size(24.dp)) },
                    )
                }
            }
            QuickStartStep.GOAL -> item("goal") {
                QuickStartCard {
                    QuickStartGoal.entries.forEach { option ->
                        RadioButtonPreference(
                            title = option.label,
                            summary = option.description,
                            selected = goal == option,
                            onClick = { onGoalChange(option) },
                        )
                    }
                }
            }
            QuickStartStep.SOURCES -> item("sources") {
                QuickStartCard {
                    ArrowPreference(
                        title = "Mở kho tiện ích",
                        summary = "Chọn tiện ích của trang truyện bạn muốn dùng và cài đặt. Sau đó, bạn có thể chọn nguồn đó trong Tìm kiếm.",
                        startAction = { Icon(ReaderIcons.Download, null, Modifier.size(24.dp)) },
                        onClick = onOpenCatalog,
                    )
                    if (goal == QuickStartGoal.AUDIO) {
                        ArrowPreference(
                            title = "Nhập EPUB",
                            summary = "Chọn tệp .epub trên thiết bị. NovelBook sẽ nhập sách và mở Thư viện.",
                            startAction = { Icon(ReaderIcons.Import, null, Modifier.size(24.dp)) },
                            onClick = onPickEpub,
                        )
                    }
                }
            }
            QuickStartStep.VOICE -> item("voice") {
                val voiceName = ui.voiceGroups.asSequence().flatMap { it.voices.asSequence() }
                    .firstOrNull { it.id == ui.selectedVoice }?.label ?: "Giọng đọc Android mặc định"
                QuickStartCard {
                    BasicComponent(
                        title = "Nghe thử",
                        summary = "Giọng hiện tại: $voiceName",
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
                        color = colors.onSurfaceVariantSummary,
                    )
                }
            }
            QuickStartStep.READY -> item("guide") {
                QuickStartCard {
                    BasicComponent(
                        title = "Tìm hoặc mở truyện",
                        summary = "Vào Tìm kiếm, chọn nguồn đã cài rồi nhập tên truyện. Nếu có sẵn liên kết, dùng nút liên kết ở Trang chủ để dán.",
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
                        summary = "Bấm Lưu ở màn Chi tiết truyện. Để xem tiếp, mở lại truyện từ Thư viện hoặc mục Đọc và nghe tiếp ở Trang chủ.",
                        startAction = { Icon(ReaderIcons.AddBookmark, null, Modifier.size(24.dp)) },
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickStartWelcomeLogo(backdrop: LayerBackdrop?) {
    val colors = MiuixTheme.colorScheme
    val modifier = Modifier.size(80.dp)
    if (backdrop == null) {
        AppLogo(modifier, tint = colors.primary)
        return
    }

    val dark = colors.surface.luminance() < 0.5f
    // Use the light and dark Logo Blend recipes from the Miuix Foreground Blur sample.
    val logoBlend = remember(dark) {
        if (dark) {
            listOf(
                BlendColorEntry(Color(0xe6a1a1a1), BlurBlendMode.ColorDodge),
                BlendColorEntry(Color(0x4de6e6e6), BlurBlendMode.LinearLight),
                BlendColorEntry(Color(0xff1af500), BlurBlendMode.Lab),
            )
        } else {
            listOf(
                BlendColorEntry(Color(0xcc4a4a4a), BlurBlendMode.ColorBurn),
                BlendColorEntry(Color(0xff4f4f4f), BlurBlendMode.LinearLight),
                BlendColorEntry(Color(0xff1af200), BlurBlendMode.Lab),
            )
        }
    }
    AppLogo(
        modifier.textureBlur(
            backdrop = backdrop,
            shape = RectangleShape,
            blurRadiusX = 100f,
            blurRadiusY = 100f,
            colors = BlurDefaults.blurColors(blendColors = logoBlend),
            contentBlendMode = BlendMode.DstIn,
        ),
        tint = colors.onBackground,
    )
}

@Composable
private fun QuickStartCard(content: @Composable ColumnScope.() -> Unit) {
    val modifier = Modifier.fillMaxWidth()
    if (useMiuixGlass()) {
        GlassCard(modifier = modifier, content = content)
    } else {
        Card(modifier = modifier, content = content)
    }
}
