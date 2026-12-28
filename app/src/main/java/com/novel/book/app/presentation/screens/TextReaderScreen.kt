package com.novel.book.app.presentation.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.novel.book.app.model.ComicScreenOrientation
import com.novel.book.app.presentation.TextChapter
import com.novel.book.app.presentation.collectAsStateSafe
import com.novel.book.app.presentation.components.PHOTO_PAPER
import com.novel.book.app.presentation.components.PaperTexture
import com.novel.book.app.presentation.components.readingPapers
import com.novel.book.app.presentation.components.TEXT_READER_MARKS
import com.novel.book.app.presentation.components.TEXT_READER_TYPE
import com.novel.book.app.presentation.components.TEXT_READER_THEME
import com.novel.book.app.presentation.PlayerViewModel
import com.novel.book.app.presentation.ReaderGlassHeaderButton
import com.novel.book.app.presentation.ReaderPageBackdrop
import com.novel.book.app.presentation.ReaderTopAppBar
import com.novel.book.app.presentation.TextReaderSettings
import com.novel.book.app.presentation.UiState
import com.novel.book.app.presentation.useGlassCards
import com.novel.book.app.presentation.components.LocalPageWallpaperBackdrop
import com.novel.book.app.presentation.components.rememberSolidMaterialBackdrop
import com.novel.book.app.presentation.components.ReaderIconButton as IconButton
import com.novel.book.app.presentation.components.ReaderIcons
import com.novel.book.app.presentation.components.ReaderTextButton
import com.novel.book.app.presentation.components.WallpaperCard
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

@Composable
private fun ReaderWindow(settings: TextReaderSettings) {
    val activity = LocalContext.current.findActivity() ?: return
    ReaderOrientation(activity, ComicScreenOrientation.entries.getOrNull(settings.orientation) ?: ComicScreenOrientation.AUTO)
    val window = activity.window
    DisposableEffect(window) {
        val previous = window.attributes.screenBrightness
        onDispose { window.attributes = window.attributes.apply { screenBrightness = previous } }
    }
    LaunchedEffect(window, settings.brightness) {
        window.attributes = window.attributes.apply {
            screenBrightness = if (settings.brightness < 0) -1f else settings.brightness.coerceIn(5, 100) / 100f
        }
    }
}

@Composable
private fun ReadingProgress(vm: PlayerViewModel, chapter: TextChapter, number: Int, modifier: Modifier) {
    val offset = vm.readingOffset.collectAsStateSafe()
    val percent by remember(chapter, offset) { derivedStateOf { (chapter.fraction(offset.value) * 100).toInt() } }
    val clockFormat = remember { java.time.format.DateTimeFormatter.ofPattern("HH:mm") }
    var clock by remember { mutableStateOf(java.time.LocalTime.now().format(clockFormat)) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            clock = java.time.LocalTime.now().format(clockFormat)
        }
    }
    Surface(shape = RoundedCornerShape(999.dp), color = Color.Black.copy(alpha = 0.62f), modifier = modifier) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Chương $number", modifier = Modifier.weight(1f, fill = false), maxLines = 1,
                overflow = TextOverflow.Ellipsis, color = Color.White.copy(alpha = 0.92f),
                style = MiuixTheme.textStyles.footnote1)
            Text(" · $percent% · $clock", maxLines = 1, color = Color.White.copy(alpha = 0.92f),
                style = MiuixTheme.textStyles.footnote1)
        }
    }
}

