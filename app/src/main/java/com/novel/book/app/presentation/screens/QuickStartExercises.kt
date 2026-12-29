package com.novel.book.app.presentation.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.novel.book.app.model.ComicReadingMode
import com.novel.book.app.presentation.PlayerViewModel
import com.novel.book.app.presentation.ReaderDialog
import com.novel.book.app.presentation.ReaderDropdownPreference
import com.novel.book.app.presentation.ReaderGlassHeaderButton
import com.novel.book.app.presentation.UiState
import com.novel.book.app.presentation.components.ReaderFilterTabs
import com.novel.book.app.presentation.components.ReaderIcons
import com.novel.book.app.presentation.components.ReaderSearchField
import java.io.IOException
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.novel.book.app.presentation.components.ReaderBasicComponent as BasicComponent
import com.novel.book.app.presentation.components.ReaderButton as Button
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Surface
import com.novel.book.app.presentation.components.ReaderMaterialSurface
import top.yukonga.miuix.kmp.basic.Text
import com.novel.book.app.presentation.components.ReaderArrowPreference as ArrowPreference
import top.yukonga.miuix.kmp.preference.RadioButtonPreference
import com.novel.book.app.presentation.components.PreciseSliderPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.novel.book.app.presentation.components.readerModalButtonColors
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole

internal data class QuickStartRestoreActions(
    val busy: Boolean,
    val feedback: String?,
    val openBackupFile: () -> Unit,
    val openDrive: () -> Unit,
)

@Composable
internal fun rememberQuickStartRestore(vm: PlayerViewModel, ui: UiState): QuickStartRestoreActions {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var feedback by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingBackupUri by rememberSaveable { mutableStateOf<String?>(null) }
    var importing by remember { mutableStateOf(false) }
    val google = rememberGoogleAccountFlow(vm, ui) { feedback = it }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        pendingBackupUri = uri?.toString()
    }
    AccountConfirmationDialog(
        show = pendingBackupUri != null,
        title = "Khôi phục từ tệp sao lưu?",
        summary = "Thư viện, tiến độ và cài đặt sẽ được cập nhật theo dữ liệu trong tệp.",
        confirmLabel = "Khôi phục",
        onDismiss = { pendingBackupUri = null },
        onConfirm = {
            val uri = pendingBackupUri?.let(Uri::parse)
            pendingBackupUri = null
            if (uri != null) {
                importing = true
                feedback = "Đang đọc tệp sao lưu…"
                scope.launch {
                    try {
                        val raw = withContext(Dispatchers.IO) {
                            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                                ?: throw IOException("Không đọc được tệp sao lưu.")
                        }
                        feedback = vm.importBackupJsonSuspend(raw).fold(
                            onSuccess = { "Đã khôi phục dữ liệu từ tệp." },
                            onFailure = { it.message ?: "Không khôi phục được dữ liệu." },
                        )
                    } catch (failure: IOException) {
                        feedback = failure.message ?: "Không đọc được tệp sao lưu."
                    } catch (_: SecurityException) {
                        feedback = "Không có quyền đọc tệp sao lưu."
                    } finally {
                        importing = false
                    }
                }
            }
        },
    )
    return QuickStartRestoreActions(
        busy = importing || google.isBusy,
        feedback = feedback,
        openBackupFile = { picker.launch(arrayOf("application/json", "text/plain")) },
        openDrive = if (ui.googleProfile.signedIn) google::requestRestoreConfirmation else google::pickAccount,
    )
}

