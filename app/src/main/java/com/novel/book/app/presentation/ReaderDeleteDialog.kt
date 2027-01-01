package com.novel.book.app.presentation

import androidx.compose.foundation.layout.*
import com.novel.book.app.presentation.components.readerModalTextButtonColors
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole

@Composable
internal fun ReaderDeleteDialog(
    title: String,
    summary: String,
    onDismiss: () -> Unit,
    enabled: Boolean = true,
    options: @Composable () -> Unit = {},
    onConfirm: () -> Unit,
) {
    val glass = useMiuixGlass()
    ReaderDialog(true, title, onDismiss, summary) {
        Column(Modifier.fillMaxWidth()) {
            options()
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                for (delete in listOf(false, true)) {
                    val role = if (delete) GlassDialogButtonRole.Destructive else GlassDialogButtonRole.Normal
                    val action = if (delete) onConfirm else onDismiss
                    val text = if (delete) "Xóa" else "Hủy"
                    val modifier = Modifier.weight(1f).height(50.dp)
                    if (glass) {
                        GlassDialogButton(action, modifier, enabled = !delete || enabled, role = role, cornerRadius = 16.dp) {
                            Text(text)
                        }
                    } else {
                        TextButton(text = text, onClick = action, modifier = modifier, enabled = !delete || enabled,
                            colors = readerModalTextButtonColors(role))
                    }
                }
            }
        }
    }
}
