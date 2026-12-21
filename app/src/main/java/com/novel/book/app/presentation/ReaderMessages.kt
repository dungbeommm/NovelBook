package com.novel.book.app.presentation

import android.content.Context
import android.os.SystemClock
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext

internal val LocalReaderMessage = staticCompositionLocalOf<(String, Boolean) -> Unit> { { _, _ -> } }

@Composable
internal fun ReaderMessageHost(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val show: (String, Boolean) -> Unit = remember(context) {
        { message, isError -> showReaderToast(context, message, isError) }
    }
    CompositionLocalProvider(LocalReaderMessage provides show, content = content)
}

private var currentToast: Toast? = null
private var lastMessage: String? = null
private var lastShownAt = 0L

internal fun showReaderToast(context: Context, message: String, isError: Boolean = false) {
    val text = message.trim()
    if (text.isEmpty()) return
    val now = SystemClock.elapsedRealtime()
    if (text == lastMessage && now - lastShownAt < 1000L) return
    currentToast?.cancel()
    currentToast = Toast.makeText(
        context.applicationContext,
        text,
        if (isError) Toast.LENGTH_LONG else Toast.LENGTH_SHORT,
    ).also { it.show() }
    lastMessage = text
    lastShownAt = now
}
