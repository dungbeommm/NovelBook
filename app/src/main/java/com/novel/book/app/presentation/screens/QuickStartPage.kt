package com.novel.book.app.presentation.screens

import android.app.Activity
import android.content.Context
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.novel.book.app.engine.extensions.NovelBookExtensionPolicy
import com.novel.book.app.engine.extensions.NovelBookExtensionStore
import com.novel.book.app.engine.extensions.NovelBookMahoaCodec
import com.novel.book.app.model.Tab
import com.novel.book.app.model.UiTheme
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
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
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
    WELCOME("NovelBook", "Đọc truyện tranh, nghe truyện chữ và mở sách EPUB."),
    GOAL("Chọn cách bắt đầu", "Chọn nội dung bạn muốn dùng trước."),
    SOURCES("Thêm nguồn truyện", "Cài ít nhất một tiện ích nguồn để tiếp tục."),
    VOICE("Thử giọng đọc", "Nghe một đoạn để kiểm tra giọng hiện tại. Bạn có thể đổi giọng trong trình phát."),
    THEME("Chọn giao diện", "Giao diện sẽ đổi ngay khi bạn chọn."),
    READY("Thiết lập hoàn tất", "Bạn có thể tìm truyện từ nguồn vừa cài hoặc mở liên kết từ Trang chủ."),
}

