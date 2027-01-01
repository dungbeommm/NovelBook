// Grouped sort menus adapted from Melox MusicSortButton.kt and LibrarySortButtons.kt
// (Inefy-03/Melox d19d5a1, GPL-3.0). The native Miuix cascading popup supplies
// both section dividers and the nested "Chế độ xem" popup; no custom menu rows.
package com.novel.book.app.presentation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.novel.book.app.presentation.components.ReaderIcons
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.glass.GlassIconDropdownMenu
import top.yukonga.miuix.kmp.glass.GlassPopupSizing
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.glass.glassPopupAnchor
import top.yukonga.miuix.kmp.glass.glassPopupAnchorContent
import top.yukonga.miuix.kmp.glass.rememberGlassPopupAnchor
import top.yukonga.miuix.kmp.window.WindowCascadingListPopup

@Composable
internal fun MusicSortMenu(music: LocalMusic) {
    val entries = buildList {
        when {
            music.category == 1 && music.browsingGroups -> {
                val config = music.albumSortConfig
                val styles = listOf(
                    MusicAlbumGridStyle.THREE to "Ảnh bìa lớn",
                    MusicAlbumGridStyle.TWO_SMALL to "Ảnh bìa nhỏ",
                )
                add(DropdownEntry(listOf(
                    DropdownItem(
                        text = "Chế độ xem",
                        children = styles.map { (style, label) ->
                            DropdownItem(
                                text = label,
                                selected = config.gridStyle == style,
                                onClick = { music.setAlbumSortConfig(config.copy(gridStyle = style)) },
                            )
                        },
                    ),
                )))
                val fields = listOf(
                    MusicAlbumSortField.ALBUM to "Tên album",
                    MusicAlbumSortField.ALBUM_ARTIST to "Nghệ sĩ album",
                    MusicAlbumSortField.SONG_COUNT to "Số bài hát",
                    MusicAlbumSortField.YEAR to "Năm",
                )
                add(DropdownEntry(fields.map { (field, label) ->
                    DropdownItem(text = label, selected = config.field == field,
                        onClick = { music.setAlbumSortConfig(config.copy(field = field)) })
                }))
                add(directionEntry(config.descending) {
                    music.setAlbumSortConfig(config.copy(descending = !config.descending))
                })
            }
            music.category == 2 && music.browsingGroups -> {
                val config = music.artistSortConfig
                val fields = listOf(
                    MusicArtistSortField.NAME to "Tên nghệ sĩ",
                    MusicArtistSortField.SONG_COUNT to "Số bài hát",
                    MusicArtistSortField.ALBUM_COUNT to "Số album",
                )
                add(DropdownEntry(fields.map { (field, label) ->
                    DropdownItem(text = label, selected = config.field == field,
                        onClick = { music.setArtistSortConfig(config.copy(field = field)) })
                }))
                add(directionEntry(config.descending) {
                    music.setArtistSortConfig(config.copy(descending = !config.descending))
                })
            }
            music.category == 3 && music.browsingGroups -> {
                val fields = listOf(
                    MusicSort.TITLE to "Tên thư mục",
                    MusicSort.COUNT to "Số bài hát",
                )
                add(DropdownEntry(fields.map { (field, label) ->
                    DropdownItem(text = label, selected = music.groupSort == field,
                        onClick = { music.groupSort = field })
                }))
                add(directionEntry(music.descending) { music.descending = !music.descending })
            }
            else -> {
                val fields = listOf(
                    MusicSort.TITLE,
                    MusicSort.ARTIST,
                    MusicSort.ALBUM,
                    MusicSort.FILE,
                    MusicSort.SIZE,
                    MusicSort.ADDED,
                    MusicSort.DURATION,
                )
                add(DropdownEntry(fields.map { field ->
                    DropdownItem(text = field.label, selected = music.songSort == field,
                        onClick = { music.songSort = field })
                }))
                add(directionEntry(music.descending) { music.descending = !music.descending })
            }
        }
        val libraryActions = buildList {
            music.playlistNames.forEach { name ->
                add(DropdownItem(
                    text = "Danh sách phát · $name",
                    onClick = {
                        music.category = 0
                        music.group = null
                        music.query = ""
                        music.playlistFilter = name
                    },
                ))
            }
            if (music.hiddenIds.isNotEmpty()) {
                add(DropdownItem(
                    text = "Hiện lại ${music.hiddenIds.size} bài đã ẩn",
                    onClick = { music.restoreHidden() },
                ))
            }
        }
        if (libraryActions.isNotEmpty()) add(DropdownEntry(libraryActions))
    }
    MusicSortDropdown(entries)
}

private fun directionEntry(descending: Boolean, onToggle: () -> Unit) =
    DropdownEntry(listOf(DropdownItem(
        text = "Giảm dần",
        selected = descending,
        onClick = onToggle,
    )))

@Composable
private fun MusicSortDropdown(entries: List<DropdownEntry>) {
    var expanded by remember { mutableStateOf(false) }
    val icon: @Composable () -> Unit = {
        Icon(ReaderIcons.Tune, "Sắp xếp", Modifier.size(22.dp))
    }
    if (useMiuixGlass()) {
        // Same root page host/anchor as GlassReaderHeaderPopup and Melox
        // GlassMenuHost. Register the popup above the scene instead of placing
        // it inside the TopAppBar's clipped bounds.
        val anchor = rememberGlassPopupAnchor()
        val menus = LocalRootPageMenus.current ?: LocalPageMenus.current
        val backdrop = LocalHeaderBackdrop.current ?: LocalOverlayBackdrop.current
        ReaderGlassHeaderButton(
            onClick = { expanded = !expanded },
            modifier = Modifier.glassPopupAnchor(
                anchor,
                cornerRadius = GlassTopAppBarDefaults.ButtonSize / 2,
                floating = true,
            ),
        ) {
            Box(Modifier.glassPopupAnchorContent(anchor)) { icon() }
        }
        val popup by rememberUpdatedState<@Composable BoxScope.() -> Unit> {
            GlassIconDropdownMenu(
                show = expanded,
                onDismissRequest = { expanded = false },
                anchor = anchor,
                anchorContent = icon,
                entries = entries,
                backdrop = backdrop,
                sizing = GlassPopupSizing(maxHeight = 432.dp),
                collapseOnSelection = true,
            )
        }
        DisposableEffect(menus, anchor) {
            menus[anchor] = { popup() }
            onDispose { menus.remove(anchor) }
        }
    } else {
        Box {
            ReaderGlassHeaderButton(onClick = { expanded = !expanded }, content = icon)
            WindowCascadingListPopup(
                show = expanded,
                entries = entries,
                onDismissRequest = { expanded = false },
                maxHeight = 432.dp,
                collapseOnSelection = true,
            )
        }
    }
}
