package com.novel.book.app.presentation

import com.novel.book.app.presentation.melox.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.sp
import com.novel.book.app.R
import com.novel.book.app.presentation.screens.HyperProgressBar
import com.novel.book.app.presentation.screens.pullDownPlayer
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.tween
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.LocalLayoutDirection
import com.novel.book.app.presentation.theme.PlayerFlowTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.offset
import kotlin.math.roundToInt
import androidx.media3.common.Player
import com.novel.book.app.presentation.components.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Translate
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal fun parseLrc(raw: String): List<Pair<Long, String>> {
    val time = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")
    return raw.lineSequence().flatMap { line ->
        val words = line.substringAfterLast(']').trim()
        time.findAll(line).map { match ->
            val (m,s,f) = match.destructured
            (m.toLong()*60000 + s.toLong()*1000 + f.padEnd(3,'0').toLong()) to words
        }
    }.filter { it.second.isNotEmpty() }.sortedBy { it.first }.toList()
}

internal fun musicTime(ms: Long): String {
    val seconds = ms.coerceAtLeast(0L) / 1000
    val minutes = seconds / 60
    val prefix = if (minutes < 60) minutes.toString()
        else "${minutes / 60}:" + (minutes % 60).toString().padStart(2, '0')
    return prefix + ":" + (seconds % 60).toString().padStart(2, '0')
}

private fun lyricOffset(raw: String): Long = Regex("""\[offset:([+-]?\d+)]""", RegexOption.IGNORE_CASE)
    .find(raw)?.groupValues?.get(1)?.toLongOrNull()?.coerceIn(-600_000, 600_000) ?: 0L

internal fun parseMusicLyrics(raw: String, annotations: MusicLyricAnnotations? = null): List<Pair<Long, String>> {
    if (raw.trimStart().startsWith("<") && raw.contains("<tt")) return parseTtml(raw, annotations)
    val lrc = parseLrc(raw)
    if (lrc.isNotEmpty()) {
        val offset = lyricOffset(raw)
        return lrc.map { (time, line) -> (time - offset).coerceAtLeast(0) to line }
    }
    val cue = Regex("""(?m)^\s*(?:(\d+):)?(\d{2}):(\d{2})[.,](\d{3})\s+-->[^\r\n]*""")
    val subtitles = raw.replace("\r\n", "\n").split(Regex("""\n[ \t]*\n""")).mapNotNull { block ->
        val match = cue.find(block) ?: return@mapNotNull null
        val (hour, minute, second, millis) = match.destructured
        val time = (hour.toLongOrNull() ?: 0) * 3_600_000 + minute.toLong() * 60_000 +
            second.toLong() * 1000 + millis.toLong()
        val line = block.substring(match.range.last + 1).replace(Regex("<[^>]+>"), "").trim()
        line.takeIf(String::isNotBlank)?.let { time to it }
    }.sortedBy { it.first }
    return subtitles.ifEmpty { raw.lineSequence().map(String::trim).filter(String::isNotBlank).map { -1L to it }.toList() }
}

@Composable
internal fun MusicPlayer(music: LocalMusic, ui: UiState, loaded: LoadedMusicArt?, dark: Boolean?, sheetDark: Boolean?) {
    val song = music.current ?: return
    val reveal = music.reveal
    var viewport by remember { mutableStateOf<Rect?>(null) }
    val host = viewport
    val panel = rememberPlayerPanel(host, reveal, music.expanded, ui)
    Box(Modifier.fillMaxSize().onGloballyPositioned { viewport = it.readerBounds() }) {
        if (!panel.visible && (!reveal.motion.prepared || reveal.motion.layer == null)) return@Box
        CompositionLocalProvider(LocalPlayerReveal provides reveal) {
            val panelDark = panel.stableDark(dark, reveal, music.expanded)
            PlayerFlowTheme(ui.colorMode, panelDark) {
                MusicContent(song, music, ui, panel, host, loaded, panelDark ?: true)
            }
        }
    }
    if (music.expanded && music.pane.isNotEmpty()) PlayerFlowTheme(ui.colorMode, sheetDark) {
        MusicSheets(music)
    }
}

