package com.novel.book.app.presentation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.vector.ImageVector
import com.novel.book.app.presentation.components.ReaderIcons
import com.novel.book.app.presentation.components.ReaderMenuAction
import top.yukonga.miuix.kmp.basic.DropdownArrowEndAction
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.Icon
import com.novel.book.app.presentation.components.ReaderIconButton as IconButton
import top.yukonga.miuix.kmp.window.WindowCascadingListPopup
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun ReaderOverflowMenu(
    description: String,
    show: Boolean,
    onShowChange: (Boolean) -> Unit,
    actions: List<ReaderMenuAction>,
    triggerIcon: ImageVector = ReaderIcons.More,
    inlineTrigger: Boolean = false,
    triggerSize: Dp? = null,
) {
    if (useMiuixGlass()) {
        GlassReaderOverflowMenu(description, show, onShowChange, actions, triggerIcon, inlineTrigger, triggerSize)
        return
    }
    Box {
        if (inlineTrigger) {
            Row { DropdownArrowEndAction(actionColor = MiuixTheme.colorScheme.onSurfaceVariantSummary) }
        } else {
            val buttonSize = triggerSize ?: 40.dp
            IconButton(onClick = { onShowChange(!show) }, minWidth = buttonSize, minHeight = buttonSize) {
                Icon(triggerIcon, description, modifier = if (triggerSize != null) Modifier.size(16.dp) else Modifier)
            }
        }
        WindowCascadingListPopup(
            show = show,
            entries = listOf(DropdownEntry(actions.map { it.toDropdownItem { onShowChange(false) } })),
            onDismissRequest = { onShowChange(false) },
            maxHeight = 240.dp,
        )
    }
}

internal fun ReaderMenuAction.toDropdownItem(onDismiss: () -> Unit): DropdownItem = DropdownItem(
    text = title,
    icon = when {
        customIcon != null -> customIcon
        icon != null -> { modifier -> Icon(icon, null, modifier) }
        else -> null
    },
    selected = selected,
    summary = summary,
    children = children.takeIf { it.isNotEmpty() }?.map { it.toDropdownItem(onDismiss) },
    onClick = if (children.isEmpty()) {
        {
            onDismiss()
            onClick()
        }
    } else null,
)
