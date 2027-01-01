package com.novel.book.app.presentation

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import com.novel.book.app.presentation.melox.playerLayout
import com.novel.book.app.presentation.melox.PlayerLayout
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Dp
import com.novel.book.app.model.StoryCategory
import com.novel.book.app.presentation.components.LocalReaderWallpaper
import com.novel.book.app.presentation.components.ProvideReaderWallpaper
import com.novel.book.app.presentation.components.wallpaperSurfaceColor
import android.graphics.Bitmap
import androidx.activity.BackEventCompat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.gestures.stopScroll
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.key
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import com.novel.book.app.presentation.screens.HomeTabActions
import com.novel.book.app.presentation.screens.LibraryCategoryTabs
import com.novel.book.app.presentation.screens.LibraryTabActions
import com.novel.book.app.presentation.screens.rememberLibraryEpubPicker
import kotlin.math.abs
import com.novel.book.app.model.BackPreviewStyle
import com.novel.book.app.model.DynamicFlowColorMode
import com.novel.book.app.model.PlayerBackdropStyle
import com.novel.book.app.model.PlayerSeekStyle
import com.novel.book.app.model.Tab
import com.novel.book.app.presentation.screens.AppUpdateState
import com.novel.book.app.presentation.screens.LocalAppUpdateState
import com.novel.book.app.presentation.screens.SettingsUpdateNotice
import com.novel.book.app.presentation.components.CoverArt
import com.novel.book.app.presentation.components.DeleteDialogModal
import com.novel.book.app.presentation.components.EpubImportModal
import com.novel.book.app.presentation.components.PasteLinkDialog
import com.novel.book.app.presentation.components.PlayerBackdrop
import com.novel.book.app.presentation.components.isDarkFlowArtwork
import com.novel.book.app.presentation.components.rememberPlayerBackdropArtwork
import com.novel.book.app.presentation.components.PlayerSheetModal
import com.novel.book.app.presentation.motion.applyReaderBackPose
import com.novel.book.app.presentation.motion.miuixBackTravel
import com.novel.book.app.presentation.motion.readerPageOffsetFraction
import com.novel.book.app.presentation.motion.readerSwipeBack
import com.novel.book.app.presentation.screens.HomeScreen
import com.novel.book.app.presentation.screens.rememberHomeRecommendationContent
import com.novel.book.app.presentation.screens.LibraryScreen
import com.novel.book.app.presentation.screens.NovelBookExploreModal
import com.novel.book.app.presentation.screens.ComicReaderScreen
import com.novel.book.app.presentation.screens.TextReaderScreen
import com.novel.book.app.presentation.screens.PlayerScreen
import com.novel.book.app.presentation.screens.RecentListeningSheet
import com.novel.book.app.presentation.screens.SearchScreen
import com.novel.book.app.presentation.screens.SettingsRoute
import com.novel.book.app.presentation.screens.SettingsScreen
import com.novel.book.app.presentation.screens.StoryDetailScreen
import com.novel.book.app.presentation.screens.VinylPlatter
import com.novel.book.app.presentation.screens.rememberPlayerBackdropColors
import com.novel.book.app.presentation.theme.LocalUiStyleConfig
import com.novel.book.app.presentation.theme.PlayerFlowTheme
import com.novel.book.app.presentation.theme.rememberSystemNightMode
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import com.novel.book.app.presentation.components.ReaderTextButton
import com.novel.book.app.video.VideoViewModel
import com.novel.book.app.video.hasFilmDock
import com.novel.book.app.video.VideoStage
import com.novel.book.app.video.VideoSurfaceHost
import com.novel.book.app.video.VideoMiniDock
import com.novel.book.app.video.VideoEpisodePicker
import com.novel.book.app.video.LocalVideoReveal
import com.novel.book.app.video.VideoRevealState
import com.novel.book.app.video.VideoRevealMode
import com.novel.book.app.video.rememberVideoCoverBitmap
import com.novel.book.app.presentation.components.MiniDockContent
import com.novel.book.app.presentation.components.ReaderMiniPlayer
import com.novel.book.app.presentation.components.miniPlayerStory
import com.novel.book.app.presentation.components.rememberReaderSearchHeader
import com.novel.book.app.presentation.components.ReaderSearchHeaderState
import com.novel.book.app.presentation.components.searchHeaderPosition
import com.novel.book.app.video.VideoBrowseHeaderTabs
import com.novel.book.app.video.VideoChildDetailPage
import com.novel.book.app.video.VideoState
import com.novel.book.app.video.VideoShelf
import com.novel.book.app.video.browserPage
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.nav.core.NavController
import top.yukonga.miuix.kmp.nav.core.rememberNavController
import com.novel.book.app.presentation.screens.SettingsPageKey
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PagerGestureNestedScrollConnection
import top.yukonga.miuix.kmp.utils.PagerNavigationSpringSpec
import top.yukonga.miuix.kmp.utils.pagerGestureOverride
import top.yukonga.miuix.kmp.utils.springAnimateToPage

internal val LocalReaderTabs = androidx.compose.runtime.compositionLocalOf<List<Tab>?> { null }

internal fun readerTabs(videoUnlocked: Boolean): List<Tab> =
    if (videoUnlocked) listOf(Tab.HOME, Tab.LIBRARY, Tab.MUSIC, Tab.VIDEO, Tab.SETTINGS)
    else listOf(Tab.HOME, Tab.LIBRARY, Tab.MUSIC, Tab.SETTINGS)
internal const val RECENT_LISTENING_SHEET = "recent_listening"

@Composable
internal fun useReaderWideLayout(): Boolean {
    val window = LocalWindowInfo.current.containerSize
    val width = with(LocalDensity.current) { window.width.toDp() }
    return width >= 840.dp || (width >= 600.dp && window.height < window.width * 1.2f)
}
private val readerTravelSpring = spring<Float>(dampingRatio = 0.92f, stiffness = 460f)
internal val playerSettleSpring = spring<Float>(dampingRatio = 0.94f, stiffness = 460f)
private val pageSlideSpring = spring<IntOffset>(dampingRatio = 1f, stiffness = 480f)
private val pageSlideFloatSpring = spring<Float>(dampingRatio = 1f, stiffness = 480f)

// Interactive navigation uses a short local settle even if decorative animations are disabled.
internal object ReaderGestureDurationScale : MotionDurationScale {
    override val scaleFactor: Float = 1f
}

internal suspend fun Animatable<Float, AnimationVector1D>.settlePlayer(
    target: Float, velocity: Float, style: BackPreviewStyle, opening: Boolean,
) {
    when (style) {
        BackPreviewStyle.OFF -> snapTo(target)
        BackPreviewStyle.MIUIX -> withContext(ReaderGestureDurationScale) {
            animateTo(target, playerSettleSpring, initialVelocity = velocity)
        }
        BackPreviewStyle.AOSP -> withContext(ReaderGestureDurationScale) {
            animateTo(target, tween(if (opening) 300 else 220))
        }
    }
}

val LocalBottomBarInset = staticCompositionLocalOf { 0.dp }
internal val LocalReaderBlurEnabled = staticCompositionLocalOf { false }
internal val LocalPlayerReveal = staticCompositionLocalOf<PlayerRevealState?> { null }

internal class PlayerRevealState {
    var roundDock by mutableStateOf(false)
    var dockBounds by mutableStateOf<Rect?>(null)
    var dockCover by mutableStateOf<Rect?>(null)
    var dockLabels by mutableStateOf<Rect?>(null)
    var dragDistance by mutableFloatStateOf(0f)
    var releaseVelocityPx: Float = 0f
    var dragging by mutableStateOf(false)
    var draggingClosed by mutableStateOf(false)
    var released by mutableStateOf(false)
    var backReleaseFraction by mutableStateOf<Float?>(null)
    var fromDock by mutableStateOf(false)
}

