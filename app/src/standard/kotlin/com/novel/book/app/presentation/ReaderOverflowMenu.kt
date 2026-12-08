package com.novel.book.app.presentation

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.novel.book.app.presentation.components.ReaderIcons
import com.novel.book.app.presentation.components.ReaderMenuAction
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.ListPopupColumn
import top.yukonga.miuix.kmp.basic.PopupPositionProvider
import top.yukonga.miuix.kmp.window.WindowListPopup

@Composable
internal fun ReaderOverflowMenu(
    description: String,
    show: Boolean,
    onShowChange: (Boolean) -> Unit,
    actions: List<ReaderMenuAction>,
) {
    Box {
        IconButton(onClick = { onShowChange(!show) }) { Icon(ReaderIcons.More, description) }
        WindowListPopup(
            show = show,
            onDismissRequest = { onShowChange(false) },
            alignment = PopupPositionProvider.Align.End,
            enableWindowDim = false,
            maxHeight = 240.dp,
        ) {
            ListPopupColumn {
                actions.forEach { action ->
                    BasicComponent(
                        title = action.title,
                        startAction = { Icon(action.icon, null) },
                        onClick = {
                            onShowChange(false)
                            action.onClick()
                        },
                    )
                }
            }
        }
    }
}
