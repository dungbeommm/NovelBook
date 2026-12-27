package com.novel.book.app.presentation.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.PullToRefresh
import top.yukonga.miuix.kmp.basic.ScrollBehavior

private val refreshLabels = listOf("Kéo để làm mới", "Thả để làm mới", "Đang làm mới…", "Hoàn tất")

@Composable
internal fun ReaderPullToRefresh(
    busy: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier.fillMaxSize(),
    enabled: Boolean = true,
    headerInset: Dp = 0.dp,
    scrollBehavior: ScrollBehavior? = null,
    content: @Composable () -> Unit,
) {
    if (!enabled) {
        val nested = scrollBehavior?.let { Modifier.nestedScroll(it.nestedScrollConnection) } ?: Modifier
        Box(modifier.then(nested)) { content() }
        return
    }
    // Initial loads and incremental searches have their own loading UI.
    var pulled by remember { mutableStateOf(false) }
    LaunchedEffect(pulled, busy) {
        if (pulled && !busy) {
            // Allow the request to enter its loading state, including feeds launched by produceState.
            delay(150)
            pulled = false
        }
    }
    PullToRefresh(
        isRefreshing = pulled,
        onRefresh = {
            if (!busy && !pulled) {
                pulled = true
                onRefresh()
            }
        },
        modifier = modifier,
        contentPadding = PaddingValues(top = headerInset),
        topAppBarScrollBehavior = scrollBehavior,
        refreshTexts = refreshLabels,
        content = content,
    )
}
