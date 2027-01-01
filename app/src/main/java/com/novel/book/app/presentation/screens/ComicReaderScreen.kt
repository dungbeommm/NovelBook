package com.novel.book.app.presentation.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import coil.Coil
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.novel.book.app.model.ComicImageScaleMode
import com.novel.book.app.model.ComicPageImage
import com.novel.book.app.model.ComicReadingMode
import com.novel.book.app.model.ComicScreenOrientation
import com.novel.book.app.NovelBookApplication
import com.novel.book.app.SourceBrowserActivity
import com.novel.book.app.engine.BrowserOpenPolicy
import com.novel.book.app.engine.ReadingEngine
import com.novel.book.app.model.Story
import com.novel.book.app.presentation.LocalHeaderBackdrop
import com.novel.book.app.presentation.useMiuixGlass
import com.novel.book.app.presentation.components.rememberSolidMaterialBackdrop
import com.novel.book.app.presentation.PlayerViewModel
import com.novel.book.app.presentation.components.ReaderPageGutter
import com.novel.book.app.presentation.ReaderDropdownPreference
import com.novel.book.app.presentation.ReaderGlassHeaderButton
import com.novel.book.app.presentation.ReaderPageBackdrop
import com.novel.book.app.presentation.ReaderTopAppBar
import com.novel.book.app.presentation.ReaderBottomSheet
import com.novel.book.app.presentation.UiState
import com.novel.book.app.presentation.canNavigateComicChapter
import com.novel.book.app.presentation.comicChapterLabel
import com.novel.book.app.presentation.components.ReaderIcons
import com.novel.book.app.presentation.openStoryDetail
import java.net.URI
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import com.novel.book.app.presentation.components.WallpaperCard as Card
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.FloatingToolbar
import top.yukonga.miuix.kmp.basic.Icon
import com.novel.book.app.presentation.components.ReaderIconButton as IconButton
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Text
import com.novel.book.app.presentation.components.ReaderTextButton as TextButton
import top.yukonga.miuix.kmp.glass.GlassFloatingToolbar
import top.yukonga.miuix.kmp.glass.GlassNavigationBarDefaults
import top.yukonga.miuix.kmp.glass.GlassRenderer
import top.yukonga.miuix.kmp.glass.LocalGlassRenderer
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import com.novel.book.app.presentation.components.PreciseSliderPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.roundToInt

private const val COMIC_MOBILE_USER_AGENT =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

