@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
)
package com.novel.book.app.presentation.screens
import com.novel.book.app.presentation.motion.BouncyOverscrollContainer
import com.novel.book.app.presentation.motion.Motion
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.statusBarsPadding

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.geometry.Offset
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Animatable
import kotlin.math.roundToInt
import androidx.compose.ui.layout.layout
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novel.book.app.SourceBrowserActivity
import com.novel.book.app.engine.extensions.NovelBookExtensionStore
import com.novel.book.app.engine.extensions.NovelBookExtension
import coil.request.ImageRequest
import coil.compose.AsyncImage
import androidx.compose.ui.layout.ContentScale
import com.novel.book.app.engine.extensions.NovelBookTab
import com.novel.book.app.engine.sources.BrowserSession
import com.novel.book.app.presentation.openExtensionsSettings
import com.novel.book.app.presentation.openStoryDetailFromSearch
import com.novel.book.app.model.UiStyle
import com.novel.book.app.model.WebSearchHit
import com.novel.book.app.presentation.LocalBottomBarInset
import com.novel.book.app.presentation.PlayerViewModel
import com.novel.book.app.presentation.UiState
import com.novel.book.app.presentation.components.CoverArt
import com.novel.book.app.presentation.components.CoverDefaults
import com.novel.book.app.presentation.components.Radii
import com.novel.book.app.presentation.components.SourceBadge
import com.novel.book.app.presentation.components.noGrayClick
import com.novel.book.app.presentation.motion.rememberHaptics
import com.novel.book.app.presentation.theme.LocalUiStyleConfig
import com.novel.book.app.presentation.theme.nbCardShape
import com.novel.book.app.presentation.theme.nbCardSurface
import com.novel.book.app.presentation.theme.nbControlShape
import com.novel.book.app.presentation.theme.nbPillButtonSurface
import com.novel.book.app.presentation.theme.rememberCoverCornerDp

/**
 * Man TIM KIEM.
 *
 * O nhap la "o thong minh":
 *  - Go chu   -> tim tren trang web dang chon.
 *  - Dan link -> nhan ra ngay va chuyen sang luong phan tich link.
 *
 * Phan dieu khien tren dau duoc ghim co dinh trong khi danh sach ket qua cuon doc.
 */