@Composable
internal fun QuickStartReadingControls(vm: PlayerViewModel, ui: UiState, comic: Boolean) {
    if (comic) {
        val mode = ui.comicReadingMode
        QuickStartCard {
            ComicReadingMode.entries.forEach { option ->
                RadioButtonPreference(
                    title = when (option) {
                        ComicReadingMode.WEBTOON -> "Cuộn dọc"
                        ComicReadingMode.LTR -> "Lật trái → phải"
                        ComicReadingMode.RTL -> "Lật phải → trái"
                    },
                    selected = option == mode,
                    onClick = { vm.setComicReadingMode(option) },
                )
            }
        }
        QuickStartCard {
            BasicComponent(
                title = "Thử cách đọc",
                summary = if (mode == ComicReadingMode.WEBTOON) "Vuốt lên để sang trang sau."
                else if (mode == ComicReadingMode.RTL) "Vuốt sang phải để sang trang sau."
                else "Vuốt sang trái để sang trang sau.",
            )
            if (mode == ComicReadingMode.WEBTOON) {
                LazyColumn(Modifier.fillMaxWidth().height(140.dp)) {
                    items(3) { page -> QuickStartSamplePage(page) }
                }
            } else {
                HorizontalPager(
                    state = rememberPagerState { 3 },
                    modifier = Modifier.fillMaxWidth().height(140.dp),
                    reverseLayout = mode == ComicReadingMode.RTL,
                ) { page -> QuickStartSamplePage(page) }
            }
        }
    } else {
        val groups = ui.voiceGroups.filter { it.voices.isNotEmpty() }
        val selectedGroup = groups.indexOfFirst { group -> group.voices.any { it.id == ui.selectedVoice } }
        var groupIndex by rememberSaveable { mutableIntStateOf(-1) }
        val activeGroup = groupIndex.takeIf { it in groups.indices }
            ?: selectedGroup.takeIf { it >= 0 } ?: 0
        val voices = groups.getOrNull(activeGroup)?.voices.orEmpty()
        val selectedVoice = voices.firstOrNull { it.id == ui.selectedVoice }
        val voiceName = groups.asSequence().flatMap { it.voices.asSequence() }
            .firstOrNull { it.id == ui.selectedVoice }?.label ?: "Giọng mặc định"
        QuickStartCard {
            if (groups.isNotEmpty()) {
                ReaderDropdownPreference(
                    title = "Nhóm giọng đọc",
                    items = groups.map { it.name },
                    selectedIndex = activeGroup,
                    onSelectedIndexChange = { groupIndex = it },
                )
            }
            if (voices.isNotEmpty()) {
                ReaderDropdownPreference(
                    title = "Giọng đọc",
                    items = voices.map { it.label },
                    selectedIndex = voices.indexOfFirst { it.id == ui.selectedVoice }.coerceAtLeast(0),
                    onSelectedIndexChange = { index -> voices.getOrNull(index)?.let { vm.setVoice(it.id) } },
                )
                if (selectedVoice == null) {
                    ArrowPreference(
                        title = "Dùng ${voices.first().label}",
                        onClick = { vm.setVoice(voices.first().id) },
                    )
                }
            }
            PreciseSliderPreference(
                title = "Tốc độ đọc",
                valueText = { String.format(Locale.US, "%.1f×", it) },
                value = ui.speed.coerceIn(0.5f, 3f),
                valueRange = 0.5f..3f,
                defaultValue = 1f,
                decimalPlaces = 1,
                inputUnit = "×",
                steps = 24,
                onValueChange = { value -> vm.setSpeed((value * 10f).roundToInt() / 10f) },
            )
            BasicComponent(
                title = "Nghe thử",
                summary = voiceName,
                startAction = { Icon(ReaderIcons.Play, null, Modifier.size(24.dp)) },
                onClick = { vm.previewVoice(ui.selectedVoice, ui.speed) },
            )
            ui.voiceActionStatus?.let { BasicComponent(summary = it) }
        }
    }
}

@Composable
private fun QuickStartSamplePage(page: Int) {
    ReaderMaterialSurface(
        modifier = Modifier.fillMaxWidth().height(132.dp).padding(horizontal = 12.dp, vertical = 4.dp),
        color = MiuixTheme.colorScheme.surfaceContainerHigh,
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Trang ${page + 1}", style = MiuixTheme.textStyles.title3)
        }
    }
}