internal tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
internal fun ReaderOrientation(activity: Activity?, orientation: ComicScreenOrientation) {
    // Apply screen orientation preference and restore original orientation once on exit.
    DisposableEffect(activity) {
        val previousOrientation = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        onDispose {
            if (activity != null) {
                activity.requestedOrientation = previousOrientation
            }
        }
    }
    LaunchedEffect(activity, orientation) {
        activity ?: return@LaunchedEffect
        activity.requestedOrientation = when (orientation) {
            ComicScreenOrientation.AUTO -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            ComicScreenOrientation.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            ComicScreenOrientation.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
    }
}

private fun comicChapterReferer(chapterUrl: String?, storyUrl: String?): String? =
    sequenceOf(chapterUrl, storyUrl).filterNotNull().firstNotNullOfOrNull { candidate ->
        runCatching { URI(candidate.substringBefore('#')) }.getOrNull()
            ?.takeIf { it.host != null && (it.scheme.equals("https", true) || it.scheme.equals("http", true)) }
            ?.toASCIIString()
    }

private fun comicImageReferer(chapterReferer: String?, policy: String?): String? {
    if (chapterReferer == null || policy == "no-referrer") return null
    if (policy != "origin") return chapterReferer
    val uri = URI(chapterReferer)
    return URI(uri.scheme, null, uri.host, uri.port, "/", null, null).toASCIIString()
}

private val Story.imageLoginKey: String get() = "$id\n$chapterUrl"

private val COMIC_CLOCK_FMT: java.time.format.DateTimeFormatter = java.time.format.DateTimeFormatter.ofPattern("HH:mm")

@Composable
fun ComicReaderScreen(
    vm: PlayerViewModel,
    ui: UiState,
) {
    val story = ui.activeStory ?: return
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val cs = MiuixTheme.colorScheme
    val isDark = cs.surface.luminance() < 0.45f
    val scope = rememberCoroutineScope()

    val images = ui.comicImages
    val totalPages = images.size
    val currentPage = ui.comicPageIndex.coerceIn(0, (totalPages - 1).coerceAtLeast(0))
    val referer = remember(story.chapterUrl, story.storyUrl) {
        comicChapterReferer(story.chapterUrl, story.storyUrl)
    }

    var hudVisible by remember(story.id, story.chapterUrl) { mutableStateOf(false) }
    var dockHeightPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val systemInsets = WindowInsets.navigationBars.union(WindowInsets.displayCutout)
    val systemBottom = systemInsets.asPaddingValues().calculateBottomPadding()
    val footerGap = maxOf(systemBottom + 24.dp, if (hudVisible) with(density) { dockHeightPx.toDp() } + 12.dp else 0.dp)
    var showSettings by remember { mutableStateOf(false) }
    var autoScrollActive by remember(story.chapterUrl) { mutableStateOf(false) }
    var autoScrollPaused by remember(story.chapterUrl) { mutableStateOf(false) }
    var reloadAllNonce by remember(story.id, story.chapterUrl) { mutableIntStateOf(0) }
    val sourceUrl = remember(story.chapterUrl, story.storyUrl) {
        BrowserOpenPolicy.resolve(chapterUrl = story.chapterUrl, storyUrl = story.storyUrl)
            .takeUnless { it == BrowserOpenPolicy.HOME }
    }
    var browserChapter by rememberSaveable { mutableStateOf<String?>(null) }
    val browserLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        val openedChapter = browserChapter
        browserChapter = null
        val current = vm.ui.value
        val activeStory = current.activeStory
        if (current.isPlayerOpen && activeStory != null && openedChapter == activeStory.imageLoginKey) {
            ComicScriptImageCache.invalidate(current.comicImages)
            reloadAllNonce++
        }
    }
    val openSourceForLogin: (() -> Unit)? = sourceUrl?.let { url ->
        {
            if (browserChapter == null) {
                browserChapter = story.imageLoginKey
                browserLauncher.launch(SourceBrowserActivity.createIntent(context, url, vm, returnToComic = true))
            }
        }
    }
    // Official-reader chapters (chap.js {externalUrl}): auto-open the source reader
    // in the in-app browser once per chapter; returning does not relaunch it, the
    // placeholder state below offers a manual reopen button instead.
    val externalUrl = ui.chapterExternalUrl?.takeIf { it.isNotBlank() && images.isEmpty() }
    var externalOpenedKey by rememberSaveable { mutableStateOf<String?>(null) }
    val openExternalReader: () -> Unit = {
        externalUrl?.let { url ->
            externalOpenedKey = story.id + "|" + story.chapterUrl + "|" + url
            browserLauncher.launch(SourceBrowserActivity.createIntent(context, url, vm, returnToComic = true))
        }
    }
    LaunchedEffect(story.id, story.chapterUrl, externalUrl) {
        val url = externalUrl ?: return@LaunchedEffect
        val key = story.id + "|" + story.chapterUrl + "|" + url
        if (externalOpenedKey != key) {
            externalOpenedKey = key
            browserLauncher.launch(SourceBrowserActivity.createIntent(context, url, vm, returnToComic = true))
        }
    }
    var clockText by remember { mutableStateOf("") }

    // Live clock for the unobtrusive bottom reading status pill.
    LaunchedEffect(Unit) {
        while (isActive) {
            clockText = java.time.LocalTime.now().format(COMIC_CLOCK_FMT)
            delay(30_000L)
        }
    }

    // Apply custom screen brightness and restore original brightness once on exit.
    DisposableEffect(activity) {
        val window = activity?.window
        val previous = window?.attributes?.screenBrightness ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        onDispose {
            if (window != null) {
                val lp = window.attributes
                lp.screenBrightness = previous
                window.attributes = lp
            }
        }
    }
    LaunchedEffect(activity, ui.comicBrightness) {
        val window = activity?.window ?: return@LaunchedEffect
        val lp = window.attributes
        lp.screenBrightness = if (ui.comicBrightness in 0.05f..1.0f) {
            ui.comicBrightness
        } else {
            WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        }
        window.attributes = lp
    }

    ReaderOrientation(activity, ui.comicOrientation)

    // Stop auto-scroll if user switches out of Webtoon mode.
    LaunchedEffect(ui.comicReadingMode) {
        if (ui.comicReadingMode != ComicReadingMode.WEBTOON) {
            autoScrollActive = false
            autoScrollPaused = false
        }
    }

    // Shared scroll/pager state synced with vm.setComicPageIndex.
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = currentPage)
    LaunchedEffect(hudVisible, dockHeightPx, listState, ui.comicReadingMode) {
        if (!hudVisible || dockHeightPx <= 0 || ui.comicReadingMode != ComicReadingMode.WEBTOON) return@LaunchedEffect
        withFrameNanos { }
        val layout = listState.layoutInfo
        val footer = layout.visibleItemsInfo.firstOrNull { it.key == ChapterEndItemKey } ?: return@LaunchedEffect
        val clearance = dockHeightPx + with(density) { 8.dp.roundToPx() }
        val covered = footer.offset + footer.size - (layout.viewportEndOffset - clearance)
        if (covered > 0) listState.scrollBy(covered.toFloat())
    }
    val pagerState = rememberPagerState(
        initialPage = currentPage,
        pageCount = { totalPages.coerceAtLeast(1) },
    )

    // Jump to saved page when chapter changes.
    LaunchedEffect(story.chapterUrl, totalPages, ui.comicReadingMode) {
        if (totalPages <= 0) return@LaunchedEffect
        val target = ui.comicPageIndex.coerceIn(0, totalPages - 1)
        if (ui.comicReadingMode == ComicReadingMode.WEBTOON) {
            if (listState.firstVisibleItemIndex != target) {
                listState.scrollToItem(target)
            }
        } else {
            if (pagerState.currentPage != target) {
                pagerState.scrollToPage(target)
            }
        }
    }

    // Track visible page in Webtoon mode.
    LaunchedEffect(listState, ui.comicReadingMode, totalPages) {
        if (ui.comicReadingMode != ComicReadingMode.WEBTOON || totalPages <= 0) return@LaunchedEffect
        snapshotFlow { listState.firstVisibleItemIndex }
            .distinctUntilChanged()
            .collect { idx ->
                if (idx in 0 until totalPages) {
                    vm.setComicPageIndex(idx)
                }
            }
    }

    // Track current page in Paged (LTR / RTL) mode.
    LaunchedEffect(pagerState, ui.comicReadingMode, totalPages) {
        if (ui.comicReadingMode == ComicReadingMode.WEBTOON || totalPages <= 0) return@LaunchedEffect
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collect { page ->
                if (page in 0 until totalPages) {
                    vm.setComicPageIndex(page)
                }
            }
    }

    val jumpToPage: (Int) -> Unit = { targetIndex ->
        if (totalPages > 0) {
            val clamped = targetIndex.coerceIn(0, totalPages - 1)
            vm.setComicPageIndex(clamped)
            scope.launch {
                if (ui.comicReadingMode == ComicReadingMode.WEBTOON) {
                    listState.scrollToItem(clamped)
                } else {
                    pagerState.scrollToPage(clamped)
                }
            }
        }
    }

    val readerBg = cs.background
    val dimOverlayAlpha = if (isDark && ui.comicDimNightImages) 0.28f else 0f

    ReaderPageBackdrop { backdropModifier ->
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().then(backdropModifier).background(readerBg)) {
                when {
                    ui.isBuffering && images.isEmpty() -> {
                        ComicLoadingState(
                            chapterTitle = ui.comicChapterLabel,
                            isDark = isDark,
                        )
                    }
                    ui.chapterLoadError != null && images.isEmpty() -> {
                        ComicErrorState(
                            errorMessage = ui.chapterLoadError,
                            onRetry = { vm.reloadCurrentComicChapter() },
                            onOpenChapters = { vm.openSheet("chapters") },
                            onBack = { vm.closePlayer() },
                        )
                    }
                    externalUrl != null -> {
                        ComicExternalReaderState(
                            chapterTitle = ui.chapterTitle,
                            onOpenReader = openExternalReader,
                            onOpenChapters = { vm.openSheet("chapters") },
                            onBack = { vm.closePlayer() },
                        )
                    }
                    images.isEmpty() -> {
                        ComicErrorState(
                            errorMessage = "Chương này chưa có hình ảnh để hiển thị.",
                            onRetry = { vm.reloadCurrentComicChapter() },
                            onOpenChapters = { vm.openSheet("chapters") },
                            onBack = { vm.closePlayer() },
                        )
                    }
                    ui.comicReadingMode == ComicReadingMode.WEBTOON -> {
                        WebtoonViewport(
                            images = images,
                            listState = listState,
                            autoScroll = autoScrollActive && !autoScrollPaused && !hudVisible && !showSettings &&
                                ui.isPlayerOpen && ui.sheet == null && ui.standaloneSettingsRoute == null &&
                                !ui.isBuffering && ui.chapterLoadError == null,
                            onAutoScrollEnd = { autoScrollActive = false },
                            footerGap = footerGap,
                            story = story,
                            ui = ui,
                            referer = referer,
                            reloadAllNonce = reloadAllNonce,
                            dimOverlayAlpha = dimOverlayAlpha,
                            onOpenSourceForLogin = openSourceForLogin,
                            onToggleHud = { hudVisible = !hudVisible },
                            onPrevChapter = { vm.prevChapter() },
                            onNextChapter = { vm.nextChapter() },
                            onReloadChapter = {
                                reloadAllNonce++
                                vm.reloadCurrentComicChapter()
                            },
                        )
                    }
                    else -> {
                        PagedComicViewport(
                            images = images,
                            pagerState = pagerState,
                            isRtl = ui.comicReadingMode == ComicReadingMode.RTL,
                            scaleMode = ui.comicScaleMode,
                            doubleTapZoom = ui.comicDoubleTapZoom,
                            referer = referer,
                            reloadAllNonce = reloadAllNonce,
                            dimOverlayAlpha = dimOverlayAlpha,
                            onOpenSourceForLogin = openSourceForLogin,
                            onToggleHud = { hudVisible = !hudVisible },
                            onTurnPage = { delta ->
                                val nextIdx = pagerState.currentPage + delta
                                when {
                                    nextIdx in 0 until totalPages -> {
                                        scope.launch { pagerState.animateScrollToPage(nextIdx) }
                                    }
                                    nextIdx < 0 -> vm.prevChapter()
                                    else -> vm.nextChapter()
                                }
                            },
                        )
                    }
                }
            }

            // Subtle floating status pill when HUD is hidden.
            AnimatedVisibility(
                visible = !hudVisible && ui.comicShowProgress && totalPages > 0,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .windowInsetsPadding(systemInsets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color.Black.copy(alpha = 0.62f),
                ) {
                    ComicProgressLabel(
                        title = ui.comicChapterLabel,
                        suffix = buildString {
                            append(" · ${currentPage + 1}/$totalPages")
                            if (clockText.isNotBlank()) append(" · $clockText")
                        },
                        color = Color.White.copy(alpha = 0.92f),
                        modifier = Modifier.widthIn(max = 300.dp).padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            // Compact floating auto-scroll controller when auto-scroll is active and HUD is hidden.
            AnimatedVisibility(
                visible = autoScrollActive && !hudVisible && ui.comicReadingMode == ComicReadingMode.WEBTOON,
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 },
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .windowInsetsPadding(systemInsets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color.Black.copy(alpha = 0.72f),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        IconButton(
                            onClick = { autoScrollPaused = !autoScrollPaused },
                            modifier = Modifier.size(34.dp),
                        ) {
                            Icon(
                                imageVector = if (autoScrollPaused) ReaderIcons.Play else ReaderIcons.Pause,
                                contentDescription = if (autoScrollPaused) "Tiếp tục cuộn" else "Tạm dừng cuộn",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        IconButton(
                            onClick = { vm.setComicAutoScrollSpeed((ui.comicAutoScrollSpeed - 0.2f).coerceAtLeast(0.4f)) },
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(ReaderIcons.Minus, "Chậm hơn", tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                        Text(
                            text = String.format(Locale.US, "%.1fx", ui.comicAutoScrollSpeed),
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                        IconButton(
                            onClick = { vm.setComicAutoScrollSpeed((ui.comicAutoScrollSpeed + 0.2f).coerceAtMost(3.0f)) },
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(ReaderIcons.Add, "Nhanh hơn", tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                        IconButton(
                            onClick = {
                                autoScrollActive = false
                                autoScrollPaused = false
                            },
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(ReaderIcons.Close1, "Tắt cuộn tự động", tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            // Top HUD bar.
            AnimatedVisibility(
                visible = hudVisible,
                enter = fadeIn() + slideInVertically { -it },
                exit = fadeOut() + slideOutVertically { -it },
                modifier = Modifier.align(Alignment.TopCenter)
                    .windowInsetsPadding(systemInsets.only(WindowInsetsSides.Horizontal)),
            ) {
                ComicTopHudBar(
                    story = story,
                    onBack = { vm.closePlayer() },
                    onReload = {
                        reloadAllNonce++
                        vm.reloadCurrentComicChapter()
                    },
                    onOpenDetail = { vm.openStoryDetail(story) },
                )
            }

            // Bottom HUD dock.
            AnimatedVisibility(
                visible = hudVisible,
                enter = fadeIn() + slideInVertically { it },
                exit = fadeOut() + slideOutVertically { it },
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                ComicBottomHudDock(
                    ui = ui,
                    currentPage = currentPage,
                    totalPages = totalPages,
                    autoScrollActive = autoScrollActive,
                    onHeightChanged = { dockHeightPx = it },
                    onSeekPage = jumpToPage,
                    onPrevChapter = { vm.prevChapter() },
                    onNextChapter = { vm.nextChapter() },
                    onOpenChapters = {
                        hudVisible = false
                        vm.openSheet("chapters")
                    },
                    onToggleAutoScroll = {
                        autoScrollActive = !autoScrollActive
                        autoScrollPaused = false
                        if (autoScrollActive) hudVisible = false
                    },
                    onOpenSettings = {
                        hudVisible = false
                        showSettings = true
                    },
                )
            }
        }
    }

    if (showSettings) {
        ComicReaderSettingsSheet(
            ui = ui,
            vm = vm,
            onDismiss = { showSettings = false },
        )
    }
}

private const val ChapterEndItemKey = "chapter_end_footer"

@Composable
private fun WebtoonViewport(
    images: List<ComicPageImage>,
    listState: LazyListState,
    autoScroll: Boolean,
    onAutoScrollEnd: () -> Unit,
    footerGap: Dp,
    story: Story,
    ui: UiState,
    referer: String?,
    reloadAllNonce: Int,
    dimOverlayAlpha: Float,
    onOpenSourceForLogin: (() -> Unit)?,
    onToggleHud: () -> Unit,
    onPrevChapter: () -> Unit,
    onNextChapter: () -> Unit,
    onReloadChapter: () -> Unit,
) {
    var zoom by remember(story.chapterUrl) { mutableFloatStateOf(1f) }
    var panOffset by remember(story.chapterUrl) { mutableStateOf(Offset.Zero) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }

    // A touch suspends motion without changing the user's explicit pause setting.
    var touching by remember(listState) { mutableStateOf(false) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val onEnd by rememberUpdatedState(onAutoScrollEnd)
    LaunchedEffect(listState, autoScroll, ui.comicAutoScrollSpeed, lifecycle) {
        if (!autoScroll) return@LaunchedEffect
        // Preserve the old rate of 2.6 px per 16 ms at 1x, independent of display refresh rate.
        val pixelsPerSecond = ui.comicAutoScrollSpeed.coerceIn(0.4f, 3f) * (2.6f / 0.016f)
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (isActive) {
                snapshotFlow { !touching && !listState.isScrollInProgress }.first { it }
                // Let the drag hand off to its fling, including when released at a list boundary.
                withFrameNanos { }
                if (touching || listState.isScrollInProgress) continue
                if (!listState.canScrollForward) {
                    onEnd()
                    break
                }
                // A higher-priority drag may cancel the scroll mutation. Keep the session
                // alive, and release the list between frames so tap and double-tap still work.
                val motion = launch {
                    var previous = withFrameNanos { it }
                    while (isActive) {
                        val now = withFrameNanos { it }
                        if (touching || listState.isScrollInProgress || !listState.canScrollForward) break
                        val elapsed = (now - previous).coerceIn(0L, 50_000_000L)
                        previous = now
                        listState.scrollBy(pixelsPerSecond * (elapsed / 1_000_000_000f))
                    }
                }
                motion.join()
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { viewportSize = it }
            .pointerInput(listState) {
                // Observe all pointers without consuming events used by the list or zoom gestures.
                try {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            touching = event.changes.any { it.pressed }
                        }
                    }
                } finally {
                    touching = false
                }
            }
            .pointerInput(ui.comicDoubleTapZoom) {
                detectTapGestures(
                    onTap = { onToggleHud() },
                    onDoubleTap = { tapOffset ->
                        if (!ui.comicDoubleTapZoom) {
                            onToggleHud()
                        } else if (zoom > 1.05f) {
                            zoom = 1f
                            panOffset = Offset.Zero
                        } else {
                            zoom = 2.1f
                            val cx = viewportSize.width / 2f
                            val maxX = (viewportSize.width * (zoom - 1f)) / 2f
                            panOffset = Offset(
                                x = ((cx - tapOffset.x) * (zoom - 1f)).coerceIn(-maxX, maxX),
                                y = 0f,
                            )
                        }
                    },
                )
            }
            .pointerInput(zoom > 1.02f) {
                if (zoom > 1.02f) {
                    detectTransformGestures { _, pan, gestureZoom, _ ->
                        val nextZoom = (zoom * gestureZoom).coerceIn(1f, 3.2f)
                        zoom = nextZoom
                        if (nextZoom <= 1.02f) {
                            panOffset = Offset.Zero
                        } else {
                            val maxX = (viewportSize.width * (nextZoom - 1f)) / 2f
                            val maxY = (viewportSize.height * (nextZoom - 1f)) / 2f
                            panOffset = Offset(
                                x = (panOffset.x + pan.x).coerceIn(-maxX, maxX),
                                y = (panOffset.y + pan.y).coerceIn(-maxY, maxY),
                            )
                        }
                    }
                }
            }
            .graphicsLayer {
                scaleX = zoom
                scaleY = zoom
                translationX = panOffset.x
                translationY = panOffset.y
            },
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(ui.comicImageSpacingDp.dp),
            contentPadding = PaddingValues(bottom = footerGap),
        ) {
            itemsIndexed(
                items = images,
                key = { index, image -> "$index:${image.url}" },
                contentType = { _, _ -> "comic_page" },
            ) { index, image ->
                ComicImagePage(
                    image = image,
                    pageIndex = index,
                    totalPages = images.size,
                    referer = referer,
                    scaleMode = ui.comicScaleMode,
                    isWebtoon = true,
                    reloadAllNonce = reloadAllNonce,
                    dimOverlayAlpha = dimOverlayAlpha,
                    onOpenSourceForLogin = onOpenSourceForLogin,
                )
            }

            item(key = ChapterEndItemKey, contentType = "chapter_end") {
                ComicChapterEndCard(
                    story = story,
                    chapterTitle = ui.comicChapterLabel,
                    hasPrev = ui.canNavigateComicChapter(-1),
                    hasNext = ui.canNavigateComicChapter(1),
                    onPrevChapter = onPrevChapter,
                    onNextChapter = onNextChapter,
                    onReloadChapter = onReloadChapter,
                )
            }
        }
    }
}

@Composable
private fun PagedComicViewport(
    images: List<ComicPageImage>,
    pagerState: androidx.compose.foundation.pager.PagerState,
    isRtl: Boolean,
    scaleMode: ComicImageScaleMode,
    doubleTapZoom: Boolean,
    referer: String?,
    reloadAllNonce: Int,
    dimOverlayAlpha: Float,
    onOpenSourceForLogin: (() -> Unit)?,
    onToggleHud: () -> Unit,
    onTurnPage: (Int) -> Unit,
) {
    var activePageZoom by remember(pagerState.currentPage) { mutableFloatStateOf(1f) }

    HorizontalPager(
        state = pagerState,
        reverseLayout = isRtl,
        userScrollEnabled = activePageZoom <= 1.03f,
        beyondViewportPageCount = 1,
        modifier = Modifier.fillMaxSize(),
    ) { page ->
        var zoom by remember(page, images.getOrNull(page)) { mutableFloatStateOf(1f) }
        var panOffset by remember(page, images.getOrNull(page)) { mutableStateOf(Offset.Zero) }
        var pageSize by remember { mutableStateOf(IntSize.Zero) }

        LaunchedEffect(zoom, pagerState.currentPage) {
            if (page == pagerState.currentPage) {
                activePageZoom = zoom
            }
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { pageSize = it }
                .pointerInput(doubleTapZoom, isRtl, pageSize) {
                    detectTapGestures(
                        onTap = { tap ->
                            val w = pageSize.width.toFloat().coerceAtLeast(1f)
                            val frac = tap.x / w
                            when {
                                frac < 0.25f -> onTurnPage(if (isRtl) 1 else -1)
                                frac > 0.75f -> onTurnPage(if (isRtl) -1 else 1)
                                else -> onToggleHud()
                            }
                        },
                        onDoubleTap = { tap ->
                            if (!doubleTapZoom) {
                                onToggleHud()
                            } else if (zoom > 1.05f) {
                                zoom = 1f
                                panOffset = Offset.Zero
                            } else {
                                zoom = 2.25f
                                val maxX = (pageSize.width * (zoom - 1f)) / 2f
                                val maxY = (pageSize.height * (zoom - 1f)) / 2f
                                panOffset = Offset(
                                    x = ((pageSize.width / 2f - tap.x) * (zoom - 1f)).coerceIn(-maxX, maxX),
                                    y = ((pageSize.height / 2f - tap.y) * (zoom - 1f)).coerceIn(-maxY, maxY),
                                )
                            }
                        },
                    )
                }
                .pointerInput(zoom > 1.03f) {
                    if (zoom > 1.03f) {
                        detectTransformGestures { _, pan, gestureZoom, _ ->
                            val nextZoom = (zoom * gestureZoom).coerceIn(1f, 3.5f)
                            zoom = nextZoom
                            if (nextZoom <= 1.03f) {
                                panOffset = Offset.Zero
                            } else {
                                val maxX = (pageSize.width * (nextZoom - 1f)) / 2f
                                val maxY = (pageSize.height * (nextZoom - 1f)) / 2f
                                panOffset = Offset(
                                    x = (panOffset.x + pan.x).coerceIn(-maxX, maxX),
                                    y = (panOffset.y + pan.y).coerceIn(-maxY, maxY),
                                )
                            }
                        }
                    }
                }
                .graphicsLayer {
                    scaleX = zoom
                    scaleY = zoom
                    translationX = panOffset.x
                    translationY = panOffset.y
                },
        ) {
            ComicImagePage(
                image = images[page],
                pageIndex = page,
                totalPages = images.size,
                referer = referer,
                scaleMode = scaleMode,
                isWebtoon = false,
                reloadAllNonce = reloadAllNonce,
                dimOverlayAlpha = dimOverlayAlpha,
                onOpenSourceForLogin = onOpenSourceForLogin,
            )
        }
    }
}

@Composable
private fun ComicImageErrorActions(
    onRetry: () -> Unit,
    onOpenSourceForLogin: (() -> Unit)?,
) {
    TextButton(text = "Thử lại", onClick = onRetry)
    if (onOpenSourceForLogin != null) {
        TextButton(text = "Mở web nguồn để đăng nhập", onClick = onOpenSourceForLogin)
    }
}

// Decoded bytes for script-backed comic pages (e.g. MoeTruyen decrypt.js).
// Keyed by extension+script+link so scrolling back does not re-decrypt;
// bounded by total bytes because each page can be several hundred KB.
private object ComicScriptImageCache {
    private const val MAX_BYTES = 64L * 1024 * 1024
    private val entries = LinkedHashMap<String, ByteArray>(16, 0.75f, true)
    private var totalBytes = 0L

    fun key(image: ComicPageImage): String? = image.script?.takeIf { it.isNotBlank() }?.let {
        "${image.extensionId.orEmpty()}|$it|${image.url}"
    }

    @Synchronized
    fun invalidate(images: List<ComicPageImage>) {
        images.forEach { image ->
            val key = key(image) ?: return@forEach
            totalBytes -= entries.remove(key)?.size ?: 0
        }
    }

    @Synchronized
    fun get(key: String): ByteArray? = entries[key]

    @Synchronized
    fun put(key: String, bytes: ByteArray) {
        entries.remove(key)?.let { totalBytes -= it.size }
        entries[key] = bytes
        totalBytes += bytes.size
        val iterator = entries.entries.iterator()
        while (totalBytes > MAX_BYTES && iterator.hasNext()) {
            val eldest = iterator.next()
            if (eldest.key == key) break
            totalBytes -= eldest.value.size
            iterator.remove()
        }
    }
}

@Composable
private fun ComicImagePage(
    image: ComicPageImage,
    pageIndex: Int,
    totalPages: Int,
    referer: String?,
    scaleMode: ComicImageScaleMode,
    isWebtoon: Boolean,
    reloadAllNonce: Int,
    dimOverlayAlpha: Float,
    onOpenSourceForLogin: (() -> Unit)?,
) {
    val context = LocalContext.current
    val cs = MiuixTheme.colorScheme
    val imageLoader = remember(context) {
        (context.applicationContext as? NovelBookApplication)?.comicImageLoader ?: Coil.imageLoader(context)
    }
    var retryNonce by remember(image, referer, reloadAllNonce) { mutableIntStateOf(0) }
    var candidateIndex by remember(image, referer, reloadAllNonce, retryNonce) { mutableIntStateOf(0) }
    val requestedIndex = candidateIndex
    val imageUrl = if (requestedIndex == 0) image.url else image.fallbackUrls[requestedIndex - 1]
    val imageReferer = remember(referer, image.referrerPolicy) { comicImageReferer(referer, image.referrerPolicy) }

    // Script-backed pages: `image.url` is a payload for the extension's
    // image script (decrypt.js/image.js), not a loadable URL. Decode lazily
    // when the page is composed; fallbacks (plain URLs) skip the script.
    val pageScript = image.script?.takeIf { it.isNotBlank() && requestedIndex == 0 }
    val scriptCacheKey = remember(image, pageScript) {
        if (pageScript == null) null else ComicScriptImageCache.key(image)
    }
    var scriptBytes by remember(scriptCacheKey, reloadAllNonce, retryNonce) {
        mutableStateOf(scriptCacheKey?.let { ComicScriptImageCache.get(it) })
    }
    var scriptFailed by remember(scriptCacheKey, reloadAllNonce, retryNonce) { mutableStateOf(false) }
    LaunchedEffect(scriptCacheKey, reloadAllNonce, retryNonce) {
        val key = scriptCacheKey ?: return@LaunchedEffect
        if (scriptBytes != null) return@LaunchedEffect
        scriptFailed = false
        try {
            val bytes = withContext(Dispatchers.IO) {
                ReadingEngine.comicPageImage(image.extensionId, pageScript.orEmpty(), image.url)
            }
            ComicScriptImageCache.put(key, bytes)
            scriptBytes = bytes
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            scriptFailed = true
        }
    }

    // Coil 2 has no data-URI fetcher; decode inline base64 pages ourselves
    // (same approach as the cover component).
    val dataUriBytes = remember(imageUrl) {
        val raw = imageUrl.trim()
        if (raw.startsWith("data:image/", ignoreCase = true)) {
            val comma = raw.indexOf(',')
            if (comma in 1 until raw.length - 1 &&
                raw.substring(0, comma).contains(";base64", ignoreCase = true)
            ) {
                runCatching {
                    android.util.Base64.decode(raw.substring(comma + 1), android.util.Base64.DEFAULT)
                }.getOrNull()
            } else null
        } else null
    }

    val request = remember(imageUrl, imageReferer, reloadAllNonce, retryNonce, scriptBytes, dataUriBytes) {
        ImageRequest.Builder(context)
            .data(scriptBytes ?: dataUriBytes ?: imageUrl)
            .apply {
                if (scriptBytes == null && dataUriBytes == null) {
                    addHeader("User-Agent", COMIC_MOBILE_USER_AGENT)
                    if (imageReferer != null && !imageUrl.startsWith("data:", ignoreCase = true)) {
                        addHeader("Referer", imageReferer)
                    }
                    diskCacheKey("comic-page:$imageUrl")
                    if (reloadAllNonce != 0 || retryNonce != 0) {
                        diskCachePolicy(CachePolicy.WRITE_ONLY)
                        memoryCachePolicy(CachePolicy.WRITE_ONLY)
                    }
                }
                setParameter("retry_nonce", "${reloadAllNonce}_$retryNonce", memoryCacheKey = null)
            }
            .crossfade(false)
            .build()
    }

    val contentScale = when (scaleMode) {
        ComicImageScaleMode.FIT_WIDTH -> if (isWebtoon) ContentScale.FillWidth else ContentScale.Fit
        ComicImageScaleMode.FIT_SCREEN -> ContentScale.Fit
        ComicImageScaleMode.ORIGINAL -> ContentScale.Inside
    }

    val imageModifier = if (isWebtoon) {
        Modifier.fillMaxWidth()
    } else {
        Modifier.fillMaxSize()
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = if (isWebtoon) Modifier.fillMaxWidth() else Modifier.fillMaxSize(),
    ) {
        if (pageScript != null && scriptBytes == null) {
            // Decoding (or failed): never hand the payload to Coil.
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (isWebtoon) 320.dp else 420.dp),
            ) {
                if (scriptFailed) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "Không tải được trang ${pageIndex + 1}",
                            style = MiuixTheme.textStyles.body1,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center,
                        )
                        ComicImageErrorActions(
                            onRetry = { retryNonce++ },
                            onOpenSourceForLogin = onOpenSourceForLogin,
                        )
                    }
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CircularProgressIndicator(size = 28.dp)
                        Text(
                            text = "Trang ${pageIndex + 1}",
                            color = cs.onSurfaceVariantSummary,
                            fontSize = 12.sp,
                        )
                    }
                }
            }
        } else {
            var loadState by remember(request) { mutableIntStateOf(0) } // 0=loading, 1=success, 2=error
            AsyncImage(
                model = request,
                imageLoader = imageLoader,
                contentDescription = "Trang ${pageIndex + 1}/$totalPages",
                contentScale = contentScale,
                modifier = imageModifier,
                onLoading = { loadState = 0 },
                onSuccess = { loadState = 1 },
                onError = {
                    if (candidateIndex == requestedIndex && requestedIndex < image.fallbackUrls.size) {
                        candidateIndex++
                    } else {
                        loadState = 2
                    }
                },
            )
            if (loadState == 0) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (isWebtoon) 320.dp else 420.dp),
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CircularProgressIndicator(size = 28.dp)
                        Text(
                            text = "Trang ${pageIndex + 1}",
                            color = cs.onSurfaceVariantSummary,
                            fontSize = 12.sp,
                        )
                    }
                }
            } else if (loadState == 2) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (isWebtoon) 260.dp else 360.dp)
                        .padding(24.dp),
                ) {
                    Card(modifier = Modifier.widthIn(max = 320.dp)) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 18.dp),
                        ) {
                            Icon(
                                imageVector = ReaderIcons.Photos,
                                contentDescription = null,
                                tint = cs.onSurfaceVariantSummary,
                                modifier = Modifier.size(28.dp),
                            )
                            Text(
                                text = "Không tải được trang ${pageIndex + 1}",
                                style = MiuixTheme.textStyles.body1,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.Center,
                            )
                            ComicImageErrorActions(
                                onRetry = {
                                    loadState = 0
                                    retryNonce++
                                },
                                onOpenSourceForLogin = onOpenSourceForLogin,
                            )
                        }
                    }
                }
            }
        }
        if (dimOverlayAlpha > 0f) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(Color.Black.copy(alpha = dimOverlayAlpha)),
            )
        }
    }
}

