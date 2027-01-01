package com.novel.book.app.presentation.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.novel.book.app.presentation.ReaderDropdownPreference
import com.novel.book.app.presentation.ReaderInterfaceMode
import com.novel.book.app.presentation.audioPermission
import com.novel.book.app.presentation.supportsMiuixGlass
import com.novel.book.app.presentation.setReaderInterfaceMode
import com.novel.book.app.presentation.updateMiuixAppearance
import com.novel.book.app.presentation.components.LocalPageWallpaperBackdrop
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.novel.book.app.engine.extensions.NovelBookMahoaCodec
import com.novel.book.app.model.Tab
import com.novel.book.app.model.UiTheme
import com.novel.book.app.presentation.PlayerViewModel
import com.novel.book.app.presentation.UiState
import com.novel.book.app.LocalQuickStartEntranceReady
import com.novel.book.app.NovelBookLogo
import com.novel.book.app.presentation.components.ReaderIcons
import com.novel.book.app.presentation.selectNovelBookCatalogRepo
import com.novel.book.app.presentation.useMiuixGlass
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.novel.book.app.presentation.components.ReaderBasicComponent as BasicComponent
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import com.novel.book.app.presentation.components.WallpaperCard as Card
import top.yukonga.miuix.kmp.basic.Icon
import com.novel.book.app.presentation.components.ReaderIconButton as IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import com.novel.book.app.presentation.components.ReaderTextButton as TextButton
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurBlendMode
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import com.novel.book.app.presentation.components.WallpaperCard as GlassCard
import com.novel.book.app.presentation.components.ReaderArrowPreference as ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import androidx.compose.foundation.pager.rememberPagerState
import com.novel.book.app.presentation.components.ReaderFilterTabs
import com.novel.book.app.presentation.components.ReaderTabPager
import com.novel.book.app.presentation.components.rememberReaderTabSelection
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassRenderer
import top.yukonga.miuix.kmp.glass.GlassSegmentedTabRowDefaults
import top.yukonga.miuix.kmp.glass.LocalGlassRenderer
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.GridView
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

private enum class QuickStartGoal(val label: String, val tab: String, val compactTab: String = tab) {
    TEXT("Đọc truyện chữ", "Truyện chữ", "Chữ"), COMIC("Đọc truyện tranh", "Truyện tranh", "Tranh"),
    AUDIO("Nghe truyện Audio", "Audio"), MUSIC("Nghe nhạc", "Nhạc"),
}

private enum class QuickStartStep(val title: String, val description: String) {
    WELCOME("NovelBook", "Đọc truyện chữ, truyện tranh và EPUB. Nghe truyện hoặc thưởng thức nhạc trên thiết bị."),
    RESTORE("Khôi phục dữ liệu", "Chọn bản sao lưu hoặc bắt đầu thiết lập mới."),
    THEME("Cá nhân hóa", "Chọn giao diện và tỷ lệ hiển thị."),
    GOAL("Bạn thích làm gì?", "Có thể chọn nhiều mục hoặc bỏ qua."),
    CONTENT("Thiết lập nội dung", "Bạn có thể hoàn tất ngay và thiết lập thêm sau."),
    READY("Thiết lập hoàn tất", "Mọi tùy chọn đều có thể thay đổi trong Cài đặt."),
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
internal fun QuickStartPage(
    vm: PlayerViewModel,
    ui: UiState,
    onClose: () -> Unit,
    onOpenCatalog: () -> Unit,
    navigationActive: Boolean,
) {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("quick_start", Context.MODE_PRIVATE) }
    var step by rememberSaveable { mutableStateOf(QuickStartStep.entries.firstOrNull {
        it.name == prefs.getString("step", null)
    } ?: QuickStartStep.WELCOME) }
    var choices by rememberSaveable { mutableIntStateOf(prefs.getInt("choices", 0)) }
    val goals = remember(choices) { QuickStartGoal.entries.filter { choices and (1 shl it.ordinal) != 0 } }
    val pageCount = goals.size.coerceAtLeast(1)
    val systemDark = androidx.compose.foundation.isSystemInDarkTheme()
    var manualTheme by rememberSaveable {
        mutableStateOf(if (ui.uiTheme != UiTheme.SYSTEM) ui.uiTheme else if (systemDark) UiTheme.DARK else UiTheme.LIGHT)
    }
    val pageState = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
    val contentPager = key(choices) {
        val initial = if (step == QuickStartStep.CONTENT || step == QuickStartStep.READY)
            prefs.getInt("contentPage", 0).coerceIn(0, goals.lastIndex.coerceAtLeast(0)) else 0
        rememberPagerState(initialPage = initial) { pageCount }
    }
    val contentTabs = rememberReaderTabSelection(contentPager,
        ui.smoothAnimations && !com.novel.book.app.engine.RenderRecovery.restricted)
    LaunchedEffect(step, choices, contentTabs.selectedIndex) {
        prefs.edit().putString("step", step.name).putInt("choices", choices)
            .putInt("contentPage", contentTabs.selectedIndex).apply()
    }
    var importExtensionOpen by rememberSaveable { mutableStateOf(false) }
    val restore = rememberQuickStartRestore(vm, ui)
    val steps = QuickStartStep.entries.filter { it != QuickStartStep.CONTENT || goals.isNotEmpty() }
    val stepIndex = steps.indexOf(step)
    val canContinue = !restore.busy
    var welcomePlayed by rememberSaveable { mutableStateOf(false) }
    var forward by remember { mutableStateOf(true) }
    val animate = ui.smoothAnimations && !com.novel.book.app.engine.RenderRecovery.restricted && remember { ValueAnimator.areAnimatorsEnabled() }
    val scene = when (step) {
        QuickStartStep.WELCOME -> QuickStartScene.WELCOME
        QuickStartStep.READY -> QuickStartScene.READY
        else -> QuickStartScene.STEPS
    }

