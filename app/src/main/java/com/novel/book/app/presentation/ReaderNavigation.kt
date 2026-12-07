@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
    androidx.compose.foundation.ExperimentalFoundationApi::class,
)
package com.novel.book.app.presentation

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.novel.book.app.model.Tab
import com.novel.book.app.model.placeholderStory
import com.novel.book.app.presentation.components.DeleteDialogModal
import com.novel.book.app.presentation.components.EpubImportModal
import com.novel.book.app.presentation.components.NbFloatingDock
import com.novel.book.app.presentation.components.PasteSheetModal
import com.novel.book.app.presentation.components.PlayerSheetModal
import com.novel.book.app.presentation.components.dockBottomInsetDp
import com.novel.book.app.presentation.motion.Motion
import com.novel.book.app.presentation.motion.PlayerMorphHost
import com.novel.book.app.presentation.motion.globalHapticFeedback
import com.novel.book.app.presentation.motion.rememberHaptics
import com.novel.book.app.presentation.motion.rememberPlayerMorphState
import com.novel.book.app.presentation.screens.HomeScreen
import com.novel.book.app.presentation.screens.LibraryScreen
import com.novel.book.app.presentation.screens.NovelBookExploreModal
import com.novel.book.app.presentation.screens.PlayerScreen
import com.novel.book.app.presentation.screens.SearchScreen
import com.novel.book.app.presentation.screens.SettingsScreen
import com.novel.book.app.presentation.screens.StoryDetailScreen
import com.novel.book.app.presentation.theme.LocalLiquidBackdrop
import com.novel.book.app.presentation.theme.nbAppBackground
import top.yukonga.miuix.kmp.basic.Scaffold

/** Thứ tự tab chính — hằng số ở cấp file, không cấp phát lại mỗi lần recompose. */
private val MAIN_TABS = listOf(Tab.HOME, Tab.LIBRARY, Tab.SEARCH)

/** Bottom space each page reserves so the floating dock never covers content. */
val LocalBottomBarInset = staticCompositionLocalOf { 0.dp }