@Composable
internal fun ReaderNavigation(
    vm: PlayerViewModel, videoBrowser: VideoViewModel, videoPlayback: VideoViewModel,
    videoPip: Boolean, videoFull: Boolean, supportsVideoPip: Boolean,
    onVideoFullscreen: () -> Unit, onVideoRotate: () -> Unit, onVideoPip: () -> Unit,
    onSystemBarsDarkChange: (Boolean) -> Unit,
) {
    val ui by vm.contentUi.collectAsStateSafe()
    val expandedByUser by videoPlayback.expanded.collectAsStateSafe()
    // PiP always needs the stage surface. Restore the previous dock on return.
    val videoExpanded = expandedByUser || videoPip
    val playbackState by videoPlayback.state.collectAsStateSafe()
    val videoReveal = remember { VideoRevealState() }
    SideEffect { videoReveal.style = ui.backPreviewStyle }
    val videoStageVisible = videoExpanded || videoReveal.mode == VideoRevealMode.OPEN
    val videoArtwork = if (ui.videoUnlocked && playbackState.episode != null && !videoFull && !videoPip) {
        playbackState.film?.title?.let { rememberVideoCoverBitmap(it) }
    } else null
    LaunchedEffect(ui.videoUnlocked, ui.settingsLoaded) {
        if (ui.settingsLoaded && !ui.videoUnlocked) videoPlayback.closePlayback()
    }
    LaunchedEffect(ui.playback.isPlaying) {
        if (ui.playback.isPlaying) {
            vm.music.pause()
            videoPlayback.pauseForReaderAudio()
        }
    }
    MusicEffects(vm, videoPlayback)
    val settingsNavigator = rememberNavController(SettingsPageKey(null))
    LaunchedEffect(ui.currentTab) {
        if (ui.currentTab != Tab.SETTINGS) settingsNavigator.popUntil { it == SettingsPageKey(null) }
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val updates = remember(context, scope, lifecycle) { AppUpdateState(context, scope, lifecycle) }
    LifecycleResumeEffect(updates) {
        updates.check(automatic = true)
        onPauseOrDispose {}
    }
    val audioStory = ui.activeStory?.takeIf { !it.isComic && !ui.isTextReader && ui.comicImages.isEmpty() }
    val artwork = rememberPlayerBackdropArtwork(audioStory, audioStory != null)
    val canShowMusic = !videoExpanded && !ui.isPlayerOpen && !ui.storyDetail.isOpen && ui.sheet == null &&
        ui.currentTab != Tab.SEARCH && ui.standaloneSettingsRoute == null
    val song = vm.music.current
    val musicOpen = canShowMusic && vm.music.expanded && song != null
    val musicArtwork = rememberMusicArtwork(song, song != null)
    val appDark = LocalUiStyleConfig.current.isDark
    val systemDark = rememberSystemNightMode()
    val musicStyle = if (vm.music.appearance.cover == MusicCover.IMMERSIVE)
        PlayerBackdropStyle.DYNAMIC_FLOW else vm.music.musicBackdropStyle
    // Each panel outlives its "open" flag during a drag or spring settlement.
    val audioDark = when {
        audioStory == null -> null
        ui.playerBackdropStyle == PlayerBackdropStyle.BLURRED -> true
        ui.playerBackdropStyle == PlayerBackdropStyle.DYNAMIC_FLOW -> ui.dynamicFlowColorMode.isDark(
            systemDark, appDark, if (ui.dynamicFlowColorMode == DynamicFlowColorMode.ADAPTIVE)
                remember(artwork) { artwork?.isDarkFlowArtwork() } else null)
        else -> null
    }
    val musicMode = vm.music.appearance.colorMode
    val musicDark = when {
        song == null -> null
        musicStyle == PlayerBackdropStyle.BLURRED -> true
        musicStyle == PlayerBackdropStyle.DYNAMIC_FLOW -> musicMode.isDark(
            systemDark, appDark, if (musicMode == DynamicFlowColorMode.ADAPTIVE)
                rememberMusicArtworkDark(musicArtwork?.bitmap, vm.music.appearance) else null)
        else -> null
    }
    val fullPlayerVisible = ui.isPlayerOpen && ui.standaloneSettingsRoute == null
    val audioSheetDark = if (ui.playerBackdropStyle == PlayerBackdropStyle.BLURRED) false else audioDark
    val musicSheetDark = if (musicStyle == PlayerBackdropStyle.BLURRED) false else musicDark
    val playerSheetDark = when {
        musicOpen -> musicSheetDark
        fullPlayerVisible -> audioSheetDark
        else -> null
    }
    val videoDark = when {
        !videoStageVisible || !ui.videoUnlocked -> null
        videoFull || videoPip -> true
        videoArtwork != null && ui.playerBackdropStyle == PlayerBackdropStyle.BLURRED -> true
        videoArtwork != null && ui.playerBackdropStyle == PlayerBackdropStyle.DYNAMIC_FLOW -> {
            val artworkDark = if (ui.dynamicFlowColorMode == DynamicFlowColorMode.ADAPTIVE) {
                remember(videoArtwork) { videoArtwork.isDarkFlowArtwork() }
            } else null
            val systemDark = if (ui.dynamicFlowColorMode == DynamicFlowColorMode.SYSTEM) rememberSystemNightMode() else appDark
            ui.dynamicFlowColorMode.isDark(systemDark, appDark, artworkDark)
        }
        else -> null
    }
    val barsDark = if (videoExpanded && ui.videoUnlocked) videoDark ?: appDark
        else if (musicOpen) musicDark ?: appDark else audioDark.takeIf { fullPlayerVisible } ?: appDark
    LaunchedEffect(barsDark) {
        onSystemBarsDarkChange(barsDark)
    }
    ReaderOverlayHost(
        blurEnabled = ui.appBlur > 0 && !com.novel.book.app.engine.RenderRecovery.restricted,
        overlayTheme = { content -> PlayerFlowTheme(ui.colorMode, if (videoExpanded) videoDark else playerSheetDark, content) },
    ) {
        // Keep the underlying pager stable while the user edits the dock.
        // Apply the latest saved order and visibility on return to the root.
        val roots = if (settingsNavigator.backStack.size > 1 || ui.standaloneSettingsRoute != null) {
            remember(vm, ui.videoUnlocked, ui.currentTab) {
                vm.dockLayout.visible(ui.videoUnlocked, ui.currentTab)
            }
        } else vm.dockLayout.visible(ui.videoUnlocked, ui.currentTab)
        CompositionLocalProvider(LocalAppUpdateState provides updates, LocalReaderTabs provides roots) {
            ReaderMessageHost {
                val showMessage = LocalReaderMessage.current
                LaunchedEffect(vm, lifecycle, showMessage) {
                    lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                        vm.readerNotices.collect { (message, isError) -> showMessage(message, isError) }
                    }
                }
                ReaderNavigationContent(vm, ui, settingsNavigator, artwork, audioDark, audioSheetDark.takeIf { fullPlayerVisible },
                    videoBrowser, videoPlayback, videoExpanded, videoPip, videoFull,
                    videoArtwork, videoDark, supportsVideoPip, onVideoFullscreen, onVideoRotate, onVideoPip, videoReveal)
                if (canShowMusic) {
                    SettingsUpdateNotice(updates)
                    MusicPlayer(vm.music, ui, musicArtwork, musicDark, musicSheetDark)
                    vm.music.actionSong?.let { selected ->
                        PlayerFlowTheme(ui.colorMode, playerSheetDark) {
                            MusicTrackActions(vm.music, selected) { category, _ ->
                                vm.music.expanded = false
                                vm.music.query = ""
                                vm.music.playlistFilter = null
                                vm.music.category = category
                                val route = when (category) {
                                    3 -> MusicDetailRoute.Folder(selected.folderPath())
                                    1 -> MusicDetailRoute.Album(musicAlbumGroupKey(selected.album, selected.albumArtist))
                                    2 -> groupMusicArtists(listOf(selected)).firstOrNull()?.let { MusicDetailRoute.Artist(it.key) }
                                    else -> null
                                }
                                if (route != null) {
                                    val stack = vm.music.detailRoutes
                                    val existing = stack.indexOf(route)
                                    vm.music.detailRoutes = if (existing >= 0) stack.take(existing + 1) else stack + route
                                } else vm.music.detailRoutes = emptyList()
                                vm.setTab(Tab.MUSIC)
                            }
                        }
                    }
                    if (vm.music.queueVisible) PlayerFlowTheme(ui.colorMode, playerSheetDark) {
                        MusicQueueSheet(vm.music)
                    }
                }
            }
        }
    }
}

