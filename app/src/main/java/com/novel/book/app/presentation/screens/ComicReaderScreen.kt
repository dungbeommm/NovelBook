package com.novel.book.app.presentation.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.novel.book.app.model.ComicImageScaleMode
import com.novel.book.app.model.ComicReadingMode
import com.novel.book.app.model.ComicScreenOrientation
import com.novel.book.app.model.Story
import com.novel.book.app.presentation.PlayerViewModel
import com.novel.book.app.presentation.ReaderBottomSheet
import com.novel.book.app.presentation.UiState
import com.novel.book.app.presentation.components.ReaderIcons
import com.novel.book.app.presentation.openStoryDetail
import java.net.URI
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.preference.SliderPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.roundToInt

private const val COMIC_MOBILE_USER_AGENT =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun deriveReferer(chapterUrl: String?, storyUrl: String?): String? {
    val candidate = chapterUrl?.takeIf { it.startsWith("http", ignoreCase = true) }
        ?: storyUrl?.takeIf { it.startsWith("http", ignoreCase = true) }
        ?: return null
    return runCatching {
        val uri = URI(candidate)
        val scheme = uri.scheme ?: return@runCatching candidate
        val host = uri.host ?: return@runCatching candidate
        "$scheme://$host/"
    }.getOrDefault(candidate)
}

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
        deriveReferer(story.chapterUrl, story.storyUrl)
    }

    var hudVisible by remember(story.id, story.chapterUrl) { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var autoScrollActive by remember(story.chapterUrl) { mutableStateOf(false) }
    var autoScrollPaused by remember(story.chapterUrl) { mutableStateOf(false) }
    var reloadAllNonce by remember(story.chapterUrl) { mutableIntStateOf(0) }
    var clockText by remember { mutableStateOf("") }

    // Live clock for the unobtrusive bottom reading status pill.
    LaunchedEffect(Unit) {
        val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        while (isActive) {
            clockText = fmt.format(Date())
            delay(30_000L)
        }
    }

    // Keep screen awake while reading comics.
    DisposableEffect(activity, ui.comicKeepScreenOn) {
        val window = activity?.window
        if (window != null && ui.comicKeepScreenOn) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            if (window != null && ui.comicKeepScreenOn) {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    }

    // Apply custom screen brightness and restore system brightness on exit.
    DisposableEffect(activity, ui.comicBrightness) {
        val window = activity?.window
        val previous = window?.attributes?.screenBrightness ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        if (window != null) {
            val lp = window.attributes
            lp.screenBrightness = if (ui.comicBrightness in 0.05f..1.0f) {
                ui.comicBrightness
            } else {
                WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            }
            window.attributes = lp
        }
        onDispose {
            if (window != null) {
                val lp = window.attributes
                lp.screenBrightness = previous
                window.attributes = lp
            }
        }
    }

    // Apply screen orientation preference and restore on exit.
    DisposableEffect(activity, ui.comicOrientation) {
        val previousOrientation = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        if (activity != null) {
            activity.requestedOrientation = when (ui.comicOrientation) {
                ComicScreenOrientation.AUTO -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                ComicScreenOrientation.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                ComicScreenOrientation.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            }
        }
        onDispose {
            if (activity != null && ui.comicOrientation != ComicScreenOrientation.AUTO) {
                activity.requestedOrientation = previousOrientation
            }
        }
    }

    // Stop auto-scroll if user switches out of Webtoon mode.
    LaunchedEffect(ui.comicReadingMode) {
        if (ui.comicReadingMode != ComicReadingMode.WEBTOON) {
            autoScrollActive = false
            autoScrollPaused = false
        }
    }

    // Shared scroll/pager state synced with vm.setComicPageIndex.
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = currentPage)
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

    // Smooth auto-scroll loop for Webtoon mode.
    LaunchedEffect(
        autoScrollActive,
        autoScrollPaused,
        ui.comicAutoScrollSpeed,
        ui.comicReadingMode,
        hudVisible,
        showSettings,
        totalPages,
    ) {
        if (!autoScrollActive || autoScrollPaused || ui.comicReadingMode != ComicReadingMode.WEBTOON ||
            hudVisible || showSettings || totalPages <= 0
        ) {
            return@LaunchedEffect
        }
        while (isActive && autoScrollActive && !autoScrollPaused) {
            if (!listState.isScrollInProgress) {
                val deltaPx = (ui.comicAutoScrollSpeed.coerceIn(0.4f, 3.0f) * 2.6f)
                val consumed = listState.scrollBy(deltaPx)
                if (consumed < 0.1f && !listState.canScrollForward) {
                    autoScrollActive = false
                    break
                }
            }
            delay(16L)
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

    val readerBg = if (isDark) Color(0xFF0A0A0C) else Color(0xFFF3F4F6)
    val dimOverlayAlpha = if (isDark && ui.comicDimNightImages) 0.28f else 0f

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(readerBg),
    ) {
        when {
            ui.isBuffering && images.isEmpty() -> {
                ComicLoadingState(
                    chapterTitle = ui.chapterTitle.ifBlank { "Chương ${ui.chapterNumber}" },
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
                    story = story,
                    ui = ui,
                    referer = referer,
                    reloadAllNonce = reloadAllNonce,
                    dimOverlayAlpha = dimOverlayAlpha,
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

        // Subtle floating status pill when HUD is hidden.
        AnimatedVisibility(
            visible = !hudVisible && ui.comicShowProgress && totalPages > 0,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color.Black.copy(alpha = 0.62f),
            ) {
                Text(
                    text = buildString {
                        append("Ch. ${ui.chapterNumber}")
                        append(" · ${currentPage + 1}/$totalPages")
                        if (clockText.isNotBlank()) append(" · $clockText")
                    },
                    color = Color.White.copy(alpha = 0.92f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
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
                .navigationBarsPadding()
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
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            ComicTopHudBar(
                story = story,
                chapterNumber = ui.chapterNumber,
                chapterTitle = ui.chapterTitle,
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
                onSeekPage = jumpToPage,
                onPrevChapter = { vm.prevChapter() },
                onNextChapter = { vm.nextChapter() },
                onOpenChapters = {
                    hudVisible = false
                    vm.openSheet("chapters")
                },
                onCycleReadingMode = {
                    val modes = ComicReadingMode.entries
                    val next = modes[(modes.indexOf(ui.comicReadingMode) + 1) % modes.size]
                    vm.setComicReadingMode(next)
                },
                onToggleAutoScrollOrScale = {
                    if (ui.comicReadingMode == ComicReadingMode.WEBTOON) {
                        autoScrollActive = !autoScrollActive
                        autoScrollPaused = false
                        if (autoScrollActive) hudVisible = false
                    } else {
                        val scales = ComicImageScaleMode.entries
                        val next = scales[(scales.indexOf(ui.comicScaleMode) + 1) % scales.size]
                        vm.setComicScaleMode(next)
                    }
                },
                onToggleDimNight = { vm.setComicDimNightImages(!ui.comicDimNightImages) },
                onOpenSettings = {
                    hudVisible = false
                    showSettings = true
                },
            )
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

@Composable
private fun WebtoonViewport(
    images: List<String>,
    listState: androidx.compose.foundation.lazy.LazyListState,
    story: Story,
    ui: UiState,
    referer: String?,
    reloadAllNonce: Int,
    dimOverlayAlpha: Float,
    onToggleHud: () -> Unit,
    onPrevChapter: () -> Unit,
    onNextChapter: () -> Unit,
    onReloadChapter: () -> Unit,
) {
    var zoom by remember(story.chapterUrl) { mutableFloatStateOf(1f) }
    var panOffset by remember(story.chapterUrl) { mutableStateOf(Offset.Zero) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { viewportSize = it }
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
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            itemsIndexed(
                items = images,
                key = { idx, url -> "$idx:$url" },
            ) { index, imageUrl ->
                ComicImagePage(
                    imageUrl = imageUrl,
                    pageIndex = index,
                    totalPages = images.size,
                    referer = referer,
                    scaleMode = ui.comicScaleMode,
                    isWebtoon = true,
                    reloadAllNonce = reloadAllNonce,
                    dimOverlayAlpha = dimOverlayAlpha,
                )
            }

            item(key = "chapter_end_footer") {
                ComicChapterEndCard(
                    story = story,
                    chapterNumber = ui.chapterNumber,
                    chapterTitle = ui.chapterTitle,
                    hasPrev = !story.prevUrl.isNullOrBlank() || ui.chapterNumber > 1,
                    hasNext = !story.nextUrl.isNullOrBlank() || (story.totalChapters > 0 && ui.chapterNumber < story.totalChapters),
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
    images: List<String>,
    pagerState: androidx.compose.foundation.pager.PagerState,
    isRtl: Boolean,
    scaleMode: ComicImageScaleMode,
    doubleTapZoom: Boolean,
    referer: String?,
    reloadAllNonce: Int,
    dimOverlayAlpha: Float,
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
                imageUrl = images[page],
                pageIndex = page,
                totalPages = images.size,
                referer = referer,
                scaleMode = scaleMode,
                isWebtoon = false,
                reloadAllNonce = reloadAllNonce,
                dimOverlayAlpha = dimOverlayAlpha,
            )
        }
    }
}

@Composable
private fun ComicImagePage(
    imageUrl: String,
    pageIndex: Int,
    totalPages: Int,
    referer: String?,
    scaleMode: ComicImageScaleMode,
    isWebtoon: Boolean,
    reloadAllNonce: Int,
    dimOverlayAlpha: Float,
) {
    val context = LocalContext.current
    val cs = MiuixTheme.colorScheme
    var retryNonce by remember(imageUrl, reloadAllNonce) { mutableIntStateOf(0) }

    val request = remember(imageUrl, referer, reloadAllNonce, retryNonce) {
        ImageRequest.Builder(context)
            .data(imageUrl)
            .apply {
                addHeader("User-Agent", COMIC_MOBILE_USER_AGENT)
                if (!referer.isNullOrBlank()) {
                    addHeader("Referer", referer)
                }
                setParameter("retry_nonce", "${reloadAllNonce}_$retryNonce", memoryCacheKey = null)
            }
            .crossfade(180)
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
        SubcomposeAsyncImage(
            model = request,
            contentDescription = "Trang ${pageIndex + 1}/$totalPages",
            contentScale = contentScale,
            modifier = imageModifier,
            loading = {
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
            },
            error = {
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
                            TextButton(
                                text = "Thử lại",
                                onClick = { retryNonce++ },
                            )
                        }
                    }
                }
            },
        )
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
    chapterNumber: Int,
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
                text = "Hết ${chapterTitle.ifBlank { "Chương $chapterNumber" }}",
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
            Text(
                text = "Tải lại chương",
                style = MiuixTheme.textStyles.body2,
                color = cs.primary,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onReloadChapter)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
private fun ComicTopHudBar(
    story: Story,
    chapterNumber: Int,
    chapterTitle: String,
    onBack: () -> Unit,
    onReload: () -> Unit,
    onOpenDetail: () -> Unit,
) {
    val cs = MiuixTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(
                        cs.surface.copy(alpha = 0.96f),
                        cs.surface.copy(alpha = 0.88f),
                    ),
                ),
            )
            .statusBarsPadding()
            .padding(horizontal = 8.dp, vertical = 8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            IconButton(onClick = onBack) {
                Icon(ReaderIcons.Back, contentDescription = "Quay lại", tint = cs.onSurface)
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 6.dp),
            ) {
                Text(
                    text = story.title.ifBlank { "Truyện tranh" },
                    style = MiuixTheme.textStyles.title4,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = chapterTitle.ifBlank { "Chương $chapterNumber" },
                    style = MiuixTheme.textStyles.body2,
                    color = cs.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onReload) {
                Icon(ReaderIcons.Refresh, contentDescription = "Tải lại chương", tint = cs.onSurface)
            }
            IconButton(onClick = onOpenDetail) {
                Icon(ReaderIcons.Info, contentDescription = "Thông tin truyện", tint = cs.onSurface)
            }
        }
    }
}

@Composable
private fun ComicBottomHudDock(
    ui: UiState,
    currentPage: Int,
    totalPages: Int,
    autoScrollActive: Boolean,
    onSeekPage: (Int) -> Unit,
    onPrevChapter: () -> Unit,
    onNextChapter: () -> Unit,
    onOpenChapters: () -> Unit,
    onCycleReadingMode: () -> Unit,
    onToggleAutoScrollOrScale: () -> Unit,
    onToggleDimNight: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val cs = MiuixTheme.colorScheme
    Surface(
        color = cs.surface.copy(alpha = 0.95f),
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Chapter skip + page scrubber row.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                IconButton(onClick = onPrevChapter, modifier = Modifier.size(38.dp)) {
                    Icon(ReaderIcons.JumpPrevious, contentDescription = "Chương trước", tint = cs.onSurface)
                }
                ComicPageScrubber(
                    currentPage = currentPage,
                    totalPages = totalPages,
                    onSeekPage = onSeekPage,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onNextChapter, modifier = Modifier.size(38.dp)) {
                    Icon(ReaderIcons.JumpNext, contentDescription = "Chương sau", tint = cs.onSurface)
                }
            }

            // Bottom quick actions.
            Row(
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                ComicHudActionItem(
                    icon = ReaderIcons.ListView,
                    label = "Mục lục",
                    active = false,
                    onClick = onOpenChapters,
                )
                ComicHudActionItem(
                    icon = ReaderIcons.Read,
                    label = ui.comicReadingMode.label,
                    active = false,
                    onClick = onCycleReadingMode,
                )
                ComicHudActionItem(
                    icon = if (ui.comicReadingMode == ComicReadingMode.WEBTOON) {
                        if (autoScrollActive) ReaderIcons.Pause else ReaderIcons.Play
                    } else {
                        ReaderIcons.Photos
                    },
                    label = if (ui.comicReadingMode == ComicReadingMode.WEBTOON) {
                        if (autoScrollActive) "Đang cuộn" else "Cuộn tự động"
                    } else {
                        ui.comicScaleMode.label
                    },
                    active = autoScrollActive && ui.comicReadingMode == ComicReadingMode.WEBTOON,
                    onClick = onToggleAutoScrollOrScale,
                )
                ComicHudActionItem(
                    icon = ReaderIcons.Theme,
                    label = "Giảm sáng",
                    active = ui.comicDimNightImages,
                    onClick = onToggleDimNight,
                )
                ComicHudActionItem(
                    icon = ReaderIcons.Tune,
                    label = "Cài đặt",
                    active = false,
                    onClick = onOpenSettings,
                )
            }
        }
    }
}

@Composable
private fun ComicPageScrubber(
    currentPage: Int,
    totalPages: Int,
    onSeekPage: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MiuixTheme.colorScheme
    val maxIndex = (totalPages - 1).coerceAtLeast(1)
    var dragFraction by remember(currentPage, totalPages) {
        mutableFloatStateOf(if (totalPages <= 1) 1f else currentPage.toFloat() / maxIndex.toFloat())
    }
    var dragging by remember { mutableStateOf(false) }

    val displayFraction = if (dragging) {
        dragFraction
    } else if (totalPages <= 1) {
        1f
    } else {
        (currentPage.toFloat() / maxIndex.toFloat()).coerceIn(0f, 1f)
    }
    val displayPage = if (totalPages <= 0) 0 else (displayFraction * maxIndex).roundToInt().coerceIn(0, totalPages - 1) + 1

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier,
    ) {
        Text(
            text = if (totalPages > 0) "Trang $displayPage / $totalPages" else "0 / 0",
            style = MiuixTheme.textStyles.footnote1,
            color = cs.onSurfaceVariantSummary,
            fontWeight = FontWeight.Medium,
        )
        Spacer(Modifier.height(4.dp))
        BoxWithConstraints(
            contentAlignment = Alignment.CenterStart,
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp)
                .pointerInput(totalPages) {
                    if (totalPages <= 1) return@pointerInput
                    detectTapGestures { offset ->
                        val frac = (offset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                        dragFraction = frac
                        onSeekPage((frac * maxIndex).roundToInt())
                    }
                }
                .pointerInput(totalPages) {
                    if (totalPages <= 1) return@pointerInput
                    detectDragGestures(
                        onDragStart = { offset ->
                            dragging = true
                            dragFraction = (offset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                        },
                        onDragEnd = {
                            dragging = false
                            onSeekPage((dragFraction * maxIndex).roundToInt())
                        },
                        onDragCancel = { dragging = false },
                        onDrag = { change, _ ->
                            change.consume()
                            val frac = (change.position.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                            dragFraction = frac
                        },
                    )
                },
        ) {
            val trackHeight = 6.dp
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(trackHeight)
                    .clip(CircleShape)
                    .background(cs.onSurface.copy(alpha = 0.14f)),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(displayFraction.coerceIn(0.02f, 1f))
                    .height(trackHeight)
                    .clip(CircleShape)
                    .background(cs.primary),
            )
            val thumbSize = 16.dp
            val travelWidth = (maxWidth - thumbSize).coerceAtLeast(0.dp)
            Box(
                modifier = Modifier
                    .padding(start = travelWidth * displayFraction)
                    .size(thumbSize)
                    .clip(CircleShape)
                    .background(cs.primary)
                    .border(2.dp, cs.surface, CircleShape),
            )
        }
    }
}

@Composable
private fun ComicHudActionItem(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    val cs = MiuixTheme.colorScheme
    val tint = if (active) cs.primary else cs.onSurface
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(21.dp),
        )
        Text(
            text = label,
            fontSize = 11.sp,
            color = if (active) cs.primary else cs.onSurfaceVariantSummary,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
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
    ReaderBottomSheet(
        show = true,
        onDismissRequest = onDismiss,
        title = "Cài đặt đọc truyện tranh",
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 16.dp),
        ) {
            SmallTitle(text = "Chế độ đọc")
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(12.dp),
                ) {
                    ComicOptionPillRow(
                        options = ComicReadingMode.entries.map { it to it.label },
                        selected = ui.comicReadingMode,
                        onSelect = vm::setComicReadingMode,
                    )
                    ComicOptionPillRow(
                        options = ComicImageScaleMode.entries.map { it to it.label },
                        selected = ui.comicScaleMode,
                        onSelect = vm::setComicScaleMode,
                    )
                }
            }

            if (ui.comicReadingMode == ComicReadingMode.WEBTOON) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column {
                        SliderPreference(
                            title = "Khoảng cách giữa các trang",
                            valueText = "${ui.comicImageSpacingDp} dp",
                            value = ui.comicImageSpacingDp / 24f,
                            onValueChange = { vm.setComicImageSpacingDp((it * 24f).roundToInt()) },
                        )
                        SliderPreference(
                            title = "Tốc độ cuộn tự động",
                            valueText = String.format(Locale.US, "%.1fx", ui.comicAutoScrollSpeed),
                            value = ((ui.comicAutoScrollSpeed - 0.4f) / 2.6f).coerceIn(0f, 1f),
                            onValueChange = { vm.setComicAutoScrollSpeed(0.4f + it * 2.6f) },
                        )
                    }
                }
            }

            SmallTitle(text = "Hiển thị & Màn hình")
            Card(modifier = Modifier.fillMaxWidth()) {
                Column {
                    SwitchPreference(
                        title = "Độ sáng tự động theo hệ thống",
                        checked = autoBrightness,
                        onCheckedChange = { useAuto ->
                            vm.setComicBrightness(if (useAuto) -1f else 0.7f)
                        },
                    )
                    if (!autoBrightness) {
                        val manualFrac = ((ui.comicBrightness - 0.05f) / 0.95f).coerceIn(0f, 1f)
                        SliderPreference(
                            title = "Độ sáng trình đọc",
                            valueText = "${(ui.comicBrightness * 100f).roundToInt()}%",
                            value = manualFrac,
                            onValueChange = { vm.setComicBrightness(0.05f + it * 0.95f) },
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
                Box(modifier = Modifier.padding(12.dp)) {
                    ComicOptionPillRow(
                        options = ComicScreenOrientation.entries.map { it to it.label },
                        selected = ui.comicOrientation,
                        onSelect = vm::setComicOrientation,
                    )
                }
            }
        }
    }
}

@Composable
private fun <T> ComicOptionPillRow(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
) {
    val cs = MiuixTheme.colorScheme
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        options.forEach { (value, label) ->
            val isSelected = value == selected
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (isSelected) cs.primary.copy(alpha = 0.16f)
                        else cs.surfaceVariant.copy(alpha = 0.5f),
                    )
                    .border(
                        width = 1.dp,
                        color = if (isSelected) cs.primary else Color.Transparent,
                        shape = RoundedCornerShape(12.dp),
                    )
                    .clickable { onSelect(value) }
                    .padding(horizontal = 8.dp, vertical = 10.dp),
            ) {
                Text(
                    text = label,
                    style = MiuixTheme.textStyles.body2,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (isSelected) cs.primary else cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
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