@Composable
private fun MusicContent(song: Song, music: LocalMusic, ui: UiState, panel: PlayerPanelState, host: Rect?, loaded: LoadedMusicArt?, dark: Boolean) {
    val colors = MiuixTheme.colorScheme
    val scope = rememberCoroutineScope()
    val pager = rememberPagerState { 2 }
    val reveal = music.reveal
    val artwork = loaded?.bitmap
    val look = music.appearance
    val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    val lifecycle by owner.lifecycle.currentStateFlow.collectAsState()
    val foreground = music.expanded && lifecycle.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)
    val view = androidx.compose.ui.platform.LocalView.current
    if (foreground && music.optionEnabled("awake")) DisposableEffect(view) {
        val previous = view.keepScreenOn
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = previous }
    }
    val immersive = look.cover == MusicCover.IMMERSIVE
    val density = androidx.compose.ui.platform.LocalDensity.current
    val safe = WindowInsets.safeDrawing.asPaddingValues()
    val direction = LocalLayoutDirection.current
    val top = safe.calculateTopPadding()
    val bottom = safe.calculateBottomPadding()
    val start = safe.calculateStartPadding(direction)
    val end = safe.calculateEndPadding(direction)
    val layout = with(density) {
        playerLayout((host?.width ?: 0f).toDp() - start - end, (host?.height ?: 0f).toDp() - top - bottom)
    }
    val portrait = layout == PlayerLayout.PORTRAIT
    var slot by remember(layout) { mutableStateOf<Rect?>(null) }
    var thumbnail by remember(layout) { mutableStateOf<Rect?>(null) }
    val morph = (panel.morphing || !panel.visible) && host != null
    val lyricProgress = { if (portrait) (pager.currentPage + pager.currentPageOffsetFraction).coerceIn(0f, 1f) else 0f }
    val forcedDark = dark.takeUnless { look.immersive == com.novel.book.app.model.DynamicFlowColorMode.ADAPTIVE }
    val backdrops = rememberImmersiveArtworkBackdrops(dark, forcedDark, look.immersiveRectangular)
    LaunchedEffect(immersive, artwork, backdrops) {
        if (immersive && artwork != null) backdrops.prepare(artwork)
    }
    val blend = rememberArtworkBlend(artwork, ui.smoothAnimations, contentKey = song.id,
        transitionDirection = music.transitionDirection, flipAnimationEnabled = look.flip && !immersive,
        targetReady = loaded?.mediaId == song.id &&
            (!immersive || artwork == null || backdrops.preparedPalette(artwork) != null))
    val art = MusicArt(blend, look.cover == MusicCover.CIRCLE)
    val image = blend.currentBitmap
    val cover = slot?.takeUnless { it.isEmpty }?.let { bounds ->
        val side = minOf(bounds.width, bounds.height)
        val square = Rect(bounds.center.x - side/2, bounds.center.y - side/2,
            bounds.center.x + side/2, bounds.center.y + side/2)
        if (look.cover == MusicCover.NORMAL && look.rectangular && image != null)
            fittedArtworkRect(square, image.width, image.height) else square
    }
    val useImmersive = immersive && image != null && host != null && cover != null
    val lyricTarget = portrait && pager.currentPage == 1 && thumbnail != null
    val showCover = morph && reveal.dockCover != null && cover != null && (!useImmersive || lyricTarget)
    var immersiveThumbnail: Rect? = null
    PlayerSheetContentOverlay(reveal, panel, host, morph && reveal.dockCover != null && (!useImmersive || lyricTarget), useImmersive && !showCover, song.id) {
        val recording = LocalSheetRecording.current
        Spacer(Modifier.matchParentSize().pointerInput(Unit) { detectTapGestures {} })
        val background = Modifier.fillMaxSize().recordSheet(SheetPart.BACKGROUND)
        if (!useImmersive) {
            PlayerBackdrop(artwork, music.musicBackdropStyle, ui.smoothAnimations, panel.visible && music.playing,
                modifier = background)
        } else {
            val bounds = slot?.translate(-host.topLeft) ?: Rect.Zero
            val viewport = Rect(androidx.compose.ui.geometry.Offset.Zero, host.size)
            // Wide mode keeps NovelBook's header above the artwork. Constrain the Melox
            // mask to its measured slot so the sharp image never covers text or controls.
            val frame = immersiveArtworkFrame(if (portrait) viewport else bounds, bounds, layout)
            if (lyricTarget) {
                val actual = immersiveCoverBounds(frame, image.width, image.height, look.immersiveRectangular)
                immersiveThumbnail = immersiveLyricsArtworkFrame(actual, thumbnail!!.translate(-host.topLeft),
                    1f, look.immersiveRectangular).translate(host.topLeft)
            }
            val placement = rememberUpdatedState(ImmersiveCoverLayout(
                IntSize(host.width.roundToInt(), host.height.roundToInt()), frame, frame,
                immersiveRasterGeometry(host.size, frame, with(density) { 44.dp.toPx() }),
                if (portrait) thumbnail?.translate(-host.topLeft) ?: Rect.Zero else Rect.Zero,
            ))
            ImmersivePlayerArtwork(placement, blend, backdrops, lyricsVisibility = lyricProgress,
                showBackdrop = true, showArtwork = { !showCover }, modifier = background)
        }
        fun page(index: Int) {
            if (!portrait) pager.requestScrollToPage(index)
            else scope.launch { if (ui.smoothAnimations) pager.animateScrollToPage(index) else pager.scrollToPage(index) }
        }
        BackHandler(music.expanded && music.pane.isEmpty() && !music.queueVisible && music.actionSong == null) {
            if (layout != PlayerLayout.WIDE_TWO_PANE && pager.currentPage == 1) page(0) else music.expanded = false
        }
        val header: @Composable (Float) -> Unit = { centerOffset ->
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                Spacer(Modifier.size(56.dp).onGloballyPositioned { thumbnail = recording?.rootBounds(it) ?: it.readerBounds() })
                val coverInset = with(density) { 68.dp.roundToPx() }
                @Composable
                fun titleModifier() = Modifier.fillMaxWidth().playerHeaderMarquee(ui.smoothAnimations) { width, text ->
                    if (portrait) playerLyricsHeaderTextOffset(width, text, coverInset, lyricProgress(), if (music.optionEnabled("left")) 0f else 1f)
                    else playerTextAlignmentOffset(0f, text, width, if (music.optionEnabled("left")) 0f else 1f, centerOffsetPx = centerOffset)
                }
                Column(Modifier.layout { child, bounds ->
                    val inset = (coverInset * lyricProgress()).roundToInt().coerceAtMost(bounds.maxWidth)
                    val content = child.measure(bounds.offset(horizontal = -inset))
                    layout(content.width + inset, content.height) { content.placeRelative(inset, 0) }
                }
                    .pointerInput(music) {
                        detectTapGestures(onTap = { music.expanded = false }, onDoubleTap = { music.toggle() },
                            onLongPress = { music.pane = LYRICS_SETTINGS })
                    }) {
                    Text(song.title, titleModifier(), style = MiuixTheme.textStyles.title3, maxLines = 1)
                    Text(song.artist, titleModifier(), style = MiuixTheme.textStyles.body2, maxLines = 1,
                        color = colors.onSurface.copy(alpha = .65f))
                }
            }
        }
        val artworkSlot = Modifier.onGloballyPositioned {
            val measured = recording?.rootBounds(it) ?: it.readerBounds()
            slot = if (portrait && host != null) measured.translate(
                androidx.compose.ui.geometry.Offset(host.center.x + with(density) {
                    (safe.calculateLeftPadding(direction) - safe.calculateRightPadding(direction)).toPx() / 2
                } - measured.center.x, 0f)) else measured
        }
        val portraitArtwork: @Composable (Modifier) -> Unit = { modifier ->
            BoxWithConstraints(modifier) {
                val width = maxWidth
                val height = maxHeight
                if (!music.showArtworkLyrics || compactLyricsDocument(music.lyricState, song.id) == null || (pager.currentPage != 0 && !pager.isScrollInProgress)) {
                    Spacer(Modifier.fillMaxSize().then(artworkSlot).readerPressClick(onClick = { page(1) }))
                } else key(song.id) {
                    val samples = music.lyricClock.collectAsState()
                    val controls by remember(samples) { derivedStateOf { samples.value.withoutPosition() } }
                    PortraitArtworkWithLyrics(
                        lyrics = music.lyricState, playback = controls, enabled = true,
                        lyricTextSizeSp = music.previewSize, active = music.expanded && pager.currentPage == 0,
                        showTranslation = music.translations, centerLyrics = music.lyricAlign == 2,
                        translationLanguage = LyricsTranslationLanguage.entries[music.option("language")], lyricAdvanceEnabled = music.advanceLyrics, animationMode = music.animationMode(ui.smoothAnimations),
                        lyricBlurEnabled = music.lyricBlur, lyricFontWeight = music.lyricWeight,
                        contentWidth = width, preferredArtworkSize = minOf(width, height), color = colors.onSurface,
                        modifier = Modifier.fillMaxSize(), playbackSample = { samples.value },
                        artworkContent = { available ->
                            Spacer(Modifier.fillMaxWidth().height(available).then(artworkSlot)
                                .readerPressClick(onClick = { page(1) }))
                        })
                }
            }
        }
        val controls: @Composable (Boolean) -> Unit = { compact ->
            MusicSeek(music, song, ui.smoothAnimations, panel.visible)
            MusicControls(music, ui, compact)
        }
        BoxWithConstraints(Modifier.fillMaxSize().recordSheet(SheetPart.CONTENT).then(spectrumModifier(SpectrumStyle.entries[music.option("spectrum").coerceIn(0, 2)],
            foreground && !com.novel.book.app.engine.RenderRecovery.restricted, music.playing, music.discontinuity,
            colors.onSurface, start, end, top + bottom, immersive)).pullDownPlayer(music.expanded && music.pane.isEmpty()) { music.expanded = false }
            .padding(start = start, end = end)
            .then(if (portrait) Modifier.padding(top = top, bottom = bottom) else Modifier), contentAlignment = Alignment.Center) {
            val compact = maxHeight < 546.dp
            when (layout) {
                PlayerLayout.COMPACT_LANDSCAPE -> CompactLandscapePlayerLayout(
                    pagerState = pager, lyricsPagingEnabled = true,
                    // NovelBook hides controls on the lyrics page only. Cover style never hides the header.
                    immersiveMode = false, chromeVerticalInset = maxOf(top, bottom), modifier = Modifier.fillMaxSize(),
                    artworkContent = { size ->
                        Spacer(Modifier.size(size).then(artworkSlot)
                            .readerPressClick(onClick = { page(1 - pager.currentPage) }))
                    },
                    headerContent = { width, center -> Box(Modifier.width(width)) { header(center) } },
                    lyricsToggleContent = { showing, enabled, toggle ->
                        if (enabled) ReaderIconButton(onClick = toggle) {
                            Icon(ReaderIcons.NotesFill, if (showing) "Hiện điều khiển" else "Hiện lời bài hát",
                                Modifier.size(28.dp), tint = if (showing) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurface.copy(alpha = .72f))
                        }
                    },
                    lyricsContent = { pane, width, height, offset, active ->
                        Box(Modifier.width(pane).height(height)) {
                            MusicLyrics(song, music, ui, panel.visible && active, offset, width)
                        }
                    },
                    controlsContent = { pane, width ->
                        Column(Modifier.width(pane), horizontalAlignment = Alignment.CenterHorizontally) {
                            Column(Modifier.width(width)) { controls(true) }
                        }
                    },
                )
                PlayerLayout.WIDE_TWO_PANE -> {
                    val left = landscapePlayerPlaybackPaneWidth(maxWidth)
                    val right = landscapePlayerLyricsPaneWidth(maxWidth)
                    val width = playerUnboundedContentWidth(left)
                    val preferred = landscapePlayerArtworkSize(left, maxHeight)
                    val spacing = landscapePlayerSpacing()
                    WidePlayerContent(
                        playerHeaderTopPadding(layout, top), playerControlsBottomPadding(bottom),
                        left, right, landscapePlayerPaneSpacing(maxWidth),
                        playbackContent = {
                            Box(Modifier.width(width)) { header(0f) }
                            Spacer(Modifier.height(spacing.headerToArtwork))
                            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                Spacer(Modifier.size(fitPlayerArtworkSize(preferred, maxHeight)).then(artworkSlot))
                            }
                            Spacer(Modifier.height(spacing.artworkToProgress))
                            Column(Modifier.width(width)) {
                                MusicSeek(music, song, ui.smoothAnimations, panel.visible)
                                Spacer(Modifier.height(spacing.progressToPrimary))
                                MusicControls(music, ui, false, spacing.controlGroup)
                            }
                        },
                        lyricsContent = {
                            MusicLyrics(song, music, ui, panel.visible, contentWidth = landscapePlayerLyricsContentWidth(right))
                        },
                    )
                }
                PlayerLayout.PORTRAIT -> Column(Modifier.width(playerContentWidth(maxWidth, PLAYER_PORTRAIT_CONTENT_MAX_WIDTH))
                    .fillMaxHeight()) {
                    Box(Modifier.padding(vertical = 10.dp)) { header(0f) }
                    HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth(), beyondViewportPageCount = 1) { index ->
                        if (index == 0) portraitArtwork(Modifier.fillMaxSize())
                        else MusicLyrics(song, music, ui, panel.visible && (pager.currentPage == 1 || pager.isScrollInProgress))
                    }
                    LyricsPlaybackControls(music.hideControlsOnLyrics, ui.smoothAnimations, pager.currentPage == 1) {
                        controls(compact)
                    }
                }
            }
        }
        if (host != null && cover != null && (!useImmersive || showCover)) {
            val small = if (portrait && thumbnail != null) {
                immersiveThumbnail ?: portraitLyricsArtworkFrame(cover, thumbnail!!, 1f)
            } else cover
            val from = (reveal.motion.frozen?.cover ?: reveal.dockCover)?.takeIf { showCover }
            val to = if (from == null) cover else sharedContainerRect(cover, small, lyricProgress())
            val target = remember(recording, from, lyricTarget, song.id) { to }
            PlayerMorphOverlay(song, host, art, from ?: small, if (from != null) target else cover,
                linear = from == null || lyricTarget, landscape = !portrait,
                roundDock = from != null && (reveal.motion.frozen?.round ?: reveal.roundDock),
                endCorner = if (from != null && lyricTarget) 8f else 12f,
                startCorner = if (from == null || ui.taskbarStyle == com.novel.book.app.model.TaskbarStyle.PILL_CD) 8f else 6f,
                readProgress = if (from != null) reveal.motion::displayed else ({ 1f - lyricProgress() }))
        }
    }
}