@Composable
private fun ComicChapterEndCard(
    story: Story,
    chapterTitle: String,
    hasPrev: Boolean,
    hasNext: Boolean,
    onPrevChapter: () -> Unit,
    onNextChapter: () -> Unit,
    onReloadChapter: () -> Unit,
) {
    val cs = MiuixTheme.colorScheme
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 20.dp),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 20.dp),
        ) {
            Text(
                text = "Hết $chapterTitle",
                style = MiuixTheme.textStyles.title4,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = story.title,
                style = MiuixTheme.textStyles.body2,
                color = cs.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                TextButton(
                    text = "Chương trước",
                    enabled = hasPrev,
                    onClick = onPrevChapter,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    text = "Chương sau",
                    enabled = hasNext,
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    onClick = onNextChapter,
                    modifier = Modifier.weight(1f),
                )
            }
            TextButton(text = "Tải lại chương", onClick = onReloadChapter)
        }
    }
}

@Composable
private fun ComicTopHudBar(
    story: Story,
    onBack: () -> Unit,
    onReload: () -> Unit,
    onOpenDetail: () -> Unit,
) {
    ReaderTopAppBar(
        title = story.title.ifBlank { "Truyện tranh" },
        expandable = false,
        navigationIcon = {
            ReaderGlassHeaderButton(onClick = onBack) {
                Icon(ReaderIcons.Back, contentDescription = "Quay lại")
            }
        },
        actions = {
            ReaderGlassHeaderButton(onClick = onReload) {
                Icon(ReaderIcons.Refresh, contentDescription = "Tải lại chương")
            }
            ReaderGlassHeaderButton(onClick = onOpenDetail) {
                Icon(ReaderIcons.Info, contentDescription = "Thông tin truyện")
            }
        },
    )
}

