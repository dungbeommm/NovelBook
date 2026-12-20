package com.novel.book.app.presentation.screens

import android.animation.ValueAnimator
import android.app.Activity
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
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
import com.novel.book.app.presentation.selectNovelBookCatalogRepo
import com.novel.book.app.presentation.useMiuixGlass
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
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
    AUDIO("Nghe truyện chữ", "Chọn nguồn truyện chữ và nghe bằng giọng đọc của ứng dụng."),
}

private enum class QuickStartStep(val title: String, val description: String) {
    WELCOME("NovelBook", "Đọc truyện tranh, nghe truyện chữ và mở sách EPUB."),
    RESTORE("Khôi phục dữ liệu", "Chuyển thư viện và tiến độ từ bản sao lưu trước khi bắt đầu."),
    GOAL("Chọn cách bắt đầu", "Chọn nội dung bạn muốn dùng trước."),
    SOURCES("Thêm nguồn truyện", "Cài ít nhất một tiện ích nguồn để tiếp tục."),
    READING("Thiết lập đọc và nghe", ""),
    THEME("Chọn giao diện", "Giao diện sẽ đổi ngay khi bạn chọn."),
    PRACTICE("Làm quen với NovelBook", "Bấm thử các nút tìm truyện, dán liên kết và lưu truyện."),
    READY("Thiết lập hoàn tất", "Bạn có thể tìm truyện từ nguồn vừa cài hoặc mở liên kết từ Trang chủ."),
}

private enum class QuickStartScene { WELCOME, STEPS, READY }

private fun <T : Enum<T>> AnimatedContentTransitionScope<T>.quickStartPush(): ContentTransform {
    val direction = if (targetState.ordinal > initialState.ordinal) {
        AnimatedContentTransitionScope.SlideDirection.Start
    } else {
        AnimatedContentTransitionScope.SlideDirection.End
    }
    val slide = tween<IntOffset>(410, easing = LinearOutSlowInEasing)
    return slideIntoContainer(direction, animationSpec = slide) togetherWith
        slideOutOfContainer(direction, animationSpec = slide)
}

