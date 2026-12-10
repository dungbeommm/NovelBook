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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.novel.book.app.engine.extensions.NovelBookExtension
import com.novel.book.app.model.Story
import com.novel.book.app.model.StorySourceType
import com.novel.book.app.model.placeholderStory
import com.novel.book.app.presentation.ReaderGlassHeaderButton
import com.novel.book.app.presentation.ReaderOverflowMenu
import com.novel.book.app.presentation.ReaderPageBackdrop
import com.novel.book.app.presentation.ReaderTopAppBar
import com.novel.book.app.presentation.LocalBottomBarInset
import com.novel.book.app.presentation.PlayerViewModel
import com.novel.book.app.presentation.UiState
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
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.novel.book.app.presentation.ReaderAnchoredPopup

private enum class LibraryCategory(val label: String) {
    ALL("Tất cả"),
    TEXT("Truyện chữ"),
    COMICS("Truyện tranh");

    fun includes(story: Story): Boolean = when (this) {
        ALL -> true
        TEXT -> !story.isComic
        COMICS -> story.isComic
    }
}

@Composable
fun LibraryScreen(vm: PlayerViewModel, ui: UiState) {
    val epubPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(vm::importEpub)
    }
    val openEpubPicker = {
        epubPicker.launch(arrayOf("application/epub+zip", "application/zip"))
    }
    var selectedCategory by rememberSaveable { mutableStateOf(LibraryCategory.ALL) }
    var filterOpen by remember { mutableStateOf(false) }
    val showComics = selectedCategory == LibraryCategory.COMICS
    val tabState = rememberSaveableStateHolder()
    val allStories = remember(ui.libraryItems, ui.activeStory) {
        vm.libraryStories("all").filterNot { it.id == placeholderStory.id }
    }
    val inProgress = remember(ui.libraryItems, ui.activeStory) {
        vm.libraryStories("reading").filterNot { it.id == placeholderStory.id }
    }
    val category = remember(allStories, selectedCategory) { allStories.filter(selectedCategory::includes) }
    val reading = ui.libFilter == "reading"
    val stories = if (reading) inProgress.filter(selectedCategory::includes) else category
    val progressLabel = when (selectedCategory) {
        LibraryCategory.ALL -> "Đang đọc hoặc nghe"
        LibraryCategory.TEXT -> "Đang nghe"
        LibraryCategory.COMICS -> "Đang đọc"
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
                        ReaderOverflowMenu(
                            description = "Bộ lọc thư viện",
                            triggerIcon = ReaderIcons.Tune,
                            show = filterOpen,
                            onShowChange = { filterOpen = it },
                            actions = buildList {
                                add(ReaderMenuAction("Mọi tiến độ", selected = !reading) { vm.setLibFilter("all") })
                                add(ReaderMenuAction(progressLabel, selected = reading) { vm.setLibFilter("reading") })
                                if (!showComics) add(ReaderMenuAction("Nhập EPUB", ReaderIcons.Import, onClick = openEpubPicker))
                            },
                        )
                    },
                    bottomContent = {
                        ReaderFilterTabs(
                            tabs = LibraryCategory.entries.map { it.label },
                            selectedTabIndex = selectedCategory.ordinal,
                            onTabSelected = { selectedCategory = LibraryCategory.entries[it] },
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
                                    Text("Chưa có truyện • $progressLabel")
                                }
                            }
                        }
                        items(stories, key = Story::id, contentType = { "book" }) { story ->
                            val ext = remember(story.extensionId, story.storyUrl, ui.novelbook.installed) {
                                resolveStoryExtension(story, ui.novelbook.installed)
                            }
                            BookCard(
                                story = story,
                                extension = ext,
                                showProgressBar = ui.showCoverProgress,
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
    category: LibraryCategory,
    modifier: Modifier = Modifier,
    onPaste: () -> Unit,
    onEpub: () -> Unit,
) {
    val cs = MiuixTheme.colorScheme
    val comics = category == LibraryCategory.COMICS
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
                        LibraryCategory.ALL -> "Thư viện chưa có truyện"
                        LibraryCategory.TEXT -> "Chưa có truyện chữ"
                        LibraryCategory.COMICS -> "Chưa có truyện tranh"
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
    extension: NovelBookExtension? = null,
    showProgressBar: Boolean,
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

    val menu: @Composable () -> Unit = {
        ReaderAnchoredPopup(
            show = menuExpanded,
            onDismissRequest = { menuExpanded = false },
            maxHeight = 220.dp,
            minWidth = 216.dp,
            sampleBackdrop = false,
            anchor = {
                IconButton(
                    onClick = { menuExpanded = true },
                    minWidth = 32.dp,
                    minHeight = 32.dp,
                    cornerRadius = 16.dp,
                    backgroundColor = if (wide) cs.surfaceContainerHigh else Color.Black.copy(alpha = 0.42f),
                ) {
                    Icon(
                        ReaderIcons.More,
                        contentDescription = "Tuỳ chọn truyện",
                        tint = if (wide) cs.onSurface else Color.White,
                        modifier = Modifier.size(16.dp),
                    )
                }
            },
        ) {
            BasicComponent(
                title = "Thông tin truyện",
                onClick = {
                    haptics.tap()
                    menuExpanded = false
                    onClick()
                },
                startAction = { Icon(ReaderIcons.Read, null) },
            )
            BasicComponent(
                title = if (story.isComic) "Đọc tiếp" else "Nghe tiếp",
                onClick = {
                    haptics.tap()
                    menuExpanded = false
                    onPlay()
                },
                startAction = { Icon(if (story.isComic) ReaderIcons.Book else ReaderIcons.Play, null) },
            )
            BasicComponent(
                title = "Xoá khỏi tủ",
                onClick = {
                    haptics.tick()
                    menuExpanded = false
                    onDelete()
                },
                titleColor = BasicComponentDefaults.titleColor(cs.error),
                startAction = { Icon(ReaderIcons.Delete, null, tint = cs.error) },
            )
        }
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
                    showProgressBar = showProgressBar,
                    sizeHintPx = 160,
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
                    val subtitle = listOfNotNull(
                        story.author.takeIf { it.isNotBlank() },
                        story.totalChapters.takeIf { it > 0 }?.let { "$it chương" },
                    ).joinToString(" · ")
                    if (subtitle.isNotEmpty()) {
                        Text(
                            subtitle,
                            style = MiuixTheme.textStyles.footnote2,
                            color = cs.onSurfaceVariantSummary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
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
                showProgressBar = showProgressBar,
                sizeHintPx = 420,
            )
            val extLogoModel: Any? = remember(extension) {
                extension?.localIconFile()
                    ?: extension?.iconUrl?.trim()?.takeIf { it.startsWith("https://") }
            }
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
            } else if (extLogoModel != null) {
                val context = LocalContext.current
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .size(26.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = 0.36f))
                        .padding(2.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(extLogoModel)
                            .crossfade(true)
                            .build(),
                        contentDescription = extension?.metadata?.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(6.dp)),
                    )
                }
            }
            if (story.totalChapters > 0) {
                Surface(
                    modifier = Modifier.align(Alignment.BottomStart).padding(8.dp),
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.62f),
                    contentColor = Color.White,
                ) {
                    Text(
                        text = "C${story.totalChapters}",
                        style = MiuixTheme.textStyles.footnote2,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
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