@Composable
private fun ComicBottomHudDock(
    ui: UiState,
    currentPage: Int,
    totalPages: Int,
    autoScrollActive: Boolean,
    onHeightChanged: (Int) -> Unit,
    onSeekPage: (Int) -> Unit,
    onPrevChapter: () -> Unit,
    onNextChapter: () -> Unit,
    onOpenChapters: () -> Unit,
    onToggleAutoScroll: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    ReaderHudDock(onHeightChanged) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
            ComicPageScrubber(ui.comicChapterLabel, currentPage, totalPages, onSeekPage)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                ReaderDockButton(
                    ReaderIcons.ChevronBackward, "Chương trước", onPrevChapter, Modifier.weight(1f),
                    enabled = ui.canNavigateComicChapter(-1),
                )
                ReaderDockButton(ReaderIcons.ListView, "Mục lục", onOpenChapters, Modifier.weight(1f))
                if (ui.comicReadingMode == ComicReadingMode.WEBTOON) {
                    ReaderDockButton(
                        icon = if (autoScrollActive) ReaderIcons.Pause else ReaderIcons.Play,
                        label = if (autoScrollActive) "Dừng cuộn tự động" else "Cuộn tự động",
                        onClick = onToggleAutoScroll,
                        modifier = Modifier.weight(1f),
                        active = autoScrollActive,
                    )
                }
                ReaderDockButton(ReaderIcons.Tune, "Cài đặt đọc", onOpenSettings, Modifier.weight(1f))
                ReaderDockButton(
                    ReaderIcons.ChevronForward, "Chương sau", onNextChapter, Modifier.weight(1f),
                    enabled = ui.canNavigateComicChapter(1),
                )
            }
        }
    }
}

