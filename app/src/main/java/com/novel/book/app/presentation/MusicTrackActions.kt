package com.novel.book.app.presentation

import android.content.Intent
import android.media.MediaMetadataRetriever
import android.os.Build
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.basic.Text
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.vectorResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownItem
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.novel.book.app.presentation.components.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Icon

@Composable
internal fun MusicTrackActions(music: LocalMusic, song: Song, browse: (Int, String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var page by remember(song.id) { mutableStateOf("") }
    var confirm by remember { mutableStateOf(false) }
    fun close() {
        music.actionSong = null
    }
    fun message(text: String) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
    val uri = song.id.toUri()
    val deletion = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        if (it.resultCode == android.app.Activity.RESULT_OK) {
            music.fileDeleted(song)
            close()
        }
    }
    // Query once per sheet/resume, off the UI thread. The actual installed apps
    // populate native dropdown entries before any popup opens.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val enabledEditors = MusicExternalAction.entries.filter { music.optionEnabled(it.optionKey, true) }
    var editorChoices by remember(song.id, enabledEditors) { mutableStateOf<List<MusicExternalAction>?>(null) }
    val latestSong by rememberUpdatedState(song)
    LaunchedEffect(song.id, song.metadataRevision, enabledEditors, lifecycle) {
        if (enabledEditors.isEmpty()) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            editorChoices = withContext(Dispatchers.IO) {
                installedMusicExternalEditors(context, latestSong).filter { it in enabledEditors }
            }
        }
    }
    var pendingEditor by rememberSaveable(song.id) { mutableStateOf<MusicExternalAction?>(null) }
    val edit = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        val action = pendingEditor
        pendingEditor = null
        if (action?.edits == true) music.onExternalMetadataReturned(song.id)
    }
    fun launchEditor(action: MusicExternalAction, writeApproved: Boolean = false) {
        pendingEditor = action
        val opened = runCatching { musicExternalEditorIntents(context, song, action)
            .filter { context.canOpenMusicExternalEditor(it) } }.getOrDefault(emptyList())
            .any { intent ->
                if (writeApproved && action.edits) intent.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                runCatching { edit.launch(intent) }.isSuccess
            }
        if (!opened) {
            pendingEditor = null
            message("Không mở được ${action.label}. Kiểm tra phiên bản và quyền truy cập tệp của ứng dụng đó.")
        }
    }
    val writeAccess = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        val action = pendingEditor
        pendingEditor = null
        if (action != null && it.resultCode == android.app.Activity.RESULT_OK) launchEditor(action, writeApproved = true)
        else message("Chưa cấp quyền chỉnh sửa tệp nhạc")
    }
    fun chooseEditor(action: MusicExternalAction) {
        if (pendingEditor != null) return
        val canOpen = runCatching {
            musicExternalEditorIntents(context, song, action).any(context::canOpenMusicExternalEditor)
        }.getOrDefault(false)
        if (!canOpen) return message("${action.label} chưa hỗ trợ mở trình chỉnh sửa từ NovelBook. Thử cập nhật ứng dụng.")
        val audioUri = song.externalEditorUri() ?: return message("Không đọc được tệp nhạc")
        if (action.edits && Build.VERSION.SDK_INT >= 30 && audioUri.authority == MediaStore.AUTHORITY &&
            !context.canWriteMusicEditorUri(audioUri)) {
            val request = runCatching {
                MediaStore.createWriteRequest(context.contentResolver, listOf(audioUri))
            }.getOrNull()
            if (request != null) {
                pendingEditor = action
                if (runCatching { writeAccess.launch(IntentSenderRequest.Builder(request.intentSender).build()) }.isSuccess) return
                pendingEditor = null
            }
            // The external editor can request its own scoped access if the provider rejects
            // a write request. Never grant more than the original single-track URI.
        }
        launchEditor(action)
    }
    var lyricBusy by remember(song.id) { mutableStateOf(false) }
    fun lyricOperation(action: suspend () -> Unit) {
        if (lyricBusy) return
        lyricBusy = true
        scope.launch {
            try {
                action()
            } catch (error: Exception) {
                if (error is kotlinx.coroutines.CancellationException) throw error
                message("Không đọc được tệp lời bài hát")
            } finally {
                lyricBusy = false
            }
        }
    }
    val lyricsPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) lyricOperation {
            music.importLyrics(song, uri)
            message("Đã nhập lời bài hát")
        }
    }
    fun delete() {
        if (Build.VERSION.SDK_INT >= 30 && uri.authority == MediaStore.AUTHORITY) {
            runCatching {
                val request = MediaStore.createDeleteRequest(context.contentResolver, listOf(uri))
                deletion.launch(IntentSenderRequest.Builder(request.intentSender).build())
            }.onFailure { message("Không thể yêu cầu xóa tệp này") }
        } else scope.launch {
            val removed = withContext(Dispatchers.IO) {
                runCatching {
                    if (android.provider.DocumentsContract.isDocumentUri(context, uri))
                        android.provider.DocumentsContract.deleteDocument(context.contentResolver, uri)
                    else context.contentResolver.delete(uri, null, null) > 0
                }.getOrDefault(false)
            }
            if (removed) { music.fileDeleted(song); close() }
            else message("Không xóa được tệp. Hãy kiểm tra quyền ghi của nguồn nhạc.")
        }
    }
    PlayerBottomSheet(page.takeIf { it.isNotEmpty() }, { if (page.isEmpty()) close() else page = "" }) {
        key(page) {
            PlayerSheetColumn {
                PlayerSheetCard {
                    ReaderBasicComponent(startAction = { AlbumArt(song, Modifier.padding(end = 12.dp).size(56.dp), 8.dp) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(song.title, Modifier.weight(1f, fill = false), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            MusicQualityBadge(song)
                        }
                        Text("${song.artist} · ${song.album}", style = top.yukonga.miuix.kmp.theme.MiuixTheme.textStyles.body2,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                when (page) {
                    "Thông tin bài hát" -> MusicFileDetails(song)
                    "Lời bài hát" -> PlayerSheetCard {
                        var delay by remember(song.id) { mutableIntStateOf(music.lyricDelayFor(song)) }
                        PreciseSliderPreference(title = "Độ trễ", value = delay.toFloat(), defaultValue = 0f,
                            valueRange = -5000f..5000f, steps = 99, inputUnit = "ms",
                            valueText = { "${it.roundToInt()} ms" },
                            onValueChange = {
                                delay = (it / 100).roundToInt() * 100
                                music.setTrackLyricDelay(song, delay, persist = false)
                            },
                            onValueChangeFinished = { music.setTrackLyricDelay(song, delay) })
                        ReaderArrowPreference(title = "Chọn tệp lời",
                            summary = "LRC, SPL, TTML, YRC, KRC, QRC, LYS, SRT, VTT hoặc TXT",
                            enabled = !lyricBusy, onClick = { lyricsPicker.launch(arrayOf("*/*")) })
                        ReaderArrowPreference(title = "Dùng lại lời tự động",
                            summary = "Bỏ bản lời nhập thủ công của bài này",
                            enabled = !lyricBusy, onClick = {
                                lyricOperation {
                                    music.restoreLyrics(song)
                                    message("Đã dùng lại lời tự động")
                                }
                            })
                    }
                    "Danh sách phát" -> PlayerSheetCard {
                        var name by remember { mutableStateOf("") }
                        fun add(title: String) {
                            music.addToPlaylist(title, song)
                            message("Đã thêm vào $title")
                            close()
                        }
                        ReaderThemedTextField(value = name, onValueChange = { name = it.replace("\n", " ").take(64) },
                            label = "Tên danh sách mới", modifier = Modifier.fillMaxWidth().padding(12.dp))
                        ReaderTextButton("Tạo và thêm", { if (name.isNotBlank()) add(name.trim()) }, Modifier.fillMaxWidth())
                        music.playlistNames.forEach { title -> TrackAction(title, ReaderIcons.Playlist) { add(title) } }
                    }
                    else -> PlayerSheetCard {
                        ReaderSheetActionDropdown(
                            title = "Thêm vào hàng đợi",
                            startAction = { Icon(ReaderIcons.AddCircle, null, Modifier.padding(end = 14.dp).size(24.dp)) },
                            entry = DropdownEntry(listOf(
                                DropdownItem(
                                    text = "Phát tiếp theo",
                                    icon = { Icon(ReaderIcons.MusicNext, null, it) },
                                    onClick = { music.enqueue(song, true); close() },
                                ),
                                DropdownItem(
                                    text = "Thêm vào cuối",
                                    icon = { Icon(ReaderIcons.Add, null, it) },
                                    onClick = { music.enqueue(song, false); close() },
                                ),
                            )),
                        )
                        TrackAction("Thêm vào danh sách phát", ReaderIcons.CopyEditPoint) { page = "Danh sách phát" }
                        TrackAction("Album: ${song.album}", ReaderIcons.Album) { close(); browse(1, song.album) }
                        TrackAction("Nghệ sĩ: ${song.artist}", ReaderIcons.ContactsFill) { close(); browse(2, song.artist) }
                        TrackAction("Thư mục: ${song.folder}", ReaderIcons.Folder) { close(); browse(3, song.folder) }
                        if (enabledEditors.isNotEmpty()) ReaderSheetActionDropdown(
                            title = "Chỉnh sửa siêu dữ liệu",
                            startAction = { Icon(ReaderIcons.Edit, null, Modifier.padding(end = 14.dp).size(24.dp)) },
                            summary = when {
                                editorChoices == null -> "Đang kiểm tra ứng dụng đã cài…"
                                editorChoices.orEmpty().isEmpty() -> "Không tìm thấy ứng dụng chỉnh sửa đã cài"
                                else -> null
                            },
                            enabled = pendingEditor == null && !editorChoices.isNullOrEmpty(),
                            entry = DropdownEntry(editorChoices.orEmpty().map { action ->
                                val image = ImageVector.vectorResource(action.icon)
                                DropdownItem(
                                    text = action.label,
                                    icon = { Icon(image, null, it) },
                                    onClick = { chooseEditor(action) },
                                )
                            }),
                        )
                        TrackAction("Chia sẻ", ReaderIcons.Share) { close(); shareMusic(context, music, song) }
                        TrackAction("Lời bài hát", ReaderIcons.TextExtraction) { page = "Lời bài hát" }
                        TrackAction("Thông tin bài hát", ReaderIcons.Info) { page = "Thông tin bài hát" }
                        TrackAction("Ẩn bài hát", ReaderIcons.Hide) { music.hideSong(song); close(); message("Có thể hiện lại trong menu sắp xếp") }
                        TrackAction("Xóa bài hát", ReaderIcons.Delete) { confirm = true }
                    }
                }
                if (page.isNotEmpty()) ReaderTextButton("Quay lại", { page = "" }, Modifier.fillMaxWidth())
            }
        }
    }
    if (confirm) ReaderDeleteDialog("Xóa tệp nhạc?", "Tệp “${song.filename}” sẽ bị xóa khỏi thiết bị.", { confirm = false }) {
        confirm = false
        delete()
    }
}

@Composable
private fun TrackAction(title: String, icon: ImageVector, action: () -> Unit) {
    ReaderBasicComponent(onClick = action,
        startAction = { Icon(icon, null, Modifier.padding(end = 14.dp).size(24.dp)) }) {
        Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis,
            style = top.yukonga.miuix.kmp.theme.MiuixTheme.textStyles.headline1)
    }
}

@Composable
internal fun musicMetadata(song: Song): Map<String, String> {
    val context = LocalContext.current
    val metadata by key(song.id) { produceState(emptyMap<String, String>(), song) {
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
    }
    return metadata
}

@Composable
private fun MusicFileDetails(song: Song) {
    val context = LocalContext.current
    val metadata = musicMetadata(song)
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
