package com.novel.book.app.presentation.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import coil.compose.AsyncImage
import com.novel.book.app.presentation.PlayerViewModel
import com.novel.book.app.presentation.ReaderBottomSheet
import com.novel.book.app.presentation.ReaderDropdownPreference
import com.novel.book.app.presentation.ReaderGlassHeaderButton
import com.novel.book.app.presentation.ReaderPageBackdrop
import com.novel.book.app.presentation.ReaderTopAppBar
import com.novel.book.app.presentation.TextReaderSettings
import com.novel.book.app.presentation.UiState
import com.novel.book.app.presentation.useGlassCards
import com.novel.book.app.presentation.components.LocalPageWallpaperBackdrop
import com.novel.book.app.presentation.components.PreciseSliderPreference
import com.novel.book.app.presentation.components.ReaderArrowPreference
import com.novel.book.app.presentation.components.ReaderBasicComponent
import com.novel.book.app.presentation.components.readerModalTextButtonColors
import com.novel.book.app.presentation.components.rememberSolidMaterialBackdrop
import com.novel.book.app.presentation.components.ReaderIcons
import com.novel.book.app.presentation.components.ReaderTextButton
import com.novel.book.app.presentation.components.WallpaperCard
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

private enum class ReaderPanel { TYPE, THEME, MARKS }

@Composable
private fun ReaderWindow(settings: TextReaderSettings, immersive: Boolean, scrolling: Boolean) {
    val window = LocalContext.current.findActivity()?.window ?: return
    val view = LocalView.current
    DisposableEffect(window, immersive) {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        val behavior = controller.systemBarsBehavior
        if (immersive) {
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            if (immersive) {
                controller.show(WindowInsetsCompat.Type.systemBars())
                controller.systemBarsBehavior = behavior
            }
        }
    }
    DisposableEffect(window) {
        val previous = window.attributes.screenBrightness
        onDispose { window.attributes = window.attributes.apply { screenBrightness = previous } }
    }
    LaunchedEffect(window, settings.brightness) {
        window.attributes = window.attributes.apply {
            screenBrightness = if (settings.brightness < 0) -1f else settings.brightness.coerceIn(5, 100) / 100f
        }
    }
    DisposableEffect(view, scrolling) {
        val old = view.keepScreenOn
        if (scrolling) view.keepScreenOn = true
        onDispose { if (scrolling) view.keepScreenOn = old }
    }
}

