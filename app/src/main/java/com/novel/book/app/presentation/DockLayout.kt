package com.novel.book.app.presentation

import android.content.Context
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import com.novel.book.app.model.Tab
import com.novel.book.app.presentation.components.ReaderIcons
import com.novel.book.app.presentation.components.ReaderIconButton
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text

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
    fun move(tab: Tab, adjacent: Tab) {
        order = order.toMutableList().apply { java.util.Collections.swap(this, indexOf(tab), indexOf(adjacent)) }
        prefs.edit().putString("order", order.joinToString(",") { it.name }).apply()
    }
    fun toggle(tab: Tab) {
        hidden = if (tab in hidden) hidden - tab else hidden + tab
        prefs.edit().putString("hidden", hidden.joinToString(",") { it.name }).apply()
    }
}

@Composable
internal fun DockLayoutButton(vm: PlayerViewModel) {
    var show by remember { mutableStateOf(false) }
    ReaderGlassHeaderButton(onClick = { show = true }) { Icon(ReaderIcons.Tune, "Tùy chỉnh thanh điều hướng") }
    ReaderBottomSheet(show = show, title = "Thanh điều hướng", onDismissRequest = { show = false }) {
        val layout = vm.dockLayout
        val available = readerTabs(vm.currentUi().videoUnlocked)
        val rows = layout.order.filter { it in available }
        rows.forEachIndexed { i, tab ->
            key(tab) {
                var rowHeight by remember { mutableIntStateOf(1) }
                Row(Modifier.fillMaxWidth().onSizeChanged { rowHeight = it.height.coerceAtLeast(1) }
                    .padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(44.dp).pointerInput(tab, available) {
                        var distance = 0f
                        detectDragGesturesAfterLongPress(onDragStart = { distance = 0f }) { change, delta ->
                            change.consume()
                            distance += delta.y
                            if (kotlin.math.abs(distance) >= rowHeight) {
                                val current = layout.order.filter { it in available }
                                val step = if (distance > 0) 1 else -1
                                current.getOrNull(current.indexOf(tab) + step)?.let { layout.move(tab, it) }
                                distance = 0f
                            }
                        }
                    }, contentAlignment = Alignment.Center) {
                        Icon(ReaderIcons.ListView, "Giữ và kéo để đổi thứ tự")
                    }
                    Text(when(tab) {
                        Tab.HOME -> "Trang chủ"
                        Tab.LIBRARY -> "Thư viện"
                        Tab.MUSIC -> "Nhạc"
                        Tab.VIDEO -> "Phim"
                        Tab.SETTINGS -> "Cài đặt"
                        Tab.SEARCH -> ""
                    }, Modifier.weight(1f))
                    if (tab != Tab.HOME && tab != Tab.SETTINGS) {
                        ReaderIconButton(onClick = { layout.toggle(tab) }) {
                            Icon(if (tab in layout.hidden) ReaderIcons.Hide else ReaderIcons.Show, "Ẩn hoặc hiện")
                        }
                    }
                    ReaderIconButton(enabled = i > 0, onClick = { layout.move(tab, rows[i-1]) }) {
                        Icon(ReaderIcons.ExpandLess,"Lên")
                    }
                    ReaderIconButton(enabled = i < rows.lastIndex, onClick = { layout.move(tab, rows[i+1]) }) {
                        Icon(ReaderIcons.ExpandMore1,"Xuống")
                    }
                }
            }
        }
    }
}