@Composable
fun SearchScreen(vm: PlayerViewModel, ui: UiState) {
    val cs = MaterialTheme.colorScheme
    val context = LocalContext.current
    val haptics = rememberHaptics()
    val q = ui.searchQuery
    val selectedExt = remember(ui.selectedWebSearchSource, ui.novelbook.installed) {
        NovelBookExtensionStore.findBySearchKey(ui.selectedWebSearchSource)
    }
    val selectedClean = remember(ui.selectedWebSearchSource, selectedExt) {
        selectedExt?.metadata?.name ?: ui.selectedWebSearchSource.removePrefix("www.")
    }
    val isLink = remember(q) { vm.isLinkQuery(q) }
    val keyboard = LocalSoftwareKeyboardController.current
    val submitSearch: () -> Unit = {
        keyboard?.hide()
        if (isLink) vm.analyzeFromSearch(q)
        else if (q.isNotBlank()) vm.searchWeb(q)
    }
    val webList = ui.webResults
    val webSources = ui.webSearchSources
    val explore = ui.searchExplore
    val hasBothExploreGroups = explore.homeTabs.isNotEmpty() && explore.genreTabs.isNotEmpty()
    val activeExploreTabs = remember(explore.homeTabs, explore.genreTabs, explore.showGenres) {
        if (explore.showGenres && explore.genreTabs.isNotEmpty()) explore.genreTabs
        else if (explore.homeTabs.isNotEmpty()) explore.homeTabs
        else explore.genreTabs
    }
    val smoothAnimations = LocalUiStyleConfig.current.smoothAnimations

    LaunchedEffect(Unit) { vm.prepareWebSearchSources() }

    val collapseScope = rememberCoroutineScope()
    val collapsibleHeightRef = remember { floatArrayOf(0f) }
    var collapseOffsetPx by remember { mutableFloatStateOf(0f) }
    var snapJob by remember { mutableStateOf<Job?>(null) }

    val filterCollapseConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val maxH = collapsibleHeightRef[0]
                if (maxH <= 1f || available.y == 0f) return Offset.Zero
                snapJob?.cancel()
                snapJob = null
                // Scrolling up (available.y < 0) hides source/genre rows; scrolling down (available.y > 0) reveals them.
                val prev = collapseOffsetPx.coerceIn(0f, maxH)
                val next = (prev - available.y).coerceIn(0f, maxH)
                val consumedDelta = prev - next
                collapseOffsetPx = next
                return Offset(0f, consumedDelta)
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                val maxH = collapsibleHeightRef[0]
                if (maxH <= 1f) return Velocity.Zero
                val current = collapseOffsetPx.coerceIn(0f, maxH)
                val frac = (current / maxH).coerceIn(0f, 1f)
                if (frac in 0.01f..0.99f) {
                    val target = if (frac >= 0.45f) maxH else 0f
                    snapJob?.cancel()
                    snapJob = collapseScope.launch {
                        val anim = Animatable(current)
                        anim.animateTo(target, tween(durationMillis = 190, easing = FastOutSlowInEasing)) {
                            collapseOffsetPx = value
                        }
                    }
                }
                return Velocity.Zero
            }
        }
    }

    BouncyOverscrollContainer(modifier = Modifier.fillMaxSize()) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(filterCollapseConnection),
    ) {
        // Stationary title + SearchField; only source & genre rows below collapse on scroll.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 6.dp),
        ) {
            SearchHeader()
            Spacer(Modifier.height(14.dp))
            SearchField(
                value = q,
                onValueChange = vm::setSearchQuery,
                onClear = { vm.setSearchQuery("") },
                onSearch = submitSearch,
                modifier = Modifier.fillMaxWidth(),
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clipToBounds()
                    .layout { measurable, constraints ->
                        val placeable = measurable.measure(constraints)
                        val fullH = placeable.height.toFloat()
                        if (fullH > 0f) {
                            collapsibleHeightRef[0] = fullH
                        }
                        val clampedOffset = collapseOffsetPx.coerceIn(0f, fullH)
                        val visibleH = (placeable.height - clampedOffset).roundToInt().coerceIn(0, placeable.height)
                        layout(placeable.width, visibleH) {
                            if (visibleH > 0) {
                                placeable.placeRelative(0, visibleH - placeable.height)
                            }
                        }
                    }
                    .graphicsLayer {
                        val maxH = collapsibleHeightRef[0]
                        val expandFraction = if (maxH > 1f) {
                            (1f - collapseOffsetPx.coerceIn(0f, maxH) / maxH).coerceIn(0f, 1f)
                        } else {
                            1f
                        }
                        alpha = ((expandFraction - 0.12f) / 0.88f).coerceIn(0f, 1f)
                    },
            ) {
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SearchSourcePicker(
                    sources = webSources,
                    selected = ui.selectedWebSearchSource,
                    onSelect = vm::selectWebSearchSource,
                    onOpenBrowser = {
                        context.startActivity(
                            Intent(context, SourceBrowserActivity::class.java)
                                .putExtra(SourceBrowserActivity.EXTRA_URL, BrowserSession.HOME_URL),
                        )
                    },
                    onOpenExtensions = { vm.openExtensionsSettings() },
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .nbPillButtonSurface(
                            containerColor = cs.primaryContainer,
                            shape = CircleShape,
                        )
                        .clip(CircleShape)
                        .semantics {
                            role = Role.Button
                            contentDescription = "Mở trình duyệt"
                        }
                        .noGrayClick {
                            keyboard?.hide()
                            haptics.tap()
                            context.startActivity(
                                Intent(context, SourceBrowserActivity::class.java)
                                    .putExtra(SourceBrowserActivity.EXTRA_URL, vm.browserUrl()),
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Outlined.Public,
                        contentDescription = null,
                        tint = cs.onPrimaryContainer,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))

            if (!isLink && q.isBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ExploreTabPopupSelector(
                        tabs = activeExploreTabs,
                        selectedTab = explore.selectedTab,
                        loading = explore.loadingTabs,
                        onSelect = { tab ->
                            haptics.tick()
                            vm.selectSearchExploreTab(tab)
                        },
                        modifier = Modifier.weight(1f),
                    )
                    if (hasBothExploreGroups) {
                        ExploreSectionToggle(
                            showGenres = explore.showGenres,
                            onSelectGenres = { genres ->
                                haptics.tick()
                                vm.switchSearchExploreSection(genres)
                            },
                        )
                    }
                    if (ui.selectedWebSearchSource.isNotBlank()) {
                        val busy = explore.loadingTabs || explore.loadingItems
                        IconButton(
                            onClick = { vm.refreshSearchExplore() },
                            enabled = !busy,
                            modifier = Modifier.size(34.dp),
                        ) {
                            androidx.compose.animation.AnimatedContent(
                                targetState = busy,
                                transitionSpec = { Motion.playPauseIconTransition(smoothAnimations) },
                                label = "searchRefreshBusy",
                            ) { isBusy ->
                                if (isBusy) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                    )
                                } else {
                                    Icon(
                                        Icons.Filled.Refresh,
                                        "Tải lại danh sách",
                                        tint = cs.onSurfaceVariant,
                                        modifier = Modifier.size(19.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
            }
            val smoothAnim = LocalUiStyleConfig.current.smoothAnimations
            androidx.compose.animation.AnimatedVisibility(
                visible = !isLink && q.isNotBlank(),
                enter = Motion.expandFadeEnter(smoothAnim),
                exit = Motion.shrinkFadeExit(smoothAnim),
            ) {
                WebSectionHeader(
                    searching = ui.webSearching,
                    sites = ui.webSitesSearched,
                    total = webList.size,
                    exact = webList.count { hit -> hit.exact },
                    onRetry = { vm.searchWeb(q) },
                )
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(
                start = 18.dp,
                end = 18.dp,
                top = 4.dp,
                bottom = 24.dp + LocalBottomBarInset.current,
            ),
        ) {
            when {
                isLink -> item(key = "link_result", contentType = "link") {
                    LinkCard(q) { vm.analyzeFromSearch(q) }
                }

                q.isBlank() -> {
                    if (webSources.isEmpty()) {
                        item(key = "no_extensions_installed", contentType = "empty") {
                            EmptyState(
                                title = "Chưa có extension truyện chữ nào được bật.\nHãy tải extension hoặc thêm kho tiện ích trong Cài đặt để khám phá và tìm truyện.",
                                actionLabel = "Tải Extension NovelBook",
                                onRetry = { vm.openExtensionsSettings() },
                            )
                        }
                    } else if (explore.loadingTabs || (explore.loadingItems && explore.items.isEmpty())) {
                        items(4, key = { "explore_skeleton_$it" }, contentType = { "skeleton" }) { SkeletonHitRow() }
                    } else if (explore.sourceKey == ui.selectedWebSearchSource && explore.items.isNotEmpty()) {
                        items(
                            explore.items,
                            key = { "explore_${explore.selectedTab?.input.orEmpty()}_${it.url}" },
                            contentType = { "webHit" },
                        ) { hit ->
                            val smooth = LocalUiStyleConfig.current.smoothAnimations
                            Box(
                                Modifier.animateItem(
                                    fadeInSpec = Motion.effectsFloat(smooth),
                                    fadeOutSpec = Motion.effectsFastFloat(smooth),
                                    placementSpec = if (smooth) Motion.ListPlacementSpring else null,
                                ),
                            ) {
                                WebHitCard(
                                    hit = hit,
                                    opening = ui.webOpeningUrl == hit.url,
                                    onClick = { vm.openStoryDetailFromSearch(hit) },
                                    onPlay = { vm.playFirstChapter(hit) },
                                    onOpenLink = { vm.analyzeFromSearch(hit.url) },
                                )
                            }
                        }
                        if (!explore.nextPage.isNullOrBlank()) {
                            item(key = "explore_load_more", contentType = "load_more") {
                                LoadMoreButtonRow(
                                    loading = explore.loadingMore,
                                    onClick = { vm.loadMoreSearchExplore() },
                                )
                            }
                        }
                    } else if (explore.error != null) {
                        item(key = "explore_error", contentType = "empty") {
                            EmptyState(
                                title = explore.error,
                                actionLabel = "Thử lại",
                                onRetry = { vm.refreshSearchExplore() },
                            )
                        }
                    }
                }

                else -> {
                    if (webList.isEmpty() && ui.webSearching) {
                        items(3, key = { index -> "web_skeleton_$index" }, contentType = { "skeleton" }) {
                            SkeletonHitRow()
                        }
                    }

                    itemsIndexed(
                        webList,
                        key = { index, hit -> "$index:${hit.url}" },
                        contentType = { _, _ -> "webHit" },
                    ) { _, hit ->
                        val smooth = LocalUiStyleConfig.current.smoothAnimations
                        Box(
                            Modifier.animateItem(
                                fadeInSpec = Motion.effectsFloat(smooth),
                                fadeOutSpec = Motion.effectsFastFloat(smooth),
                                placementSpec = if (smooth) Motion.ListPlacementSpring else null,
                            ),
                        ) {
                            WebHitCard(
                                hit = hit,
                                opening = ui.webOpeningUrl == hit.url,
                                onClick = { vm.openStoryDetailFromSearch(hit) },
                                onPlay = { vm.playFirstChapter(hit) },
                                onOpenLink = { vm.analyzeFromSearch(hit.url) },
                            )
                        }
                    }

                    if (webList.isNotEmpty() && !ui.webSearchNextPage.isNullOrBlank()) {
                        item(key = "search_load_more", contentType = "load_more") {
                            LoadMoreButtonRow(
                                loading = ui.webSearchLoadingMore,
                                onClick = { vm.loadMoreWebSearch() },
                            )
                        }
                    }

                    val err = ui.webError
                    if (!ui.webSearching && webList.isEmpty()) {
                        item(key = "web_empty", contentType = "empty") {
                            val trimmed = q.trim()
                            val searchedCurrent = ui.webSearchedQuery.equals(trimmed, ignoreCase = true) &&
                                ui.webSearchedSource == ui.selectedWebSearchSource
                            when {
                                err != null -> EmptyState(err, actionLabel = "Tìm lại") { vm.searchWeb(q) }
                                !searchedCurrent -> EmptyState(
                                    title = "Nhấn Tìm để tìm “$trimmed” trên ${selectedClean.ifBlank { "web" }}",
                                    actionLabel = "Tìm ngay",
                                    onRetry = { vm.searchWeb(q) },
                                )
                                else -> EmptyState("Không có kết quả cho “$trimmed”", actionLabel = "Tìm lại") { vm.searchWeb(q) }
                            }
                        }
                    }
                }
            }
        }
    }
}

}

@Composable
private fun ExploreTabPopupSelector(
    tabs: List<NovelBookTab>,
    selectedTab: NovelBookTab?,
    loading: Boolean,
    onSelect: (NovelBookTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    var expanded by remember { mutableStateOf(false) }
    val label = when {
        selectedTab != null -> selectedTab.title
        loading -> "Đang tải mục..."
        tabs.isNotEmpty() -> tabs.first().title
        else -> "Danh mục"
    }
    val canOpen = tabs.isNotEmpty() && !loading

    Box(modifier = modifier) {
        Surface(
            shape = CircleShape,
            color = cs.secondaryContainer.copy(alpha = 0.72f),
            modifier = Modifier
                .fillMaxWidth()
                .clip(CircleShape)
                .noGrayClick(enabled = canOpen) { expanded = true },
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = label,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSecondaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (canOpen) {
                    Icon(
                        Icons.Filled.KeyboardArrowDown,
                        contentDescription = "Chọn mục",
                        tint = cs.onSecondaryContainer,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = RoundedCornerShape(18.dp),
            containerColor = cs.surfaceContainerHigh,
            modifier = Modifier.heightIn(max = 360.dp),
        ) {
            tabs.forEach { tab ->
                val isSelected = tab == selectedTab
                DropdownMenuItem(
                    text = {
                        Text(
                            text = tab.title,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isSelected) cs.primary else cs.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    trailingIcon = if (isSelected) {
                        {
                            Icon(
                                Icons.Filled.Check,
                                contentDescription = "Đang chọn",
                                tint = cs.primary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    } else null,
                    onClick = {
                        expanded = false
                        onSelect(tab)
                    },
                )
            }
        }
    }
}

@Composable
private fun ExploreSectionToggle(
    showGenres: Boolean,
    onSelectGenres: (Boolean) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = CircleShape,
        color = cs.surfaceContainerHigh,
    ) {
        Row(
            modifier = Modifier.padding(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ExploreTogglePill(
                label = "Trang chủ",
                selected = !showGenres,
                onClick = { onSelectGenres(false) },
            )
            ExploreTogglePill(
                label = "Thể loại",
                selected = showGenres,
                onClick = { onSelectGenres(true) },
            )
        }
    }
}

@Composable
private fun ExploreTogglePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = CircleShape,
        color = if (selected) cs.primary else Color.Transparent,
        modifier = Modifier
            .clip(CircleShape)
            .noGrayClick(onClick = onClick),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) cs.onPrimary else cs.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
    }
}

@Composable
private fun LoadMoreButtonRow(
    loading: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        FilledTonalButton(
            onClick = onClick,
            enabled = !loading,
            shape = CircleShape,
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
        ) {
            if (loading) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
            }
            Text(if (loading) "Đang tải thêm..." else "Tải thêm")
        }
    }
}

/** O nhap tim kiem bo tron kieu "vien thuoc", thich ung theo UiStyle. */
@Composable
private fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    onClear: () -> Unit,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val keyboard = LocalSoftwareKeyboardController.current
    var field by remember { mutableStateOf(TextFieldValue(value)) }
    LaunchedEffect(value) {
        if (field.text != value) field = TextFieldValue(value, TextRange(value.length))
    }
    Box(
        modifier = modifier
            .heightIn(min = 56.dp)
            .nbCardSurface(shape = CircleShape, elevated = true)
            .clip(CircleShape),
    ) {
        TextField(
            value = field,
            onValueChange = { next ->
                field = next
                if (next.text != value) onValueChange(next.text)
            },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = CircleShape,
            textStyle = MaterialTheme.typography.bodyMedium,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = {
                keyboard?.hide()
                onSearch()
            }),
            placeholder = {
                Text(
                    "Nhập tên truyện, tác giả hoặc dán link",
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            leadingIcon = {
                IconButton(
                    onClick = {
                        keyboard?.hide()
                        onSearch()
                    },
                ) {
                    Icon(Icons.Filled.Search, "Tìm kiếm", tint = cs.primary)
                }
            },
            trailingIcon = {
                if (value.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(end = 4.dp),
                    ) {
                        IconButton(onClick = onClear, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Filled.Close, "Xoá", modifier = Modifier.size(18.dp))
                        }
                        Surface(
                            shape = CircleShape,
                            color = cs.primary,
                            modifier = Modifier
                                .clip(CircleShape)
                                .noGrayClick {
                                    keyboard?.hide()
                                    onSearch()
                                },
                        ) {
                            Text(
                                text = "Tìm",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = cs.onPrimary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            },
            colors = TextFieldDefaults.colors(
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent,
                disabledContainerColor = Color.Transparent,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                disabledIndicatorColor = Color.Transparent,
            ),
        )
    }
}

@Composable
private fun SearchHeader() {
    val cs = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            "Tìm kiếm",
            style = MaterialTheme.typography.headlineSmall.copy(
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
            ),
            color = cs.onSurface,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun SearchSourcePicker(
    sources: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
    onOpenBrowser: () -> Unit,
    onOpenExtensions: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    val keyboard = LocalSoftwareKeyboardController.current
    var expanded by remember { mutableStateOf(false) }
    val selectedExt = remember(selected) { NovelBookExtensionStore.findBySearchKey(selected) }
    val label = selectedExt?.metadata?.name ?: selected.removePrefix("www.").ifBlank { "Chọn web" }
    val badgeDomain = selectedExt?.effectiveDomain()?.ifBlank { selectedExt.metadata.name } ?: selected
    val pickerShape = nbControlShape(16.dp)

    Row(
        modifier = modifier
            .heightIn(min = 54.dp)
            .nbPillButtonSurface(
                containerColor = cs.secondaryContainer,
                shape = pickerShape,
            )
            .clip(pickerShape)
            .noGrayClick {
                keyboard?.hide()
                haptics.tap()
                expanded = true
            }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ExtensionOrSourceIcon(ext = selectedExt, fallbackDomain = badgeDomain, fallbackLabel = selectedExt?.metadata?.name.orEmpty(), size = 28.dp, corner = 8.dp)
        Text(
            "Nguồn: $label",
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
            fontWeight = FontWeight.SemiBold,
            color = cs.onSecondaryContainer,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Icon(
            Icons.Filled.KeyboardArrowDown,
            contentDescription = "Chọn nguồn tìm kiếm",
            tint = cs.onSecondaryContainer,
            modifier = Modifier.size(20.dp),
        )
    }

    if (expanded) {
        SearchSourceSheet(
            sources = sources,
            selected = selected,
            onDismiss = {
                keyboard?.hide()
                expanded = false
            },
            onSelect = { domain ->
                haptics.tick()
                expanded = false
                onSelect(domain)
            },
            onOpenBrowser = {
                haptics.tap()
                expanded = false
                onOpenBrowser()
            },
            onOpenExtensions = {
                haptics.tap()
                expanded = false
                onOpenExtensions()
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SearchSourceSheet(
    sources: List<String>,
    selected: String,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
    onOpenBrowser: () -> Unit,
    onOpenExtensions: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val style = LocalUiStyleConfig.current.style
    val keyboard = LocalSoftwareKeyboardController.current
    val distinctSources = remember(sources, selected) {
        sources.distinct().sortedBy { if (it == selected) 0 else 1 }
    }
    val maxHeight = LocalConfiguration.current.screenHeightDp.dp * 0.78f
    val tileShape = nbCardShape(18.dp)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = cs.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        modifier = Modifier.statusBarsPadding().displayCutoutPadding().imePadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxHeight)
                .padding(start = 18.dp, end = 18.dp, bottom = 20.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "Chọn nguồn tìm kiếm",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Medium,
                        color = cs.onSurface,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "${distinctSources.size} nguồn · Chạm để chọn nhanh",
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant,
                    )
                }
                IconButton(onClick = { keyboard?.hide(); onDismiss() }) {
                    Icon(Icons.Filled.Close, "Đóng chọn nguồn")
                }
            }
            Spacer(Modifier.height(14.dp))
            if (distinctSources.isEmpty()) {
                Box(
                    Modifier.fillMaxWidth().padding(vertical = 28.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "Chưa có extension hỗ trợ tìm kiếm",
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant,
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 12.dp),
                ) {
                    gridItems(distinctSources, key = { it }, contentType = { "source" }) { domain ->
                        val isSelected = domain == selected
                        val ext = remember(domain) { NovelBookExtensionStore.findBySearchKey(domain) }
                        val cleanDomain = ext?.metadata?.name ?: domain.removePrefix("www.")
                        val badgeHost = ext?.effectiveDomain()?.ifBlank { ext.metadata.name } ?: domain
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .nbCardSurface(
                                    shape = tileShape,
                                    containerColor = if (isSelected) cs.primaryContainer else cs.surfaceContainerLowest,
                                    active = isSelected,
                                )
                                .then(
                                    if (style == UiStyle.MD3) {
                                        Modifier.border(
                                            width = if (isSelected) 1.5.dp else 1.dp,
                                            color = if (isSelected) cs.primary else cs.outlineVariant,
                                            shape = tileShape,
                                        )
                                    } else {
                                        Modifier
                                    },
                                )
                                .clip(tileShape)
                                .semantics { this.selected = isSelected }
                                .noGrayClick {
                                    keyboard?.hide()
                                    onSelect(domain)
                                }
                                .padding(horizontal = 10.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ExtensionOrSourceIcon(ext = ext, fallbackDomain = badgeHost, fallbackLabel = ext?.metadata?.name.orEmpty(), size = 32.dp, corner = 10.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    cleanDomain,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (isSelected) cs.onPrimaryContainer else cs.onSurface,
                                )
                                if (ext != null) {
                                    Text(
                                        "NovelBook · ${ext.effectiveDomain().ifBlank { "ext" }}",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isSelected) cs.onPrimaryContainer.copy(alpha = 0.78f) else cs.onSurfaceVariant,
                                    )
                                }
                            }
                            if (isSelected) {
                                Icon(
                                    Icons.Filled.Check,
                                    contentDescription = "Đang chọn",
                                    tint = cs.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }
            HorizontalDivider(color = cs.outlineVariant)
            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = {
                    keyboard?.hide()
                    onOpenExtensions()
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp),
                shape = CircleShape,
                border = BorderStroke(1.dp, cs.outlineVariant),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = cs.onSurface,
                ),
            ) {
                Icon(Icons.Filled.Add, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Quản lý & tải Extension NovelBook", fontWeight = FontWeight.Medium)
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    keyboard?.hide()
                    onOpenBrowser()
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp),
                shape = CircleShape,
                border = BorderStroke(1.dp, cs.outlineVariant),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = cs.onSurface,
                ),
            ) {
                Icon(Icons.Outlined.Public, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Mở trình duyệt web", fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun WebSectionHeader(
    searching: Boolean,
    sites: Int,
    total: Int,
    exact: Int,
    onRetry: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Public, null, tint = cs.primary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                "Kết quả từ web",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = cs.onSurface,
            )
            Spacer(Modifier.weight(1f))
            if (searching) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
            } else {
                IconButton(onClick = onRetry, modifier = Modifier.size(44.dp)) {
                    Icon(
                        Icons.Filled.Refresh,
                        "Tìm lại",
                        tint = cs.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (exact > 0) Pill("$exact đúng tên", cs.primary)
            if (total > 0) Pill("$total kết quả", cs.onSurfaceVariant)
            if (searching) {
                Pill(if (sites > 0) "Đang quét $sites nguồn" else "Đang quét…", cs.tertiary)
            } else if (sites > 0) {
                Pill("$sites nguồn", cs.onSurfaceVariant)
            }
        }

        if (searching) {
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(3.dp))
        }
    }
}

@Composable
private fun Pill(text: String, color: Color) {
    Surface(shape = CircleShape, color = color.copy(alpha = 0.14f)) {
        Text(
            text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
        )
    }
}

@Composable
private fun WebHitCard(
    hit: WebSearchHit,
    opening: Boolean,
    onPlay: () -> Unit,
    onOpenLink: () -> Unit,
    onClick: () -> Unit = onPlay,
) {
    val cs = MaterialTheme.colorScheme
    val highlight = hit.exact
    val cardShape = nbCardShape(20.dp)
    val coverCorner = rememberCoverCornerDp().coerceAtMost(12.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .nbCardSurface(
                shape = cardShape,
                containerColor = if (highlight) cs.primary.copy(alpha = 0.07f) else null,
            )
            .clip(cardShape)
            .noGrayClick(enabled = !opening, onClick = onClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CoverArt(
            colorHex = CoverDefaults.colorForKey(hit.url),
            imageUrl = hit.coverUrl,
            modifier = Modifier.width(64.dp).height(84.dp),
            corner = coverCorner,
            sizeHintPx = 192,
            fallbackKey = hit.url,
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                hit.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium,
                color = cs.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (hit.author.isNotBlank()) {
                Text(
                    hit.author,
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (hit.exact) {
                    Box(Modifier.align(Alignment.CenterVertically)) {
                        Pill("Đúng tên", cs.primary)
                    }
                } else if (hit.matchLabel.isNotBlank()) {
                    Box(Modifier.align(Alignment.CenterVertically)) {
                        Pill(hit.matchLabel, cs.onSurfaceVariant)
                    }
                }
                if (hit.source.isNotBlank()) {
                    Row(
                        modifier = Modifier.align(Alignment.CenterVertically),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val hitExt = remember(hit.source) { NovelBookExtensionStore.findBySearchKey(hit.source) }
                        ExtensionOrSourceIcon(ext = hitExt, fallbackDomain = hit.source, fallbackLabel = hitExt?.metadata?.name.orEmpty(), size = 18.dp, corner = 5.dp)
                        Spacer(Modifier.width(5.dp))
                        Text(
                            hit.source.removePrefix("www."),
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (hit.mirrors.isNotEmpty()) {
                    Text(
                        "+${hit.mirrors.size} nguồn",
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.CenterVertically),
                    )
                }
            }
        }
        Spacer(Modifier.width(4.dp))
        IconButton(onClick = onOpenLink, modifier = Modifier.size(40.dp)) {
            Icon(
                Icons.Outlined.Link,
                "Xem liên kết",
                tint = cs.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(Modifier.width(2.dp))
        if (opening) {
            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            }
        } else {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .nbPillButtonSurface(
                        containerColor = cs.primary,
                        shape = CircleShape,
                    )
                    .clip(CircleShape)
                    .semantics {
                        role = Role.Button
                        contentDescription = "Nghe chương 1"
                    }
                    .noGrayClick(onClick = onPlay),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Filled.PlayArrow,
                    contentDescription = null,
                    tint = cs.onPrimary,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

@Composable
private fun SkeletonHitRow() {
    val cs = MaterialTheme.colorScheme
    val cardShape = nbCardShape(16.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .alpha(0.58f)
            .nbCardSurface(shape = cardShape)
            .clip(cardShape)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = RoundedCornerShape(Radii.xs),
            color = cs.onSurface.copy(alpha = 0.10f),
            content = {},
            modifier = Modifier.size(56.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Surface(
                shape = CircleShape,
                color = cs.onSurface.copy(alpha = 0.10f),
                content = {},
                modifier = Modifier.fillMaxWidth(0.75f).height(13.dp),
            )
            Spacer(Modifier.height(8.dp))
            Surface(
                shape = CircleShape,
                color = cs.onSurface.copy(alpha = 0.10f),
                content = {},
                modifier = Modifier.fillMaxWidth(0.45f).height(11.dp),
            )
        }
    }
}

@Composable
private fun LinkCard(url: String, onAnalyze: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val cardShape = nbCardShape(18.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .nbCardSurface(shape = cardShape)
            .clip(cardShape)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Link, null, tint = cs.primary)
            Spacer(Modifier.width(10.dp))
            Text(
                "Đây là một liên kết",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = cs.onSurface,
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            url,
            style = MaterialTheme.typography.bodySmall,
            color = cs.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = onAnalyze,
            shape = CircleShape,
            modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp),
        ) {
            Icon(Icons.Filled.PlayArrow, null, Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Phân tích và nghe ngay")
        }
    }
}

@Composable
private fun EmptyState(
    title: String,
    actionLabel: String = "Tìm lại",
    onRetry: (() -> Unit)? = null,
) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(shape = CircleShape, color = cs.primary.copy(alpha = 0.10f)) {
            Icon(
                Icons.Outlined.Info,
                null,
                tint = cs.primary,
                modifier = Modifier.padding(12.dp).size(22.dp),
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = cs.onSurface,
            textAlign = TextAlign.Center,
        )
        if (onRetry != null) {
            Spacer(Modifier.height(14.dp))
            OutlinedButton(
                onClick = onRetry,
                shape = CircleShape,
                border = BorderStroke(1.dp, cs.outlineVariant),
            ) {
                Icon(Icons.Filled.Refresh, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(actionLabel)
            }
        }
    }
}

@Composable
private fun ExtensionOrSourceIcon(
    ext: NovelBookExtension?,
    fallbackDomain: String,
    fallbackLabel: String,
    size: androidx.compose.ui.unit.Dp,
    corner: androidx.compose.ui.unit.Dp,
) {
    val context = LocalContext.current
    val model: Any? = remember(ext?.id, ext?.iconUrl) {
        ext?.localIconFile() ?: ext?.iconUrl?.takeIf { it.startsWith("https://") }
    }
    if (model != null) {
        AsyncImage(
            model = ImageRequest.Builder(context)
                .data(model)
                .crossfade(true)
                .build(),
            contentDescription = fallbackLabel.ifBlank { fallbackDomain },
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(corner)),
        )
    } else {
        SourceBadge(domain = fallbackDomain, label = fallbackLabel, size = size)
    }
}