@Composable
internal fun ReaderHudDock(
    onHeightChanged: (Int) -> Unit = {},
    controls: @Composable () -> Unit,
) {
    val renderGlass = useMiuixGlass() && isRuntimeShaderSupported()
    val liveBackdrop = LocalHeaderBackdrop.current
    val backdrop = if (renderGlass) liveBackdrop ?: rememberSolidMaterialBackdrop(MiuixTheme.colorScheme.surface) else null
    val shadeMiuix = renderGlass && LocalGlassRenderer.current == GlassRenderer.Miuix
    val modifier = Modifier.onSizeChanged { onHeightChanged(it.height) }
        .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.displayCutout).only(
            WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom,
        ))
        .padding(horizontal = ReaderPageGutter, vertical = 6.dp)
        .widthIn(max = 420.dp).fillMaxWidth()
    val noPadding = PaddingValues(0.dp)
    if (backdrop != null) {
        GlassFloatingToolbar(
            modifier = modifier,
            backdrop = backdrop,
            cornerRadius = 24.dp,
            outSidePadding = noPadding,
            material = GlassNavigationBarDefaults.material(),
            stroke = GlassNavigationBarDefaults.stroke(),
            shadow = GlassShadows.Float,
            shading = shadeMiuix,
            content = controls,
        )
    } else {
        FloatingToolbar(modifier = modifier, cornerRadius = 24.dp, outSidePadding = noPadding, content = controls)
    }
}

