package com.novel.book.app.presentation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.novel.book.app.model.Tab
import com.novel.book.app.presentation.components.DeleteDialogModal
import com.novel.book.app.presentation.components.EpubImportModal
import com.novel.book.app.presentation.components.PasteSheetModal
import com.novel.book.app.presentation.components.PlayerSheetModal
import com.novel.book.app.presentation.motion.Motion
import com.novel.book.app.presentation.screens.HomeScreen
import com.novel.book.app.presentation.screens.LibraryScreen
import com.novel.book.app.presentation.screens.NovelBookExploreModal
import com.novel.book.app.presentation.screens.PlayerScreen
import com.novel.book.app.presentation.screens.SearchScreen
import com.novel.book.app.presentation.screens.SettingsScreen
import com.novel.book.app.presentation.screens.StoryDetailScreen
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState

val LocalBottomBarInset = staticCompositionLocalOf { 0.dp }
internal val LocalReaderBlurEnabled = staticCompositionLocalOf { false }
internal val LocalPlayerReveal = staticCompositionLocalOf<PlayerRevealState?> { null }

internal class PlayerRevealState {
    var dockTop by mutableFloatStateOf(Float.NaN)
    var rootTop by mutableFloatStateOf(0f)
    var dragDistance by mutableFloatStateOf(0f)
    var dragging by mutableStateOf(false)
    var fromDock by mutableStateOf(false)
}

@Composable
fun ReaderNavigation(vm: PlayerViewModel) {
    val ui by vm.contentUi.collectAsStateSafe()
    val tabs = rememberSaveableStateHolder()
    val snackbar = remember { SnackbarHostState() }
    val reveal = remember { PlayerRevealState() }
    LaunchedEffect(ui.errorMessage) {
        ui.errorMessage?.let {
            snackbar.showSnackbar(it, actionLabel = "Đóng")
            vm.clearError()
        }
    }

    BackHandler(
        enabled = ui.isPlayerOpen || ui.pasteOpen || ui.sheet != null ||
            ui.storyDetail.isOpen || ui.novelbook.exploreExt != null || ui.currentTab != Tab.HOME,
        onBack = vm::goBack,
    )

    CompositionLocalProvider(
        LocalReaderBlurEnabled provides (ui.appBlur > 0),
        LocalPlayerReveal provides reveal,
    ) {
        ReaderScaffold(vm, ui, snackbarHost = { SnackbarHost(snackbar) }) { padding ->
            Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
                tabs.SaveableStateProvider(ui.currentTab.name) {
                    when (ui.currentTab) {
                        Tab.HOME -> HomeScreen(vm, ui)
                        Tab.LIBRARY -> LibraryScreen(vm, ui)
                        Tab.SEARCH -> SearchScreen(vm, ui, onBack = vm::goBack)
                        Tab.SETTINGS -> SettingsScreen(vm, ui)
                    }
                }
            }
        }

        ReaderPlayerLayer(vm, ui, reveal)

        val detailTopInset = WindowInsets.statusBars.union(WindowInsets.displayCutout)
            .asPaddingValues().calculateTopPadding()
        AnimatedVisibility(
            visible = ui.storyDetail.isOpen,
            enter = Motion.storyDetailEnter(ui.smoothAnimations, ui.uiStyle),
            exit = Motion.storyDetailExit(ui.smoothAnimations, ui.uiStyle),
        ) {
            StoryDetailScreen(vm, ui, topBarInset = detailTopInset)
        }
    }

    if (ui.sheet != null && (ui.isPlayerOpen || ui.sheet == "chapters")) {
        PlayerSheetModal(vm, ui)
    }
    if (ui.pasteOpen) PasteSheetModal(vm, ui)
    if (ui.novelbook.exploreExt != null && !ui.storyDetail.isOpen && !ui.isPlayerOpen) {
        NovelBookExploreModal(vm, ui)
    }
    if (ui.epubImport.importing || ui.epubImport.result != null || ui.epubImport.error != null) {
        EpubImportModal(vm, ui)
    }
    DeleteDialogModal(vm, ui)
}

@Composable
private fun ReaderPlayerLayer(vm: PlayerViewModel, ui: UiState, reveal: PlayerRevealState) {
    val open = ui.isPlayerOpen && ui.activeStory != null
    var heightPx by remember { mutableFloatStateOf(0f) }
    val dockDistance = (reveal.dockTop - reveal.rootTop)
        .takeIf { reveal.fromDock && it.isFinite() && it > 0f } ?: heightPx
    val travel = dockDistance.coerceAtLeast(1f)
    val dragging = reveal.dragging && ui.smoothAnimations
    val dragFraction = if (dragging) (reveal.dragDistance / travel).coerceIn(0f, 1f) else 0f
    val fraction by animateFloatAsState(
        targetValue = if (open) 1f else dragFraction,
        animationSpec = if (dragging || !ui.smoothAnimations) snap() else spring(0.92f, 400f),
        label = "playerReveal",
    )
    val progress = if (dragging) dragFraction else fraction.coerceIn(0f, 1f)
    LaunchedEffect(open, dragging, progress == 0f) {
        if (!open && !dragging && progress == 0f) reveal.fromDock = false
    }

    Box(
        Modifier.fillMaxSize().onGloballyPositioned { coordinates ->
            heightPx = coordinates.size.height.toFloat()
            reveal.rootTop = coordinates.positionInRoot().y
        },
    ) {
        if (open || progress > 0f) {
            if (reveal.fromDock && progress < 1f) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = progress * 0.16f)))
            }
            Box(
                Modifier.fillMaxSize()
                    .then(if (open) Modifier else Modifier.clearAndSetSemantics {})
                    .graphicsLayer {
                        translationY = (1f - progress) * travel
                        val corner = (26 * (1f - progress)).dp
                        shape = RoundedCornerShape(topStart = corner, topEnd = corner)
                        clip = true
                    },
            ) {
                PlayerScreen(vm, ui)
            }
        }
    }
}