@Composable
internal fun QuickStartPage(vm: PlayerViewModel, ui: UiState, onClose: () -> Unit) {
    val context = LocalContext.current
    var step by rememberSaveable { mutableStateOf(QuickStartStep.WELCOME) }
    var goal by rememberSaveable { mutableStateOf(QuickStartGoal.AUDIO) }
    var catalogOpen by rememberSaveable { mutableStateOf(false) }
    var importExtensionOpen by rememberSaveable { mutableStateOf(false) }
    val restore = rememberQuickStartRestore(vm, ui)
    val enabled = ui.novelbook.installed.filter { it.enabled }
    val enabledSources = enabled.size
    var installationBaseline by remember { mutableStateOf<Set<String>?>(null) }
    var latestInstalledName by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(enabled, installationBaseline) {
        val baseline = installationBaseline ?: return@LaunchedEffect
        enabled.firstOrNull { it.id !in baseline }?.let { extension ->
            latestInstalledName = extension.metadata.name
            installationBaseline = enabled.map { it.id }.toSet()
        }
    }
    val sourceName = latestInstalledName?.takeIf { name -> enabled.any { it.metadata.name == name } }
        ?: enabled.firstOrNull {
            NovelBookExtensionPolicy.isComicType(it.metadata.type) == (goal == QuickStartGoal.COMIC)
        }?.metadata?.name ?: enabled.firstOrNull()?.metadata?.name
    val steps = QuickStartStep.entries
    val stepIndex = steps.indexOf(step)
    val canContinue = !restore.busy && (step != QuickStartStep.SOURCES || enabledSources > 0)
    var welcomePlayed by rememberSaveable { mutableStateOf(false) }
    var forward by remember { mutableStateOf(true) }
    val animate = remember { ValueAnimator.areAnimatorsEnabled() }
    val scene = when (step) {
        QuickStartStep.WELCOME -> QuickStartScene.WELCOME
        QuickStartStep.READY -> QuickStartScene.READY
        else -> QuickStartScene.STEPS
    }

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

    fun openCatalog() {
        installationBaseline = enabled.map { it.id }.toSet()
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

    fun goToPreviousStep() {
        if (restore.busy) return
        val previous = steps.getOrNull(stepIndex - 1) ?: return
        forward = false
        step = previous
    }

    fun goBack() {
        if (restore.busy) return
        when {
            stepIndex > 0 -> goToPreviousStep()
            ui.quickStartRequired -> (context as? Activity)?.finish()
            else -> onClose()
        }
    }
    fun goForward() {
        if (!canContinue) return
        val next = steps.getOrNull(stepIndex + 1)
        if (next == null) {
            start()
        } else {
            forward = true
            if (step == QuickStartStep.WELCOME) welcomePlayed = true
            step = next
        }
    }
    BackHandler(enabled = !catalogOpen && !importExtensionOpen, onBack = ::goBack)

    val colors = MiuixTheme.colorScheme
    Scaffold(modifier = Modifier.fillMaxSize()) { insets ->
        val page: @Composable (QuickStartScene) -> Unit = { currentScene ->
            when (currentScene) {
                QuickStartScene.WELCOME, QuickStartScene.READY -> {
                    val complete = currentScene == QuickStartScene.READY
                    QuickStartHero(
                        complete = complete,
                        active = scene == currentScene,
                        animate = animate,
                        playEntrance = animate && (complete || !welcomePlayed),
                        insets = insets,
                        onContinue = ::goForward,
                        onPreviousStep = if (complete) ::goToPreviousStep else null,
                    )
                }
                QuickStartScene.STEPS -> Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(listOf(lerp(colors.surface, colors.primary, 0.10f), colors.surface)),
                    ),
                ) {
                    Column(
                        Modifier.align(Alignment.TopCenter)
                            .padding(insets)
                            .consumeWindowInsets(insets)
                            .widthIn(max = 490.dp)
                            .fillMaxSize()
                            .padding(horizontal = 22.dp),
                    ) {
                        QuickStartBackButton(
                            onClick = ::goToPreviousStep,
                            enabled = scene == QuickStartScene.STEPS && !restore.busy,
                            modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
                        )

                        val visibleStep = step.coerceIn(QuickStartStep.RESTORE, QuickStartStep.PRACTICE)
                        val body: @Composable (QuickStartStep) -> Unit = { current ->
                            Column(Modifier.fillMaxSize()) {
                                QuickStartStepContent(
                                    step = current,
                                    goal = goal,
                                    onGoalChange = { goal = it },
                                    onOpenCatalog = ::openCatalog,
                                    onImportExtension = {
                                        installationBaseline = enabled.map { it.id }.toSet()
                                        importExtensionOpen = true
                                    },
                                    vm = vm,
                                    ui = ui,
                                    restore = restore,
                                    enabledSources = enabledSources,
                                    sourceName = sourceName,
                                    animate = animate,
                                    forward = forward,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(
                                    text = if (current == QuickStartStep.RESTORE && restore.feedback == null) "Thiết lập mới" else "Tiếp tục",
                                    onClick = ::goForward,
                                    enabled = current == step && canContinue,
                                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 20.dp),
                                    minHeight = 50.dp,
                                    cornerRadius = 17.dp,
                                    colors = ButtonDefaults.textButtonColorsPrimary(),
                                )
                            }
                        }
                        val bodyArea = Modifier.weight(1f).fillMaxWidth().clipToBounds()
                        if (animate) {
                            AnimatedContent(
                                targetState = visibleStep,
                                modifier = bodyArea,
                                transitionSpec = { quickStartPush() },
                                label = "quickStartContent",
                                content = { current -> body(current) },
                            )
                        } else {
                            Box(bodyArea) { body(visibleStep) }
                        }
                    }
                }
            }
        }
        if (animate) {
            AnimatedContent(
                targetState = scene,
                modifier = Modifier.fillMaxSize().clipToBounds().background(colors.surface),
                transitionSpec = { quickStartPush() },
                label = "quickStartScene",
                content = { current -> page(current) },
            )
        } else {
            page(scene)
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
private fun QuickStartHero(
    complete: Boolean,
    active: Boolean,
    animate: Boolean,
    playEntrance: Boolean,
    insets: PaddingValues,
    onContinue: () -> Unit,
    onPreviousStep: (() -> Unit)?,
) {
    val colors = MiuixTheme.colorScheme
    val backdrop = if (useMiuixGlass()) rememberLayerBackdrop() else null
    val initial = if (playEntrance) 0f else 1f
    val glow = remember { Animatable(initial) }
    val title = remember { Animatable(initial) }
    val action = remember { Animatable(initial) }
    LaunchedEffect(Unit) {
        if (!playEntrance) return@LaunchedEffect
        launch { glow.animateTo(1f, tween(860, easing = LinearOutSlowInEasing)) }
        launch {
            delay(if (complete) 90L else 190L)
            title.animateTo(1f, tween(if (complete) 930 else 630, easing = LinearOutSlowInEasing))
        }
        delay(if (complete) 850L else 570L)
        action.animateTo(1f, tween(370, easing = LinearOutSlowInEasing))
    }

    BoxWithConstraints(
        Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        val isCompact = maxHeight < 540.dp
        val welcomeBottom = if (isCompact) 20.dp else maxHeight * 0.15f
        QuickStartGlow(
            complete = complete,
            animate = animate,
            strength = { glow.value },
            modifier = Modifier.matchParentSize().then(
                if (backdrop == null) Modifier else Modifier.layerBackdrop(backdrop),
            ),
        )
        Column(
            Modifier.padding(insets).consumeWindowInsets(insets)
                .widthIn(max = 460.dp).fillMaxSize().padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = BiasAlignment(0f, -0.22f)) {
                Column(
                    Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).graphicsLayer {
                        val shown = title.value
                        alpha = shown
                        translationY = (1f - shown) * 40.dp.toPx()
                        scaleX = 0.92f + 0.08f * shown
                        scaleY = scaleX
                    },
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    QuickStartWelcomeLogo(backdrop)
                    Text("NovelBook", style = MiuixTheme.textStyles.headline1, textAlign = TextAlign.Center)
                    Text(
                        text = if (complete) QuickStartStep.READY.title else QuickStartStep.WELCOME.description,
                        style = if (complete) MiuixTheme.textStyles.title3 else MiuixTheme.textStyles.body1,
                        color = colors.onSurface,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            val actionMotion = Modifier.graphicsLayer {
                val shown = action.value
                alpha = shown
                translationY = (1f - shown) * 18.dp.toPx()
                scaleX = 0.88f + 0.12f * shown
                scaleY = scaleX
            }
            if (complete) {
                TextButton(
                    text = "Bắt đầu",
                    onClick = onContinue,
                    enabled = active && action.value > 0.75f,
                    modifier = actionMotion.fillMaxWidth().padding(bottom = 22.dp),
                    minHeight = 52.dp,
                    cornerRadius = 17.dp,
                    colors = ButtonDefaults.textButtonColors(
                        color = colors.surface,
                        textColor = colors.onSurface,
                    ),
                )
            } else {
                IconButton(
                    onClick = onContinue,
                    enabled = active && action.value > 0.75f,
                    modifier = Modifier.padding(bottom = welcomeBottom).then(actionMotion),
                    backgroundColor = colors.surface.copy(alpha = 0.78f),
                    cornerRadius = 44.dp,
                    minHeight = if (isCompact) 64.dp else 82.dp,
                    minWidth = if (isCompact) 64.dp else 82.dp,
                ) {
                    Canvas(Modifier.size(30.dp).semantics { contentDescription = "Bắt đầu thiết lập" }) {
                        val start = Offset(size.width * 0.14f, center.y)
                        val tip = Offset(size.width * 0.86f, center.y)
                        val head = size.width * 0.24f
                        val stroke = 2.dp.toPx()
                        drawLine(colors.onSurface, start, tip, stroke, StrokeCap.Round)
                        drawLine(colors.onSurface, tip, tip - Offset(head, head), stroke, StrokeCap.Round)
                        drawLine(colors.onSurface, tip, tip - Offset(head, -head), stroke, StrokeCap.Round)
                    }
                }
            }
        }
        if (onPreviousStep != null) {
            Box(
                Modifier.align(Alignment.TopCenter)
                    .padding(insets).widthIn(max = 490.dp).fillMaxWidth()
                    .padding(start = 22.dp, top = 8.dp),
            ) {
                QuickStartBackButton(onClick = onPreviousStep, enabled = active)
            }
        }
    }
}

@Composable
private fun QuickStartBackButton(onClick: () -> Unit, enabled: Boolean, modifier: Modifier = Modifier) {
    val colors = MiuixTheme.colorScheme
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        backgroundColor = colors.surfaceContainerHigh,
        cornerRadius = 25.dp,
        minHeight = 46.dp,
        minWidth = 46.dp,
    ) {
        Icon(ReaderIcons.ChevronBackward, "Quay lại bước trước", Modifier.size(23.dp), tint = colors.onSurface)
    }
}

@Composable
private fun QuickStartGlow(
    complete: Boolean,
    animate: Boolean,
    strength: () -> Float,
    modifier: Modifier = Modifier,
) {
    val colors = MiuixTheme.colorScheme
    val dark = colors.surface.luminance() < 0.5f
    val base = colors.surface
    val tint = if (complete) Color(0xFF49B9AE) else Color(0xFF8586E8)
    val accent = if (complete) Color(0xFF428ACB) else Color(0xFFD488B5)
    val drift = if (animate) {
        val motion = rememberInfiniteTransition(label = "setupGlow")
        motion.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(6200), RepeatMode.Reverse),
            label = "setupGlowPhase",
        )
    } else {
        remember { mutableStateOf(0.4f) }
    }
    Canvas(modifier) {
        val phase = drift.value
        val reveal = strength()
        val amount = reveal * if (dark) 0.60f else 0.68f
        drawRect(base)
        val upper = Offset(size.width * (0.23f + 0.46f * phase), size.height * (0.22f + 0.11f * phase))
        val lower = Offset(size.width * (0.86f - 0.65f * phase), size.height * (0.66f + 0.12f * phase))
        drawRect(
            brush = Brush.radialGradient(
                listOf(tint.copy(alpha = amount), tint.copy(alpha = 0f)),
                center = upper,
                radius = maxOf(size.width, size.height) * (0.38f + 0.10f * reveal),
            ),
        )
        drawRect(
            brush = Brush.radialGradient(
                listOf(accent.copy(alpha = amount), accent.copy(alpha = 0f)),
                center = lower,
                radius = maxOf(size.width, size.height) * 0.45f,
            ),
        )
    }
}