@Composable
internal fun TextReaderScreen(vm: PlayerViewModel, ui: UiState) {
    val story = ui.activeStory ?: return
    val settings = ui.textSettings
    val chapter = ui.textChapter
    var controls by remember(story.id) { mutableStateOf(true) }
    var panel by remember(story.id) { mutableStateOf<ReaderPanel?>(null) }
    var auto by remember(story.id, settings.paged) { mutableStateOf(false) }
    val visible = controls || ui.chapterLoadError != null
    val active = ui.isPlayerOpen && ui.sheet == null && panel == null && ui.standaloneSettingsRoute == null
    val scrolling = auto && active && !ui.isBuffering && chapter != null
    var firstOpen by remember(story.id) { mutableStateOf(true) }
    LaunchedEffect(chapter, active, controls) {
        if (firstOpen && active && chapter != null && controls) {
            firstOpen = false
            delay(3500)
            controls = false
        }
    }
    if (ui.isPlayerOpen) ReaderWindow(settings, settings.fullscreen && active && !visible, scrolling)
    LaunchedEffect(ui.chapterLoadError, ui.isPlayerOpen) {
        if (ui.chapterLoadError != null || !ui.isPlayerOpen) auto = false
    }
    val (paper, ink) = when (settings.theme) {
        0 -> Color(0xFFFAFAFA) to Color(0xFF24262B)
        2 -> Color(0xFF15171C) to Color(0xFFD4D6DD)
        3 -> Color(0xFFDCEBDE) to Color(0xFF203C30)
        4 -> Color(0xFF191A20) to Color.White
        else -> Color(0xFFF5EAD2) to Color(0xFF403427)
    }
    val next: () -> Unit = {
        if (!vm.advanceTextChapter()) {
            auto = false
            controls = true
        }
    }
    ReaderPageBackdrop { capture ->
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().then(capture).background(paper)) {
                // The HUD samples this entire page. Inline cards must sample only the
                // paper/photo sibling, never the ancestor layer containing those cards.
                val photo = settings.theme == 4 && settings.photo.isNotBlank()
                val photoLayer = if (photo && useGlassCards() && isRuntimeShaderSupported()) {
                    rememberLayerBackdrop(backgroundColor = paper)
                } else null
                if (photo) {
                    AsyncImage(
                        model = settings.photo, contentDescription = null, contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize().then(
                            if (photoLayer != null) Modifier.layerBackdrop(photoLayer) else Modifier,
                        ),
                        alpha = 0.32f,
                        onError = { vm.postReaderNotice("Ảnh nền không còn truy cập được", true) },
                    )
                }
                val pageSource = photoLayer ?: rememberSolidMaterialBackdrop(paper)
                CompositionLocalProvider(LocalPageWallpaperBackdrop provides pageSource) {
                    Column(Modifier.fillMaxSize()
                        .windowInsetsPadding(WindowInsets.systemBarsIgnoringVisibility.union(WindowInsets.displayCutout))
                        .padding(vertical = 6.dp)) {
                        Text(
                            ui.chapterTitle.ifBlank { "Chương ${ui.chapterNumber}" },
                            Modifier.padding(horizontal = settings.margin.dp),
                            color = ink.copy(alpha = .65f), style = MiuixTheme.textStyles.footnote1.copy(fontSize = 12.sp),
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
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
                                            ReaderTextButton("Mục lục", { vm.openSheet("chapters") }, Modifier.weight(1f))
                                            ReaderTextButton("Thử lại", vm::retryTextChapter, Modifier.weight(1f))
                                        }
                                    }
                                }
                                chapter == null -> TextReaderStatus("Đang tải chương…")
                                else -> TextReaderPages(
                                    chapter, settings, ink, ui.readerOffset, ui.readerJump, scrolling,
                                    onPosition = { vm.updateReadingPosition(chapter, it) },
                                    onToggleControls = { if (auto) { auto = false; controls = true } else controls = !controls },
                                    onAutoStop = { auto = false; controls = true },
                                    onEnd = next,
                                )
                            }
                        }
                        Text(
                            "Chương ${ui.chapterNumber}  ·  ${(ui.progress * 100).toInt()}%",
                            Modifier.padding(horizontal = settings.margin.dp),
                            color = ink.copy(alpha = .65f), style = MiuixTheme.textStyles.footnote1.copy(fontSize = 12.sp),
                        )
                    }
                }
            }
            if (visible) {
                Box(Modifier.align(Alignment.TopCenter)) {
                    ReaderTopAppBar(
                        title = story.title, expandable = false,
                        navigationIcon = {
                            ReaderGlassHeaderButton(onClick = vm::closePlayer) {
                                Icon(ReaderIcons.Back, "Quay lại")
                            }
                        },
                        actions = {
                            ReaderGlassHeaderButton(onClick = { panel = ReaderPanel.MARKS }) {
                                Icon(ReaderIcons.AddBookmark, "Dấu trang")
                            }
                            ReaderGlassHeaderButton(onClick = { panel = ReaderPanel.THEME }) {
                                Icon(ReaderIcons.Theme, "Nền và độ sáng")
                            }
                        },
                    )
                }
                if (chapter != null) Box(Modifier.align(Alignment.BottomCenter)) {
                    ReaderHudDock {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
                            var pending by remember(chapter) { mutableStateOf<Float?>(null) }
                            val progress = pending ?: ui.progress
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
                                ReaderDockButton(ReaderIcons.ListView, "Mục lục", { vm.openSheet("chapters") }, Modifier.weight(1f))
                                if (!settings.paged) ReaderDockButton(ReaderIcons.Play, "Cuộn tự động", {
                                    controls = false
                                    auto = true
                                }, Modifier.weight(1f))
                                ReaderDockButton(ReaderIcons.Tune, "Cài đặt đọc", { panel = ReaderPanel.TYPE }, Modifier.weight(1f))
                                ReaderDockButton(ReaderIcons.Audio, "Nghe từ đây", vm::listenFromReader, Modifier.weight(1f))
                                ReaderDockButton(ReaderIcons.ChevronForward, "Chương sau", next, Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
    if (ui.isPlayerOpen) when (panel) {
        ReaderPanel.MARKS -> BookmarkSheet(vm, ui) { panel = null }
        ReaderPanel.TYPE, ReaderPanel.THEME -> ReadingOptions(vm, settings, panel == ReaderPanel.THEME) { panel = null }
        null -> Unit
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

@Composable
private fun BookmarkSheet(vm: PlayerViewModel, ui: UiState, dismiss: () -> Unit) {
    val marks = remember(ui.readerBookmarks, ui.activeStory?.id) {
        ui.readerBookmarks.filter { it.storyId == ui.activeStory?.id }
    }
    ReaderBottomSheet(show = true, onDismissRequest = dismiss, title = "Dấu trang") {
        LazyColumn(
            modifier = Modifier.fillMaxWidth().heightIn(max = 500.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 16.dp),
        ) {
            if (ui.textChapter != null) item(key = "add") {
                ReaderTextButton(
                    text = "Đánh dấu vị trí này", modifier = Modifier.fillMaxWidth(),
                    colors = readerModalTextButtonColors(GlassDialogButtonRole.Primary),
                    onClick = { vm.bookmarkReadingPosition(); dismiss() },
                )
            }
            if (marks.isEmpty()) item(key = "empty") {
                Text("Chưa có dấu trang cho truyện này", modifier = Modifier.padding(12.dp),
                    color = MiuixTheme.colorScheme.onSurfaceSecondary, style = MiuixTheme.textStyles.body2)
            }
            items(marks, key = { "${it.url}#${it.offset}" }) { mark ->
                WallpaperCard(modifier = Modifier.fillMaxWidth()) {
                    ReaderBasicComponent(
                        title = mark.title.ifBlank { "Chương ${mark.chapter}" },
                        summary = mark.excerpt,
                        onClickLabel = "Đọc từ dấu trang",
                        onClick = { dismiss(); vm.openTextBookmark(mark) },
                        endActions = {
                            ReaderDockButton(ReaderIcons.Delete, "Xóa dấu trang", { vm.deleteTextBookmark(mark) }, Modifier)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ReadingOptions(vm: PlayerViewModel, prefs: TextReaderSettings, theme: Boolean, dismiss: () -> Unit) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(vm::setTextPhoto) }
    val save = vm::setTextSettings
    ReaderBottomSheet(show = true, onDismissRequest = dismiss, title = if (theme) "Nền và độ sáng" else "Cài đặt đọc") {
        Column(Modifier.fillMaxWidth().heightIn(max = 560.dp).verticalScroll(rememberScrollState())
            .padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            WallpaperCard(modifier = Modifier.fillMaxWidth()) {
                Column {
                    if (theme) {
                        ReaderDropdownPreference(
                            "Màu nền", listOf("Sáng", "Giấy", "Tối", "Xanh dịu", "Ảnh riêng"), prefs.theme,
                            { if (it == 4 && prefs.photo.isEmpty()) picker.launch(arrayOf("image/*")) else save(prefs.copy(theme = it)) },
                        )
                        ReaderArrowPreference(title = "Chọn ảnh nền", onClick = { picker.launch(arrayOf("image/*")) })
                        Choice("Độ sáng tự động", prefs.brightness < 0) { save(prefs.copy(brightness = if (it) -1 else 50)) }
                        if (prefs.brightness >= 0) NumberSetting("Độ sáng", prefs.brightness, 5..100, 50, "%") {
                            save(prefs.copy(brightness = it))
                        }
                    } else {
                        ReaderDropdownPreference("Cách đọc", listOf("Cuộn dọc", "Lật ngang"), if (prefs.paged) 1 else 0,
                            { save(prefs.copy(paged = it == 1)) })
                        Choice("Tự chuyển chương", prefs.autoNext) { save(prefs.copy(autoNext = it)) }
                        Choice("Toàn màn hình", prefs.fullscreen) { save(prefs.copy(fullscreen = it)) }
                        if (!prefs.paged) NumberSetting("Tốc độ cuộn", prefs.speed, 5..110, 32, "dp/s") { save(prefs.copy(speed = it)) }
                        ReaderDropdownPreference("Phông chữ", listOf("Không chân", "Có chân", "Đơn cách"), prefs.font,
                            { save(prefs.copy(font = it)) })
                        Choice("Chữ đậm", prefs.bold) { save(prefs.copy(bold = it)) }
                        Choice("Căn đều hai bên", prefs.justify) { save(prefs.copy(justify = it)) }
                        NumberSetting("Cỡ chữ", prefs.size, 12..40, 20, "sp") { save(prefs.copy(size = it)) }
                        NumberSetting("Chiều cao dòng", prefs.lineHeight, 110..220, 155, "%") { save(prefs.copy(lineHeight = it)) }
                        NumberSetting("Khoảng cách đoạn", prefs.spacing, 0..36, 12, "dp") { save(prefs.copy(spacing = it)) }
                        NumberSetting("Lề hai bên", prefs.margin, 6..48, 20, "dp") { save(prefs.copy(margin = it)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Choice(title: String, enabled: Boolean, change: (Boolean) -> Unit) {
    SwitchPreference(title = title, checked = enabled, onCheckedChange = change)
}

@Composable
private fun NumberSetting(title: String, value: Int, range: IntRange, default: Int, unit: String, change: (Int) -> Unit) {
    PreciseSliderPreference(
        title = title, valueText = { "${it.roundToInt()} $unit" },
        value = value.toFloat(), valueRange = range.first.toFloat()..range.last.toFloat(),
        defaultValue = default.toFloat(), inputUnit = unit,
        onValueChange = { change(it.roundToInt()) },
    )
}