@Composable
internal fun LyricsPlaybackControls(
    hideControls: Boolean,
    smooth: Boolean,
    onLyricsPage: Boolean,
    content: @Composable () -> Unit,
) {
    val duration = if (smooth) 340 else 0
    AnimatedVisibility(!onLyricsPage || !hideControls,
        enter = expandVertically(tween(duration), expandFrom = Alignment.Top) + fadeIn(tween(duration)),
        exit = shrinkVertically(tween(duration), shrinkTowards = Alignment.Top) + fadeOut(tween(duration))) {
        Column(Modifier.fillMaxWidth()) { content() }
    }
}

@Composable
private fun MusicControls(music: LocalMusic, ui: UiState, compact: Boolean, gap: Dp? = null) {
    val tint = MiuixTheme.colorScheme.onSurface
    val item = music.current?.id
    val feedback = rememberSkipFeedback(item, ui.smoothAnimations)
    Row(Modifier.fillMaxWidth().padding(vertical = if (compact || gap != null) 0.dp else 12.dp),
        horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        TransportButton(52.dp, ui.smoothAnimations, onClick = feedback.click(true, item, music::previous)) {
            ReaderChapterSkipIcon(true, 25.dp, tint, "Bài trước", feedback)
        }
        ReaderPlayPauseButton(music.playing, false, ui.smoothAnimations, if (compact) 56.dp else 76.dp,
            38.dp, tint, onClick = music::toggle)
        TransportButton(52.dp, ui.smoothAnimations, onClick = feedback.click(false, item, music::next)) {
            ReaderChapterSkipIcon(false, 25.dp, tint, "Bài tiếp", feedback)
        }
    }
    if (gap != null) Spacer(Modifier.height(gap))
    Row(Modifier.fillMaxWidth().padding(bottom = if (compact || gap != null) 0.dp else 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween) {
        ReaderIconButton(onClick = music::cycle) {
            when {
                music.shuffle -> ShuffleIcon("Ngẫu nhiên")
                else -> {
                    val one = music.repeat == Player.REPEAT_MODE_ONE
                    Icon(painterResource(if (one) R.drawable.melox_player_repeat_one else R.drawable.melox_player_repeat_all),
                        if (one) "Lặp một bài" else if (music.repeat == Player.REPEAT_MODE_OFF) "Tuần tự" else "Lặp tất cả", Modifier.size(26.dp),
                        if (music.repeat == Player.REPEAT_MODE_OFF) tint.copy(alpha = .6f) else tint)
                }
            }
        }
        SleepTimerAction(music.countdown, tint.copy(alpha = .8f)) { music.pane = "Hẹn giờ" }
        listOf("Âm thanh" to ReaderIcons.Audio,
            "Hàng đợi" to ReaderIcons.Playlist, "Tùy chọn" to ReaderIcons.More).forEach { (name, icon) ->
            ReaderIconButton(onClick = {
                when (name) {
                    "Hàng đợi" -> music.queueVisible = true
                    "Tùy chọn" -> music.actionSong = music.current
                    else -> music.pane = name
                }
            }) {
                Icon(icon, name, tint = tint.copy(alpha = .8f))
            }
        }
    }
}

@Composable
internal fun ShuffleIcon(label: String) {
    Icon(painterResource(R.drawable.music_shuffle), label, Modifier.size(23.dp), MiuixTheme.colorScheme.onSurface)
}

@Composable
private fun MusicLyrics(song: Song, music: LocalMusic, ui: UiState, visible: Boolean,
    offset: Dp = 0.dp, contentWidth: Dp? = null) = key(song.id) {
    val colors = MiuixTheme.colorScheme
    val state = music.lyricState
    val presentation = when {
        state is LyricsUiState.Available && state.mediaId != song.id -> LyricsUiState.Loading
        state is LyricsUiState.Available -> lyricPagePresentation(state)
        else -> state
    }
    val lyricSettings = { music.pane = LYRICS_SETTINGS }
    var browse by remember { mutableStateOf<LyricBrowseAnchor?>(null) }
    var resume by remember { mutableIntStateOf(0) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val width = contentWidth ?: maxWidth
        LyricContentTransition(presentation, Modifier.fillMaxSize()) { frame, _, target ->
        val document = compactLyricsDocument(frame, song.id)
        if (document != null) {
            val samples = music.lyricClock.collectAsState()
            val annotations = rememberLyricAnnotations(document)
            LyricsView(
                document = document, positionMs = { samples.value.positionMs },
                positionUpdateElapsedRealtimeMs = { samples.value.positionUpdateElapsedRealtimeMs },
                playbackSample = { samples.value }, playbackIteration = 0, playbackSpeed = music.speed,
                previewPositionMs = { null }, isPlaying = visible && music.playing,
                onSeek = { music.seek((it + music.lyricDelay).coerceAtLeast(0)) },
                contentWidth = width, lyricFontScale = music.lyricSize / LYRIC_PRIMARY_FONT_SIZE_SP,
                lyricFontWeight = music.lyricWeight, lyricAnimationMode = music.animationMode(ui.smoothAnimations),
                lyricBlurEnabled = music.lyricBlur, centerLyrics = music.lyricAlign == 2,
                centerOffsetY = offset, showLyricsTranslation = music.translations, lyricAdvanceEnabled = music.advanceLyrics,
                lyricsTranslationLanguage = LyricsTranslationLanguage.entries[music.option("language")], showBottomFade = true,
                resumeFollowRequestKey = resume, seekRequestKey = 0, seekPositionMs = 0,
                emphasisColor = colors.onSurface, modifier = Modifier.fillMaxSize(), active = target && visible && music.expanded,
                playerActive = music.expanded, positionDiscontinuityRevision = music.discontinuity,
                showLyricsRomanization = music.showReadings, annotations = annotations,
                onBrowseAnchorChange = { browse = it },
            )
        } else if (frame == LyricsUiState.Unavailable) {
            val lines = music.fallbackLyrics
            if (lines.isNotEmpty()) {
                val list = androidx.compose.foundation.lazy.rememberLazyListState()
                LaunchedEffect(lines, visible, music.lyricDelay) {
                    if (visible && lines.first().first >= 0) {
                        var last = -1
                        while (true) {
                            val result = lines.binarySearchBy(music.position - music.lyricDelay) { it.first }
                            val index = if (result < 0) -result - 2 else result
                            if (index >= 0 && last != index) list.animateScrollToItem(index)
                            last = index
                            delay(250)
                        }
                    }
                }
                LazyColumn(Modifier.fillMaxSize(), state = list) {
                    itemsIndexed(lines) { _, line ->
                        Text(line.second, Modifier.fillMaxWidth().readerPressClick(enabled = line.first >= 0,
                            onClick = { music.seek((line.first + music.lyricDelay).coerceAtLeast(0)) }).padding(vertical = 14.dp),
                            fontSize = music.lyricSize.sp, lineHeight = (music.lyricSize * 1.2f).sp)
                    }
                }
            } else {
                val family = rememberLyricFontFamily(music.lyricWeight)
                val scale = music.lyricSize / LYRIC_PRIMARY_FONT_SIZE_SP
                var measured by remember { mutableStateOf<androidx.compose.ui.text.TextLayoutResult?>(null) }
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Không có lời bài hát", modifier = Modifier.width(width).offset {
                        val line = measured?.let { it.size.height / 2f - it.getLineBottom(0) } ?: 0f
                        androidx.compose.ui.unit.IntOffset(0, (offset.toPx() + line).roundToInt())
                    }, style = androidx.compose.ui.text.TextStyle(
                        fontSize = music.lyricSize.sp, lineHeight = (LYRIC_PRIMARY_LINE_HEIGHT_SP * scale).sp,
                        fontFamily = family, fontWeight = androidx.compose.ui.text.font.FontWeight(music.lyricWeight),
                        fontSynthesis = androidx.compose.ui.text.font.FontSynthesis.None),
                        color = colors.onSurface.copy(alpha = .72f), textAlign = androidx.compose.ui.text.style.TextAlign.Start,
                        onTextLayout = { measured = it })
                }
            }
        }
        }
        Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween) {
            ReaderIconButton(onClick = lyricSettings, backgroundColor = Color.Transparent) {
                Icon(ReaderIcons.TextExtraction, "Cài đặt lời bài hát", Modifier.size(28.dp), tint = colors.onSurface.copy(alpha = .78f))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).noGrayCombinedClick(
                    onClick = { music.setOption("translation", if (music.translations) 0 else 1) },
                    onLongClick = { music.pane = LYRICS_TRANSLATION },
                ), contentAlignment = Alignment.Center) {
                    Icon(MiuixIcons.Symbol.Translate.toImageVector(),
                        "Bản dịch và phiên âm (nhấn giữ để cài đặt)", Modifier.size(28.dp),
                        tint = if (music.translations) colors.primary else colors.onSurface.copy(alpha = .78f))
                }
                if (browse != null) ReaderIconButton(onClick = { resume++ }) {
                    Icon(painterResource(R.drawable.music_locate), "Về dòng đang hát", Modifier.size(24.dp))
                }
            }
        }
    }
}