@Composable
internal fun TextReaderScreen(vm: PlayerViewModel, ui: UiState) {
    val story = ui.activeStory ?: return
    val settings = ui.textSettings
    val chapter = ui.textChapter
    var pageLabel by remember(chapter, settings.paged) { mutableStateOf("") }
    var controls by remember(story.id) { mutableStateOf(false) }
    var auto by remember(story.id, settings.paged) { mutableStateOf(false) }
    var paused by remember(story.id, settings.paged) { mutableStateOf(false) }
    var pendingAdvance by remember(story.id) { mutableStateOf<TextChapter?>(null) }
    val visible = controls || ui.chapterLoadError != null
    val active = ui.isPlayerOpen && ui.sheet == null && ui.standaloneSettingsRoute == null
    val scrolling = auto && !paused && !visible && active && !ui.isBuffering && chapter != null && pendingAdvance == null
    if (ui.isPlayerOpen) ReaderWindow(settings)
    LaunchedEffect(ui.chapterLoadError, ui.isPlayerOpen) {
        if (ui.chapterLoadError != null || !ui.isPlayerOpen) {
            auto = false
            paused = false
            pendingAdvance = null
        }
    }
    LaunchedEffect(pendingAdvance, chapter, ui.isBuffering) {
        val old = pendingAdvance ?: return@LaunchedEffect
        val current = vm.currentUi()
        if (current.isBuffering || current.textChapter == null) return@LaunchedEffect
        pendingAdvance = null
        if (current.textChapter === old) {
            auto = false
            paused = false
            controls = true
        }
    }
    val background = readingPapers.getOrElse(settings.theme) { readingPapers[1] }
    val paper = background.color
    val ink = background.ink
    val openPanel: (String) -> Unit = { name ->
        controls = false
        vm.openSheet(name)
    }
    val next: () -> Unit = {
        if (pendingAdvance == null) {
            if (vm.advanceTextChapter()) {
                if (auto) pendingAdvance = chapter
            } else {
                auto = false
                paused = false
                controls = true
            }
        }
    }
    ReaderPageBackdrop { capture ->
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().then(capture).background(paper)) {
                // The HUD samples this entire page. Inline cards must sample only the
                // paper/photo sibling, never the ancestor layer containing those cards.
                val photo = settings.theme == PHOTO_PAPER && settings.photo.isNotBlank()
                val paperLayer = if ((photo || background.grain > 0) && useGlassCards() && isRuntimeShaderSupported()) {
                    rememberLayerBackdrop(backgroundColor = paper)
                } else null
                val paperModifier = Modifier.matchParentSize().then(
                    if (paperLayer != null) Modifier.layerBackdrop(paperLayer) else Modifier,
                )
                if (background.grain > 0) PaperTexture(background, paperModifier)
                if (photo) {
                    AsyncImage(
                        model = settings.photo, contentDescription = null, contentScale = ContentScale.Crop,
                        modifier = paperModifier,
                        alpha = 0.32f,
                        onError = { vm.postReaderNotice("Ảnh nền không còn truy cập được", true) },
                    )
                }
                val pageSource = paperLayer ?: rememberSolidMaterialBackdrop(paper)
                CompositionLocalProvider(LocalPageWallpaperBackdrop provides pageSource) {
                    Column(Modifier.fillMaxSize()
                        .windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout))
                        .padding(vertical = 6.dp)) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = settings.margin.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            val headerStyle = MiuixTheme.textStyles.footnote1.copy(fontSize = 12.sp)
                            Text(
                                ui.chapterTitle.ifBlank { "Chương ${ui.chapterNumber}" },
                                Modifier.weight(1f),
                                color = ink.copy(alpha = .65f), style = headerStyle,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                            if (settings.paged && pageLabel.isNotEmpty()) {
                                Text(pageLabel, color = ink.copy(alpha = .7f), style = headerStyle, maxLines = 1)
                            }
                        }
                        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            when {
                                ui.chapterLoadError != null -> WallpaperCard(
                                    modifier = Modifier.padding(20.dp).widthIn(max = 420.dp).fillMaxWidth(),
                                ) {
                                    Column(
                                        Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Text(ui.chapterLoadError, style = MiuixTheme.textStyles.body1)
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            ReaderTextButton("Mục lục", { openPanel("chapters") }, Modifier.weight(1f))
                                            ReaderTextButton("Thử lại", vm::retryTextChapter, Modifier.weight(1f))
                                        }
                                    }
                                }
                                chapter == null -> TextReaderStatus("Đang tải chương…")
                                else -> TextReaderPages(
                                    chapter, settings, ink, vm::readingAnchor, ui.readerJump, scrolling,
                                    autoScrollActive = auto,
                                    onPosition = { vm.updateReadingPosition(chapter, it) },
                                    onToggleControls = { controls = !controls },
                                    onPageLabel = { pageLabel = it },
                                    onAutoStop = { auto = false; paused = false; controls = true },
                                    onEnd = next,
                                )
                            }
                        }
                    }
                }
            }
            val systemInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout)
            if (chapter != null) AnimatedVisibility(
                visible = !visible && settings.showProgress,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.BottomEnd)
                    .windowInsetsPadding(systemInsets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .padding(bottom = if (auto) 42.dp else 0.dp),
            ) {
                ReadingProgress(vm, chapter, ui.chapterNumber, Modifier.widthIn(max = 300.dp))
            }
            // The compact controls use the existing comic reader's native floating pill.
            AnimatedVisibility(
                visible = auto && !visible && !settings.paged,
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 },
                modifier = Modifier.align(Alignment.BottomStart)
                    .windowInsetsPadding(systemInsets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Surface(shape = RoundedCornerShape(999.dp), color = Color.Black.copy(alpha = 0.72f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        IconButton(onClick = { paused = !paused }, modifier = Modifier.size(34.dp)) {
                            Icon(if (paused) ReaderIcons.Play else ReaderIcons.Pause,
                                if (paused) "Tiếp tục cuộn" else "Tạm dừng cuộn",
                                tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { vm.setTextSettings(settings.copy(speed = (settings.speed - 5).coerceAtLeast(5))) },
                            modifier = Modifier.size(32.dp)) {
                            Icon(ReaderIcons.Minus, "Chậm hơn", tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                        Text("${settings.speed} dp/s", color = Color.White, fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 4.dp))
                        IconButton(onClick = { vm.setTextSettings(settings.copy(speed = (settings.speed + 5).coerceAtMost(110))) },
                            modifier = Modifier.size(32.dp)) {
                            Icon(ReaderIcons.Add, "Nhanh hơn", tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                        IconButton(onClick = { auto = false; paused = false }, modifier = Modifier.size(32.dp)) {
                            Icon(ReaderIcons.Close1, "Tắt cuộn tự động", tint = Color.White.copy(alpha = 0.85f),
                                modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
            AnimatedVisibility(
                visible = visible,
                enter = fadeIn() + slideInVertically { -it },
                exit = fadeOut() + slideOutVertically { -it },
                modifier = Modifier.align(Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)),
            ) {
                ReaderTopAppBar(
                    title = story.title, expandable = false,
                    navigationIcon = {
                        ReaderGlassHeaderButton(onClick = vm::closePlayer) {
                            Icon(ReaderIcons.Back, "Quay lại")
                        }
                    },
                    actions = {
                        ReaderGlassHeaderButton(onClick = { openPanel(TEXT_READER_MARKS) }) {
                            Icon(ReaderIcons.AddBookmark, "Dấu trang")
                        }
                        ReaderGlassHeaderButton(onClick = { openPanel(TEXT_READER_THEME) }) {
                            Icon(ReaderIcons.Theme, "Nền và màn hình")
                        }
                    },
                )
            }
            if (chapter != null) AnimatedVisibility(
                visible = visible,
                enter = fadeIn() + slideInVertically { it },
                exit = fadeOut() + slideOutVertically { it },
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                ReaderHudDock {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
                        var pending by remember(chapter) { mutableStateOf<Float?>(null) }
                        val offset by vm.readingOffset.collectAsStateSafe()
                        val progress = pending ?: chapter.fraction(offset)
                        Text(
                            "Chương ${ui.chapterNumber}  ·  ${(progress * 100).roundToInt()}%",
                            modifier = Modifier.align(Alignment.CenterHorizontally),
                            style = MiuixTheme.textStyles.footnote1,
                        )
                        Slider(
                            value = progress.coerceIn(0f, 1f),
                            onValueChange = { pending = it },
                            onValueChangeFinished = {
                                pending?.let { vm.updateReadingPosition(chapter, (it * chapter.text.lastIndex).roundToInt(), true) }
                                pending = null
                            },
                            height = 22.dp, modifier = Modifier.fillMaxWidth(),
                        )
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            ReaderDockButton(ReaderIcons.ChevronBackward, "Chương trước", vm::prevChapter, Modifier.weight(1f))
                            ReaderDockButton(ReaderIcons.ListView, "Mục lục", { openPanel("chapters") }, Modifier.weight(1f))
                            if (!settings.paged) ReaderDockButton(
                                if (auto) ReaderIcons.Pause else ReaderIcons.Play,
                                if (auto) "Dừng cuộn tự động" else "Cuộn tự động", {
                                    auto = !auto
                                    paused = false
                                    if (auto) controls = false
                                }, Modifier.weight(1f), active = auto,
                            )
                            ReaderDockButton(ReaderIcons.Tune, "Cài đặt đọc", { openPanel(TEXT_READER_TYPE) }, Modifier.weight(1f))
                            ReaderDockButton(ReaderIcons.Audio, "Nghe từ đây", vm::listenFromReader, Modifier.weight(1f))
                            ReaderDockButton(ReaderIcons.ChevronForward, "Chương sau", next, Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun TextReaderStatus(message: String, modifier: Modifier = Modifier, loading: Boolean = true) {
    WallpaperCard(modifier = modifier.padding(horizontal = 16.dp).widthIn(max = 340.dp)) {
        Row(
            Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (loading) CircularProgressIndicator(size = 24.dp)
            Text(message, style = MiuixTheme.textStyles.body2)
        }
    }
}
