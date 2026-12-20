package com.novel.book.app.presentation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.SnackbarDuration
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState

internal val LocalReaderMessage = staticCompositionLocalOf<(String, Boolean) -> Unit> { { _, _ -> } }

@Composable
internal fun ReaderMessageHost(
    state: SnackbarHostState = remember { SnackbarHostState() },
    bottomClearance: Dp = 0.dp,
    content: @Composable () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val show: (String, Boolean) -> Unit = remember(state, scope) {
        { message, isError ->
            scope.launch { state.showReaderMessage(message, isError) }
        }
    }
    Box(Modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalReaderMessage provides show, content = content)
        SnackbarHost(
            state = state,
            modifier = Modifier.align(Alignment.BottomCenter)
                .navigationBarsPadding().imePadding().padding(bottom = bottomClearance),
        )
    }
}

internal suspend fun SnackbarHostState.showReaderMessage(message: String, isError: Boolean = false) {
    showSnackbar(message, duration = if (isError) SnackbarDuration.Long else SnackbarDuration.Short)
}
