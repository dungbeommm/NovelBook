package com.novel.book.app.presentation

import android.media.MediaMetadataRetriever
import com.novel.book.app.model.PlayerBackdropStyle
import com.novel.book.app.model.DynamicFlowColorMode
import top.yukonga.miuix.kmp.preference.SwitchPreference
import android.os.Build
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.novel.book.app.presentation.components.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Icon

@Composable
internal fun MusicTrackActions(music: LocalMusic, song: Song, browse: (Int, String) -> Unit) {
    val context = LocalContext.current
    val rows = music.actionRows
    var info by remember(song.id) { mutableStateOf(false) }
    fun close() {
        music.actionSong = null
        music.actionRows = emptyList()
    }
    PlayerBottomSheet(if (info) "Thông tin bài hát" else "Tùy chọn", {
        if (info) info = false else close()
    }) {
        key(info) {
            PlayerSheetColumn {
                PlayerSheetCard {
                    ReaderBasicComponent(title = song.title, summary = song.artist,
                        startAction = { AlbumArt(song, Modifier.padding(end = 12.dp).size(54.dp)) },
                        endActions = { MusicQualityBadge(song) })
                }
                if (info) {
                    MusicFileDetails(song)
                    ReaderTextButton("Quay lại", { info = false }, Modifier.fillMaxWidth())
                } else {
                    PlayerSheetCard {
                        if (!music.expanded) TrackAction("Phát ngay", ReaderIcons.MusicPlay) {
                            close()
                            music.play(song, rows)
                        }
                        if (song.id != music.current?.id) TrackAction("Phát tiếp theo", ReaderIcons.MusicNext) {
                            close()
                            music.enqueue(song, true)
                        }
                        if (music.queue.none { it.id == song.id }) TrackAction("Thêm vào hàng đợi", ReaderIcons.Add) {
                            close()
                            music.enqueue(song, false)
                        }
                        TrackAction("Album", ReaderIcons.Music1, song.album) { close(); browse(1, song.album) }
                        TrackAction("Nghệ sĩ", ReaderIcons.Audio, song.artist) { close(); browse(2, song.artist) }
                        TrackAction("Thư mục", ReaderIcons.Folder, song.folder) { close(); browse(3, song.folder) }
                    }
                    PlayerSheetCard {
                        if (music.expanded) {
                            val look = music.appearance
                            val immersive = look.cover == MusicCover.IMMERSIVE
                            ReaderDropdownPreference(title = "Kiểu bìa", items = MusicCover.entries.map { it.label },
                                selectedIndex = look.cover.ordinal,
                                onSelectedIndexChange = { music.updateAppearance(look.copy(cover = MusicCover.entries[it])) })
                            if (look.cover != MusicCover.CIRCLE) SwitchPreference(title = "Cho phép bìa chữ nhật",
                                checked = if (immersive) look.immersiveRectangular else look.rectangular,
                                onCheckedChange = { music.updateAppearance(if (immersive) look.copy(immersiveRectangular = it)
                                    else look.copy(rectangular = it)) })
                            if (!immersive) {
                                val styles = PlayerBackdropStyle.entries
                                ReaderDropdownPreference(title = "Kiểu nền", items = styles.map { it.label },
                                    selectedIndex = music.musicBackdropStyle.ordinal,
                                    onSelectedIndexChange = { music.changeBackdrop(styles[it]) })
                            }
                            if (immersive || music.musicBackdropStyle == PlayerBackdropStyle.DYNAMIC_FLOW) {
                                val modes = DynamicFlowColorMode.entries
                                ReaderDropdownPreference(title = if (immersive) "Màu nền Immersive" else "Màu nền động",
                                    items = modes.map { it.label }, selectedIndex = look.colorMode.ordinal,
                                    onSelectedIndexChange = { music.updateAppearance(if (immersive) look.copy(immersive = modes[it])
                                        else look.copy(flow = modes[it])) })
                            }
                            if (!immersive) SwitchPreference(title = "Lật bìa khi đổi bài", checked = look.flip,
                                onCheckedChange = { music.updateAppearance(look.copy(flip = it)) })
                        }
                        if (music.expanded) TrackAction("Lời bài hát", ReaderIcons.EditSubtitle) {
                            close()
                            music.pane = "Lời bài hát"
                        }
                        TrackAction("Chia sẻ", ReaderIcons.Share) { close(); shareMusic(context, music, song) }
                        TrackAction("Thông tin bài hát", ReaderIcons.Info) { info = true }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackAction(title: String, icon: ImageVector, detail: String? = null, action: () -> Unit) {
    ReaderBasicComponent(title = title, summary = detail, onClick = action,
        startAction = { Icon(icon, null, Modifier.padding(end = 14.dp).size(23.dp)) })
}

@Composable
private fun MusicFileDetails(song: Song) {
    val context = LocalContext.current
    val metadata by produceState(emptyMap<String, String>(), song) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val input = MediaMetadataRetriever()
                try {
                    input.setDataSource(context, song.id.toUri())
                    buildMap {
                        input.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST)?.let { put("Nghệ sĩ album", it) }
                        val bitrate = input.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toIntOrNull() ?: song.bitrate
                        if (bitrate > 0) put("Tốc độ bit", "${bitrate / 1000} kbps")
                        if (Build.VERSION.SDK_INT >= 31) {
                            input.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)?.toIntOrNull()
                                ?.takeIf { it > 0 }?.let { put("Tần số lấy mẫu", "${it / 1000f} kHz") }
                            input.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITS_PER_SAMPLE)?.toIntOrNull()
                                ?.takeIf { it > 0 }?.let { put("Độ sâu bit", "$it bit") }
                        }
                    }
                } finally { input.release() }
            }.getOrDefault(emptyMap())
        }
    }
    PlayerSheetCard {
        ReaderBasicComponent(title = "Album", summary = song.album)
        ReaderBasicComponent(title = "Thời lượng", summary = musicTime(song.duration))
        ReaderBasicComponent(title = "Định dạng", summary = song.filename.substringAfterLast('.', song.mime).uppercase())
        if (song.sizeBytes > 0) ReaderBasicComponent(title = "Kích thước",
            summary = android.text.format.Formatter.formatFileSize(context, song.sizeBytes))
        metadata.forEach { (label, value) -> ReaderBasicComponent(title = label, summary = value) }
        ReaderBasicComponent(title = "Tên tệp", summary = song.filename)
        ReaderBasicComponent(title = "Vị trí", summary = song.folder)
    }
}