@Composable
internal fun ReaderDockButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier,
    active: Boolean = false,
    enabled: Boolean = true,
) {
    val colors = MiuixTheme.colorScheme
    Box(modifier, contentAlignment = Alignment.Center) {
        IconButton(onClick = onClick, enabled = enabled, minWidth = 44.dp, minHeight = 44.dp) {
            Icon(
                icon,
                contentDescription = label,
                modifier = Modifier.size(22.dp),
                tint = when {
                    !enabled -> colors.onSurface.copy(alpha = 0.38f)
                    active -> colors.primary
                    else -> colors.onSurface
                },
            )
        }
    }
}

@Composable
private fun ComicProgressLabel(
    title: String,
    suffix: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = title,
            modifier = Modifier.weight(1f, fill = false),
            style = MiuixTheme.textStyles.footnote1,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (suffix.isNotEmpty()) {
            Text(suffix, style = MiuixTheme.textStyles.footnote1, color = color, maxLines = 1)
        }
    }
}

@Composable
private fun ComicPageScrubber(
    chapterTitle: String,
    currentPage: Int,
    totalPages: Int,
    onSeekPage: (Int) -> Unit,
) {
    val lastPage = (totalPages - 1).coerceAtLeast(0)
    var pendingFraction by remember(totalPages) { mutableStateOf<Float?>(null) }
    val fraction = pendingFraction ?: if (lastPage > 0) currentPage.toFloat() / lastPage else 0f
    val page = (fraction * lastPage).roundToInt().coerceIn(0, lastPage)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp),
    ) {
        ComicProgressLabel(
            title = chapterTitle,
            suffix = if (totalPages > 0) " · Trang ${page + 1}/$totalPages" else "",
            color = MiuixTheme.colorScheme.onSurface,
        )
        Slider(
            value = fraction,
            onValueChange = { pendingFraction = it },
            onValueChangeFinished = {
                pendingFraction?.let { onSeekPage((it * lastPage).roundToInt()) }
                pendingFraction = null
            },
            enabled = lastPage > 0,
            height = 22.dp,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun ComicReaderSettingsSheet(
    ui: UiState,
    vm: PlayerViewModel,
    onDismiss: () -> Unit,
) {
    val autoBrightness = ui.comicBrightness < 0f
    ReaderBottomSheet(scrollBody = true,
        show = true,
        onDismissRequest = onDismiss,
        title = "Cài đặt đọc truyện tranh",
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .then(com.novel.book.app.presentation.LocalSheetScroll.current ?: Modifier.verticalScroll(rememberScrollState()))
                .padding(bottom = 16.dp),
        ) {
            SmallTitle(text = "Chế độ đọc")
            Card(modifier = Modifier.fillMaxWidth()) {
                Column {
                    ReaderDropdownPreference(
                        title = "Kiểu lật trang",
                        items = ComicReadingMode.entries.map { it.label },
                        selectedIndex = ui.comicReadingMode.ordinal,
                        onSelectedIndexChange = { vm.setComicReadingMode(ComicReadingMode.entries[it]) },
                    )
                    ReaderDropdownPreference(
                        title = "Tỷ lệ ảnh",
                        items = ComicImageScaleMode.entries.map { it.label },
                        selectedIndex = ui.comicScaleMode.ordinal,
                        onSelectedIndexChange = { vm.setComicScaleMode(ComicImageScaleMode.entries[it]) },
                    )
                }
            }

            if (ui.comicReadingMode == ComicReadingMode.WEBTOON) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column {
                        PreciseSliderPreference(
                            title = "Khoảng cách giữa các trang",
                            valueText = { "${it.roundToInt()} dp" },
                            value = ui.comicImageSpacingDp.toFloat(),
                            valueRange = 0f..24f,
                            defaultValue = 0f,
                            inputUnit = "dp",
                            onValueChange = { vm.setComicImageSpacingDp(it.roundToInt()) },
                        )
                        PreciseSliderPreference(
                            title = "Tốc độ cuộn tự động",
                            valueText = { String.format(Locale.US, "%.1fx", it) },
                            value = ui.comicAutoScrollSpeed.coerceIn(0.4f, 3f),
                            valueRange = 0.4f..3f,
                            defaultValue = 1f,
                            decimalPlaces = 2,
                            inputUnit = "×",
                            onValueChange = vm::setComicAutoScrollSpeed,
                        )
                    }
                }
            }

            SmallTitle(text = "Hiển thị & Màn hình")
            Card(modifier = Modifier.fillMaxWidth()) {
                Column {
                    SwitchPreference(
                        title = "Ẩn thanh trạng thái",
                        summary = "Ẩn giờ, pin và sóng khi đọc truyện tranh",
                        checked = ui.comicHideStatusBar,
                        onCheckedChange = vm::setComicHideStatusBar,
                    )
                    SwitchPreference(
                        title = "Độ sáng tự động theo hệ thống",
                        checked = autoBrightness,
                        onCheckedChange = { useAuto ->
                            vm.setComicBrightness(if (useAuto) -1f else 0.7f)
                        },
                    )
                    if (!autoBrightness) {
                        PreciseSliderPreference(
                            title = "Độ sáng trình đọc",
                            valueText = { "${it.roundToInt()}%" },
                            value = (ui.comicBrightness * 100f).coerceIn(5f, 100f),
                            valueRange = 5f..100f,
                            defaultValue = 70f,
                            inputUnit = "%",
                            defaultText = "Theo hệ thống",
                            onReset = { vm.setComicBrightness(-1f) },
                            onValueChange = { vm.setComicBrightness(it / 100f) },
                        )
                    }
                    SwitchPreference(
                        title = "Giảm sáng ảnh chế độ tối",
                        summary = "Làm dịu ảnh trắng sáng khi đọc ban đêm",
                        checked = ui.comicDimNightImages,
                        onCheckedChange = vm::setComicDimNightImages,
                    )
                    SwitchPreference(
                        title = "Chạm đúp để phóng to",
                        checked = ui.comicDoubleTapZoom,
                        onCheckedChange = vm::setComicDoubleTapZoom,
                    )
                    SwitchPreference(
                        title = "Hiển thị thanh tiến độ nhỏ",
                        summary = "Hiện số chương, số trang và giờ ở góc màn hình",
                        checked = ui.comicShowProgress,
                        onCheckedChange = vm::setComicShowProgress,
                    )
                    SwitchPreference(
                        title = "Luôn bật màn hình khi đọc",
                        checked = ui.comicKeepScreenOn,
                        onCheckedChange = vm::setComicKeepScreenOn,
                    )
                }
            }

            SmallTitle(text = "Định hướng màn hình")
            Card(modifier = Modifier.fillMaxWidth()) {
                ReaderDropdownPreference(
                    title = "Hướng màn hình",
                    items = ComicScreenOrientation.entries.map { it.label },
                    selectedIndex = ui.comicOrientation.ordinal,
                    onSelectedIndexChange = { vm.setComicOrientation(ComicScreenOrientation.entries[it]) },
                )
            }
        }
    }
}

