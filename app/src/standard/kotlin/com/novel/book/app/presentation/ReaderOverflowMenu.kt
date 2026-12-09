package com.novel.book.app.presentation

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.vector.ImageVector
import com.novel.book.app.presentation.components.ReaderIcons
import com.novel.book.app.presentation.components.ReaderMenuAction
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.window.WindowCascadingListPopup

@Composable
internal fun ReaderOverflowMenu(
    description: String,
    show: Boolean,
    onShowChange: (Boolean) -> Unit,
    actions: List<ReaderMenuAction>,
    triggerIcon: ImageVector = ReaderIcons.More,
) {
    if (useMiuixGlass()) {
        GlassReaderOverflowMenu(description, show, onShowChange, actions, triggerIcon)
        return
    }
    Box {
        IconButton(onClick = { onShowChange(!show) }) { Icon(triggerIcon, description) }
        WindowCascadingListPopup(
            show = show,
            entries = listOf(DropdownEntry(actions.map { action ->
                DropdownItem(
                    text = action.title,
                    icon = if (action.icon != null) {
                        { modifier -> Icon(action.icon, null, modifier) }
                    } else null,
                    selected = action.selected,
                    onClick = {
                        onShowChange(false)
                        action.onClick()
                    },
                )
            })),
            onDismissRequest = { onShowChange(false) },
            enableWindowDim = false,
            maxHeight = 240.dp,
        )
    }
}
