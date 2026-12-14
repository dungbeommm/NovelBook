package com.novel.book.app.presentation.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.unit.dp
import com.novel.book.app.engine.extensions.NovelBookExtensionPolicy
import com.novel.book.app.engine.extensions.NovelBookExtensionStore
import com.novel.book.app.engine.extensions.NovelBookMahoaCodec
import com.novel.book.app.model.Tab
import com.novel.book.app.presentation.LocalBottomBarInset
import com.novel.book.app.presentation.PlayerViewModel
import com.novel.book.app.presentation.UiState
import com.novel.book.app.presentation.components.ReaderIcons
import com.novel.book.app.presentation.selectNovelBookCatalogRepo
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

private enum class QuickStartGoal(val label: String) {
    TEXT("Đọc truyện chữ"),
    COMIC("Đọc truyện tranh"),
    AUDIO("Nghe truyện"),
}

@Composable
internal fun QuickStartPage(vm: PlayerViewModel, ui: UiState, onClose: () -> Unit) {
    var goal by rememberSaveable { mutableStateOf(QuickStartGoal.TEXT) }
    var catalogOpen by rememberSaveable { mutableStateOf(false) }
    var importExtensionOpen by rememberSaveable { mutableStateOf(false) }
    var previewRequested by rememberSaveable { mutableStateOf(false) }
    val epubPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            onClose()
            vm.setTab(Tab.LIBRARY)
            vm.importEpub(uri)
        }
    }
    fun openCatalog() {
        vm.selectNovelBookCatalogRepo(
            if (goal == QuickStartGoal.COMIC) NovelBookMahoaCodec.TRUYEN_TRANH_CATALOG_URL
            else NovelBookMahoaCodec.TRUYEN_CHU_CATALOG_URL,
        )
        catalogOpen = true
    }
    fun start() {
        if (goal == QuickStartGoal.AUDIO) {
            onClose()
            vm.setTab(Tab.HOME)
            return
        }
        val comic = goal == QuickStartGoal.COMIC
        val matchingSources = ui.novelbook.installed.asSequence()
            .filter { extension ->
                val type = extension.metadata.type
                extension.enabled && NovelBookExtensionPolicy.isComicType(type) == comic
            }
            .map(NovelBookExtensionStore::searchKeyFor)
            .filter { it in ui.webSearchSources }
            .toList()
        val source = ui.selectedWebSearchSource.takeIf { it in matchingSources } ?: matchingSources.firstOrNull()
        if (source == null) {
            openCatalog()
        } else {
            onClose()
            vm.selectWebSearchSource(source)
            vm.setTab(Tab.SEARCH)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = SettingsOuterPadding,
            end = SettingsOuterPadding,
            top = LocalSettingsHeaderInset.current + 8.dp,
            bottom = LocalBottomBarInset.current + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item("goal") {
            SettingsSubHeader("Bạn muốn dùng NovelBook để làm gì?")
            SettingsPreferenceGroup {
                QuickStartGoal.entries.forEach { option ->
                    SettingsRadioTile(
                        title = option.label,
                        selected = goal == option,
                        onClick = {
                            goal = option
                            previewRequested = false
                        },
                        shape = RectangleShape,
                    )
                }
            }
        }
        item("sources") {
            SettingsSubHeader("Thêm truyện")
            SettingsPreferenceGroup {
                ArrowPreference(
                    title = "Mở kho tiện ích",
                    summary = "Chọn nguồn truyện để tìm và đọc trực tuyến",
                    startAction = { Icon(ReaderIcons.Download, contentDescription = null, modifier = Modifier.size(24.dp)) },
                    onClick = ::openCatalog,
                )
                ArrowPreference(
                    title = "Nhập EPUB",
                    summary = "Mở sách đã có trên thiết bị",
                    startAction = { Icon(ReaderIcons.Import, contentDescription = null, modifier = Modifier.size(24.dp)) },
                    onClick = { epubPicker.launch(arrayOf("application/epub+zip", "application/zip")) },
                )
            }
        }
        if (goal != QuickStartGoal.COMIC) {
            item("voice") {
                SettingsSubHeader("Giọng đọc")
                val voiceName = ui.voiceGroups.asSequence().flatMap { it.voices.asSequence() }
                    .firstOrNull { it.id == ui.selectedVoice }?.label ?: "Giọng đọc Android mặc định"
                SettingsPreferenceGroup {
                    BasicComponent(
                        title = "Nghe thử giọng",
                        summary = voiceName,
                        startAction = { Icon(ReaderIcons.Play, contentDescription = null, modifier = Modifier.size(24.dp)) },
                        onClick = {
                            previewRequested = true
                            vm.previewVoice(ui.selectedVoice)
                        },
                    )
                }
                if (previewRequested) ui.voiceActionStatus?.let {
                    Text(
                        it,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.error,
                    )
                }
            }
        }
        item("actions") {
            Button(
                onClick = ::start,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColorsPrimary(),
            ) { Text("Bắt đầu") }
            TextButton(text = "Bỏ qua", modifier = Modifier.fillMaxWidth(), onClick = onClose)
        }
    }

    if (catalogOpen) {
        NovelBookCatalogDownloadSheet(
            vm = vm,
            ui = ui,
            onOpenImport = { importExtensionOpen = true },
            onDismiss = { catalogOpen = false },
        )
    }
    NovelBookImportExtensionDialog(
        vm = vm,
        ui = ui,
        show = importExtensionOpen,
        onDismiss = { importExtensionOpen = false },
    )
}
