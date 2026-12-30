package com.novel.book.app.presentation

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import sh.calvin.reorderable.ReorderableColumn
import com.novel.book.app.presentation.components.ReaderBasicComponent
import com.novel.book.app.presentation.components.readerNavigationItems
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.ui.unit.dp
import com.novel.book.app.model.Tab
import com.novel.book.app.presentation.components.ReaderIcons
import com.novel.book.app.presentation.components.ReaderIconButton
import top.yukonga.miuix.kmp.basic.Icon

internal fun orderedRoots(order: List<Tab>, hidden: Set<Tab>, unlocked: Boolean, current: Tab): List<Tab> {
    val available = readerTabs(unlocked)
    return (order + available).distinct().filter {
        it in available && (it == current || it == Tab.HOME || it == Tab.SETTINGS || it !in hidden)
    }
}

internal class DockLayout(context: Context) {
    private val prefs = context.getSharedPreferences("reader_dock_order", Context.MODE_PRIVATE)
    private fun load(key: String) = prefs.getString(key, "").orEmpty().split(",")
        .mapNotNull { name -> readerTabs(true).find { it.name == name } }
    var order by mutableStateOf((load("order") + readerTabs(true)).distinct())
        private set
    var hidden by mutableStateOf(load("hidden").toSet())
        private set
    fun visible(unlocked: Boolean, current: Tab) = orderedRoots(order, hidden, unlocked, current)
    fun move(tab: Tab, target: Tab) {
        order = reorderDock(order, tab, target)
        prefs.edit().putString("order", order.joinToString(",") { it.name }).apply()
    }

    fun toggle(tab: Tab) {
        hidden = if (tab in hidden) hidden - tab else hidden + tab
        prefs.edit().putString("hidden", hidden.joinToString(",") { it.name }).apply()
    }
}

internal fun reorderDock(order: List<Tab>, tab: Tab, target: Tab): List<Tab> {
    val destination = order.indexOf(target)
    if (destination < 0 || tab !in order || tab == target) return order
    return order.toMutableList().apply {
        remove(tab)
        add(destination, tab)
    }
}

@Composable
internal fun DockOrderSettings(layout: DockLayout, unlocked: Boolean) {
    val tabs = layout.order.filter { it in readerTabs(unlocked) }
    val items = readerNavigationItems(unlocked, tabs).toMap()
    val feedback = LocalHapticFeedback.current
    val colors = MiuixTheme.colorScheme
    ReorderableColumn(
        list = tabs,
        onSettle = { from, to -> layout.move(tabs[from], tabs[to]) },
        onMove = { feedback.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick) },
    ) { index, tab, dragging ->
        key(tab) {
            ReorderableItem {
                val item = items.getValue(tab)
                val optional = tab != Tab.HOME && tab != Tab.SETTINGS
                val hidden = optional && tab in layout.hidden
                val tint = if (hidden) colors.disabledOnSurface else colors.onSurface
                ReaderBasicComponent(
                    title = item.label,
                    summary = if (hidden) "Đã ẩn" else null,
                    holdDownState = dragging,
                    modifier = Modifier.longPressDraggableHandle().semantics {
                        customActions = listOfNotNull(
                            tabs.getOrNull(index - 1)?.let { prev ->
                                CustomAccessibilityAction("Chuyển lên") { layout.move(tab, prev); true }
                            },
                            tabs.getOrNull(index + 1)?.let { next ->
                                CustomAccessibilityAction("Chuyển xuống") { layout.move(tab, next); true }
                            },
                        )
                    },
                    startAction = { Icon(item.icon, null, Modifier.padding(end = 12.dp).size(24.dp), tint) },
                    endActions = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (optional) ReaderIconButton(onClick = { layout.toggle(tab) }) {
                                Icon(if (hidden) ReaderIcons.Hide else ReaderIcons.Show,
                                    (if (hidden) "Hiện " else "Ẩn ") + item.label, tint = tint)
                            }
                            Icon(ReaderIcons.DrawerListHandle, "Giữ và kéo để xếp lại",
                                Modifier.padding(start = 10.dp).size(24.dp), colors.onSurfaceVariantActions)
                        }
                    },
                    insideMargin = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }
    }
}
