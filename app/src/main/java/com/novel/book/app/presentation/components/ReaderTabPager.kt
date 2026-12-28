package com.novel.book.app.presentation.components

import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import com.novel.book.app.presentation.motion.readerTabSwipe
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.utils.PagerNavigationSpringSpec
import top.yukonga.miuix.kmp.utils.springAnimateToPage

internal data class ReaderTabSelection(
    val selectedIndex: Int,
    val onSelect: (Int) -> Unit,
)

/**
 * The native GlassSegmentedTabRow settles its indicator at selectedIndex
 * immediately after pointer release. A spring pager reports currentPage
 * only as it traverses the pages, so feeding that back can briefly send the
 * indicator to the old or an intermediate tab. Publish the requested tab
 * synchronously and retain it until the native pager transition finishes.
 */
@Composable
internal fun rememberReaderTabSelection(
    pager: PagerState,
    smoothAnimations: Boolean,
): ReaderTabSelection {
    val scope = rememberCoroutineScope()
    var requestedPage by remember(pager) { mutableStateOf<Int?>(null) }
    var generation by remember(pager) { mutableIntStateOf(0) }
    val selectedIndex = (requestedPage ?: pager.currentPage).coerceIn(0, (pager.pageCount - 1).coerceAtLeast(0))
    return ReaderTabSelection(selectedIndex) { page ->
        if (page in 0 until pager.pageCount && page != requestedPage &&
            (requestedPage != null || page != pager.currentPage)
        ) {
            generation++
            val requestGeneration = generation
            requestedPage = page
            scope.launch {
                try {
                    if (smoothAnimations) pager.springAnimateToPage(page)
                    else pager.scrollToPage(page)
                } finally {
                    if (generation == requestGeneration) requestedPage = null
                }
            }
        }
    }
}

@Composable
internal fun ReaderTabPager(
    pager: PagerState,
    modifier: Modifier = Modifier,
    selection: ReaderTabSelection? = null,
    swipeEnabled: Boolean = true,
    content: @Composable (Int) -> Unit,
) {
    HorizontalPager(
        state = pager,
        modifier = if (selection != null) {
            modifier.readerTabSwipe(selection.selectedIndex, pager.pageCount, swipeEnabled, selection.onSelect)
        } else modifier,
        // Keep native programmatic spring; unrestricted pager dragging would
        // consume a back-direction gesture at index zero.
        userScrollEnabled = false,
        flingBehavior = PagerDefaults.flingBehavior(
            state = pager,
            snapAnimationSpec = PagerNavigationSpringSpec,
        ),
        key = { it },
        pageContent = { page -> content(page) },
    )
}