@Composable
private fun ComicLoadingState(
    chapterTitle: String,
    isDark: Boolean,
) {
    val textColor = if (isDark) Color.White.copy(alpha = 0.88f) else MiuixTheme.colorScheme.onSurface
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.fillMaxSize(),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.padding(24.dp),
        ) {
            CircularProgressIndicator(size = 34.dp)
            Text(
                text = "Đang tải $chapterTitle...",
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = MiuixTheme.textStyles.body1,
                color = textColor,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun ComicErrorState(
    errorMessage: String,
    onRetry: () -> Unit,
    onOpenChapters: () -> Unit,
    onBack: () -> Unit,
) {
    val cs = MiuixTheme.colorScheme
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
    ) {
        Card(modifier = Modifier.widthIn(max = 360.dp)) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
            ) {
                Icon(
                    imageVector = ReaderIcons.Photos,
                    contentDescription = null,
                    tint = cs.onSurfaceVariantSummary,
                    modifier = Modifier.size(32.dp),
                )
                Text(
                    text = "Không tải được chương truyện tranh",
                    style = MiuixTheme.textStyles.title4,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = errorMessage,
                    style = MiuixTheme.textStyles.body2,
                    color = cs.onSurfaceVariantSummary,
                    textAlign = TextAlign.Center,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    TextButton(
                        text = "Quay lại",
                        onClick = onBack,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        text = "Mục lục",
                        onClick = onOpenChapters,
                        modifier = Modifier.weight(1f),
                    )
                }
                TextButton(
                    text = "Thử lại",
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    onClick = onRetry,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}


@Composable
private fun ComicExternalReaderState(
    chapterTitle: String,
    onOpenReader: () -> Unit,
    onOpenChapters: () -> Unit,
    onBack: () -> Unit,
) {
    val cs = MiuixTheme.colorScheme
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
    ) {
        Card(modifier = Modifier.widthIn(max = 360.dp)) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
            ) {
                Icon(
                    imageVector = ReaderIcons.Photos,
                    contentDescription = null,
                    tint = cs.onSurfaceVariantSummary,
                    modifier = Modifier.size(32.dp),
                )
                Text(
                    text = chapterTitle.ifBlank { "Chương truyện" },
                    style = MiuixTheme.textStyles.title4,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "Nguồn này chỉ cho đọc bằng trình đọc chính thức của trang. Chương đã được mở trong trình duyệt của ứng dụng.",
                    style = MiuixTheme.textStyles.body2,
                    color = cs.onSurfaceVariantSummary,
                    textAlign = TextAlign.Center,
                )
                TextButton(
                    text = "Mở trình đọc chính thức",
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    onClick = onOpenReader,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    TextButton(
                        text = "Quay lại",
                        onClick = onBack,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        text = "Mục lục",
                        onClick = onOpenChapters,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}
