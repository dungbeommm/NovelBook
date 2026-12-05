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
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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

/** Thứ tự tab chính — hằng số ở cấp file, không cấp phát lại mỗi lần recompose. */
private val MAIN_TABS = listOf(Tab.HOME, Tab.LIBRARY, Tab.SEARCH)

/** Bottom space each page reserves so the floating dock never covers content. */
val LocalBottomBarInset = staticCompositionLocalOf { 0.dp }

@Composable
fun ReaderNavigation(vm: PlayerViewModel) {
    val ui by vm.contentUi.collectAsStateSafe()
    val contentUi = ui
    val appHaptics = rememberHaptics()

    // Navigation-only fields must not invalidate precomposed tab trees on every tab change.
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
    // Remember last active main tab so Settings overlays cleanly without losing the tab underneath.
    var lastMainTab by remember {
        mutableStateOf(contentUi.currentTab.takeIf { it in MAIN_TABS } ?: Tab.HOME)
    }
    if (contentUi.currentTab in MAIN_TABS && contentUi.currentTab != lastMainTab) {
        lastMainTab = contentUi.currentTab
    }

    val navigateToMainTab: (Tab) -> Unit = { tab ->
        vm.setTab(tab)
    }

    // Animated style-aware spring index for crisp Mornye Liquid Glass / M3 Expressive indicator glide.
    val activeMainIndex = MAIN_TABS.indexOf(lastMainTab).coerceAtLeast(0)
    val animatedTabIndex = androidx.compose.animation.core.animateFloatAsState(
        targetValue = activeMainIndex.toFloat(),
        animationSpec = Motion.tabIndicatorSpring(ui.uiStyle, ui.smoothAnimations),
        label = "mornyeTabIndex",
    )
    val pagerOffsetProvider = remember(animatedTabIndex) {
        { animatedTabIndex.value }
    }
    val visualDockTab = if (settingsOpen) Tab.SETTINGS else lastMainTab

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
                        .graphicsLayer {
                            val p = morph.progress.coerceIn(0f, 1f)
                            if (p > 0.001f) {
                                val s = 1f - 0.032f * p
                                scaleX = s
                                scaleY = s
                                shape = backdropCornerShape
                                clip = true
                            }
                        }
                        .nbAppBackground()
                        .then(if (liquidBackdrop != null) Modifier.layerBackdrop(liquidBackdrop) else Modifier),
                ) {
                    AnimatedContent(
                        targetState = lastMainTab,
                        modifier = Modifier.fillMaxSize(),
                        transitionSpec = { Motion.tabFadeThroughTransform(ui.smoothAnimations, ui.uiStyle) },
                        contentKey = { it.name },
                        label = "mornyeTabFadeThrough",
                    ) { targetTab ->
                        tabStateHolder.SaveableStateProvider(targetTab.name) {
                            when (targetTab) {
                                Tab.HOME -> HomeScreen(vm, pageUi)
                                Tab.LIBRARY -> LibraryScreen(vm, pageUi)
                                Tab.SEARCH -> SearchScreen(vm, pageUi)
                                Tab.SETTINGS -> Unit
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
    if (ui.novelbook.exploreExt != null && !ui.storyDetail.isOpen && !ui.isPlayerOpen) {
        NovelBookExploreModal(vm, ui)
    }
    if (ui.epubImport.importing || ui.epubImport.result != null || ui.epubImport.error != null) {
        EpubImportModal(vm, ui)
    }
    DeleteDialogModal(vm, ui)
}