internal fun timedLyricWords(text: String): List<Pair<Long, String>> {
    val marks = Regex("""<(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?>""").findAll(text).toList()
    if (marks.isEmpty()) return listOf(-1L to text)
    return buildList {
        if (marks.first().range.first > 0) add(-1L to text.substring(0, marks.first().range.first))
        marks.forEachIndexed { index, mark ->
            val (minutes, seconds, fraction) = mark.destructured
            val start = mark.range.last + 1
            val end = marks.getOrNull(index + 1)?.range?.first ?: text.length
            if (end > start) add((minutes.toLong() * 60000 + seconds.toLong() * 1000 +
                fraction.padEnd(3, '0').toLong()) to text.substring(start, end))
        }
    }
}

@Composable
private fun MusicSeek(music: LocalMusic, song: Song, smooth: Boolean, visible: Boolean) {
    var position by remember(song.id) { mutableLongStateOf(0L) }
    var drag by remember(song.id) { mutableStateOf<Float?>(null) }
    LaunchedEffect(song.id, visible) { while(visible) { position=music.position; delay(500) } }
    val duration = music.duration.coerceAtLeast(1L)
    val value=drag ?: (position.toFloat()/duration).coerceIn(0f,1f)
    HyperProgressBar(value, music.duration > 0, drag != null, smooth, song.id,
        onPreview = { drag = it },
        onSeek = { position = (it * duration).toLong(); music.seek(position); drag = null })
    val timeStyle = MiuixTheme.textStyles.footnote2
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val total = remember(duration) { musicTime(duration) }
    // Reserve equal gutters for the entire track, even with proportional digits.
    val gutterPx = remember(measurer, total, timeStyle) {
        val digit = ('0'..'9').maxOf { measurer.measure(it.toString(), timeStyle).size.width }
        val separator = measurer.measure(":", timeStyle).size.width
        total.sumOf { if (it == ':') separator else digit }
    }
    val gutter = with(androidx.compose.ui.platform.LocalDensity.current) { gutterPx.toDp() }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(musicTime((value * duration).toLong()), Modifier.width(gutter), style = timeStyle, maxLines = 1)
        ProgressInfoLabel(music, song, Modifier.weight(1f).padding(horizontal = 6.dp))
        Text(total, Modifier.width(gutter), style = timeStyle, maxLines = 1,
            textAlign = androidx.compose.ui.text.style.TextAlign.End)
    }
}