@Composable
internal fun QuickStartPage(vm: PlayerViewModel, ui: UiState, onClose: () -> Unit) {
    val context = LocalContext.current
    var step by rememberSaveable { mutableStateOf(QuickStartStep.WELCOME) }
    var goal by rememberSaveable { mutableStateOf(QuickStartGoal.AUDIO) }
    var catalogOpen by rememberSaveable { mutableStateOf(false) }
    var importExtensionOpen by rememberSaveable { mutableStateOf(false) }
    var previewRequested by rememberSaveable { mutableStateOf(false) }
    val enabledSources = ui.novelbook.installed.count { it.enabled }
    val steps = QuickStartStep.entries.filter { goal == QuickStartGoal.AUDIO || it != QuickStartStep.VOICE }
    val stepIndex = steps.indexOf(step)
    val canContinue = step != QuickStartStep.SOURCES || enabledSources > 0
    val hero = step == QuickStartStep.WELCOME || step == QuickStartStep.READY

    fun completeSetup(): Boolean {
        if (vm.ui.value.novelbook.installed.none { it.enabled }) {
            step = QuickStartStep.SOURCES
            return false
        }
        context.getSharedPreferences("quick_start", Context.MODE_PRIVATE).edit()
            .putBoolean("shown", true).apply()
        vm.updateUiState { it.copy(quickStartRequired = false) }
        onClose()
        return true
    }

    val epubPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && completeSetup()) {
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
        if (!completeSetup()) return
        if (goal == QuickStartGoal.AUDIO) {
            vm.setTab(Tab.HOME)
            return
        }
        val state = vm.ui.value
        val matchingSources = state.novelbook.installed.asSequence()
            .filter { it.enabled && NovelBookExtensionPolicy.isComicType(it.metadata.type) }
            .map(NovelBookExtensionStore::searchKeyFor)
            .filter { it in state.webSearchSources }
            .toList()
        val source = state.selectedWebSearchSource.takeIf { it in matchingSources } ?: matchingSources.firstOrNull()
        if (source == null) {
            vm.setTab(Tab.HOME)
        } else {
            vm.selectWebSearchSource(source)
            vm.setTab(Tab.SEARCH)
        }
    }

    fun goBack() {
        val previous = steps.getOrNull(stepIndex - 1)
        when {
            previous != null -> step = previous
            ui.quickStartRequired -> (context as? Activity)?.finish()
            else -> onClose()
        }
    }
    fun goForward() {
        if (!canContinue) return
        val next = steps.getOrNull(stepIndex + 1)
        if (next == null) start() else step = next
    }
    BackHandler(enabled = !catalogOpen && !importExtensionOpen, onBack = ::goBack)

    val colors = MiuixTheme.colorScheme
    val logoBackdrop = if (useMiuixGlass()) rememberLayerBackdrop() else null
    Scaffold(modifier = Modifier.fillMaxSize()) { insets ->
        BgEffectBackground(
            modifier = Modifier.fillMaxSize(),
            bgModifier = if (logoBackdrop != null) Modifier.layerBackdrop(logoBackdrop) else Modifier,
            dynamicBackground = hero && ui.smoothAnimations &&
                ui.standaloneSettingsRoute == SettingsRoute.QUICK_START,
            isFullSize = true,
            alpha = { if (hero) 1f else 0.28f },
        ) {
            Column(
                Modifier.align(Alignment.TopCenter)
                    .padding(insets)
                    .consumeWindowInsets(insets)
                    .widthIn(max = 480.dp)
                    .fillMaxSize()
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (step != QuickStartStep.WELCOME) {
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 56.dp),
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = ::goBack,
                            backgroundColor = colors.surfaceContainerHigh,
                            cornerRadius = 24.dp,
                            minHeight = 44.dp,
                            minWidth = 44.dp,
                        ) {
                            Icon(ReaderIcons.ChevronBackward, "Quay lại", Modifier.size(22.dp))
                        }
                        if (step != QuickStartStep.READY) {
                            LinearProgressIndicator(
                                progress = { stepIndex.toFloat() / steps.lastIndex },
                                modifier = Modifier.weight(1f),
                                height = 4.dp,
                            )
                        }
                    }
                }

                val stageModifier = Modifier.weight(1f).fillMaxWidth()
                val stage: @Composable (QuickStartStep) -> Unit = { current ->
                    QuickStartStepContent(
                        step = current,
                        goal = goal,
                        onGoalChange = { goal = it },
                        onOpenCatalog = ::openCatalog,
                        onImportExtension = { importExtensionOpen = true },
                        onPickEpub = { epubPicker.launch(arrayOf("application/epub+zip", "application/zip")) },
                        vm = vm,
                        ui = ui,
                        previewRequested = previewRequested,
                        onPreviewRequested = { previewRequested = true },
                        logoBackdrop = logoBackdrop,
                        enabledSources = enabledSources,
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
                            (slideIntoContainer(direction, initialOffset = { it / 3 }) + fadeIn())
                                .togetherWith(slideOutOfContainer(direction, targetOffset = { it / 3 }) + fadeOut())
                        },
                        label = "quickStartStep",
                        content = { current -> stage(current) },
                    )
                } else {
                    Box(stageModifier) { stage(step) }
                }
                if (step == QuickStartStep.WELCOME) {
                    IconButton(
                        onClick = ::goForward,
                        modifier = Modifier.padding(top = 8.dp, bottom = 24.dp),
                        backgroundColor = colors.primary,
                        cornerRadius = 40.dp,
                        minHeight = 72.dp,
                        minWidth = 72.dp,
                    ) {
                        Icon(ReaderIcons.ChevronForward, "Bắt đầu thiết lập", Modifier.size(32.dp), tint = colors.onPrimary)
                    }
                } else {
                    TextButton(
                        text = if (step == QuickStartStep.READY) "Bắt đầu" else "Tiếp tục",
                        onClick = ::goForward,
                        enabled = canContinue,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 16.dp).heightIn(min = 50.dp),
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
    onImportExtension: () -> Unit,
    onPickEpub: () -> Unit,
    vm: PlayerViewModel,
    ui: UiState,
    previewRequested: Boolean,
    onPreviewRequested: () -> Unit,
    logoBackdrop: LayerBackdrop?,
    enabledSources: Int,
) {
    val colors = MiuixTheme.colorScheme
    val hero = step == QuickStartStep.WELCOME || step == QuickStartStep.READY
    val listState = key(step) { rememberLazyListState() }
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = if (hero) 24.dp else 12.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp, if (hero) Alignment.CenterVertically else Alignment.Top),
    ) {
        item("heading") {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (step == QuickStartStep.WELCOME) {
                    QuickStartWelcomeLogo(logoBackdrop)
                } else {
                    val icon = when (step) {
                        QuickStartStep.GOAL -> ReaderIcons.Book
                        QuickStartStep.SOURCES -> ReaderIcons.Download
                        QuickStartStep.VOICE -> ReaderIcons.Earphones
                        QuickStartStep.THEME -> ReaderIcons.Tune
                        QuickStartStep.READY -> ReaderIcons.AuthenticityCheck
                        QuickStartStep.WELCOME -> ReaderIcons.Book
                    }
                    Icon(icon, contentDescription = null, modifier = Modifier.size(54.dp), tint = colors.primary)
                }
                Text(step.title, style = MiuixTheme.textStyles.headline1, textAlign = TextAlign.Center)
                Text(
                    step.description,
                    style = MiuixTheme.textStyles.body1,
                    color = colors.onSurfaceVariantSummary,
                    textAlign = TextAlign.Center,
                )
            }
        }
        when (step) {
            QuickStartStep.WELCOME -> Unit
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
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickStartCard {
                        ArrowPreference(
                            title = "Mở kho tiện ích",
                            summary = if (goal == QuickStartGoal.COMIC) {
                                "Chọn một nguồn truyện tranh và bấm Cài đặt."
                            } else {
                                "Chọn một nguồn truyện chữ và bấm Cài đặt."
                            },
                            startAction = { Icon(ReaderIcons.Download, null, Modifier.size(24.dp)) },
                            onClick = onOpenCatalog,
                        )
                        ArrowPreference(
                            title = "Nhập tiện ích có sẵn",
                            summary = "Cài tệp tiện ích đã tải về trên thiết bị.",
                            startAction = { Icon(ReaderIcons.Import, null, Modifier.size(24.dp)) },
                            onClick = onImportExtension,
                        )
                    }
                    if (enabledSources > 0) {
                        QuickStartCard {
                            BasicComponent(
                                title = "Đã bật $enabledSources tiện ích",
                                startAction = {
                                    Icon(ReaderIcons.AuthenticityCheck, null, Modifier.size(24.dp), tint = colors.primary)
                                },
                            )
                        }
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
            QuickStartStep.THEME -> item("theme") {
                QuickStartCard {
                    listOf(UiTheme.SYSTEM to "Theo hệ thống", UiTheme.LIGHT to "Sáng", UiTheme.DARK to "Tối")
                        .forEach { (theme, label) ->
                            RadioButtonPreference(
                                title = label,
                                selected = ui.uiTheme == theme,
                                onClick = { vm.setUiTheme(theme) },
                            )
                        }
                }
            }
            QuickStartStep.READY -> {
                if (goal == QuickStartGoal.AUDIO && enabledSources > 0) {
                    item("epub") {
                        QuickStartCard {
                            ArrowPreference(
                                title = "Nhập EPUB",
                                summary = "Mở tệp .epub trên thiết bị và tiếp tục từ Thư viện.",
                                startAction = { Icon(ReaderIcons.Import, null, Modifier.size(24.dp)) },
                                onClick = onPickEpub,
                            )
                        }
                    }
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
