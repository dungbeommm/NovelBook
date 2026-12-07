@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.novel.book.app.presentation.screens
import androidx.compose.animation.AnimatedContent

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import com.novel.book.app.engine.extensions.NovelBookExtension
import com.novel.book.app.model.Story
import com.novel.book.app.model.StorySourceType
import com.novel.book.app.model.placeholderStory
import com.novel.book.app.presentation.LocalBottomBarInset
import com.novel.book.app.presentation.PlayerViewModel
import com.novel.book.app.presentation.UiState
import com.novel.book.app.presentation.openStoryDetail
import com.novel.book.app.presentation.components.CoverArt
import com.novel.book.app.presentation.components.noGrayClick
import com.novel.book.app.presentation.components.noGrayCombinedClick
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import com.novel.book.app.presentation.motion.BouncyOverscrollContainer
import com.novel.book.app.presentation.motion.Motion
import com.novel.book.app.presentation.motion.bouncyTitleHeader
import com.novel.book.app.presentation.motion.rememberHaptics
import com.novel.book.app.presentation.theme.LocalUiStyleConfig
import com.novel.book.app.presentation.theme.nbCardShape
import com.novel.book.app.presentation.theme.nbCardSurface
import com.novel.book.app.presentation.theme.nbControlShape
import com.novel.book.app.presentation.theme.nbPillButtonSurface
import com.novel.book.app.presentation.theme.rememberCoverCornerDp

@Composable
fun LibraryScreen(vm: PlayerViewModel, ui: UiState) {
    val cs = MaterialTheme.colorScheme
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

    BouncyOverscrollContainer(modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 18.dp, top = 14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Thư viện",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = cs.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .bouncyTitleHeader(),
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        HeaderCircleAction(
                            icon = Icons.Outlined.UploadFile,
                            label = "Nhập EPUB",
                            containerColor = cs.secondaryContainer,
                            contentColor = cs.onSecondaryContainer,
                            onClick = openEpubPicker,
                        )
                        HeaderCircleAction(
                            icon = Icons.Outlined.ContentPaste,
                            label = "Dán liên kết",
                            containerColor = cs.primaryContainer,
                            contentColor = cs.onPrimaryContainer,
                            onClick = vm::openPaste,
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "$totalCount truyện · $readingCount đang nghe",
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant,
                )
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LibraryFilterPill(
                    label = "Tất cả $totalCount",
                    selected = ui.libFilter == "all",
                    onClick = { vm.setLibFilter("all") },
                )
                LibraryFilterPill(
                    label = "Đang nghe $readingCount",
                    selected = ui.libFilter == "reading",
                    onClick = { vm.setLibFilter("reading") },
                )
            }
            Spacer(Modifier.height(14.dp))
        }

        val smooth = LocalUiStyleConfig.current.smoothAnimations
        AnimatedContent(
            targetState = Pair(stories.isEmpty(), ui.libFilter),
            modifier = Modifier.weight(1f).fillMaxWidth(),
            transitionSpec = { Motion.tabFadeThroughTransform(smooth) },
            label = "libraryContentFadeThrough",
        ) { (isEmpty, _) ->
            if (isEmpty) {
                EmptyLibrary(
                    modifier = Modifier.fillMaxSize(),
                    onPaste = vm::openPaste,
                    onEpub = openEpubPicker,
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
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
private fun HeaderCircleAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .nbPillButtonSurface(
                containerColor = containerColor,
                shape = CircleShape,
            )
            .clip(CircleShape)
            .semantics {
                role = Role.Button
                contentDescription = label
            }
            .noGrayClick(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun LibraryFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val smooth = LocalUiStyleConfig.current.smoothAnimations
    val pillShape = nbControlShape(50.dp)
    val bg by animateColorAsState(
        targetValue = if (selected) cs.secondaryContainer else cs.secondaryContainer.copy(alpha = 0f),
        animationSpec = Motion.effectsColor(smooth),
        label = "libPillBg",
    )
    val fg by animateColorAsState(
        targetValue = if (selected) cs.onSecondaryContainer else cs.onSurfaceVariant,
        animationSpec = Motion.effectsColor(smooth),
        label = "libPillFg",
    )
    val border by animateColorAsState(
        targetValue = if (selected) cs.outlineVariant.copy(alpha = 0f) else cs.outlineVariant,
        animationSpec = Motion.effectsColor(smooth),
        label = "libPillBorder",
    )

    Row(
        modifier = Modifier
            .nbPillButtonSurface(
                containerColor = bg,
                borderColor = border,
                shape = pillShape,
            )
            .clip(pillShape)
            .semantics {
                role = Role.Tab
                this.selected = selected
            }
            .noGrayClick(onClick = onClick)
            .animateContentSize(animationSpec = Motion.spatialSize(smooth))
            .padding(horizontal = 14.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AnimatedVisibility(
            visible = selected,
            enter = expandHorizontally(animationSpec = Motion.spatialSize(smooth)) + fadeIn(Motion.effectsFloat(smooth)),
            exit = shrinkHorizontally(animationSpec = Motion.spatialSize(smooth)) + fadeOut(Motion.effectsFastFloat(smooth)),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Check, contentDescription = null, tint = fg, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Medium,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun EmptyLibrary(
    modifier: Modifier = Modifier,
    onPaste: () -> Unit,
    onEpub: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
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
                    Icons.Outlined.AutoStories,
                    contentDescription = null,
                    modifier = Modifier.size(34.dp),
                    tint = cs.onPrimaryContainer,
                )
            }
            Spacer(Modifier.height(18.dp))
            Text(
                "Bắt đầu tủ sách của bạn",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = cs.onSurface,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "Dán liên kết truyện online hoặc nhập sách EPUB từ thiết bị.",
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = onPaste,
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp),
            ) {
                Icon(Icons.Outlined.ContentPaste, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Dán liên kết", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = onEpub,
                shape = CircleShape,
                border = BorderStroke(1.dp, cs.outlineVariant),
                modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp),
            ) {
                Icon(Icons.Outlined.UploadFile, null, Modifier.size(18.dp))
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
    onClick: () -> Unit,
    onPlay: () -> Unit = onClick,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    val coverCorner = rememberCoverCornerDp()
    val menuBtnShape = RoundedCornerShape(13.dp)
    var menuExpanded by remember(story.id) { mutableStateOf(false) }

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
                        Icon(Icons.Outlined.MenuBook, null, Modifier.size(12.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "EPUB",
                            style = MaterialTheme.typography.labelSmall,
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
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
            Box(Modifier.align(Alignment.TopEnd).padding(8.dp)) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.42f))
                        .semantics {
                            role = Role.Button
                            contentDescription = "Tuỳ chọn truyện"
                        }
                        .noGrayClick(onClick = { menuExpanded = true }),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Outlined.MoreVert,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp),
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                ) {
                    DropdownMenuItem(
                        text = { Text("Thông tin truyện") },
                        leadingIcon = { Icon(Icons.Outlined.MenuBook, null) },
                        onClick = {
                            haptics.tap()
                            menuExpanded = false
                            onClick()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Nghe tiếp") },
                        leadingIcon = { Icon(Icons.Filled.PlayArrow, null) },
                        onClick = {
                            haptics.tap()
                            menuExpanded = false
                            onPlay()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Xoá khỏi tủ", color = cs.error) },
                        leadingIcon = { Icon(Icons.Outlined.Delete, null, tint = cs.error) },
                        onClick = {
                            haptics.tick()
                            menuExpanded = false
                            onDelete()
                        },
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            story.title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = cs.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        )
    }
}
