package com.novel.book.app.presentation.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.novel.book.app.model.Tab
import com.novel.book.app.model.TaskbarStyle
import com.novel.book.app.model.placeholderStory
import com.novel.book.app.presentation.PlayerViewModel
import com.novel.book.app.presentation.UiState
import com.novel.book.app.presentation.collectAsStateSafe
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.FloatingNavigationBar
import top.yukonga.miuix.kmp.basic.FloatingNavigationBarItem
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator

private fun navigationItems() = listOf(
    Triple(Tab.HOME, "Trang chủ", Icons.Outlined.Home),
    Triple(Tab.LIBRARY, "Thư viện", Icons.Outlined.LibraryBooks),
    Triple(Tab.SEARCH, "Tìm kiếm", Icons.Outlined.Search),
    Triple(Tab.SETTINGS, "Cài đặt", Icons.Outlined.Settings),
)

@Composable
fun NbFloatingDock(
    vm: PlayerViewModel,
    ui: UiState,
    currentTab: Tab,
    onSelectTab: (Tab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val story = ui.activeStory?.takeIf { it.id != placeholderStory.id && it.id != ui.hiddenMiniPlayerStoryId }
    val compact = ui.taskbarStyle == TaskbarStyle.PILL_CD
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        if (story != null && !compact) {
            val progress by vm.progressUi.collectAsStateSafe()
            Card(Modifier.padding(horizontal = 16.dp).widthIn(max = 420.dp).fillMaxWidth()) {
                BasicComponent(
                    title = story.title,
                    summary = ui.chapterTitle.ifBlank { "Chương ${ui.chapterNumber}" },
                    startAction = {
                        CoverArt(story, modifier = Modifier.size(40.dp), corner = 8.dp, sizeHintPx = 128)
                    },
                    endActions = {
                        IconButton(onClick = vm::prevChapter, enabled = ui.playback.hasPrevious) {
                            Icon(Icons.Filled.FastRewind, "Chương trước")
                        }
                        IconButton(onClick = vm::togglePlay) {
                            if (ui.isBuffering) {
                                CircularProgressIndicator(size = 20.dp)
                            } else {
                                Icon(
                                    if (ui.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    if (ui.isPlaying) "Tạm dừng" else "Phát",
                                )
                            }
                        }
                        IconButton(onClick = vm::nextChapter, enabled = ui.playback.hasNext) {
                            Icon(Icons.Filled.FastForward, "Chương sau")
                        }
                    },
                    onClick = { vm.openPlayer(story) },
                )
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    progress = progress.progress.coerceIn(0f, 1f),
                )
            }
        }
        FloatingNavigationBar(modifier = Modifier.padding(top = if (story != null && !compact) 5.dp else 0.dp)) {
            navigationItems().forEach { (tab, title, image) ->
                FloatingNavigationBarItem(
                    selected = currentTab == tab,
                    icon = image,
                    label = title,
                    onClick = { if (tab != currentTab) onSelectTab(tab) },
                )
            }
            if (compact && story != null) {
                IconButton(onClick = { vm.openPlayer(story) }) {
                    Icon(Icons.Outlined.Headphones, "Mở trình phát")
                }
            }
        }
    }
}
