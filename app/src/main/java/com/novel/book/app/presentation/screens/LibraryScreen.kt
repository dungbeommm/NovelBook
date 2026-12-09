package com.novel.book.app.presentation.screens
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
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
import com.novel.book.app.presentation.components.ReaderMenuAction
import com.novel.book.app.presentation.components.collapseHeaderOnScroll
import com.novel.book.app.presentation.components.ReaderHeaderMorphSlot
import com.novel.book.app.presentation.ReaderPageBackdrop
import com.novel.book.app.presentation.ReaderTopAppBar
import com.novel.book.app.presentation.LocalBottomBarInset
import com.novel.book.app.presentation.PlayerViewModel
import com.novel.book.app.presentation.UiState
import com.novel.book.app.presentation.components.CoverArt
import com.novel.book.app.presentation.components.ReaderIcons
import com.novel.book.app.presentation.components.ReaderFilterTabs
import com.novel.book.app.presentation.components.ReaderPageGutter
import com.novel.book.app.presentation.components.noGrayClick
import com.novel.book.app.presentation.components.noGrayCombinedClick
import com.novel.book.app.presentation.motion.Motion
import com.novel.book.app.presentation.motion.rememberHaptics
import com.novel.book.app.presentation.openStoryDetail
import com.novel.book.app.presentation.useReaderWideLayout
import com.novel.book.app.presentation.theme.LocalUiStyleConfig
import com.novel.book.app.presentation.theme.nbCardShape
import com.novel.book.app.presentation.theme.nbCardSurface
import com.novel.book.app.presentation.theme.rememberCoverCornerDp
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.novel.book.app.presentation.ReaderAnchoredPopup

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun LibraryScreen(vm: PlayerViewModel, ui: UiState) {
    val epubPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(vm::importEpub)
    }
    val openEpubPicker = {
        epubPicker.launch(arrayOf("application/epub+zip", "application/zip"))
    }
    val stories = remember(ui.libraryItems, ui.libFilter, ui.activeStory) { vm.libraryStories() }
    val totalCount = remember(ui.libraryItems) {
        ui.libraryItems.count { it.id != placeholderStory.id }
    }
    val readingCount = remember(ui.libraryItems, ui.activeStory) {
        val active = ui.activeStory
        ui.libraryItems
            .asSequence()
            .filter { it.id != placeholderStory.id }
            .map { if (active != null && it.id == active.id) active else it }
            .count { it.lastListenedAt > 0L || it.progress > 0f || it.sentenceIndex > 0 || it.chapterTitle.isNotBlank() }
    }

    val wide = useReaderWideLayout()
    var filtersExpanded by rememberSaveable { mutableStateOf(true) }
    val smooth = LocalUiStyleConfig.current.smoothAnimations
    var showLibraryActions by remember { mutableStateOf(false) }
    val scrollBehavior = MiuixScrollBehavior()
    ReaderPageBackdrop { backdropModifier ->
        SharedTransitionLayout(Modifier.fillMaxSize()) {
            Scaffold(
                modifier = Modifier.fillMaxSize()
                    .collapseHeaderOnScroll(
                        onCollapse = { filtersExpanded = false },
                        onExpand = { filtersExpanded = true },
                    )
                    .nestedScroll(scrollBehavior.nestedScrollConnection),
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                topBar = {
                    ReaderTopAppBar(
                        title = "Thư viện",
                        scrollBehavior = scrollBehavior,
                        actions = {
                            ReaderHeaderMorphSlot(!filtersExpanded, expandedSlot = false, smooth = smooth) { morph ->
                                ReaderGlassHeaderButton(
                                    onClick = { filtersExpanded = true },
                                    enabled = !filtersExpanded,
                                    modifier = morph,
                                ) {
                                    Icon(ReaderIcons.Tune, "Mở bộ lọc thư viện")
                                }
                            }
                            if (wide) {
                                ReaderOverflowMenu(
                                    description = "Thao tác thư viện",
                                    show = showLibraryActions,
                                    onShowChange = { showLibraryActions = it },
                                    actions = listOf(
                                        ReaderMenuAction("Nhập EPUB", ReaderIcons.Import, openEpubPicker),
                                        ReaderMenuAction("Dán liên kết", ReaderIcons.Paste, vm::openPaste),
                                    ),
                                )
                            } else {
                                ReaderGlassHeaderButton(onClick = openEpubPicker) {
                                    Icon(ReaderIcons.Import, "Nhập EPUB")
                                }
                                ReaderGlassHeaderButton(onClick = vm::openPaste) {
                                    Icon(ReaderIcons.Paste, "Dán liên kết")
                                }
                            }
                        },
                        bottomContent = {
                            ReaderHeaderMorphSlot(filtersExpanded, expandedSlot = true, smooth = smooth) { morph ->
                                ReaderFilterTabs(
                                    tabs = listOf("Tất cả ($totalCount)", "Đang nghe ($readingCount)"),
                                    selectedTabIndex = if (ui.libFilter == "reading") 1 else 0,
                                    onTabSelected = { vm.setLibFilter(if (it == 1) "reading" else "all") },
                                    modifier = Modifier.padding(horizontal = ReaderPageGutter, vertical = 6.dp)
                                        .then(if (wide) Modifier.widthIn(max = 340.dp) else Modifier)
                                        .fillMaxWidth().then(morph),
                                )
                            }
                        },
                    )
                },
            ) { insets ->
                AnimatedContent(
                    targetState = Pair(stories.isEmpty(), ui.libFilter),
                    modifier = Modifier.fillMaxSize().then(backdropModifier),
                    transitionSpec = { Motion.tabFadeThroughTransform(smooth) },
                    label = "libraryContentFadeThrough",
                ) { (isEmpty, _) ->
                    if (isEmpty) {
                        EmptyLibrary(
                            modifier = Modifier.fillMaxSize().padding(top = insets.calculateTopPadding()),
                            onPaste = vm::openPaste,
                            onEpub = openEpubPicker,
                        )
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = if (wide) 230.dp else 132.dp),
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(if (wide) 10.dp else 20.dp),
                            contentPadding = PaddingValues(
                                start = ReaderPageGutter,
                                end = ReaderPageGutter,
                                top = insets.calculateTopPadding() + 8.dp,
                                bottom = 24.dp + LocalBottomBarInset.current,
                            ),
                        ) {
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
}

@Composable
private fun EmptyLibrary(
    modifier: Modifier = Modifier,
    onPaste: () -> Unit,
    onEpub: () -> Unit,
) {
    val cs = MiuixTheme.colorScheme
    val cardShape = nbCardShape(28.dp)
    Box(
        modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(
                start = 24.dp,
                end = 24.dp,
                top = 8.dp,
                bottom = 8.dp + LocalBottomBarInset.current,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .nbCardSurface(shape = cardShape)
                .clip(cardShape)
                .padding(horizontal = 28.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier
                    .size(76.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(cs.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    ReaderIcons.Book,
                    contentDescription = null,
                    modifier = Modifier.size(34.dp),
                    tint = cs.onPrimaryContainer,
                )
            }
            Spacer(Modifier.height(18.dp))
            Text(
                "Bắt đầu tủ sách của bạn",
                style = MiuixTheme.textStyles.title2,
                fontWeight = FontWeight.SemiBold,
                color = cs.onSurface,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "Dán liên kết truyện online hoặc nhập sách EPUB từ thiết bị.",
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
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = onEpub,
                modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp),
            ) {
                Icon(ReaderIcons.Import, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Nhập EPUB", maxLines = 1, overflow = TextOverflow.Ellipsis)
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

@OptIn(ExperimentalFoundationApi::class)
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
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(if (wide) cs.surfaceContainerHigh else Color.Black.copy(alpha = 0.42f))
                        .semantics {
                            role = Role.Button
                            contentDescription = "Tuỳ chọn truyện"
                        }
                        .noGrayClick(onClick = { menuExpanded = true }),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        ReaderIcons.More,
                        contentDescription = null,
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
                title = "Nghe tiếp",
                onClick = {
                    haptics.tap()
                    menuExpanded = false
                    onPlay()
                },
                startAction = { Icon(ReaderIcons.Play, null) },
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
    if (wide) {
        val shape = nbCardShape(16.dp)
        Row(
            modifier.fillMaxWidth().nbCardSurface(shape = shape).clip(shape)
                .noGrayCombinedClick(onClick = onClick, onLongClick = {
                    haptics.tick()
                    menuExpanded = true
                })
                .padding(10.dp),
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
        return
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .noGrayCombinedClick(
                onClick = onClick,
                onLongClick = {
                    haptics.tick()
                    menuExpanded = true
                },
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth()) {
            CoverArt(
                story = story,
                corner = coverCorner,
                modifier = Modifier.fillMaxWidth().aspectRatio(0.70f),
                showProgressBar = false,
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
        Spacer(Modifier.height(8.dp))
        Text(
            story.title,
            style = MiuixTheme.textStyles.title4,
            fontWeight = FontWeight.SemiBold,
            color = cs.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        )
    }
}
