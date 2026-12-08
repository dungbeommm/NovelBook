package com.novel.book.app.presentation

import androidx.activity.compose.BackHandler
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.DpSize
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
import top.yukonga.miuix.kmp.overlay.OverlayBottomSheet

val LocalBottomBarInset = staticCompositionLocalOf { 0.dp }
internal val LocalReaderBlurEnabled = staticCompositionLocalOf { false }

@Composable
fun ReaderNavigation(vm: PlayerViewModel) {
    val ui by vm.contentUi.collectAsStateSafe()
    val tabs = rememberSaveableStateHolder()
    val snackbar = remember { SnackbarHostState() }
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

    CompositionLocalProvider(LocalReaderBlurEnabled provides (ui.appBlur > 0)) {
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

            OverlayBottomSheet(
                show = ui.isPlayerOpen && ui.activeStory != null,
                onDismissRequest = vm::closePlayer,
                insideMargin = DpSize.Zero,
                outsideMargin = DpSize.Zero,
            ) {
                Box(Modifier.consumeWindowInsets(WindowInsets.statusBars)) {
                    PlayerScreen(vm, ui)
                }
            }
        }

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