@Composable
fun ReaderNavigation(vm: PlayerViewModel) {
    val ui by vm.contentUi.collectAsStateSafe()
    val contentUi = ui
    val appHaptics = rememberHaptics()

    // Navigation-only fields must not invalidate kept-alive tab trees on every tab change.
    val pageUi = remember(contentUi) {
        contentUi.copy(currentTab = Tab.HOME, tabHistory = emptyList())
    }
    val cs = MaterialTheme.colorScheme
    val active = ui.activeStory

    val epubNavLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(vm::importEpub)
    }

    val morph = rememberPlayerMorphState(ui.isPlayerOpen)
    val hasMini = active != null &&
        active.id != placeholderStory.id &&
        ui.hiddenMiniPlayerStoryId != active.id

    val cfg = LocalConfiguration.current
    val uiScale = remember(cfg.screenWidthDp, cfg.screenHeightDp) {
        (((cfg.screenWidthDp / 411f) + (cfg.screenHeightDp / 891f)) / 2f).coerceIn(0.9f, 1.30f)
    }
    val bottomBarInset = dockBottomInsetDp(ui.taskbarStyle, hasMini).dp
    val settingsOpen = contentUi.currentTab == Tab.SETTINGS
    val settingsBottomInset = (if (hasMini) 88.dp else 0.dp) * uiScale

    val tabStateHolder = rememberSaveableStateHolder()
    var lastMainTab by remember {
        mutableStateOf(contentUi.currentTab.takeIf { it in MAIN_TABS } ?: Tab.HOME)
    }
    val activeMainTab = contentUi.currentTab.takeIf { it in MAIN_TABS } ?: lastMainTab

    // Keep visited tabs mounted so switching tabs runs purely on GPU graphicsLayer (0 recompose hitch).
    val mountedTabs = remember { mutableStateListOf(activeMainTab) }
    LaunchedEffect(activeMainTab) {
        if (activeMainTab != lastMainTab) {
            lastMainTab = activeMainTab
        }
        if (activeMainTab !in mountedTabs) {
            mountedTabs.add(activeMainTab)
        }
    }

    val navigateToMainTab: (Tab) -> Unit = { tab ->
        vm.setTab(tab)
    }

    val activeMainIndex = MAIN_TABS.indexOf(activeMainTab).coerceAtLeast(0)
    val animatedTabIndex = animateFloatAsState(
        targetValue = activeMainIndex.toFloat(),
        animationSpec = Motion.tabIndicatorSpring(ui.uiStyle, ui.smoothAnimations),
        label = "md3TabIndex",
    )
    val pagerOffsetProvider = remember(animatedTabIndex) {
        { animatedTabIndex.value }
    }
    val visualDockTab = activeMainTab

    BackHandler(
        enabled = ui.isPlayerOpen ||
            ui.pasteOpen ||
            ui.sheet != null ||
            ui.storyDetail.isOpen ||
            ui.novelbook.exploreExt != null ||
            ui.currentTab != Tab.HOME,
    ) {
        appHaptics.back()
        vm.goBack()
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .nbAppBackground()
            .globalHapticFeedback(appHaptics),
        containerColor = Color.Transparent,
        contentWindowInsets = ScaffoldDefaults.contentWindowInsets,
        snackbarHost = {
            ui.errorMessage?.let { message ->
                Snackbar(
                    modifier = Modifier.padding(12.dp),
                    action = { TextButton(onClick = { vm.clearError() }) { Text("Đóng") } },
                ) {
                    Text(message, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        },
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad).consumeWindowInsets(pad)) {
            val liquidBackdrop = if (ui.appBlur > 0 && Build.VERSION.SDK_INT >= 31) {
                rememberLayerBackdrop()
            } else {
                null
            }
            val backdropCornerShape = remember { RoundedCornerShape(24.dp) }

            CompositionLocalProvider(LocalBottomBarInset provides bottomBarInset) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .then(if (liquidBackdrop != null) Modifier.layerBackdrop(liquidBackdrop) else Modifier)
                        .nbAppBackground(),
                ) {
                    // Keep-Alive GPU Fade-Through host: 0 LazyList rebuild on tab switches!
                    Box(Modifier.fillMaxSize()) {
                        MAIN_TABS.forEach { tab ->
                            if (tab == activeMainTab || tab in mountedTabs) {
                                val isActive = tab == activeMainTab
                                val tabProgress = animateFloatAsState(
                                    targetValue = if (isActive) 1f else 0f,
                                    animationSpec = if (ui.smoothAnimations) Motion.TabSwitchSpring else snap(),
                                    label = "tabProgress_${tab.name}",
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .zIndex(if (isActive) 1f else 0f)
                                        .drawWithContent {
                                            if (tabProgress.value > 0.002f) drawContent()
                                        }
                                        .graphicsLayer {
                                            val p = tabProgress.value
                                            alpha = p
                                            translationY = (1f - p) * 10f
                                        }
                                        .then(
                                            if (!isActive) {
                                                Modifier
                                                    .focusProperties { canFocus = false }
                                                    .clearAndSetSemantics {}
                                                    .pointerInput(Unit) {
                                                        awaitPointerEventScope {
                                                            while (true) {
                                                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                                                event.changes.forEach { it.consume() }
                                                            }
                                                        }
                                                    }
                                            } else {
                                                Modifier
                                            },
                                        ),
                                ) {
                                    tabStateHolder.SaveableStateProvider(tab.name) {
                                        when (tab) {
                                            Tab.HOME -> HomeScreen(vm, pageUi)
                                            Tab.LIBRARY -> LibraryScreen(vm, pageUi)
                                            Tab.SEARCH -> SearchScreen(vm, pageUi)
                                            Tab.SETTINGS -> Unit
                                        }
                                    }
                                }
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = settingsOpen,
                        enter = Motion.pageFadeThroughEnter(ui.smoothAnimations, ui.uiStyle),
                        exit = Motion.pageFadeThroughExit(ui.smoothAnimations, ui.uiStyle),
                    ) {
                        Surface(Modifier.fillMaxSize(), color = cs.surface) {
                            CompositionLocalProvider(LocalBottomBarInset provides settingsBottomInset) {
                                tabStateHolder.SaveableStateProvider(Tab.SETTINGS.name) {
                                    SettingsScreen(vm, contentUi)
                                }
                            }
                        }
                    }
                }
            }

            CompositionLocalProvider(LocalLiquidBackdrop provides liquidBackdrop) {
                NbFloatingDock(
                    vm = vm,
                    ui = ui,
                    morph = morph,
                    currentTab = visualDockTab,
                    pagerOffsetProvider = pagerOffsetProvider,
                    isSettingsVisible = settingsOpen,
                    onSelectTab = navigateToMainTab,
                    onOpenEpubPicker = { epubNavLauncher.launch(arrayOf("application/epub+zip")) },
                    onMiniBounds = { morph.miniBounds = it },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .graphicsLayer {
                            val f = morph.progress.coerceIn(0f, 1f)
                            alpha = (1f - f * 1.65f).coerceIn(0f, 1f)
                            translationY = size.height * 0.24f * f
                        },
                )
            }
        }
    }

    val detailTopInset = maxOf(
        ScaffoldDefaults.contentWindowInsets.asPaddingValues().calculateTopPadding(),
        WindowInsets.statusBars.union(WindowInsets.displayCutout).asPaddingValues().calculateTopPadding(),
    )

    AnimatedVisibility(
        visible = contentUi.storyDetail.isOpen,
        enter = Motion.storyDetailEnter(ui.smoothAnimations, ui.uiStyle),
        exit = Motion.storyDetailExit(ui.smoothAnimations, ui.uiStyle),
    ) {
        StoryDetailScreen(vm, ui, topBarInset = detailTopInset)
    }

    val playerMounted by remember(morph, ui.isPlayerOpen) {
        derivedStateOf { ui.isPlayerOpen || morph.dragging || morph.progress > 0.002f }
    }
    if (ui.activeStory != null) {
        PlayerMorphHost(
            state = morph,
            surfaceColor = cs.surface,
            collapsedColor = cs.surfaceContainerHigh,
            collapsedCorner = 34f,
            collapsedShadow = 0f,
            onCollapse = { vm.closePlayer() },
        ) {
            // Only compose PlayerScreen & its 120 Hz loops (mesh, wave, vinyl) when visible or dragging.
            if (playerMounted) {
                PlayerScreen(vm, ui)
            }
        }
    }

    if (ui.sheet != null && ui.isPlayerOpen) PlayerSheetModal(vm, ui)
    if (ui.pasteOpen) PasteSheetModal(vm, ui)
    val exploreVisible = ui.novelbook.exploreExt != null && !ui.storyDetail.isOpen && !ui.isPlayerOpen
    AnimatedVisibility(
        visible = exploreVisible,
        enter = Motion.pageFadeThroughEnter(ui.smoothAnimations, ui.uiStyle),
        exit = Motion.pageFadeThroughExit(ui.smoothAnimations, ui.uiStyle),
    ) {
        if (ui.novelbook.exploreExt != null) {
            NovelBookExploreModal(vm, ui)
        }
    }
    if (ui.epubImport.importing || ui.epubImport.result != null || ui.epubImport.error != null) {
        EpubImportModal(vm, ui)
    }
    DeleteDialogModal(vm, ui)
}
