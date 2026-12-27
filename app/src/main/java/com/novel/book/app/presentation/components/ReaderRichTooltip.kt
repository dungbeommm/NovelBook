package com.novel.book.app.presentation.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.RichTooltipBox
import top.yukonga.miuix.kmp.basic.rememberTooltipState
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun ReaderRichTooltip(tip: ReaderTip) {
    val state = rememberTooltipState(isPersistent = true)
    val scope = rememberCoroutineScope()
    RichTooltipBox(
        title = tip.title,
        text = tip.explanation,
        actionText = "Đã hiểu",
        state = state,
    ) {
        Box(
            modifier = Modifier.size(48.dp).clickable(role = Role.Button) {
                if (state.isVisible) state.dismiss() else scope.launch { state.show() }
            },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                ReaderIcons.Info,
                contentDescription = "Giải thích ${tip.title}",
                modifier = Modifier.size(18.dp),
                tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
            )
        }
    }
}
