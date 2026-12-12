package com.novel.book.app.presentation.screens
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.produceState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.novel.book.app.engine.Store
import com.novel.book.app.engine.extensions.NovelBookExtension
import com.novel.book.app.model.Story
import com.novel.book.app.model.StoryCategory
import com.novel.book.app.model.StorySourceType
import com.novel.book.app.model.placeholderStory
import com.novel.book.app.presentation.ReaderGlassHeaderButton
import com.novel.book.app.presentation.ReaderOverflowMenu
import com.novel.book.app.presentation.ReaderPageBackdrop
import com.novel.book.app.presentation.ReaderTopAppBar
import com.novel.book.app.presentation.LocalBottomBarInset
import com.novel.book.app.presentation.PlayerViewModel
import com.novel.book.app.presentation.UiState
import com.novel.book.app.presentation.chapterActivity
import com.novel.book.app.presentation.hasReadOrListened
import com.novel.book.app.presentation.components.CoverArt
import com.novel.book.app.presentation.components.ReaderIcons
import com.novel.book.app.presentation.components.ReaderMenuAction
import com.novel.book.app.presentation.components.ReaderFilterTabs
import com.novel.book.app.presentation.components.ReaderPageGutter
import com.novel.book.app.presentation.motion.Motion
import com.novel.book.app.presentation.motion.rememberHaptics
import com.novel.book.app.presentation.openStoryDetail
import com.novel.book.app.presentation.useReaderWideLayout
import com.novel.book.app.presentation.theme.LocalUiStyleConfig
import com.novel.book.app.presentation.theme.rememberCoverCornerDp
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun LibraryScreen(vm: PlayerViewModel, ui: UiState) {
    val epubPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(vm::importEpub)
    }
    val openEpubPicker = {
        epubPicker.launch(arrayOf("application/epub+zip", "application/zip"))
    }
    var selectedCategory by rememberSaveable { mutableStateOf(StoryCategory.ALL) }
    var filterOpen by remember { mutableStateOf(false) }
    val showComics = selectedCategory == StoryCategory.COMICS
    val tabState = rememberSaveableStateHolder()
    val reading = ui.libFilter == "reading"
    val allStories = remember(ui.libraryItems, ui.activeStory) {
        ui.libraryItems.asSequence()
            .filterNot { it.id == placeholderStory.id }
            .map { saved -> ui.activeStory?.takeIf { it.id == saved.id } ?: saved }
            .distinctBy(Story::id)
            .toList()
    }
    val playbackRevision by vm.listeningTime.revision.collectAsState()
    val activityIds by produceState<Set<String>?>(null, reading, ui.historyItems, ui.libraryItems, playbackRevision) {
        if (reading) {
            value = withContext(Dispatchers.IO) {
                val comicIds = (ui.libraryItems + ui.historyItems).filter(Story::isComic).map(Story::id).toSet()
                buildSet {
                    chapterActivity(Store.getAllChapterHistory(), comicIds)
                        .filter { it.isComic || it.hasListeningProgress }
                        .forEach { add(it.storyId) }
                    vm.listeningTime.read().forEach { add(it.storyId) }
                }
            }
        }
    }
    val category = remember(allStories, selectedCategory) { allStories.filter(selectedCategory::includes) }
    val stories = remember(reading, category, activityIds) {
        if (reading) category.filter { it.hasReadOrListened(activityIds.orEmpty()) } else category
    }
    val progressLabel = when (selectedCategory) {
        StoryCategory.ALL -> "Đã đọc hoặc nghe"
        StoryCategory.TEXT -> "Đã nghe"
        StoryCategory.COMICS -> "Đã đọc"
    }
    val wide = useReaderWideLayout()
    val smooth = LocalUiStyleConfig.current.smoothAnimations
    val scrollBehavior = MiuixScrollBehavior()

    ReaderPageBackdrop { backdropModifier ->
        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                ReaderTopAppBar(
                    title = "Thư viện",
                    scrollBehavior = scrollBehavior,
                    actions = {
                        ReaderGlassHeaderButton(onClick = vm::openPaste) {
                            Icon(ReaderIcons.Paste, "Dán liên kết")
                        }
                        if (!showComics) {
                            ReaderGlassHeaderButton(onClick = openEpubPicker) {
                                Icon(ReaderIcons.Import, "Nhập EPUB")
                            }
                        }
                        ReaderOverflowMenu(
                            description = "Lọc theo tiến độ",
                            triggerIcon = ReaderIcons.Tune,
                            show = filterOpen,
                            onShowChange = { filterOpen = it },
                            actions = listOf(
                                ReaderMenuAction("Tất cả truyện đã lưu", selected = !reading) { vm.setLibFilter("all") },
                                ReaderMenuAction(progressLabel, selected = reading) { vm.setLibFilter("reading") },
                            ),
                        )
                    },
                    bottomContent = {
                        ReaderFilterTabs(
                            tabs = StoryCategory.entries.map { it.label },
                            selectedTabIndex = selectedCategory.ordinal,
                            onTabSelected = { selectedCategory = StoryCategory.entries[it] },
                            modifier = Modifier.padding(horizontal = ReaderPageGutter, vertical = 6.dp)
                                .widthIn(max = 380.dp).fillMaxWidth(),
                            glass = true,
                        )
                    },
                )
            },
        ) { insets ->
            tabState.SaveableStateProvider(selectedCategory.name) {
                if (category.isEmpty()) {
                    EmptyLibrary(
                        category = selectedCategory,
                        modifier = Modifier.fillMaxSize().then(backdropModifier)
                            .padding(top = insets.calculateTopPadding()),
                        onPaste = vm::openPaste,
                        onEpub = openEpubPicker,
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = if (wide) 230.dp else 132.dp),
                        modifier = Modifier.fillMaxSize().then(backdropModifier)
                            .nestedScroll(scrollBehavior.nestedScrollConnection),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(
                            start = ReaderPageGutter,
                            end = ReaderPageGutter,
                            top = insets.calculateTopPadding() + 8.dp,
                            bottom = 24.dp + LocalBottomBarInset.current,
                        ),
                    ) {
                        if (stories.isEmpty()) {
                            item(key = "empty_filter", span = { GridItemSpan(maxLineSpan) }) {
                                Card(Modifier.fillMaxWidth()) {
                                    Text(if (activityIds == null) "Đang tải…" else "Chưa có truyện • $progressLabel")
                                }
                            }
                        }
                        items(stories, key = Story::id, contentType = { "book" }) { story ->
                            BookCard(
                                story = story,
                                installedExtensions = ui.novelbook.installed,
                                showProgress = ui.showCoverProgress,
                                wide = wide,
                                onClick = { vm.openStoryDetail(story) },
                                onPlay = { vm.openPlayer(story) },
                                onDelete = { vm.askDelete(story) },
                                modifier = Modifier.animateItem(
                                    fadeInSpec = Motion.effectsFloat(smooth),
                                    fadeOutSpec = Motion.effectsFastFloat(smooth),
                                    placementSpec = if (smooth) Motion.ListPlacementSpring else null,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyLibrary(
    category: StoryCategory,
    modifier: Modifier = Modifier,
    onPaste: () -> Unit,
    onEpub: () -> Unit,
) {
    val cs = MiuixTheme.colorScheme
    val comics = category == StoryCategory.COMICS
    Box(
        modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(
                start = ReaderPageGutter,
                end = ReaderPageGutter,
                top = 8.dp,
                bottom = 8.dp + LocalBottomBarInset.current,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Card(
            modifier = Modifier.widthIn(max = 440.dp).fillMaxWidth(),
            insideMargin = PaddingValues(horizontal = 24.dp, vertical = 26.dp),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier
                        .size(76.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(cs.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (comics) ReaderIcons.Photos else ReaderIcons.Book,
                        contentDescription = null,
                        modifier = Modifier.size(34.dp),
                        tint = cs.onPrimaryContainer,
                    )
                }
                Spacer(Modifier.height(18.dp))
                Text(
                    when (category) {
                        StoryCategory.ALL -> "Thư viện chưa có truyện"
                        StoryCategory.TEXT -> "Chưa có truyện chữ"
                        StoryCategory.COMICS -> "Chưa có truyện tranh"
                    },
                    style = MiuixTheme.textStyles.title2,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurface,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    if (comics) "Mở liên kết truyện tranh để thêm vào thư viện."
                    else "Mở liên kết truyện hoặc nhập EPUB để nghe.",
                    style = MiuixTheme.textStyles.body1,
                    color = cs.onSurfaceVariantSummary,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(20.dp))
                Button(
                    onClick = onPaste,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp),
                    colors = ButtonDefaults.buttonColorsPrimary(),
                ) {
                    Icon(ReaderIcons.Paste, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Dán liên kết", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (!comics) {
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = onEpub, modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)) {
                        Icon(ReaderIcons.Import, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Nhập EPUB", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

private fun resolveStoryExtension(
    story: Story,
    installed: List<NovelBookExtension>,
): NovelBookExtension? {
    if (installed.isEmpty()) return null
    val extId = story.extensionId?.trim().orEmpty()
    if (extId.isNotEmpty()) {
        installed.firstOrNull { it.id == extId }?.let { return it }
    }
    val url = story.storyUrl?.trim().orEmpty()
    if (url.isNotEmpty()) {
        installed.firstOrNull { it.matchesStoryRegexp(url) }?.let { return it }
        val host = runCatching { java.net.URI(url).host.orEmpty().lowercase().removePrefix("www.") }.getOrDefault("")
        if (host.isNotEmpty()) {
            installed.firstOrNull { ext ->
                val dom = ext.effectiveDomain()
                dom.isNotEmpty() && (host == dom || host.endsWith(".$dom"))
            }?.let { return it }
        }
    }
    val src = story.source?.trim().orEmpty()
    if (src.isNotEmpty()) {
        installed.firstOrNull { it.metadata.name.equals(src, ignoreCase = true) }?.let { return it }
    }
    return null
}

@Composable
private fun BookCard(
    story: Story,
    installedExtensions: List<NovelBookExtension>,
    showProgress: Boolean,
    wide: Boolean,
    onClick: () -> Unit,
    onPlay: () -> Unit = onClick,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MiuixTheme.colorScheme
    val haptics = rememberHaptics()
    val coverCorner = rememberCoverCornerDp()
    var menuExpanded by remember(story.id) { mutableStateOf(false) }

    val progress = if (showProgress) libraryProgressPercent(story) else null
    val menu: @Composable () -> Unit = {
        ReaderOverflowMenu(
            description = "Tuỳ chọn truyện",
            triggerSize = 30.dp,
            show = menuExpanded,
            onShowChange = { menuExpanded = it },
            actions = listOf(
                ReaderMenuAction("Thông tin truyện", ReaderIcons.Read, onClick = onClick),
                ReaderMenuAction(
                    if (story.isComic) "Đọc tiếp" else "Nghe tiếp",
                    if (story.isComic) ReaderIcons.Book else ReaderIcons.Play,
                    onClick = onPlay,
                ),
                ReaderMenuAction("Xoá khỏi thư viện", ReaderIcons.Delete, onClick = onDelete),
            ),
        )
    }
    val onLongPress = {
        haptics.tick()
        menuExpanded = true
    }
    if (wide) {
        Card(
            modifier = modifier.fillMaxWidth(),
            cornerRadius = 16.dp,
            insideMargin = PaddingValues(10.dp),
            onClick = onClick,
            onLongPress = onLongPress,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CoverArt(
                    story = story,
                    corner = 8.dp,
                    modifier = Modifier.size(width = 46.dp, height = 64.dp),
                    sizeHintPx = 160,
                    asynchronousFallback = true,
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        story.title,
                        style = MiuixTheme.textStyles.body2,
                        fontWeight = FontWeight.SemiBold,
                        color = cs.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            if (story.totalChapters > 0) "${story.totalChapters} chương" else story.author,
                            modifier = Modifier.weight(1f),
                            style = MiuixTheme.textStyles.footnote2,
                            color = cs.onSurfaceVariantSummary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (progress != null) {
                            Text("$progress%", style = MiuixTheme.textStyles.footnote2, color = cs.onSurfaceVariantSummary)
                        }
                    }
                }
                menu()
            }
        }
        return
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = coverCorner,
        insideMargin = PaddingValues(0.dp),
        onClick = onClick,
        onLongPress = onLongPress,
    ) {
        Box(Modifier.fillMaxWidth()) {
            CoverArt(
                story = story,
                corner = 0.dp,
                modifier = Modifier.fillMaxWidth().aspectRatio(0.72f),
                sizeHintPx = 420,
                asynchronousFallback = true,
            )
            if (story.sourceType == StorySourceType.EPUB) {
                Surface(
                    modifier = Modifier.align(Alignment.TopStart).padding(9.dp),
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.62f),
                    contentColor = Color.White,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(ReaderIcons.Read, null, Modifier.size(12.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "EPUB",
                            style = MiuixTheme.textStyles.footnote2,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            } else {
                LibraryExtensionBadge(story, installedExtensions, Modifier.align(Alignment.TopStart).padding(8.dp))
            }
            if (story.totalChapters > 0) {
                LibraryCoverLabel("C${story.totalChapters}", Modifier.align(Alignment.BottomStart).padding(8.dp))
            }
            if (progress != null) {
                LibraryCoverLabel("$progress%", Modifier.align(Alignment.BottomEnd).padding(8.dp))
            }
            Box(Modifier.align(Alignment.TopEnd).padding(8.dp)) { menu() }
        }
        Text(
            story.title,
            style = MiuixTheme.textStyles.body1,
            fontWeight = FontWeight.SemiBold,
            color = cs.onSurface,
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
        )
    }
}

private data class LibraryBadge(val model: Any, val label: String)

@Composable
private fun LibraryExtensionBadge(
    story: Story,
    installed: List<NovelBookExtension>,
    modifier: Modifier,
) {
    val badge by produceState<LibraryBadge?>(null, story.extensionId, story.storyUrl, story.source, installed) {
        value = withContext(Dispatchers.IO) {
            val extension = resolveStoryExtension(story, installed) ?: return@withContext null
            val model = extension.localIconFile()
                ?: extension.iconUrl.trim().takeIf { it.startsWith("https://") }
            model?.let { LibraryBadge(it, extension.metadata.name) }
        }
    }
    val current = badge ?: return
    val context = androidx.compose.ui.platform.LocalContext.current
    val request = remember(context, current.model) {
        val key = "ext_icon_${current.model}"
        coil.request.ImageRequest.Builder(context)
            .data(current.model)
            .size(72)
            .precision(coil.size.Precision.INEXACT)
            .memoryCacheKey(key)
            .diskCacheKey(key)
            .memoryCachePolicy(coil.request.CachePolicy.ENABLED)
            .diskCachePolicy(coil.request.CachePolicy.ENABLED)
            .allowHardware(true)
            .crossfade(false)
            .build()
    }
    AsyncImage(
        model = request,
        contentDescription = current.label,
        contentScale = ContentScale.Fit,
        modifier = modifier.size(24.dp).clip(RoundedCornerShape(6.dp)),
    )
}

private fun libraryProgressPercent(story: Story): Int? {
    val chapterProgress = story.progress.takeIf(Float::isFinite)?.coerceIn(0f, 1f) ?: 0f
    val hasProgress = chapterProgress > 0f || story.lastListenedAt > 0L ||
        story.sentenceCount > 0 || story.currentChapter > 1
    if (!hasProgress) return null
    val totalProgress = if (story.totalChapters > 0) {
        (story.currentChapter.coerceAtLeast(1) - 1 + chapterProgress) / story.totalChapters
    } else chapterProgress
    return (totalProgress.coerceIn(0f, 1f) * 100f).roundToInt()
}

@Composable
private fun LibraryCoverLabel(label: String, modifier: Modifier) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = Color.Black.copy(alpha = 0.62f),
        contentColor = Color.White,
    ) {
        Text(
            label,
            style = MiuixTheme.textStyles.footnote2,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}