@Composable
internal fun QuickStartPractice(ui: UiState, onOpenCatalog: () -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var source by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var searched by rememberSaveable { mutableStateOf(false) }
    var pasteOpen by rememberSaveable { mutableStateOf(false) }
    var pasted by rememberSaveable { mutableStateOf(false) }
    var saved by rememberSaveable { mutableStateOf(false) }
    var libraryOpen by rememberSaveable { mutableStateOf(false) }
    val colors = MiuixTheme.colorScheme

    ReaderFilterTabs(
        tabs = listOf("Tìm kiếm", "Liên kết", "Thư viện"),
        selectedTabIndex = tab,
        onTabSelected = { tab = it },
        modifier = Modifier.fillMaxWidth(),
    )
    QuickStartCard {
        when (tab) {
            0 -> {
                val sources = ui.webSearchSources.distinct()
                if (sources.isNotEmpty()) {
                    SearchSourcePreference(
                        sources = sources,
                        ui = ui.copy(selectedWebSearchSource = source ?: ui.selectedWebSearchSource),
                        onSelect = { source = it; searched = false },
                        onOpenExtensions = onOpenCatalog,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ReaderSearchField(
                        query = query,
                        onQueryChange = { query = it; searched = false },
                        label = "Tên truyện, tác giả hoặc liên kết",
                        modifier = Modifier.weight(1f),
                        onSearch = { searched = true },
                    )
                    ReaderGlassHeaderButton(onClick = { searched = true }) {
                        Icon(ReaderIcons.Search, "Tìm kiếm", Modifier.size(22.dp))
                    }
                }
                BasicComponent(summary = if (searched) {
                    "Kết quả sẽ hiện bên dưới. Chạm vào bìa để xem chi tiết truyện."
                } else "Thử đổi nguồn hoặc nhập tên truyện rồi bấm Tìm kiếm.")
            }
            1 -> {
                BasicComponent(
                    title = "Trang chủ",
                    summary = if (pasted) "Trong app, bấm Phân tích để mở truyện từ URL đã dán."
                    else "Chạm biểu tượng liên kết ở đầu Trang chủ.",
                    endActions = {
                        ReaderGlassHeaderButton(onClick = { pasteOpen = true }) {
                            Icon(ReaderIcons.Link, "Mở truyện từ liên kết")
                        }
                    },
                )
            }
            else -> {
                BasicComponent(
                    title = "Chi tiết truyện",
                    summary = "Bấm Lưu để thêm truyện vào Thư viện.",
                    endActions = {
                        DetailAction(
                            label = if (saved) "Đã lưu" else "Lưu",
                            icon = if (saved) ReaderIcons.Ok else ReaderIcons.AddBookmark,
                            onClick = { saved = !saved },
                        )
                    },
                )
                ArrowPreference(
                    title = "Thư viện",
                    summary = if (libraryOpen && saved) "Truyện mẫu đã được lưu trong bản xem thử."
                    else if (libraryOpen) "Bấm Lưu ở Chi tiết truyện để thêm vào đây."
                    else "Mở danh sách truyện đã lưu.",
                    startAction = { Icon(ReaderIcons.Book, null, tint = colors.primary) },
                    onClick = { libraryOpen = !libraryOpen },
                )
                BasicComponent(
                    title = "Đọc và nghe tiếp",
                    summary = "Ở Trang chủ, mục này đưa bạn về chương đang đọc hoặc nghe dở.",
                )
            }
        }
    }
    ReaderDialog(
        show = pasteOpen,
        title = "Mở truyện từ liên kết",
        onDismissRequest = { pasteOpen = false },
    ) {
        var demoLink by rememberSaveable { mutableStateOf("") }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ReaderSearchField(
                query = demoLink,
                onQueryChange = { demoLink = it },
                label = "Liên kết truyện",
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val buttonPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                Button(
                    colors = readerModalButtonColors(),
                    onClick = { demoLink = "https://example.org/truyen-mau" },
                    modifier = Modifier.weight(1f),
                    insideMargin = buttonPadding,
                ) {
                    Text("Dán liên kết mẫu", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Button(
                    onClick = {
                        pasted = true
                        pasteOpen = false
                    },
                    modifier = Modifier.weight(1f),
                    enabled = demoLink.isNotBlank(),
                    insideMargin = buttonPadding,
                    colors = readerModalButtonColors(GlassDialogButtonRole.Primary),
                ) {
                    Text("Phân tích", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