@Composable
private fun ReaderNavigationContent(
    vm: PlayerViewModel,
    ui: UiState,
    settingsNavigator: NavController,
    artwork: Bitmap?,
    flowDark: Boolean?,
    playerSheetDark: Boolean?,
    videoBrowser: VideoViewModel,
    videoPlayback: VideoViewModel,
    videoExpanded: Boolean,
    videoPip: Boolean,
    videoFull: Boolean,
    videoArtwork: Bitmap?,
    videoDark: Boolean?,
    supportsVideoPip: Boolean,
    onVideoFullscreen: () -> Unit,
    onVideoRotate: () -> Unit,
    onVideoPip: () -> Unit,
    videoReveal: VideoRevealState,
) {
    val videoState by videoPlayback.state.collectAsStateSafe()
    val filmBrowserState by videoBrowser.state.collectAsStateSafe()
    val filmPage = filmBrowserState.browserPage()
    // Separate scroll anchors and local filters per shelf; only Discover sends
    // a network query. The root owns the one native search header so the dock
    // and header always act on the same focus/restore state.
    val filmHomeGrid = rememberLazyGridState()
    val filmSavedGrid = rememberLazyGridState()
    val filmHistoryGrid = rememberLazyGridState()
    val filmGrid = when (filmPage.shelf) {
        VideoShelf.HOME -> filmHomeGrid
        VideoShelf.SAVED -> filmSavedGrid
        VideoShelf.HISTORY -> filmHistoryGrid
    }
    var savedFilmQuery by rememberSaveable { mutableStateOf("") }
    var historyFilmQuery by rememberSaveable { mutableStateOf("") }
    val filmShelfQuery = when (filmPage.shelf) {
        VideoShelf.HOME -> null
        VideoShelf.SAVED -> savedFilmQuery
        VideoShelf.HISTORY -> historyFilmQuery
    }
    val musicList = rememberLazyListState()
    val musicAlbumGrid = rememberLazyGridState()
    val musicArtistList = rememberLazyListState()
    val musicHeader = rememberReaderSearchHeader(MiuixScrollBehavior()) {
        val page = vm.music.category to vm.music.playlistFilter
        when {
            vm.music.browsingGroups && vm.music.category == 1 -> musicAlbumGrid.searchHeaderPosition(page)
            vm.music.browsingGroups && vm.music.category == 2 -> musicArtistList.searchHeaderPosition(page)
            else -> musicList.searchHeaderPosition(page)
        }
    }
    val musicDetailRoute = vm.music.detailRoutes.lastOrNull()
    val musicDetailOpen = ui.currentTab == Tab.MUSIC && musicDetailRoute != null
    var retainedMusicDetail by remember { mutableStateOf<MusicDetailRoute?>(null) }
    SideEffect { if (musicDetailOpen) retainedMusicDetail = musicDetailRoute }
    val musicDetailStates = rememberSaveableStateHolder()
    fun musicDetailKey(route: MusicDetailRoute) =
        when (route) {
            is MusicDetailRoute.Album -> "album:" + route.key
            is MusicDetailRoute.Artist -> "artist:" + route.key
            is MusicDetailRoute.Folder -> "folder:" + route.key
        }
    var previousMusicStack by remember { mutableStateOf(emptyList<MusicDetailRoute>()) }
    LaunchedEffect(vm.music.detailRoutes) {
        val stack = vm.music.detailRoutes
        (previousMusicStack - stack.toSet()).forEach { musicDetailStates.removeState(musicDetailKey(it)) }
        previousMusicStack = stack
    }
    val closeMusicDetail: () -> Unit = {
        vm.music.detailRoutes = vm.music.detailRoutes.dropLast(1)
    }
    val openMusicDetail: (MusicDetailRoute) -> Unit = { route ->
        val stack = vm.music.detailRoutes
        val existing = stack.indexOf(route)
        vm.music.detailRoutes = if (existing >= 0) stack.take(existing + 1) else stack + route
    }
    var musicSearchRequested by rememberSaveable { mutableStateOf(false) }
    var filmSearchRequested by rememberSaveable { mutableStateOf(false) }
    val filmScroll = if (ui.videoUnlocked) MiuixScrollBehavior() else null
    val filmSearchHeader = if (filmScroll != null) rememberReaderSearchHeader(filmScroll) {
        filmGrid.searchHeaderPosition(filmPage.shelf to filmPage.source)
    } else null
    val filmSearchAvailable = ui.videoUnlocked && filmShelfSearchAvailable(filmPage.shelf,
        filmPage.sources.isNotEmpty(), filmPage.library.saved.isNotEmpty(), filmPage.library.history.isNotEmpty())
    val filmFocusManager = LocalFocusManager.current
    val filmKeyboard = LocalSoftwareKeyboardController.current
    val closeMusicSearch: () -> Unit = {
        musicSearchRequested = false
        musicHeader.close()
        vm.music.query = ""
        filmFocusManager.clearFocus(force = true)
        filmKeyboard?.hide()
    }
    fun closeFilmSearch(clearQuery: Boolean = true) {
        val wasOpen = filmSearchRequested || filmSearchHeader?.isSearching == true
        filmSearchRequested = false
        if (wasOpen) {
            filmSearchHeader?.close()
            filmFocusManager.clearFocus(force = true)
            filmKeyboard?.hide()
        }
        if (wasOpen && clearQuery) {
            when (filmPage.shelf) {
                VideoShelf.HOME -> if (filmPage.query.isNotEmpty()) videoBrowser.search("")
                VideoShelf.SAVED -> savedFilmQuery = ""
                VideoShelf.HISTORY -> historyFilmQuery = ""
            }
        }
    }
    val updateFilmSearch: (String) -> Unit = { value ->
        val query = value.take(160)
        filmGrid.requestScrollToItem(0)
        when (filmPage.shelf) {
            VideoShelf.HOME -> videoBrowser.search(query)
            VideoShelf.SAVED -> savedFilmQuery = query
            VideoShelf.HISTORY -> historyFilmQuery = query
        }
    }
    val filmDetailOpen = ui.videoUnlocked && ui.currentTab == Tab.VIDEO &&
        filmBrowserState.detailRoute != null && !ui.storyDetail.isOpen
    val filmSearchOpen = ui.currentTab == Tab.VIDEO && filmSearchAvailable &&
        !filmDetailOpen && filmSearchRequested
    var previousFilmShelf by remember { mutableStateOf(filmPage.shelf) }
    LaunchedEffect(ui.currentTab, filmPage.shelf, filmDetailOpen, filmSearchAvailable) {
        val oldShelf = previousFilmShelf
        val shelfChanged = oldShelf != filmPage.shelf
        previousFilmShelf = filmPage.shelf
        if (shelfChanged) {
            closeFilmSearch(clearQuery = false)
            // An inactive shelf must not retain an invisible filter.
            savedFilmQuery = ""
            historyFilmQuery = ""
        } else if (ui.currentTab != Tab.VIDEO || !filmSearchAvailable) closeFilmSearch()
        else if (filmDetailOpen) {
            filmSearchHeader?.close()
            filmFocusManager.clearFocus(force = true)
            filmKeyboard?.hide()
        }
    }
    LaunchedEffect(ui.currentTab, musicDetailOpen) {
        if (ui.currentTab != Tab.MUSIC) {
            if (musicSearchRequested) closeMusicSearch()
            vm.music.detailRoutes = emptyList()
        } else if (musicDetailOpen) {
            musicHeader.close()
            filmFocusManager.clearFocus(force = true)
            filmKeyboard?.hide()
        }
    }
    val tabs = LocalReaderTabs.current ?: readerTabs(ui.videoUnlocked)
    // Adding the optional page must not reinterpret the current Settings page
    // as Video while the Easter egg is being revealed.
    val pager = key(tabs) {
        rememberPagerState(initialPage = tabs.indexOf(ui.currentTab).coerceAtLeast(0)) { tabs.size }
    }
    val navigationTarget = remember(tabs) { mutableIntStateOf(-1) }
    val activePage = tabs.indexOf(ui.currentTab)
    val pagerSettled by remember(pager, navigationTarget, activePage) {
        derivedStateOf {
            readerPagerSettled(navigationTarget.intValue, activePage, pager.settledPage, pager.isScrollInProgress)
        }
    }
    val selectedPage = (navigationTarget.intValue.takeIf { it >= 0 } ?: pager.currentPage).coerceIn(tabs.indices)
    // Miuix's native navigation example toggles the trailing search action
    // with the selected indicator, not after the entire page animation.
    val presentedSearch = readerDockSearchPresentation(
        activeTab = ui.currentTab, indicatedTab = tabs[selectedPage],
        filmSearchAvailable = filmSearchAvailable, filmSearchOpen = filmSearchOpen,
    ).let {
        if (musicDetailOpen && it.target == ReaderDockSearchTarget.MUSIC ||
            filmDetailOpen && it.target == ReaderDockSearchTarget.FILM) ReaderDockSearchPresentation(ReaderDockSearchTarget.NONE, false)
        else if (it.target == ReaderDockSearchTarget.MUSIC) it.copy(open = musicSearchRequested) else it
    }
    val searchEnabled = pagerSettled && presentedSearch.target != ReaderDockSearchTarget.NONE &&
        presentedSearch.target == readerDockSearchTarget(ui.currentTab, filmSearchAvailable)
    val currentDockClick by rememberUpdatedState<() -> Unit> {
        val actualTab = vm.currentUi().currentTab
        val actualTarget = readerDockSearchTarget(actualTab, filmSearchAvailable)
        // The visual action follows the indicator immediately. Only the
        // actually settled destination may handle a search click.
        if (searchEnabled && actualTarget == presentedSearch.target &&
            readerPagerSettled(navigationTarget.intValue, tabs.indexOf(actualTab), pager.settledPage, pager.isScrollInProgress)
        ) {
            when (actualTarget) {
                ReaderDockSearchTarget.STORY ->
                    if (actualTab == Tab.SEARCH) vm.goBack() else vm.setTab(Tab.SEARCH)
                ReaderDockSearchTarget.FILM ->
                    if (filmSearchRequested) closeFilmSearch() else {
                        filmSearchRequested = true
                        filmSearchHeader?.open()
                    }
                ReaderDockSearchTarget.MUSIC ->
                    if (musicSearchRequested) closeMusicSearch() else {
                        musicSearchRequested = true
                        musicHeader.open()
                    }
                ReaderDockSearchTarget.NONE -> Unit
            }
        }
    }
    val dockSearch = remember(presentedSearch, searchEnabled) {
        ReaderDockSearchAction(presentedSearch.target, presentedSearch.open, enabled = searchEnabled) { currentDockClick() }
    }
    var previousFilmDetailState by remember { mutableStateOf<VideoState?>(null) }
    SideEffect { if (filmDetailOpen) previousFilmDetailState = filmBrowserState }
    LaunchedEffect(ui.currentTab, ui.videoUnlocked) {
        if (!ui.videoUnlocked || ui.currentTab != Tab.VIDEO) videoBrowser.closeBrowserDetail()
    }
    val owner by vm.miniSessions.session.collectAsStateSafe()
    val videoHidden by videoPlayback.miniHidden.collectAsStateSafe()
    val videoSurfaceHost = remember { VideoSurfaceHost() }
    val videoActive = ui.videoUnlocked && (videoExpanded || videoState.episode != null)
    var selectedLibraryStoryId by remember { mutableStateOf<String?>(null) }
    val libraryContextAvailable = ui.currentTab == Tab.LIBRARY && !ui.isPlayerOpen &&
        !ui.storyDetail.isOpen && ui.sheet == null && !ui.pasteOpen &&
        ui.standaloneSettingsRoute == null && ui.novelbook.exploreExt == null
    val filmSelection = ui.currentTab == Tab.VIDEO && !videoExpanded && !filmDetailOpen &&
        ui.standaloneSettingsRoute == null && filmPage.shelf == VideoShelf.SAVED && filmPage.selectedSavedKey != null
    LaunchedEffect(filmSelection, filmPage.selectedSavedKey) {
        if (!filmSelection && filmPage.selectedSavedKey != null) videoBrowser.selectSaved(null)
    }
    val librarySelection = (libraryContextAvailable && selectedLibraryStoryId != null) || filmSelection
    LaunchedEffect(libraryContextAvailable, ui.libraryItems) {
        if (!libraryContextAvailable || ui.libraryItems.none { it.id == selectedLibraryStoryId }) {
            selectedLibraryStoryId = null
        }
    }
    val selectPage: (Int) -> Unit = { page ->
        tabs.getOrNull(page)?.let { tab ->
            // GlassNavigationBar settles its indicator as soon as onSelect returns.
            // Selecting a root while global search is open closes that route
            // first; otherwise a later Back would reopen a stale search.
            if (vm.currentUi().currentTab == Tab.SEARCH) vm.goBack()
            if (tab != Tab.VIDEO) {
                if (filmDetailOpen) videoBrowser.closeBrowserDetail()
                closeFilmSearch()
            }
            if (tab != Tab.MUSIC && musicSearchRequested) closeMusicSearch()
            if (tab != Tab.MUSIC) vm.music.detailRoutes = emptyList()
            if (vm.currentUi().currentTab != tab) {
                // Two taps can return to the settled tab before tabIndex ever changes.
                navigationTarget.intValue = if (!pager.isScrollInProgress && pager.settledPage == page) -1 else page
            }
            selectedLibraryStoryId = null
            vm.setTab(tab)
        }
    }
    val showMessage = LocalReaderMessage.current
    val reveal = remember { PlayerRevealState() }
    LaunchedEffect(ui.errorMessage) {
        ui.errorMessage?.let {
            showMessage(it, true)
            vm.clearError()
        }
    }

    var playerSentenceSelection by remember(ui.activeStory?.id, ui.chapterNumber, ui.sentences) { mutableStateOf<Int?>(null) }
    val playerSelection = !ui.isTextReader && ui.isPlayerOpen && playerSentenceSelection != null &&
        ui.sheet == null && ui.standaloneSettingsRoute == null
    LaunchedEffect(ui.isPlayerOpen, ui.isTextReader) {
        if (!ui.isPlayerOpen || ui.isTextReader) playerSentenceSelection = null
    }
    val previewTarget = when {
        playerSelection -> null
        ui.sheet != null || ui.pasteOpen || ui.novelbook.exploreExt != null -> null
        ui.standaloneSettingsRoute == SettingsRoute.QUICK_START -> null
        ui.standaloneSettingsRoute != null -> BackPreviewTarget.STANDALONE_SETTINGS
        ui.isPlayerOpen -> BackPreviewTarget.PLAYER
        ui.storyDetail.isOpen -> BackPreviewTarget.DETAIL
        filmDetailOpen -> BackPreviewTarget.VIDEO_DETAIL
        musicDetailOpen -> BackPreviewTarget.MUSIC_DETAIL
        filmSearchOpen || musicSearchRequested -> null
        ui.currentTab == Tab.SEARCH -> BackPreviewTarget.SEARCH
        else -> null
    }
    val predictiveBack = !videoExpanded && !librarySelection && previewTarget != null && ui.backPreviewStyle != BackPreviewStyle.OFF
    val backPreview = remember { Animatable(0f) }
    val backSettle = remember { Animatable(0f) }
    var localPreviewProgress by remember { mutableStateOf<Float?>(null) }
    var previewFromRight by remember { mutableStateOf(false) }
    var previewDeltaY by remember { mutableFloatStateOf(0f) }
    var swipeStartY by remember { mutableFloatStateOf(0f) }
    val backScope = rememberCoroutineScope()
    var previewReset by remember { mutableStateOf<Job?>(null) }
    var previewLayer by remember { mutableStateOf<BackPreviewTarget?>(null) }
    var completedPreview by remember { mutableStateOf<BackPreviewTarget?>(null) }
    val previewRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val wantsDock = ui.standaloneSettingsRoute == null && settingsNavigator.backStack.size == 1
    val waitForRootDraw = wantsDock && ui.backPreviewStyle == BackPreviewStyle.OFF
    var rootDrawn by remember(waitForRootDraw) { mutableStateOf(false) }
    val nativeDockVisible = wantsDock && !librarySelection && (!waitForRootDraw || rootDrawn)
    var videoEpisodesOpen by rememberSaveable(videoState.source, videoState.film?.title?.id) { mutableStateOf(false) }
    // Keep both kinds of session mounted behind child pages, sheets and the player.
    // Only the scaffold controls dock visibility. The stage owns Media3 while expanded.
    val videoMiniVisible = owner?.kind == MiniKind.FILM && hasFilmDock(
        ui.videoUnlocked, videoState.episode != null, videoHidden, videoPip,
    )
    val miniStory = ui.miniPlayerStory()
    val musicReady = vm.music.hasMusicSession && !ui.isPlaying && !videoState.playing
    val musicDock = owner.musicDock(miniStory?.let { ui.readerSession() }, musicReady)
    val dockSong = vm.music.current
    val miniContent: MiniDockContent? = when {
        !videoExpanded && musicDock == MusicDock.FULL ->
            MiniDockContent { wide, compact, interactive -> MusicMini(vm.music, ui, wide, compact, interactive) }
        videoMiniVisible -> MiniDockContent { wide, compact, interactive ->
            VideoMiniDock(videoPlayback, videoState, ui, videoSurfaceHost, wide, compact, interactive && !videoExpanded, expanded = videoExpanded,
                openEpisodes = { videoEpisodesOpen = true })
        }
        owner == null || owner?.kind == MiniKind.FILM || videoExpanded || miniStory == null -> null
        else -> MiniDockContent(
            reading = miniStory.isComic || ui.isTextReader,
            music = if (musicDock == MusicDock.COVER && dockSong != null) { wide, interactive ->
                MusicMini(vm.music, ui, wide, compact = false, interactive = interactive, roundSong = dockSong)
            } else null,
        ) { wide, compact, interactive ->
            ReaderMiniPlayer(vm, ui, miniStory, wide, interactive, compact)
        }
    }
    LaunchedEffect(videoActive, videoPip, videoFull, videoState.source, videoState.film?.title?.id, videoState.episode?.id) {
        videoReveal.reset()
    }
    var hadVideoSession by remember { mutableStateOf(false) }
    LaunchedEffect(videoActive) {
        if (!videoActive) {
            videoSurfaceHost.clearFrame()
            if (hadVideoSession && ui.videoUnlocked) videoBrowser.refreshShelf()
        }
        hadVideoSession = videoActive
    }

    fun playerBackTravel(progress: Float): Float =
        if (ui.backPreviewStyle == BackPreviewStyle.MIUIX) {
            miuixBackTravel(progress, ui.miuixAppearance.backFollowPercent)
        } else progress

    BackHandler(
        enabled = !videoExpanded && !predictiveBack && (ui.isPlayerOpen || ui.pasteOpen || ui.sheet != null ||
            ui.storyDetail.isOpen || ui.standaloneSettingsRoute != null || ui.novelbook.exploreExt != null || ui.currentTab != Tab.HOME),
        onBack = {
            if (playerSelection) {
                playerSentenceSelection = null
            } else if (filmSelection) {
                videoBrowser.selectSaved(null)
            } else if (librarySelection) {
                selectedLibraryStoryId = null
            } else if (previewTarget == BackPreviewTarget.VIDEO_DETAIL) {
                videoBrowser.closeBrowserDetail()
            } else if (previewTarget == BackPreviewTarget.MUSIC_DETAIL) {
                closeMusicDetail()
            } else if (musicSearchRequested && ui.currentTab == Tab.MUSIC && !ui.isPlayerOpen &&
                ui.sheet == null && !ui.pasteOpen && ui.standaloneSettingsRoute == null &&
                ui.novelbook.exploreExt == null && !ui.storyDetail.isOpen) {
                closeMusicSearch()
            } else if (filmSearchOpen && ui.sheet == null && !ui.pasteOpen &&
                ui.standaloneSettingsRoute == null && ui.novelbook.exploreExt == null && !ui.isPlayerOpen &&
                !ui.storyDetail.isOpen) {
                closeFilmSearch()
            } else {
                if (previewTarget == BackPreviewTarget.PLAYER) reveal.fromDock = reveal.dockBounds != null
                vm.goBack()
            }
        },
    )
    suspend fun commitPreview(target: BackPreviewTarget) {
        if (target == BackPreviewTarget.PLAYER) {
            reveal.fromDock = reveal.dockBounds != null
            if (previewLayer == target) reveal.backReleaseFraction = 1f - playerBackTravel(backPreview.value)
            vm.closePlayer()
            previewLayer = null
            return
        }
        if (previewLayer == target && backPreview.value > 0f) {
            if (ui.backPreviewStyle == BackPreviewStyle.AOSP) {
                backSettle.animateTo(0.25f, tween(90))
            } else {
                backPreview.animateTo(1f, tween(110))
            }
            completedPreview = target
            previewLayer = null
        }
        when (target) {
            BackPreviewTarget.DETAIL -> vm.closeStoryDetail()
            BackPreviewTarget.VIDEO_DETAIL -> videoBrowser.closeBrowserDetail()
            BackPreviewTarget.MUSIC_DETAIL -> closeMusicDetail()
            else -> vm.goBack()
        }
    }

    PredictiveBackHandler(enabled = predictiveBack) { events ->
        val target = previewTarget ?: return@PredictiveBackHandler
        var initialY: Float? = null
        previewReset?.cancel()
        localPreviewProgress = null
        backSettle.snapTo(0f)
        backPreview.snapTo(0f)
        try {
            events.collect { event ->
                if (target == BackPreviewTarget.PLAYER) reveal.fromDock = reveal.dockBounds != null
                previewLayer = target
                previewFromRight = event.swipeEdge == BackEventCompat.EDGE_RIGHT
                val startY = initialY ?: event.touchY.also { initialY = it }
                previewDeltaY = event.touchY - startY
                backPreview.snapTo(event.progress.coerceIn(0f, 1f))
            }
            commitPreview(target)
        } catch (cancelled: CancellationException) {
            previewReset = backScope.launch {
                backPreview.animateTo(0f, readerTravelSpring)
                previewLayer = null
            }
            throw cancelled
        }
    }

    @Composable
    fun Modifier.swipeBackFrom(target: BackPreviewTarget): Modifier = readerSwipeBack(
        enabled = ui.miuixAppearance.swipeBack && (previewTarget == target || (playerSelection && target == BackPreviewTarget.PLAYER)),
        onStart = { touch ->
            previewReset?.cancel()
            swipeStartY = touch.y
        },
        onProgress = { fraction, touch ->
            if (!playerSelection && ui.backPreviewStyle != BackPreviewStyle.OFF) {
                if (target == BackPreviewTarget.PLAYER) reveal.fromDock = reveal.dockBounds != null
                previewLayer = target
                previewFromRight = previewRtl
                previewDeltaY = touch.y - swipeStartY
                localPreviewProgress = fraction
            }
        },
        onBack = {
            if (playerSelection && target == BackPreviewTarget.PLAYER) {
                playerSentenceSelection = null
            } else {
                backScope.launch {
                    backSettle.snapTo(0f)
                    backPreview.snapTo(localPreviewProgress ?: 0f)
                    localPreviewProgress = null
                    commitPreview(target)
                }
            }
        },
        onCancel = {
            if (previewLayer == target && localPreviewProgress != null) {
                previewReset = backScope.launch {
                    backSettle.snapTo(0f)
                    backPreview.snapTo(localPreviewProgress ?: 0f)
                    localPreviewProgress = null
                    backPreview.animateTo(0f, readerTravelSpring)
                    if (previewLayer == target && localPreviewProgress == null) previewLayer = null
                }
            }
        },
    )

    LaunchedEffect(previewTarget, musicDetailRoute) {
        if (previewTarget != null && previewTarget == completedPreview) completedPreview = null
    }
    fun previewModifier(layer: BackPreviewTarget): Modifier = Modifier.graphicsLayer {
        if (previewLayer == layer) {
            applyReaderBackPose(
                style = ui.backPreviewStyle,
                progress = localPreviewProgress ?: backPreview.value,
                rtl = previewRtl,
                fromRight = previewFromRight,
                touchDeltaY = previewDeltaY,
                settled = if (localPreviewProgress == null) backSettle.value else 0f,
                cornerClip = ui.miuixAppearance.cornerClip,
                miuixFollowPercent = ui.miuixAppearance.backFollowPercent,
            )
        }
        if (completedPreview == layer) alpha = 0f
    }

    CompositionLocalProvider(
        LocalReaderBlurEnabled provides (ui.appBlur > 0 && !com.novel.book.app.engine.RenderRecovery.restricted),
        LocalPlayerReveal provides reveal,
        LocalVideoReveal provides videoReveal,
    ) {
        ProvideReaderWallpaper(
            refreshSignal = { pager.currentPage + pager.currentPageOffsetFraction },
            animate = !videoExpanded && !videoReveal.morphing && !ui.isPlayerOpen && ui.standaloneSettingsRoute != SettingsRoute.QUICK_START,
        ) {
            val wallpaper = LocalReaderWallpaper.current?.state?.options?.takeUnless { com.novel.book.app.engine.RenderRecovery.restricted }
            val mode = com.novel.book.app.presentation.theme.LocalMiuixAppearance.current
            val blur = if (LocalReaderBlurEnabled.current) mode.backdropBlur.name else "OFF"
            val app = LocalContext.current
            val miuixVersion = androidx.compose.ui.res.stringResource(com.novel.book.app.R.string.miuix_version)
            val versions = remember(app, miuixVersion) {
                val info = app.packageManager.getPackageInfo(app.packageName, 0)
                "app=${info.versionName}(${androidx.core.content.pm.PackageInfoCompat.getLongVersionCode(info)}) miuix=$miuixVersion rom=${android.os.Build.DISPLAY}"
            }
            LaunchedEffect(pager.settledPage, selectedPage, mode.effectiveInterfaceMode, blur, wallpaper?.enabled, wallpaper?.kind) {
                com.novel.book.app.engine.AppLogger.i("Render", "tab=${tabs.getOrNull(pager.settledPage)} target=${tabs[selectedPage]} " +
                    "glass=${mode.effectiveInterfaceMode} blur=$blur wallpaper=${wallpaper?.takeIf { it.enabled }?.kind ?: "OFF"} $versions")
            }
            Box(Modifier.fillMaxSize().onGloballyPositioned { videoReveal.viewport = it.readerBounds() }) {
            ReaderScaffold(
                vm, ui, selectedPage,
                onSelectPage = { index ->
                    if (settingsNavigator.backStack.size > 1) {
                        settingsNavigator.popUntil { it == SettingsPageKey(null) }
                    }
                    selectPage(index)
                },
                navigationVisible = ui.standaloneSettingsRoute == null,
                dockVisible = nativeDockVisible,
                snackbarHost = {},
                dockSearch = dockSearch,
                miniContent = miniContent,
            ) { padding ->
                Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
                    SettingsScreen(
                        vm,
                        ui,
                        settingsNavigator,
                        onRootDrawn = if (waitForRootDraw && !rootDrawn) ({ rootDrawn = true }) else null,
                    ) { settingsRoot ->
                        ReaderTabs(
                            tabs, vm, ui, pager, navigationTarget, settingsNavigator, settingsRoot,
                            Modifier.swipeBackFrom(BackPreviewTarget.SEARCH).then(previewModifier(BackPreviewTarget.SEARCH)),
                            selectedLibraryStoryId = selectedLibraryStoryId.takeIf { libraryContextAvailable },
                            onSelectLibraryStory = { selectedLibraryStoryId = it },
                            videoBrowser = videoBrowser,
                            videoPlayback = videoPlayback,
                            videoExpanded = videoExpanded,
                            filmGrid = filmGrid,
                            musicHeader = musicHeader,
                            musicList = musicList,
                            musicAlbumGrid = musicAlbumGrid,
                            musicArtistList = musicArtistList,
                            musicSearchOpen = musicSearchRequested,
                            onCloseMusicSearch = closeMusicSearch,
                            filmSearchOpen = filmSearchOpen,
                            onCloseFilmSearch = { closeFilmSearch() },
                            filmSearchHeader = filmSearchHeader,
                            filmShelfQuery = filmShelfQuery,
                            onFilmSearchQuery = updateFilmSearch,
                            pagerSettled = pagerSettled,
                        )
                    }
                    AnimatedVisibility(
                        visible = musicDetailOpen,
                        enter = if (ui.backPreviewStyle == BackPreviewStyle.OFF) EnterTransition.None
                            else slideInHorizontally(pageSlideSpring) { width ->
                                (width * readerPageOffsetFraction(ui.backPreviewStyle, -1f, previewRtl)).roundToInt()
                            },
                        exit = if (ui.backPreviewStyle == BackPreviewStyle.OFF) ExitTransition.None
                            else slideOutHorizontally(pageSlideSpring) { width ->
                                (width * readerPageOffsetFraction(ui.backPreviewStyle, -1f, previewRtl)).roundToInt()
                            },
                    ) {
                        val route = if (musicDetailOpen) musicDetailRoute else retainedMusicDetail
                        if (route != null) {
                            val stateKey = musicDetailKey(route)
                            Box(Modifier.fillMaxSize().swipeBackFrom(BackPreviewTarget.MUSIC_DETAIL)
                                .then(previewModifier(BackPreviewTarget.MUSIC_DETAIL))) {
                                musicDetailStates.SaveableStateProvider(stateKey) {
                                    if (route is MusicDetailRoute.Folder) {
                                        MusicFolderPage(vm.music, route.key, closeMusicDetail, openMusicDetail)
                                    } else MusicLibraryDetailPage(vm.music, route, closeMusicDetail, ui.smoothAnimations,
                                        onOpenAlbum = { openMusicDetail(MusicDetailRoute.Album(it)) },
                                        onOpenArtist = { openMusicDetail(MusicDetailRoute.Artist(it)) })
                                }
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = ui.storyDetail.isOpen,
                enter = if (ui.backPreviewStyle == BackPreviewStyle.OFF) EnterTransition.None
                    else slideInHorizontally(pageSlideSpring) { width ->
                        (width * readerPageOffsetFraction(ui.backPreviewStyle, -1f, previewRtl)).roundToInt()
                    },
                exit = if (ui.backPreviewStyle == BackPreviewStyle.OFF) ExitTransition.None
                    else slideOutHorizontally(pageSlideSpring) { width ->
                        (width * readerPageOffsetFraction(ui.backPreviewStyle, -1f, previewRtl)).roundToInt()
                    },
            ) {
                Box(
                    Modifier.fillMaxSize().swipeBackFrom(BackPreviewTarget.DETAIL)
                        .then(previewModifier(BackPreviewTarget.DETAIL)),
                ) {
                    key(ui.storyDetail.story?.id) {
                        CompositionLocalProvider(LocalSaveableStateRegistry provides null) {
                            StoryDetailScreen(vm, ui)
                        }
                    }
                }
            }

            // A film detail is an independent child surface, matching the story
            // detail transition. Keep its last state during the exit animation.
            AnimatedVisibility(
                visible = filmDetailOpen,
                enter = if (ui.backPreviewStyle == BackPreviewStyle.OFF) EnterTransition.None
                    else slideInHorizontally(pageSlideSpring) { width ->
                        (width * readerPageOffsetFraction(ui.backPreviewStyle, -1f, previewRtl)).roundToInt()
                    },
                exit = if (ui.backPreviewStyle == BackPreviewStyle.OFF) ExitTransition.None
                    else slideOutHorizontally(pageSlideSpring) { width ->
                        (width * readerPageOffsetFraction(ui.backPreviewStyle, -1f, previewRtl)).roundToInt()
                    },
            ) {
                val detailState = if (filmDetailOpen) filmBrowserState else previousFilmDetailState
                if (detailState != null) {
                    Box(Modifier.fillMaxSize().swipeBackFrom(BackPreviewTarget.VIDEO_DETAIL)
                        .then(previewModifier(BackPreviewTarget.VIDEO_DETAIL))) {
                        key(detailState.detailRoute?.source, detailState.detailRoute?.titleId) {
                            CompositionLocalProvider(LocalSaveableStateRegistry provides null) {
                                VideoChildDetailPage(
                                    videoBrowser, detailState,
                                    back = { videoBrowser.closeBrowserDetail() },
                                    play = { index ->
                                        if (filmDetailOpen && detailState.film?.episodes?.getOrNull(index) != null) {
                                            // Match story detail: return to the original shelf
                                            // before starting the existing playback session.
                                            videoBrowser.closeBrowserDetail()
                                            videoPlayback.playFromBrowser(detailState, index)
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }

            CompositionLocalProvider(LocalReaderWallpaper provides null) {
                ReaderPlayerLayer(
                    vm, ui, reveal, Modifier.swipeBackFrom(BackPreviewTarget.PLAYER),
                    flowDark = flowDark,
                    artwork = artwork,
                    selectedSentenceIndex = playerSentenceSelection,
                    onSelectSentence = { playerSentenceSelection = it },
                    backProgress = {
                        if (previewLayer == BackPreviewTarget.PLAYER) {
                            playerBackTravel(localPreviewProgress ?: backPreview.value)
                        } else null
                    },
                )
            }

            AnimatedVisibility(
                visible = ui.standaloneSettingsRoute != null,
                enter = if (ui.backPreviewStyle == BackPreviewStyle.OFF) EnterTransition.None
                    else slideInHorizontally(pageSlideSpring) { width ->
                        (width * readerPageOffsetFraction(ui.backPreviewStyle, -1f, previewRtl)).roundToInt()
                    },
                exit = if (ui.backPreviewStyle == BackPreviewStyle.OFF) ExitTransition.None
                    else slideOutHorizontally(pageSlideSpring) { width ->
                        (width * readerPageOffsetFraction(ui.backPreviewStyle, -1f, previewRtl)).roundToInt()
                    },
            ) {
                val initialRoute = remember { ui.standaloneSettingsRoute }
                val route = ui.standaloneSettingsRoute ?: initialRoute
                if (route != null) {
                    Box(
                        Modifier.fillMaxSize().swipeBackFrom(BackPreviewTarget.STANDALONE_SETTINGS)
                            .then(previewModifier(BackPreviewTarget.STANDALONE_SETTINGS)),
                    ) {
                        key(route) {
                            val navigator = rememberNavController(SettingsPageKey(route))
                            SettingsScreen(vm, ui, navigator, standaloneRoot = route)
                        }
                    }
                }
            }
            // VideoViewModel is one continuous playback owner. The native
            // dock above and expanded stage attach only a visual surface.
            if (videoActive && (videoExpanded || videoReveal.mode == VideoRevealMode.OPEN)) {
                BackHandler(enabled = !videoPip) {
                    when {
                        videoReveal.mode != null -> videoReveal.reset()
                        videoState.episode == null -> videoPlayback.minimize()
                        else -> {
                            videoReveal.update(VideoRevealMode.MINIMIZE, 0f,
                                videoSurfaceHost.frameFor(com.novel.book.app.video.videoFrameKey(videoState)))
                            backScope.launch { videoReveal.finish(true, 0f, videoPlayback::minimize) }
                        }
                    }
                }
                PlayerFlowTheme(ui.colorMode, videoDark) {
                    if (videoState.episode != null) {
                        VideoStage(videoPlayback, videoState, videoPip, videoFull,
                            supportsPip = supportsVideoPip,
                            smooth = ui.smoothAnimations,
                            onBack = videoPlayback::closePlayback,
                            onFullscreen = onVideoFullscreen,
                            onRotate = onVideoRotate,
                            onPip = onVideoPip,
                            surfaceHost = videoSurfaceHost,
                            artwork = videoArtwork,
                            backdropStyle = ui.playerBackdropStyle,
                            onMinimize = videoPlayback::minimize,
                            onDetail = {
                                val film = videoState.film
                                if (film != null && !videoReveal.morphing && !videoPip) {
                                    videoPlayback.minimize()
                                    vm.setTab(Tab.VIDEO)
                                    videoBrowser.openBrowserDetail(videoState.source, film.title.id)
                                    videoBrowser.refreshShelf()
                                }
                            })
                    } else {
                        val background = if (videoFull || videoPip) Color.Black else MiuixTheme.colorScheme.surface
                        val foreground = if (videoFull || videoPip) Color.White else MiuixTheme.colorScheme.onSurface
                        Box(Modifier.fillMaxSize().background(background), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                if (videoState.waiting || videoState.error == null) {
                                    CircularProgressIndicator(size = 32.dp)
                                    Text("Đang tải phim…", color = foreground)
                                } else {
                                    Text(videoState.error.orEmpty(), color = foreground)
                                    ReaderTextButton("Thử lại", videoPlayback::retry)
                                }
                                ReaderTextButton("Đóng", videoPlayback::closePlayback)
                            }
                        }
                    }
                }
            }
            }
        }
    }

    when {
        ui.sheet == RECENT_LISTENING_SHEET -> RecentListeningSheet(vm, ui)
        ui.sheet != null && (ui.isPlayerOpen || ui.sheet == "chapters") -> {
            PlayerFlowTheme(ui.colorMode, playerSheetDark) {
                PlayerSheetModal(vm, ui)
            }
        }
    }
    if (videoEpisodesOpen && videoActive && !videoPip) {
        VideoEpisodePicker(videoState, show = true, dismiss = { videoEpisodesOpen = false }) { index ->
            if (index != videoState.index) videoPlayback.play(index)
        }
    }
    PasteLinkDialog(vm, ui)
    if (ui.novelbook.exploreExt != null &&
        (ui.standaloneSettingsRoute != null || (!ui.storyDetail.isOpen && !ui.isPlayerOpen))) {
        NovelBookExploreModal(vm, ui)
    }
    if (ui.epubImport.importing || ui.epubImport.result != null || ui.epubImport.error != null) {
        EpubImportModal(vm, ui)
    }
    DeleteDialogModal(vm, ui)
}

private enum class BackPreviewTarget { SEARCH, DETAIL, VIDEO_DETAIL, MUSIC_DETAIL, STANDALONE_SETTINGS, PLAYER }


@Composable
private fun ReaderTabs(
    tabs: List<Tab>,
    vm: PlayerViewModel,
    ui: UiState,
    pager: PagerState,
    navigationTarget: MutableIntState,
    settingsNavigator: NavController,
    settingsRoot: @Composable (Modifier, Dp) -> Unit,
    searchPreview: Modifier,
    selectedLibraryStoryId: String?,
    onSelectLibraryStory: (String?) -> Unit,
    videoBrowser: VideoViewModel,
    videoPlayback: VideoViewModel,
    videoExpanded: Boolean,
    filmGrid: LazyGridState,
    musicHeader: ReaderSearchHeaderState,
    musicList: LazyListState,
    musicAlbumGrid: LazyGridState,
    musicArtistList: LazyListState,
    musicSearchOpen: Boolean,
    onCloseMusicSearch: () -> Unit,
    filmSearchOpen: Boolean,
    onCloseFilmSearch: () -> Unit,
    filmSearchHeader: ReaderSearchHeaderState?,
    filmShelfQuery: String?,
    onFilmSearchQuery: (String) -> Unit,
    pagerSettled: Boolean,
) {
    val currentFilmState by videoBrowser.state.collectAsStateSafe()
    val filmState = currentFilmState.browserPage()
    val surface = MiuixTheme.colorScheme.surface
    val searchSurface = if (useReaderWideLayout()) wallpaperSurfaceColor(surface) else surface
    val pageState = rememberSaveableStateHolder()
    val homeRecommendations = rememberHomeRecommendationContent(ui)
    val scrollBehaviors = tabs.map { tab -> key(tab) { MiuixScrollBehavior() } }
    var libraryCategory by rememberSaveable { mutableStateOf(StoryCategory.ALL) }
    val openEpubPicker = rememberLibraryEpubPicker(vm)
    val headerTab = tabs[(navigationTarget.intValue.takeIf { it >= 0 } ?: pager.currentPage).coerceIn(tabs.indices)]
    // Melox's independent alphabet-index padding records the expanded Music
    // header even when the actual TopAppBar collapses with the content.
    val viewport = LocalWindowInfo.current.containerSize
    val musicIndexWide = useReaderWideLayout()
    val musicIndexTopBarHeight = remember(musicHeader.scrollBehavior, musicIndexWide, LocalDensity.current, viewport) {
        mutableIntStateOf(0)
    }
    // Melox TopBarScrollContent.kt reads the visible LazyLayout's actual
    // canScrollBackward. Programmatic A-Z jumps do not dispatch nested scroll.
    val musicContentScrolled by remember(vm.music, musicList, musicAlbumGrid, musicArtistList) {
        derivedStateOf {
            when {
                vm.music.browsingGroups && vm.music.category == 1 -> musicAlbumGrid.canScrollBackward
                vm.music.browsingGroups && vm.music.category == 2 -> musicArtistList.canScrollBackward
                else -> musicList.canScrollBackward
            }
        }
    }
    val hasGlassRail = LocalReaderNavigationRail.current != null
    val searchOpen = ui.currentTab == Tab.SEARCH
    LaunchedEffect(searchOpen) {
        if (searchOpen) vm.prepareWebSearchSources()
    }
    val tabIndex = tabs.indexOf(ui.currentTab)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val swipeEnabled = selectedLibraryStoryId == null && ui.miuixAppearance.swipePages && tabIndex >= 0 && !ui.isPlayerOpen &&
        ui.sheet == null && !ui.pasteOpen && !ui.storyDetail.isOpen && currentFilmState.detailRoute == null && ui.standaloneSettingsRoute == null &&
        ui.novelbook.exploreExt == null &&
        !(ui.currentTab == Tab.SETTINGS && settingsNavigator.backStack.size > 1) &&
        !(ui.currentTab == Tab.VIDEO && filmSearchOpen) &&
        !(ui.currentTab == Tab.MUSIC && (musicSearchOpen || vm.music.detailRoutes.isNotEmpty()))
    val selectedIndex by rememberUpdatedState(tabIndex)
    val crossAxis = swipeEnabled && ui.miuixAppearance.pagerGesture == MiuixPagerGesture.CROSS_AXIS
    val fling = PagerDefaults.flingBehavior(pager, snapAnimationSpec = PagerNavigationSpringSpec)
    val pageScrollConnection = if (crossAxis) PagerGestureNestedScrollConnection
        else PagerDefaults.pageNestedScrollConnection(pager, Orientation.Horizontal)

    LaunchedEffect(pager, tabIndex, ui.backPreviewStyle) {
        if (tabIndex < 0 || (pager.currentPage == tabIndex && pager.currentPageOffsetFraction == 0f)) {
            if (tabIndex < 0 || navigationTarget.intValue == tabIndex) navigationTarget.intValue = -1
            return@LaunchedEffect
        }
        val fromDock = navigationTarget.intValue == tabIndex
        navigationTarget.intValue = tabIndex
        try {
            if (ui.backPreviewStyle == BackPreviewStyle.OFF) {
                pager.scrollToPage(tabIndex)
            } else if (fromDock && abs(tabIndex - pager.currentPage) > 1) {
                // Compose decides whether to pre-jump based on the visible range.
                // Stop the previous user-priority spring before starting its default-priority scroll.
                if (pager.isScrollInProgress) pager.stopScroll(MutatePriority.UserInput)
                pager.animateScrollToPage(tabIndex, animationSpec = PagerNavigationSpringSpec)
                // A fractional spring can leave a one-pixel seam. Only align the winning page.
                if (navigationTarget.intValue == tabIndex && pager.currentPage == tabIndex &&
                    !pager.isScrollInProgress && pager.currentPageOffsetFraction != 0f
                ) {
                    pager.scrollToPage(tabIndex)
                }
            } else {
                pager.springAnimateToPage(tabIndex)
            }
        } finally {
            if (navigationTarget.intValue == tabIndex) navigationTarget.intValue = -1
        }
    }

    LaunchedEffect(pager, swipeEnabled, tabIndex) {
        if (!swipeEnabled) return@LaunchedEffect
        snapshotFlow {
            pager.settledPage.takeIf { navigationTarget.intValue < 0 && !pager.isScrollInProgress }
        }.drop(1).collect { page ->
            if (page != null && page != selectedIndex && pager.settledPage == page &&
                vm.currentUi().currentTab == tabs.getOrNull(selectedIndex)
            ) {
                tabs.getOrNull(page)?.let(vm::setTab)
            }
        }
    }

    val searchSlide = remember { Animatable(if (searchOpen) 1f else 0f) }
    val searchVisible by remember(searchOpen) {
        derivedStateOf { searchOpen || searchSlide.value > 0.001f }
    }
    LaunchedEffect(searchOpen, ui.backPreviewStyle) {
        val destination = if (searchOpen) 1f else 0f
        if (ui.backPreviewStyle == BackPreviewStyle.OFF) searchSlide.snapTo(destination)
        else withContext(ReaderGestureDurationScale) {
            searchSlide.animateTo(destination, pageSlideFloatSpring)
        }
    }
    Box(Modifier.fillMaxSize()) {
        ReaderPageBackdrop(trackPagerMotion = false) { backdropModifier ->
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = wallpaperSurfaceColor(surface),
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                topBar = {
                    ReaderTopAppBar(
                        title = when (headerTab) {
                            Tab.HOME -> "Trang chủ"
                            Tab.LIBRARY -> "Thư viện"
                            Tab.SETTINGS -> "Cài đặt"
                            Tab.MUSIC -> "Nhạc"
                            Tab.VIDEO -> "Phim"
                            Tab.SEARCH -> "Tìm kiếm"
                        },
                        scrollBehavior = if (headerTab == Tab.MUSIC) musicHeader.scrollBehavior
                        else if (headerTab == Tab.VIDEO)
                            filmSearchHeader?.scrollBehavior ?: scrollBehaviors[tabs.indexOf(headerTab)]
                        else scrollBehaviors[tabs.indexOf(headerTab)],
                        hideTitleWithTopNavigation = true,
                        contentScrolled = if (headerTab == Tab.MUSIC) musicContentScrolled else null,
                        actions = {
                            when (headerTab) {
                                Tab.MUSIC -> MusicActions(vm.music)
                                Tab.HOME -> HomeTabActions(vm)
                                Tab.LIBRARY -> if (selectedLibraryStoryId == null) LibraryTabActions(vm, ui, libraryCategory, openEpubPicker)
                                else -> Unit
                            }
                        },
                        bottomContent = {
                            if (headerTab == Tab.LIBRARY) {
                                LibraryCategoryTabs(libraryCategory) { onSelectLibraryStory(null); libraryCategory = it }
                            } else if (headerTab == Tab.MUSIC) {
                                MusicAlphabetIndexHeader(musicHeader.scrollBehavior, musicIndexTopBarHeight) {
                                    MusicHeader(vm.music, musicHeader, musicSearchOpen, onCloseMusicSearch)
                                }
                            } else if (headerTab == Tab.VIDEO) {
                                VideoBrowseHeaderTabs(filmState, { shelf ->
                                    if (shelf != filmState.shelf) {
                                        onCloseFilmSearch()
                                        videoBrowser.shelf(shelf)
                                    }
                                }, filmSearchHeader, filmShelfQuery, onFilmSearchQuery, searchOpen = filmSearchOpen, onCloseSearch = onCloseFilmSearch)
                            }
                        },
                    )
                },
            ) { padding ->
                key(pager) {
                    Box(Modifier.fillMaxSize().then(backdropModifier)) {
                        HorizontalPager(
                            state = pager,
                            modifier = Modifier.fillMaxSize().then(
                                if (searchOpen || vm.music.detailRoutes.isNotEmpty() && ui.currentTab == Tab.MUSIC)
                                    Modifier.clearAndSetSemantics {} else Modifier,
                            ).pagerGestureOverride(pagerState = pager, flingBehavior = fling, enabled = crossAxis),
                            userScrollEnabled = swipeEnabled && !crossAxis,
                            pageNestedScrollConnection = pageScrollConnection,
                            flingBehavior = fling,
                            verticalAlignment = Alignment.Top,
                            beyondViewportPageCount = 1,
                            key = { tabs.getOrNull(it)?.name ?: "removed-$it" },
                        ) { index ->
                            val tab = tabs.getOrNull(index) ?: return@HorizontalPager
                            pageState.SaveableStateProvider(tab.name) {
                                val constraintsModifier = if (hasGlassRail) {
                                    val hidden = remember(pager, index) {
                                        derivedStateOf {
                                            abs(index - pager.currentPage - pager.currentPageOffsetFraction) >= 1f
                                        }
                                    }
                                    remember(hidden, viewport) { Modifier.keepConstraintsWhile { hidden.value } }
                                } else {
                                    Modifier
                                }
                                Box(Modifier.fillMaxSize().clipToBounds().then(constraintsModifier)) {
                                    val scrollBehavior = scrollBehaviors[index]
                                    when (tab) {
                                        Tab.MUSIC -> {
                                            val indexPadding = rememberMusicAlphabetIndexPadding(
                                                padding,
                                                musicIndexTopBarHeight.takeUnless { musicIndexWide },
                                                LocalBottomBarInset.current,
                                            )
                                            CompositionLocalProvider(LocalMusicPageAlphabetIndexPadding provides indexPadding) {
                                                MusicLibrary(vm.music, padding, musicHeader, musicList, musicAlbumGrid, musicArtistList, ui.currentTab == Tab.MUSIC, musicSearchOpen, onCloseMusicSearch)
                                            }
                                        }
                                        Tab.HOME -> HomeScreen(vm, ui, homeRecommendations, scrollBehavior, padding,
                                            if (ui.videoUnlocked) currentFilmState.library.history else emptyList(),
                                        ) { videoPlayback.openEpisode(it.source, it.title.id, it.episode) }
                                        Tab.LIBRARY -> LibraryScreen(vm, ui, libraryCategory, scrollBehavior, padding, openEpubPicker, selectedLibraryStoryId, onSelectLibraryStory)
                                        Tab.VIDEO -> com.novel.book.app.video.VideoTab(
                                            scrollBehavior = filmSearchHeader?.scrollBehavior ?: scrollBehavior,
                                            browseGridState = filmGrid,
                                            searchHeader = filmSearchHeader,
                                            shelfQuery = filmShelfQuery,
                                            insets = padding,
                                            active = ui.currentTab == Tab.VIDEO && ui.standaloneSettingsRoute == null &&
                                                !ui.isPlayerOpen && !ui.storyDetail.isOpen && !videoExpanded && currentFilmState.detailRoute == null,
                                            settled = pagerSettled,
                                            browserVm = videoBrowser,
                                            headerIntegrated = true,
                                            onPlay = videoPlayback::playFromBrowser,
                                            onPlayTitle = videoPlayback::playTitle,
                                            onOpenHistory = { mark -> videoPlayback.openEpisode(mark.source, mark.title.id, mark.episode) },
                                            onOpenCatalog = {
                                                vm.selectNovelBookCatalogRepo(com.novel.book.app.engine.extensions.NovelBookMahoaCodec.VIDEO_CATALOG)
                                                vm.openSettingsRoute(SettingsRoute.EXTENSION_CATALOG)
                                            },
                                        )
                                        Tab.SETTINGS -> settingsRoot(
                                            Modifier.fillMaxSize().consumeWindowInsets(padding)
                                                .nestedScroll(scrollBehavior.nestedScrollConnection),
                                            padding.calculateTopPadding(),
                                        )
                                        Tab.SEARCH -> Unit
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        if (searchVisible) {
            Box(
                Modifier.fillMaxSize()
                    .then(if (searchOpen) Modifier else Modifier.clearAndSetSemantics {})
                    .graphicsLayer {
                        translationX = size.width * readerPageOffsetFraction(
                            ui.backPreviewStyle, searchSlide.value.coerceIn(0f, 1f) - 1f, rtl,
                        )
                        if (ui.backPreviewStyle == BackPreviewStyle.OFF && !searchOpen) alpha = 0f
                        clip = true
                    }
                    .then(searchPreview)
                    .background(searchSurface),
            ) {
                pageState.SaveableStateProvider(Tab.SEARCH.name) {
                    SearchScreen(
                        vm, ui, onBack = vm::goBack,
                        onPlayVideoFilm = { extensionId, filmId ->
                            if (ui.videoUnlocked) videoPlayback.playTitle(extensionId, filmId)
                        },
                        onOpenVideoFilm = { extensionId, filmId ->
                            if (ui.videoUnlocked) {
                                vm.setTab(Tab.VIDEO)
                                videoBrowser.openBrowserDetail(extensionId, filmId)
                            }
                        },
                    )
                }
            }
        }
    }
}

/** Offscreen pages keep their last measured size during the rail morph. */
private fun Modifier.keepConstraintsWhile(frozen: () -> Boolean): Modifier {
    var last: Constraints? = null
    return layout { measurable, constraints ->
        val held = last
        val used = if (held != null && frozen()) held else constraints.also { last = it }
        val placeable = measurable.measure(used)
        layout(constraints.constrainWidth(placeable.width), constraints.constrainHeight(placeable.height)) {
            placeable.place(0, 0)
        }
    }
}

internal fun LayoutCoordinates.readerBounds(): Rect {
    val origin = positionInRoot()
    return Rect(origin.x, origin.y, origin.x + size.width, origin.y + size.height)
}

internal fun interpolateBounds(from: Rect, to: Rect, fraction: Float): Rect = Rect(
    from.left + (to.left - from.left) * fraction,
    from.top + (to.top - from.top) * fraction,
    from.right + (to.right - from.right) * fraction,
    from.bottom + (to.bottom - from.bottom) * fraction,
)

private val MORPH_CORNER_SHAPES = Array(25) { step ->
    RoundedCornerShape((step * 50 / 24).coerceIn(0, 50))
}

internal class PlayerPanelShape(private val bounds: Rect, private val radius: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Rounded(RoundRect(bounds, CornerRadius(radius)))
}

/** Shared by all four players. Only the content fades, the clipped backdrop stays opaque. */
internal fun androidx.compose.ui.graphics.GraphicsLayerScope.playerPanelMotion(
    frame: Rect?, host: Rect?, fraction: Float, travel: Float,
) {
    val p = fraction.coerceIn(0f, 1f)
    if (frame != null && host != null && p < 0.999f) {
        val bounds = interpolateBounds(frame, Rect(0f, 0f, host.width, host.height), p)
        translationY = 0f
        shape = PlayerPanelShape(bounds, 26.dp.toPx() * (1f - p))
        clip = true
    } else {
        clip = false
        translationY = (1f - p) * travel
    }
}

internal class PlayerPanelState(
    val frame: Rect?, val travel: Float, val visible: Boolean, val morphing: Boolean,
    val progress: () -> Float,
)

@Composable
internal fun rememberPlayerPanel(
    viewport: Rect?, reveal: PlayerRevealState, open: Boolean, ui: UiState,
    backProgress: () -> Float? = { null },
): PlayerPanelState {
    val host = viewport
    val dock = reveal.dockBounds
    val frame = if (host != null && dock != null && reveal.fromDock) {
        Rect(dock.left - host.left, dock.top - host.top, dock.right - host.left, dock.bottom - host.top)
            .takeIf { it.width > 0f && it.height > 0f && it.top > 0f && it.top < host.height }
    } else null
    val travel = (frame?.top ?: host?.height ?: 0f).coerceAtLeast(1f)
    val dragging = reveal.dragging
    val fraction = remember { Animatable(if (open) 1f else 0f) }
    LaunchedEffect(open, dragging, reveal.released, ui.backPreviewStyle) {
        if (dragging) {
            fraction.stop()
        } else {
            var initialVelocity = 0f
            if (reveal.released) {
                val dragAmount = (reveal.dragDistance / travel).coerceIn(0f, 1f)
                val dragFraction = if (reveal.draggingClosed) 1f - dragAmount else dragAmount.coerceAtMost(0.999f)
                fraction.snapTo(dragFraction)
                initialVelocity = (-reveal.releaseVelocityPx / travel).coerceIn(-8f, 8f)
                reveal.releaseVelocityPx = 0f
                reveal.released = false
            }
            if (!open) {
                reveal.backReleaseFraction?.let { releasedFraction ->
                    fraction.snapTo(releasedFraction)
                    reveal.backReleaseFraction = null
                }
            }
            val destination = if (open) 1f else 0f
            fraction.settlePlayer(destination, initialVelocity, ui.backPreviewStyle, opening = open)
        }
    }
    val currentBackProgress by rememberUpdatedState(backProgress)
    val readProgress: () -> Float = {
        reveal.backReleaseFraction
            ?: currentBackProgress()?.let { fraction.value * (1f - it.coerceIn(0f, 1f)) }
            ?: if (reveal.dragging || reveal.released) {
                val amt = (reveal.dragDistance / travel).coerceIn(0f, 1f)
                if (reveal.draggingClosed) 1f - amt else amt.coerceAtMost(0.999f)
            } else {
                fraction.value.coerceIn(0f, 1f)
            }
    }
    val layerVisible by remember(open, travel) {
        derivedStateOf { open || readProgress() > 0.001f }
    }
    val morphing by remember(frame, host, travel) {
        derivedStateOf { frame != null && host != null && readProgress() < 0.999f }
    }
    val isClosedAtRest by remember(open, dragging, travel) {
        derivedStateOf { !open && !dragging && readProgress() <= 0.001f }
    }
    LaunchedEffect(isClosedAtRest) {
        if (isClosedAtRest) reveal.fromDock = false
    }

    return PlayerPanelState(frame, travel, layerVisible, morphing, readProgress)
}

@Composable
private fun ReaderPlayerLayer(
    vm: PlayerViewModel,
    ui: UiState,
    reveal: PlayerRevealState,
    swipeBack: Modifier,
    flowDark: Boolean?,
    artwork: Bitmap?,
    selectedSentenceIndex: Int?,
    onSelectSentence: (Int?) -> Unit,
    backProgress: () -> Float?,
) {
    val story = ui.activeStory
    val open = ui.isPlayerOpen && story != null
    var viewport by remember { mutableStateOf<Rect?>(null) }
    val host = viewport
    val safe = WindowInsets.safeDrawing
    val direction = LocalLayoutDirection.current
    val layout = with(LocalDensity.current) {
        playerLayout(((host?.width ?: 0f) - safe.getLeft(this, direction) - safe.getRight(this, direction)).toDp(),
            ((host?.height ?: 0f) - safe.getTop(this) - safe.getBottom(this)).toDp())
    }
    val dock = reveal.dockBounds
    val panel = rememberPlayerPanel(host, reveal, open, ui, backProgress)
    val frame = panel.frame
    val travel = panel.travel
    val readProgress = panel.progress
    val layerVisible = panel.visible
    val morphing = panel.morphing
    val panelDark = if (layerVisible) panel.stableDark(flowDark, reveal, open) else flowDark
    PlayerFlowTheme(ui.colorMode, panelDark) {
        Box(Modifier.fillMaxSize().onGloballyPositioned { viewport = it.readerBounds() }) {
            if (layerVisible && story != null) {
                val panelModifier = Modifier.graphicsLayer {
                    playerPanelMotion(frame, host, readProgress(), travel)
                }

                val isReader = story.isComic || ui.comicImages.isNotEmpty() || ui.isTextReader
                val dockCover = reveal.dockCover?.takeIf { dock?.contains(it.center) == true }
                val dockLabels = reveal.dockLabels?.takeIf { dock?.contains(it.center) == true }
                val audioProgress = if (frame != null) readProgress else ({ 1f })
                // The karaoke action capsule samples the actual player background,
                // not the wallpaper capture of the page underneath this player layer.
                val capturePlayerBackdrop = open && (ui.isKaraoke || layout == PlayerLayout.WIDE_TWO_PANE) && !isReader &&
                    selectedSentenceIndex?.let { it in ui.sentences.indices } == true &&
                    ui.sheet == null && ui.standaloneSettingsRoute == null &&
                    useGlassCards() && isRuntimeShaderSupported()
                val playerActionBackdrop = if (capturePlayerBackdrop) {
                    rememberLayerBackdrop(backgroundColor = MiuixTheme.colorScheme.background)
                } else null

                Box(
                    Modifier.fillMaxSize()
                        .then(if (open) Modifier else Modifier.clearAndSetSemantics {})
                        .then(if (ui.isTextReader && ui.textSettings.paged) Modifier else swipeBack)
                        .then(panelModifier),
                ) {
                    if (isReader) {
                        val colors = rememberPlayerBackdropColors(story)
                        val backdrop = remember(colors) { Brush.verticalGradient(colors) }
                        Box(Modifier.matchParentSize().background(backdrop))
                    } else {
                        PlayerBackdrop(
                            artwork = artwork,
                            style = ui.playerBackdropStyle,
                            animate = ui.smoothAnimations,
                            flowPlaying = open && ui.isPlaying && ui.standaloneSettingsRoute == null,
                            modifier = Modifier.matchParentSize().then(
                                if (playerActionBackdrop != null) Modifier.layerBackdrop(playerActionBackdrop) else Modifier,
                            ),
                        )
                    }
                    Box(
                        Modifier.fillMaxSize().graphicsLayer {
                            val p = readProgress().coerceIn(0f, 1f)
                            alpha = if (isReader && frame != null && host != null && p < 0.999f) {
                                ((p - 0.18f) / 0.64f).coerceIn(0f, 1f)
                            } else {
                                1f
                            }
                        },
                    ) {
                        if (ui.isTextReader && !story.isComic) {
                            TextReaderScreen(vm, ui)
                        } else if (isReader) {
                            ComicReaderScreen(vm, ui)
                        } else {
                            PlayerScreen(
                                vm,
                                ui,
                                audioDockMotion(dockCover, audioProgress, cover = true,
                                    vinyl = ui.playerSeekStyle == PlayerSeekStyle.VINYL,
                                    compact = ui.taskbarStyle == com.novel.book.app.model.TaskbarStyle.PILL_CD),
                                audioDockMotion(dockLabels, audioProgress),
                                audioDockMotion(dockCover, audioProgress, platter = true),
                                animateVinyl = open && !morphing && ui.standaloneSettingsRoute == null,
                                dockProgress = audioProgress,
                                selectedSentenceIndex = selectedSentenceIndex,
                                onSelectSentence = onSelectSentence,
                                actionBarBackdrop = playerActionBackdrop,
                            )
                        }
                    }
                }
            }
        }
    }
}

// Measure before placing the moving layer. Its own transform never feeds back into the next frame.
internal fun audioCoverRadius(width: Float, height: Float, maxRadius: Float): Float =
    minOf(maxRadius, minOf(width, height) * .16f)

private class AudioCoverShape(val x: Float, val y: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density) =
        Outline.Rounded(RoundRect(Rect(0f, 0f, size.width, size.height), CornerRadius(x, y)))
}

internal fun audioDockMotion(
    dock: Rect?, progress: () -> Float, cover: Boolean = false, vinyl: Boolean = false,
    platter: Boolean = false, compact: Boolean = false,
) = Modifier.layout { measurable, constraints ->
    val child = measurable.measure(constraints)
    layout(child.width, child.height) {
        val origin = coordinates?.positionInRoot()
        child.placeWithLayer(0, 0) {
            val p = progress().coerceIn(0f, 1f)
            if (size.minDimension <= 0f) return@placeWithLayer
            transformOrigin = TransformOrigin(0f, 0f)
            val target = dock?.takeIf { it.width > 0 && it.height > 0 }
            if (target != null && origin != null) {
                val sx = target.width / size.width
                val sy = target.height / size.height
                scaleY = sy + (1f - sy) * p
                scaleX = if (cover || platter) sx + (1f - sx) * p else scaleY
                translationX = (target.left - origin.x) * (1f - p)
                translationY = (target.top - origin.y) * (1f - p)
            }
            if (target != null && !cover && !platter) {
                val width = (target.width + (size.width - target.width) * p) / scaleX
                shape = PlayerPanelShape(Rect(0f, 0f, width, size.height), 0f)
                clip = true
            }
            if (platter || target == null) alpha = ((p - .18f) / .64f).coerceIn(0f, 1f)
            if (cover) {
                val end = if (vinyl) size.minDimension / 2 else audioCoverRadius(size.width, size.height, 24.dp.toPx())
                val start = (if (compact) 8.dp else 6.dp).toPx()
                val radius = if (vinyl) {
                    val circle = minOf(size.width * scaleX, size.height * scaleY) / 2f
                    start + (circle - start) * (p * 4f).coerceAtMost(1f)
                } else start + (end - start) * p
                shape = AudioCoverShape(radius / scaleX, radius / scaleY)
                clip = true
                if (!vinyl) shadowElevation = 12.dp.toPx() * p
            }
        }
    }
}

// Keep the chosen palette while dragging, reversing or settling to the dock.
@Composable
internal fun PlayerPanelState.stableDark(dark: Boolean?, reveal: PlayerRevealState, open: Boolean): Boolean? =
    if (morphing || reveal.dragging || reveal.released || !open) remember { dark } else dark

@Composable
internal fun PlayerMorphOverlay(
    story: com.novel.book.app.model.Story? = null,
    song: Song? = null,
    chapterTitle: String,
    host: Rect,
    dockCover: Rect?,
    fullCover: Rect?,
    dockLabels: Rect?,
    fullLabels: Rect?,
    lyrics: Boolean,
    vinyl: Boolean,
    roundDock: Boolean = false,
    musicArt: MusicArt? = null,
    readProgress: () -> Float,
) {
    val density = LocalDensity.current
    if (dockCover != null) {
        val targetCover = fullCover ?: dockCover
        val baseW = targetCover.width.coerceAtLeast(1f)
        val baseH = targetCover.height.coerceAtLeast(1f)
        if (vinyl) {
            val baseDiameter = (baseW / 0.67f).coerceAtLeast(1f)
            VinylPlatter(
                Modifier
                    .size(with(density) { baseDiameter.toDp() })
                    .graphicsLayer {
                        val p = readProgress().coerceIn(0f, 1f)
                        val vf = ((p - 0.12f) / 0.78f).coerceIn(0f, 1f)
                        val rect = interpolateBounds(dockCover, targetCover, p)
                        val diameter = rect.width * (1f + (1f / 0.67f - 1f) * vf)
                        val s = (diameter / baseDiameter).coerceAtLeast(0.01f)
                        transformOrigin = TransformOrigin(0f, 0f)
                        translationX = rect.center.x - host.left - diameter / 2f
                        translationY = rect.center.y - host.top - diameter / 2f
                        scaleX = s
                        scaleY = s
                        alpha = vf
                    },
            )
        }
        val coverModifier = Modifier
                .size(with(density) { baseW.toDp() }, with(density) { baseH.toDp() })
                .graphicsLayer {
                    val p = readProgress().coerceIn(0f, 1f)
                    val rect = interpolateBounds(dockCover, targetCover, p)
                    transformOrigin = TransformOrigin(0f, 0f)
                    translationX = rect.left - host.left
                    translationY = rect.top - host.top
                    scaleX = (rect.width / baseW).coerceAtLeast(0.01f)
                    scaleY = (rect.height / baseH).coerceAtLeast(0.01f)
                    val curMin = minOf(rect.width, rect.height).coerceAtLeast(1f)
                    val cornerPx = if (musicArt?.circle == true) {
                        curMin * .5f
                    } else if (roundDock) {
                        curMin * 0.5f * (1f - p) + 12.dp.toPx() * p
                    } else if (vinyl) {
                        val vf = ((p - 0.12f) / 0.78f).coerceIn(0f, 1f)
                        val startPx = 6.dp.toPx()
                        startPx + (curMin / 2f - startPx) * vf
                    } else {
                        if (song != null && lyrics) (8f + 4f * p).dp.toPx()
                        else (6f + (if (song != null || lyrics) 6f else 18f) * p).dp.toPx()
                    }
                    val pct = (cornerPx / curMin * 100f).coerceIn(0f, 50f)
                    val step = (pct / 50f * 24f).roundToInt().coerceIn(0, 24)
                    shape = MORPH_CORNER_SHAPES[step]
                    clip = true
                }
        if (song != null && musicArt != null) MusicCoverFace(song, musicArt, coverModifier)
        else if (song != null) AlbumArt(song, coverModifier, 0.dp)
        else CoverArt(requireNotNull(story), modifier = coverModifier, corner = 0.dp, sizeHintPx = 640)
    }
    if (dockLabels != null) {
        val targetLabels = fullLabels ?: dockLabels
        val baseW = targetLabels.width.coerceAtLeast(1f)
        val baseH = targetLabels.height.coerceAtLeast(1f)
        val typography = MiuixTheme.textStyles
        Column(
            Modifier
                .width(with(density) { baseW.toDp() })
                .graphicsLayer {
                    val p = readProgress().coerceIn(0f, 1f)
                    val rect = interpolateBounds(dockLabels, targetLabels, p)
                    val s = (rect.height / baseH).coerceIn(0.62f, 1.15f)
                    transformOrigin = TransformOrigin(0f, 0f)
                    translationX = rect.left - host.left
                    translationY = rect.top - host.top
                    scaleX = s
                    scaleY = s
                }
                .clearAndSetSemantics {},
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                song?.title ?: requireNotNull(story).title,
                style = typography.title3,
                color = MiuixTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                chapterTitle,
                style = typography.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