@Composable
private fun QuickStartStepContent(
    step: QuickStartStep,
    goal: QuickStartGoal,
    onGoalChange: (QuickStartGoal) -> Unit,
    onOpenCatalog: () -> Unit,
    onImportExtension: () -> Unit,
    vm: PlayerViewModel,
    ui: UiState,
    restore: QuickStartRestoreActions,
    enabledSources: Int,
    sourceName: String?,
    animate: Boolean,
    forward: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = MiuixTheme.colorScheme
    val reveal = remember(step) { Animatable(if (animate) 0f else 1f) }
    LaunchedEffect(step) {
        if (animate) reveal.animateTo(1f, tween(330, easing = LinearOutSlowInEasing))
    }
    val listState = key(step) { rememberLazyListState() }
    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(top = 12.dp, bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(25.dp),
    ) {
        item("heading") {
            Column(
                modifier = Modifier.fillMaxWidth().drawWithContent {
                    val width = size.width * reveal.value
                    if (forward) clipRect(right = width) { this@drawWithContent.drawContent() }
                    else clipRect(left = size.width - width) { this@drawWithContent.drawContent() }
                },
                verticalArrangement = Arrangement.spacedBy(9.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val icon = when (step) {
                    QuickStartStep.RESTORE -> ReaderIcons.Backup
                    QuickStartStep.SOURCES -> ReaderIcons.Download
                    QuickStartStep.READING -> if (goal == QuickStartGoal.COMIC) ReaderIcons.Book else ReaderIcons.Earphones
                    QuickStartStep.THEME -> ReaderIcons.Tune
                    QuickStartStep.PRACTICE -> ReaderIcons.Search
                    else -> ReaderIcons.Book
                }
                Icon(icon, contentDescription = null, modifier = Modifier.size(56.dp), tint = colors.primary)
                val reading = step == QuickStartStep.READING
                val comic = goal == QuickStartGoal.COMIC
                val title = if (!reading) step.title else if (comic) "Thiết lập đọc truyện" else "Thiết lập giọng đọc"
                val description = if (!reading) step.description else if (comic) {
                    "Chọn kiểu cuộn hoặc lật trang, rồi vuốt thử ngay."
                } else {
                    "Chọn giọng, chỉnh tốc độ và nghe thử trước khi bắt đầu."
                }
                Text(title, style = MiuixTheme.textStyles.headline1, textAlign = TextAlign.Center)
                Text(
                    description,
                    style = MiuixTheme.textStyles.body1,
                    color = colors.onSurfaceVariantSummary,
                    textAlign = TextAlign.Center,
                )
            }
        }
        when (step) {
            QuickStartStep.WELCOME -> Unit
            QuickStartStep.RESTORE -> item("restore") {
                QuickStartCard {
                    ArrowPreference(
                        title = if (ui.googleProfile.signedIn) "Khôi phục từ Google Drive" else "Đăng nhập Google để khôi phục",
                        summary = ui.googleProfile.email.takeIf { ui.googleProfile.signedIn }
                            ?: "Sau khi đăng nhập, chọn Khôi phục từ Google Drive.",
                        enabled = !restore.busy,
                        startAction = { Icon(ReaderIcons.CloudFill, null, Modifier.size(24.dp)) },
                        onClick = restore.openDrive,
                    )
                    ArrowPreference(
                        title = "Khôi phục từ tệp sao lưu",
                        summary = "Chọn tệp JSON đã xuất từ NovelBook.",
                        enabled = !restore.busy,
                        startAction = { Icon(ReaderIcons.Import, null, Modifier.size(24.dp)) },
                        onClick = restore.openBackupFile,
                    )
                    restore.feedback?.let { BasicComponent(summary = it) }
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
                                title = sourceName ?: "Đã cài nguồn truyện",
                                summary = "Đã bật $enabledSources tiện ích",
                                startAction = {
                                    Icon(ReaderIcons.AuthenticityCheck, null, Modifier.size(24.dp), tint = colors.primary)
                                },
                            )
                        }
                    }
                }
            }
            QuickStartStep.READING -> item("reading") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    QuickStartReadingControls(vm, ui, comic = goal == QuickStartGoal.COMIC)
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
            QuickStartStep.PRACTICE -> item("practice") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    QuickStartPractice(ui, onOpenCatalog)
                }
            }
            QuickStartStep.READY -> Unit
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
internal fun QuickStartCard(content: @Composable ColumnScope.() -> Unit) {
    val modifier = Modifier.fillMaxWidth()
    if (useMiuixGlass()) {
        GlassCard(modifier = modifier, content = content)
    } else {
        Card(modifier = modifier, content = content)
    }
}