    fun openCatalog(goal: QuickStartGoal) {
        vm.selectNovelBookCatalogRepo(if (goal == QuickStartGoal.COMIC) NovelBookMahoaCodec.TRUYEN_TRANH_CATALOG_URL
            else NovelBookMahoaCodec.TRUYEN_CHU_CATALOG_URL)
        onOpenCatalog()
    }

    fun start() {
        prefs.edit().putBoolean("shown", true).remove("step").remove("choices").remove("contentPage").apply()
        vm.updateUiState { it.copy(quickStartRequired = false) }
        onClose()
        vm.setTab(Tab.HOME)
    }

    fun goToPreviousStep() {
        if (restore.busy) return
        if (step == QuickStartStep.CONTENT && contentTabs.selectedIndex > 0) {
            contentTabs.onSelect(contentTabs.selectedIndex - 1)
            return
        }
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
        if (step == QuickStartStep.CONTENT && contentTabs.selectedIndex < goals.lastIndex) {
            contentTabs.onSelect(contentTabs.selectedIndex + 1)
            return
        }
        val next = steps.getOrNull(stepIndex + 1)
        if (next == null) {
            start()
        } else {
            forward = true
            if (step == QuickStartStep.WELCOME) welcomePlayed = true
            step = next
        }
    }
    // AnimatedContent may keep a button composed while the active pager tab changes.
    val previousStep by androidx.compose.runtime.rememberUpdatedState<() -> Unit> { goToPreviousStep() }
    val nextStep by androidx.compose.runtime.rememberUpdatedState<() -> Unit> { goForward() }
    BackHandler(enabled = navigationActive && !importExtensionOpen) { goBack() }

