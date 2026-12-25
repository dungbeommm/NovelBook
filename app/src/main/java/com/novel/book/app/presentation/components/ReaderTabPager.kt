package com.novel.book.app.presentation.components

import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.utils.PagerNavigationSpringSpec
import top.yukonga.miuix.kmp.utils.springAnimateToPage

/**
 * Miuix's TabRowWithContour sample uses the pager's currentPage as the selected
 * tab and its spring API for navigation. Share that contract across tab pages.
 */
@Composable
internal fun rememberReaderTabSelection(
    pager: PagerState,
    smoothAnimations: Boolean,
): (Int) -> Unit {
    val scope = rememberCoroutineScope()
    return { page ->
        if (page in 0 until pager.pageCount) {
            scope.launch {
                if (smoothAnimations) pager.springAnimateToPage(page)
                else pager.scrollToPage(page)
            }
        }
    }
}

@Composable
internal fun ReaderTabPager(
    pager: PagerState,
    modifier: Modifier = Modifier,
    content: @Composable (Int) -> Unit,
) {
    HorizontalPager(
        state = pager,
        modifier = modifier,
        // Programmatic spring transitions remain enabled; horizontal touch belongs to back navigation.
        userScrollEnabled = false,
        flingBehavior = PagerDefaults.flingBehavior(
            state = pager,
            snapAnimationSpec = PagerNavigationSpringSpec,
        ),
        key = { it },
        pageContent = { page -> content(page) },
    )
}