    val backdrop = rememberLayerBackdrop()
    val entrance = LocalQuickStartEntranceReady.current
    val glow = remember { Animatable(if (animate && step == QuickStartStep.WELCOME) 0f else 1f) }
    LaunchedEffect(entrance, animate) {
        if (entrance) {
            if (animate) glow.animateTo(1f, tween(860, easing = LinearOutSlowInEasing)) else glow.snapTo(1f)
        }
    }
    val glassBackdrop = if (useMiuixGlass() &&
        !com.novel.book.app.engine.RenderRecovery.restricted && isRuntimeShaderSupported()
    ) backdrop else null
    Scaffold(modifier = Modifier.fillMaxSize()) { insets ->
        Box(Modifier.fillMaxSize()) {
            QuickStartGlow(animate && entrance && navigationActive, { glow.value },
                Modifier.matchParentSize().then(if (glassBackdrop != null) Modifier.layerBackdrop(glassBackdrop) else Modifier))
            androidx.compose.runtime.CompositionLocalProvider(LocalPageWallpaperBackdrop provides glassBackdrop) {
                val page: @Composable (QuickStartScene) -> Unit = { currentScene ->
                    when (currentScene) {
                        QuickStartScene.WELCOME, QuickStartScene.READY -> {
                            val complete = currentScene == QuickStartScene.READY
                            QuickStartHero(
                                backdrop = glassBackdrop,
                                selection = goals.joinToString(" · ") { it.label },
                                complete = complete,
                                active = scene == currentScene,
                                animate = animate,
                                playEntrance = animate && (complete || !welcomePlayed),
                                insets = insets,
                                onContinue = { nextStep() },
                            )
                        }
                        QuickStartScene.STEPS -> Box(Modifier.fillMaxSize()) {
                            Column(
                                Modifier.align(Alignment.TopCenter)
                                    .padding(insets)
                                    .consumeWindowInsets(insets)
                                    .widthIn(max = 490.dp)
                                    .fillMaxSize()
                                    .padding(horizontal = 22.dp),
                            ) {

                                QuickStartBackButton(
                                    onClick = { previousStep() },
                                    enabled = scene == QuickStartScene.STEPS && !restore.busy,
                                    modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
                                )

                                val visibleStep = step.coerceIn(QuickStartStep.RESTORE, QuickStartStep.CONTENT)
                                val body: @Composable (QuickStartStep) -> Unit = { current ->
                                    Column(Modifier.fillMaxSize()) {
                                        if (current == QuickStartStep.CONTENT) {
                                            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                                                val compact = maxHeight < 350.dp
                                                Column(Modifier.fillMaxSize()) {
                                                    QuickStartStepHeading(
                                                        step = QuickStartStep.CONTENT,
                                                        compact = compact,
                                                        modifier = Modifier
                                                            .padding(top = if (compact) 4.dp else 12.dp,
                                                                bottom = if (compact) 8.dp else 16.dp),
                                                    )
                                                    QuickStartContentTabs(goals, contentTabs.selectedIndex, contentTabs.onSelect)
                                                    ReaderTabPager(pager = contentPager, selection = contentTabs,
                                                        modifier = Modifier.weight(1f).fillMaxWidth()) { index ->
                                                        goals.getOrNull(index)?.let { goal ->
                                                            pageState.SaveableStateProvider(goal.name) {
                                                                QuickStartContentTab(goal, vm, ui, ::openCatalog) { importExtensionOpen = true }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        } else QuickStartStepContent(
                                            step = current,
                                            goals = goals,
                                            manualTheme = manualTheme,
                                            setTheme = { theme ->
                                                if (theme != UiTheme.SYSTEM) manualTheme = theme
                                                else if (ui.uiTheme != UiTheme.SYSTEM) manualTheme = ui.uiTheme
                                                vm.setUiTheme(theme)
                                            },
                                            onGoalChange = { choices = choices xor (1 shl it.ordinal) },
                                            vm = vm,
                                            ui = ui,
                                            restore = restore,
                                            animate = animate,
                                            forward = forward,
                                            modifier = Modifier.weight(1f),
                                        )
                                        TextButton(
                                            text = if (current == QuickStartStep.RESTORE && restore.feedback == null) "Thiết lập mới" else "Tiếp tục",
                                            onClick = { nextStep() },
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
                        modifier = Modifier.fillMaxSize().clipToBounds(),
                        transitionSpec = { quickStartPush() },
                        label = "quickStartScene",
                        content = { current -> page(current) },
                    )
                } else {
                    page(scene)
                }
            }
        }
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
    backdrop: LayerBackdrop?,
    selection: String,
    complete: Boolean,
    active: Boolean,
    animate: Boolean,
    playEntrance: Boolean,
    insets: PaddingValues,
    onContinue: () -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    val initial = if (playEntrance) 0f else 1f
    val title = remember { Animatable(initial) }
    val action = remember { Animatable(initial) }
    val entranceReady = LocalQuickStartEntranceReady.current
    LaunchedEffect(entranceReady) {
        if (!playEntrance || !entranceReady) return@LaunchedEffect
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
                    if (complete) Text(selection.ifBlank { QuickStartStep.READY.description },
                        style = MiuixTheme.textStyles.body2, textAlign = TextAlign.Center)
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
                    onClick = onContinue,
                    text = "Vào Trang chủ",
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
    }
}

@Composable
private fun QuickStartBackButton(onClick: () -> Unit, enabled: Boolean, modifier: Modifier = Modifier) {
    val colors = MiuixTheme.colorScheme
    val glyph: @Composable () -> Unit = {
        Icon(ReaderIcons.ChevronBackward, "Quay lại bước trước", Modifier.size(23.dp), tint = colors.onSurface)
    }
    // Use this setup scene's QuickStartGlow capture explicitly, rather than
    // inheriting a containing TopAppBar's backdrop.
    val setupBackdrop = LocalPageWallpaperBackdrop.current
    if (useMiuixGlass() && setupBackdrop != null &&
        !com.novel.book.app.engine.RenderRecovery.restricted && isRuntimeShaderSupported()
    ) {
        GlassIconButton(
            onClick = { if (enabled) onClick() },
            inheritTopBarMaterial = false,
            backdrop = setupBackdrop,
            shading = LocalGlassRenderer.current == GlassRenderer.Miuix,
            size = 46.dp,
            modifier = if (enabled) modifier else modifier.alpha(0.42f).clearAndSetSemantics { disabled() },
            content = glyph,
        )
    } else {
        IconButton(
            onClick = onClick,
            enabled = enabled,
            modifier = modifier,
            backgroundColor = colors.surfaceContainerHigh,
            cornerRadius = 25.dp,
            minHeight = 46.dp,
            minWidth = 46.dp,
            content = glyph,
        )
    }
}

@Composable
private fun QuickStartGlow(
    animate: Boolean,
    strength: () -> Float,
    modifier: Modifier = Modifier,
) {
    val colors = MiuixTheme.colorScheme
    val dark = colors.surface.luminance() < 0.5f
    val base = colors.surface
    val tint = Color(0xFF49B9AE)
    val accent = Color(0xFF428ACB)
    val drift = if (animate) {
        val motion = rememberInfiniteTransition(label = "setupGlow")
        motion.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(6200), RepeatMode.Reverse),
            label = "setupGlowPhase",
        )
    } else {
        remember { mutableStateOf(0f) }
    }
    Canvas(modifier) {
        val phase = drift.value
        val reveal = strength()
        val amount = (0.18f + 0.82f * reveal) * if (dark) 0.60f else 0.68f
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

// Keep this heading outside the content pager, so it remains visible and
// unchanged while swiping between the selected setup goals.
@Composable
private fun QuickStartStepHeading(
    step: QuickStartStep,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val colors = MiuixTheme.colorScheme
    val icon = when (step) {
        QuickStartStep.RESTORE -> ReaderIcons.BackupFill
        QuickStartStep.CONTENT -> MiuixIcons.Symbol.GridView.toImageVector()
        QuickStartStep.THEME -> ReaderIcons.Tune
        else -> ReaderIcons.Book
    }
    if (compact) {
        // On a short/landscape window keep the heading above the pager but
        // place its icon beside its text, leaving space for scrolling content.
        Row(
            modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(56.dp), tint = colors.primary)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(step.title, style = MiuixTheme.textStyles.title3)
                Text(step.description, style = MiuixTheme.textStyles.body2, color = colors.onSurfaceVariantSummary)
            }
        }
    } else {
        Column(
            modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(9.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(56.dp), tint = colors.primary)
            Text(step.title, style = MiuixTheme.textStyles.headline1, textAlign = TextAlign.Center)
            Text(
                step.description,
                style = MiuixTheme.textStyles.body1,
                color = colors.onSurfaceVariantSummary,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun QuickStartContentTabs(
    goals: List<QuickStartGoal>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    if (goals.isEmpty()) return
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val measurer = rememberTextMeasurer()
        val styles = MiuixTheme.textStyles
        // ReaderFilterTabs uses equal-width segments and 4dp content padding.
        // Measure both text styles so labels stay intact when selection moves.
        val innerWidth = maxWidth - GlassSegmentedTabRowDefaults.TrackPadding * 2 -
            GlassSegmentedTabRowDefaults.TabGap * (goals.size - 1)
        val labelWidthPx = with(LocalDensity.current) { (innerWidth / goals.size - 8.dp).coerceAtLeast(0.dp).toPx() }
        val labels = goals.map { goal ->
            val fits = measurer.measure(goal.tab, style = styles.subtitle).size.width <= labelWidthPx &&
                measurer.measure(goal.tab, style = styles.body2).size.width <= labelWidthPx
            if (fits) goal.tab else goal.compactTab
        }
        ReaderFilterTabs(labels, selectedIndex, onSelect, Modifier.fillMaxWidth(),
            minWidth = 62.dp, maxWidth = 140.dp)
    }
}

@Composable
private fun QuickStartStepContent(
    step: QuickStartStep,
    goals: List<QuickStartGoal>,
    manualTheme: UiTheme,
    setTheme: (UiTheme) -> Unit,
    onGoalChange: (QuickStartGoal) -> Unit,
    vm: PlayerViewModel,
    ui: UiState,
    restore: QuickStartRestoreActions,
    animate: Boolean,
    forward: Boolean,
    modifier: Modifier = Modifier,
) {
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
            QuickStartStepHeading(
                step = step,
                modifier = Modifier.drawWithContent {
                    val width = size.width * reveal.value
                    if (forward) clipRect(right = width) { this@drawWithContent.drawContent() }
                    else clipRect(left = size.width - width) { this@drawWithContent.drawContent() }
                },
            )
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
                        SwitchPreference(title = option.label,
                            checked = option in goals, onCheckedChange = { onGoalChange(option) })
                    }
                }
            }
            QuickStartStep.CONTENT -> Unit // Hosted in the content pager.
            QuickStartStep.THEME -> item("theme") {
                val appearance = ui.miuixAppearance
                val modes = if (supportsMiuixGlass()) ReaderInterfaceMode.entries else listOf(ReaderInterfaceMode.MIUIX)
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth()) {
                        listOf(UiTheme.LIGHT to "Sáng", UiTheme.DARK to "Tối").forEach { (theme, label) ->
                            ThemeModePreview(label, theme == UiTheme.DARK, false, appearance.darkStyle, null,
                                ui.uiTheme == theme, onClick = { setTheme(theme) }, modifier = Modifier.weight(1f))
                        }
                    }
                    QuickStartCard {
                        SwitchPreference(title = "Theo hệ thống", checked = ui.uiTheme == UiTheme.SYSTEM,
                            onCheckedChange = { follow ->
                                setTheme(if (follow) UiTheme.SYSTEM else manualTheme)
                            })
                        ReaderDropdownPreference(title = "Kiểu giao diện và vật liệu kính", items = modes.map { it.label },
                            selectedIndex = modes.indexOf(appearance.effectiveInterfaceMode).coerceAtLeast(0),
                            onSelectedIndexChange = { vm.setReaderInterfaceMode(modes[it]) })
                        SettingsScalePreference(appearance) { auto, percent ->
                            vm.updateMiuixAppearance { it.copy(autoScale = auto, scalePercent = percent) }
                        }
                    }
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
    if (backdrop == null || com.novel.book.app.engine.RenderRecovery.restricted) {
        NovelBookLogo(modifier, tint = colors.primary)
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
    NovelBookLogo(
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

@Composable
private fun QuickStartMusic(vm: PlayerViewModel) {
    val music = vm.music
    var denied by rememberSaveable { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        denied = !it
        music.refresh()
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) {
        if (it.isNotEmpty()) music.importAudio(it)
    }
    QuickStartCard {
        if (!music.granted) ArrowPreference(title = "Cấp quyền truy cập nhạc",
            summary = if (denied) "Bạn có thể chọn tệp riêng hoặc cấp quyền trong Cài đặt." else "Tìm nhạc trên thiết bị",
            onClick = { ask.launch(audioPermission) })
        else ArrowPreference(title = "Quét nhạc", summary = when {
            music.loading -> "Đang quét…"
            music.songs.isEmpty() -> "Chưa tìm thấy bài hát"
            else -> "${music.songs.size} bài hát"
        }, onClick = { if (!music.loading) music.refresh() })
        ArrowPreference(title = "Nhập tệp nhạc", onClick = { picker.launch(arrayOf("audio/*")) })
    }
}

@Composable
private fun QuickStartContentTab(
    goal: QuickStartGoal,
    vm: PlayerViewModel,
    ui: UiState,
    onOpenCatalog: (QuickStartGoal) -> Unit,
    onImportExtension: () -> Unit,
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        when (goal) {
            QuickStartGoal.TEXT, QuickStartGoal.COMIC -> {
                val epub = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
                    it?.let(vm::importEpub)
                }
                QuickStartCard {
                    ArrowPreference(title = "Thêm nguồn từ kho", onClick = { onOpenCatalog(goal) })
                    ArrowPreference(title = "Nhập tiện ích từ tệp", onClick = onImportExtension)
                    if (goal == QuickStartGoal.TEXT) ArrowPreference(title = "Nhập EPUB",
                        onClick = { epub.launch(arrayOf("application/epub+zip", "application/octet-stream")) })
                }
                if (goal == QuickStartGoal.COMIC) QuickStartReadingControls(vm, ui, true)
            }
            QuickStartGoal.AUDIO -> QuickStartReadingControls(vm, ui, false)
            QuickStartGoal.MUSIC -> QuickStartMusic(vm)
        }
    }
}
