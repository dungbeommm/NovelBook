package com.novel.book.app.presentation.screens
import android.content.Intent
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import android.os.Build
import android.provider.Settings
import java.text.DateFormat
import java.util.Date
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableState
import com.novel.book.app.presentation.LocalHeaderBackdrop
import com.novel.book.app.presentation.LocalOverlayBackdrop
import com.novel.book.app.presentation.LocalPageMenus
import com.novel.book.app.presentation.LocalRootPageMenus
import com.novel.book.app.presentation.useMiuixGlass
import top.yukonga.miuix.kmp.glass.GlassPopupItem
import top.yukonga.miuix.kmp.glass.GlassPopupSizing
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.glass.GlassTransformPopup
import top.yukonga.miuix.kmp.glass.glassPopupAnchor
import top.yukonga.miuix.kmp.glass.glassPopupAnchorContent
import top.yukonga.miuix.kmp.glass.rememberGlassPopupAnchor
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.novel.book.app.presentation.motion.readerTabSwipe
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novel.book.app.SourceBrowserActivity
import com.novel.book.app.engine.extensions.NovelBookMahoaCodec
import com.novel.book.app.engine.extensions.NovelBookExtensionPolicy
import com.novel.book.app.engine.network.AppDns
import com.novel.book.app.engine.sources.AdBlockManager
import com.novel.book.app.presentation.ReaderGlassHeaderButton
import com.novel.book.app.presentation.LocalBottomBarInset
import com.novel.book.app.presentation.MiuixAppearance
import com.novel.book.app.presentation.updateMiuixAppearance
import com.novel.book.app.presentation.PlayerViewModel
import com.novel.book.app.presentation.UiState
import com.novel.book.app.presentation.clearAudioAndCoverCache
import com.novel.book.app.presentation.clearBrowserPrivacyData
import com.novel.book.app.presentation.LocalReaderMessage
import com.novel.book.app.presentation.collectAsStateSafe
import com.novel.book.app.presentation.components.ReaderFilterTabs
import com.novel.book.app.presentation.components.ReaderIcons
import com.novel.book.app.presentation.components.ReaderSearchField
import com.novel.book.app.presentation.components.ReaderSearchHeaderAction
import com.novel.book.app.presentation.components.ReaderSearchHeaderField
import com.novel.book.app.presentation.components.rememberReaderSearchHeader
import com.novel.book.app.presentation.components.searchHeaderPosition
import com.novel.book.app.presentation.components.noGrayClick
import com.novel.book.app.presentation.deleteLocalBackup
import com.novel.book.app.presentation.exportSelectiveBackupJson
import com.novel.book.app.presentation.installNovelBookRepoItem
import com.novel.book.app.presentation.refreshExtensionStatus
import com.novel.book.app.presentation.refreshNovelBookRepo
import com.novel.book.app.presentation.autoRefreshNovelBookRepos
import com.novel.book.app.presentation.refreshStatsAndStorage
import com.novel.book.app.presentation.restoreLocalBackup
import com.novel.book.app.presentation.saveLocalBackup
import com.novel.book.app.presentation.selectDnsPreset
import com.novel.book.app.presentation.setBackupRetention
import com.novel.book.app.presentation.setBrowserAdBlockEnabled
import com.novel.book.app.presentation.setBrowserDesktopMode
import com.novel.book.app.presentation.setBrowserPermissions
import com.novel.book.app.presentation.setBrowserRestoreTabs
import com.novel.book.app.presentation.setBrowserSearchEngine
import com.novel.book.app.presentation.setBrowserTextZoom
import com.novel.book.app.presentation.setDriveAutoSync
import com.novel.book.app.presentation.toggleBrowserAdFilter
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Badge
import com.novel.book.app.presentation.components.ReaderBasicComponent as BasicComponent
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.basic.BadgedBox
import com.novel.book.app.presentation.components.ReaderButton as Button
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import com.novel.book.app.presentation.components.ReaderIconButton as IconButton
import com.novel.book.app.presentation.components.PreciseSliderPreference
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Text
import com.novel.book.app.presentation.components.ReaderTextButton as TextButton
import com.novel.book.app.presentation.components.ReaderArrowPreference as ArrowPreference
import top.yukonga.miuix.kmp.preference.CheckboxPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.novel.book.app.presentation.ReaderBottomSheet
import com.novel.book.app.presentation.ReaderDialog
import com.novel.book.app.presentation.ReaderDropdownPreference
import com.novel.book.app.presentation.ReaderOverflowMenu
import com.novel.book.app.presentation.components.ReaderMenuAction
import com.novel.book.app.presentation.components.readerModalButtonColors
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import com.novel.book.app.presentation.components.readerModalTextButtonColors

// =============================================================================
// 2. Storage Page (`storage`, 14_luu_tru.png)
// =============================================================================

@Composable
internal fun SettingsStoragePage(
    vm: PlayerViewModel,
    ui: UiState,
    onOpenVoiceModels: () -> Unit,
    showReminderEditor: Boolean,
    onDismissReminderEditor: () -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    val music = vm.music
    val resolver = LocalContext.current.contentResolver
    val monitorScope = rememberCoroutineScope()
    LaunchedEffect(vm) {
        vm.refreshStatsAndStorage()
        if (!music.loading) music.refresh()
    }
    DisposableEffect(resolver, music.granted) {
        var pending: Job? = null
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                pending?.cancel()
                pending = monitorScope.launch {
                    delay(500)
                    music.refresh()
                }
            }
        }
        val registered = music.granted && runCatching {
            resolver.registerContentObserver(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, true, observer)
        }.isSuccess
        onDispose {
            pending?.cancel()
            if (registered) resolver.unregisterContentObserver(observer)
        }
    }
    val storage = ui.storageStats
    val reminderMiB = ui.miuixAppearance.storageReminderMiB
    val bytesPerMiB = 1024L * 1024L
    val threshold = reminderMiB * bytesPerMiB
    val measured = storage.measuredAtMillis > 0L
    val overThreshold = storage.totalLocalBytes >= threshold
    val measuredTime = remember(storage.measuredAtMillis) {
        if (measured) DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(storage.measuredAtMillis)) else null
    }
    val entries = listOf(
        ReaderStorageBand("Truyện và sách EPUB", "${ui.readingStats.epubCount} EPUB ngoại tuyến", storage.epubBytes),
        ReaderStorageBand("Mô hình giọng AI", "Gói giọng đọc ngoại tuyến", storage.voiceModelBytes),
        ReaderStorageBand("Âm thanh và cache khác", "Âm thanh đã tổng hợp và các tệp tạm của ứng dụng", storage.audioCacheBytes),
        ReaderStorageBand("Ảnh bìa", "Bộ nhớ đệm ảnh bìa đã tải", storage.coverCacheBytes),
        ReaderStorageBand("Dữ liệu trình duyệt", "Lịch sử, cookie và bộ nhớ đệm", storage.browserDataBytes),
        ReaderStorageBand("Dữ liệu đọc và thư viện", "Tiến độ chương, tủ sách và quy tắc", storage.databaseBytes),
        ReaderStorageBand("Dữ liệu nhạc của ứng dụng", "Lời bài hát, cài đặt và lịch sử nghe.", storage.localMusicBytes),
    )
    var selectedBand by rememberSaveable { mutableStateOf<Int?>(null) }
    var message by remember { mutableStateOf<String?>(null) }

    SettingsStatusToastEffect(message = message, onShown = { message = null })
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = SettingsOuterPadding,
            top = LocalSettingsHeaderInset.current + 4.dp,
            end = SettingsOuterPadding,
            bottom = 28.dp + LocalBottomBarInset.current,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item("storage_summary") {
            SettingsPreferenceGroup {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text("Dung lượng ứng dụng", color = colors.onSurfaceVariantSummary)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            if (measured) formatByteSize(storage.totalLocalBytes) else "—",
                            modifier = Modifier.weight(1f),
                            style = MiuixTheme.textStyles.title2,
                        )
                        if (measured) {
                            val accent = if (overThreshold) colors.error else colors.primary
                            Text(
                                if (overThreshold) "Đã tới ngưỡng nhắc" else "Dưới ngưỡng nhắc",
                                modifier = Modifier.background(accent.copy(alpha = 0.12f), CircleShape)
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                                color = accent,
                                style = MiuixTheme.textStyles.body2,
                            )
                        }
                    }
                    Text(
                        "Ngưỡng nhắc ${formatByteSize(threshold)}" +
                            (measuredTime?.let { " · Đo lúc $it" } ?: " · Đang đo"),
                        color = colors.onSurfaceVariantSummary,
                        style = MiuixTheme.textStyles.body2,
                    )
                }
            }
        }
        item("storage_chart") {
            ReaderStorageChart(entries, threshold, measured) { index ->
                if (index == 1) onOpenVoiceModels() else selectedBand = index
            }
        }
        item("device_music") {
            val device = music.deviceStorage
            val summary = when {
                music.loading || device == null -> "Đang đo thư viện nhạc…"
                !device.granted && device.bytes > 0 -> "Chưa cấp quyền đọc nhạc. Tệp đã thêm: ${formatByteSize(device.bytes)}."
                !device.granted -> "Chưa cấp quyền đọc nhạc trên thiết bị."
                device.incomplete && device.bytes > 0 -> "Đã đo ${formatByteSize(device.bytes)}. Một số tệp chưa đọc được kích thước."
                device.incomplete -> "Chưa đọc được đầy đủ kích thước tệp nhạc."
                else -> "${formatByteSize(device.bytes)} · Không tính vào dung lượng ứng dụng"
            }
            SettingsPreferenceGroup {
                BasicComponent(title = "Nhạc trên thiết bị", summary = summary)
            }
        }
        item("storage_actions") {
            Column {
                SettingsSubHeader("Quản lý dữ liệu")
                SettingsPreferenceGroup {
                    BasicComponent(
                        title = "Xoá bộ nhớ đệm",
                        summary = "Âm thanh, ảnh bìa và các tệp tạm",
                        titleColor = BasicComponentDefaults.titleColor(color = colors.error),
                        enabled = storage.audioCacheBytes > 0L || storage.coverCacheBytes > 0L,
                        onClick = vm::clearAudioAndCoverCache,
                    )
                    BasicComponent(
                        title = "Xoá dữ liệu trình duyệt",
                        summary = "Lịch sử, cookie và bộ nhớ đệm",
                        titleColor = BasicComponentDefaults.titleColor(color = colors.error),
                        enabled = storage.browserDataBytes > 0L,
                        onClick = {
                            vm.clearBrowserPrivacyData(clearHistory = true, clearCookies = true, clearCache = true)
                            message = "Đã xoá dữ liệu trình duyệt"
                        },
                    )
                }
            }
        }
    }
    val info = selectedBand?.let(entries::getOrNull)
    ReaderBottomSheet(
        show = info != null,
        title = info?.label,
        onDismissRequest = { selectedBand = null },
    ) {
        if (info != null) {
            Text(info.description, Modifier.padding(bottom = 8.dp), color = colors.onSurfaceVariantSummary)
            Text("Dung lượng: ${if (measured) formatByteSize(info.bytes) else "Đang đo"}")
            if (info.label == "Nhạc local") {
                val songs = vm.music.songs
                val mediaBytes = remember(songs) { songs.sumOf { it.sizeBytes } }
                Text("${songs.size} bài hát trong thư viện · ${formatByteSize(mediaBytes)}",
                    modifier = Modifier.padding(top = 8.dp))
                Text("Tệp nhạc được giữ ở vị trí gốc.", color = colors.onSurfaceVariantSummary)
            }
        }
    }
    var draft by remember(reminderMiB, showReminderEditor) { mutableFloatStateOf(reminderMiB.toFloat()) }
    val range = MiuixAppearance.storageReminderRange
    ReaderBottomSheet(
        show = showReminderEditor,
        title = "Ngưỡng nhắc dung lượng",
        onDismissRequest = onDismissReminderEditor,
    ) {
        Column(
            modifier = Modifier.navigationBarsPadding().padding(bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Cột trụ đầy khi dung lượng ứng dụng chạm ngưỡng này.", color = colors.onSurfaceVariantSummary)
            PreciseSliderPreference(
                title = "Nhắc khi sử dụng",
                valueText = { formatByteSize(it.roundToInt() * bytesPerMiB) },
                defaultValue = 512f,
                inputUnit = "MiB",
                value = draft,
                onValueChange = { draft = it },
                valueRange = range.first.toFloat()..range.last.toFloat(),
                steps = 62,
                showKeyPoints = false,
            )
            Button(
                colors = readerModalButtonColors(GlassDialogButtonRole.Primary),
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    vm.updateMiuixAppearance { it.copy(storageReminderMiB = draft.roundToInt().coerceIn(range)) }
                    onDismissReminderEditor()
                },
            ) {
                Text("Lưu")
            }
        }
    }
}

// =============================================================================
// 3. Backup & Sync Page (`backup`, 15_dong_bo_sao_luu.png)
// =============================================================================

@Composable
internal fun SettingsBackupPage(vm: PlayerViewModel, ui: UiState, onManageAccount: () -> Unit) {
    val cs = MiuixTheme.colorScheme
    val context = LocalContext.current

    var exportDialogOpen by remember { mutableStateOf(false) }
    var includeLibrary by remember { mutableStateOf(true) }
    var includeHistory by remember { mutableStateOf(true) }
    var includeProgress by remember { mutableStateOf(true) }
    var includeSettings by remember { mutableStateOf(true) }
    var restoreSheetOpen by remember { mutableStateOf(false) }
    var localMsg by remember { mutableStateOf<String?>(null) }
    val backupScope = rememberCoroutineScope()
    val googleFlow = rememberGoogleAccountFlow(vm, ui) { msg -> localMsg = msg }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            val incLib = includeLibrary
            val incHist = includeHistory
            val incProg = includeProgress
            val incSet = includeSettings
            backupScope.launch {
                val outcome = withContext(Dispatchers.IO) {
                    runCatching {
                        val json = vm.exportSelectiveBackupJson(
                            includeLibrary = incLib,
                            includeHistory = incHist,
                            includeProgress = incProg,
                            includeSettings = incSet,
                        )
                        context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(json) }
                            ?: error("Không thể ghi tệp")
                    }
                }
                localMsg = outcome.fold(
                    onSuccess = { "Đã xuất tệp sao lưu thành công" },
                    onFailure = { it.message ?: "Xuất sao lưu thất bại" },
                )
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            backupScope.launch {
                val readRes = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                            ?: error("Không đọc được tệp sao lưu")
                    }
                }
                readRes.onSuccess { raw ->
                    vm.importBackupJson(raw)
                }.onFailure { err ->
                    localMsg = err.message ?: "Không đọc được tệp sao lưu"
                }
            }
        }
    }

    SettingsStatusToastEffect(message = localMsg, onShown = { localMsg = null })
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = SettingsOuterPadding,
            top = LocalSettingsHeaderInset.current + 4.dp,
            end = SettingsOuterPadding,
            bottom = 28.dp + LocalBottomBarInset.current,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {

        item("backup_drive") {
            Column {
                SettingsSubHeader("Google Drive")
                SettingsPreferenceGroup {
                    if (ui.googleProfile.signedIn) {
                        BasicComponent(
                            title = "Tài khoản Google",
                            summary = ui.googleProfile.email,
                        )
                    } else {
                        ArrowPreference(title = "Đăng nhập Google", onClick = onManageAccount)
                    }
                    SwitchPreference(
                        title = "Tự động sao lưu",
                        summary = "Sao lưu lên Drive sau khi đăng nhập và khi dữ liệu thay đổi.",
                        checked = ui.driveAutoSync,
                        onCheckedChange = vm::setDriveAutoSync,
                    )
                    BasicComponent(
                        title = if (googleFlow.isBusy) "Đang xử lý…" else "Đồng bộ ngay",
                        summary = if (ui.lastDriveSyncAt > 0L) "Lần gần nhất · ${formatRelativeTime(ui.lastDriveSyncAt)}" else null,
                        enabled = ui.googleProfile.signedIn && !googleFlow.isBusy,
                        onClick = googleFlow::syncDriveNow,
                    )
                    BasicComponent(
                        title = "Khôi phục từ Drive",
                        enabled = ui.googleProfile.signedIn && !googleFlow.isBusy,
                        onClick = googleFlow::requestRestoreConfirmation,
                    )
                }
            }
        }

        item("backup_file") {
            Column {
                SettingsSubHeader("Tệp JSON")
                SettingsPreferenceGroup {
                    ArrowPreference(title = "Xuất dữ liệu", onClick = { exportDialogOpen = true })
                    ArrowPreference(
                        title = "Nhập dữ liệu",
                        onClick = { importLauncher.launch(arrayOf("application/json", "text/plain")) },
                    )
                }
            }
        }

        item("backup_local") {
            val retentionOptions = listOf(3, 5, 10, 20)
            Column {
                SettingsSubHeader("Sao lưu trên thiết bị")
                SettingsPreferenceGroup {
                    BasicComponent(
                        title = "Tạo bản sao lưu",
                        onClick = {
                            localMsg = vm.saveLocalBackup(
                                includeLibrary = includeLibrary,
                                includeHistory = includeHistory,
                                includeProgress = includeProgress,
                                includeSettings = includeSettings,
                            )
                        },
                    )
                    ArrowPreference(
                        title = "Bản sao lưu đã lưu",
                        summary = "${ui.driveBackups.size} bản",
                        enabled = ui.driveBackups.isNotEmpty(),
                        onClick = { restoreSheetOpen = true },
                    )
                    ReaderDropdownPreference(
                        title = "Số bản giữ lại",
                        items = retentionOptions.map { "$it bản" },
                        selectedIndex = retentionOptions.indexOf(ui.backupRetentionCount),
                        onSelectedIndexChange = { vm.setBackupRetention(retentionOptions[it]) },
                    )
                }
            }
        }
    }

    if (exportDialogOpen) {
        val anySelected = includeLibrary || includeHistory || includeProgress || includeSettings
        ReaderDialog(
            show = true,
            title = "Xuất dữ liệu sao lưu",
            onDismissRequest = { exportDialogOpen = false },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "Chọn các thành phần cần lưu trữ vào tệp .json",
                        style = MiuixTheme.textStyles.body2,
                        color = cs.onSurfaceVariantSummary,
                    )
                    Spacer(Modifier.height(6.dp))
                    BackupCheckboxRow("Kệ truyện", includeLibrary) { includeLibrary = it }
                    BackupCheckboxRow("Lịch sử đọc", includeHistory) { includeHistory = it }
                    BackupCheckboxRow("Tiến độ chương", includeProgress) { includeProgress = it }
                    BackupCheckboxRow("Cài đặt & giao diện", includeSettings) { includeSettings = it }
                }
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            ) {
                TextButton(
                        colors = readerModalTextButtonColors(),
                        text = "Huỷ",
                        onClick = { exportDialogOpen = false },
                    )
                Button(
                        onClick = {
                            exportDialogOpen = false
                            exportLauncher.launch("NovelBook-backup.json")
                        },
                        enabled = anySelected,
                        colors = readerModalButtonColors(GlassDialogButtonRole.Primary),
                    ) { Text("Xuất file") }
            }
        }
    }

    if (restoreSheetOpen) {
        ReaderBottomSheet(
            show = true,
            insideMargin = DpSize.Zero,
            title = "Bản sao lưu cục bộ",
            onDismissRequest = { restoreSheetOpen = false },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (ui.driveBackups.isEmpty()) {
                    Text("Chưa có bản sao lưu nào.", color = cs.onSurfaceVariantSummary)
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 420.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        SettingsPreferenceGroup {
                            ui.driveBackups.forEach { entry ->
                                ArrowPreference(
                                    title = entry.name,
                                    summary = "${formatByteSize(entry.sizeBytes)} · ${formatRelativeTime(entry.updatedAt)}",
                                    onClick = {
                                        restoreSheetOpen = false
                                        vm.restoreLocalBackup(entry.id) { localMsg = it }
                                    },
                                    endActions = {
                                        IconButton(onClick = {
                                            vm.deleteLocalBackup(entry.id)
                                            localMsg = "Đã xoá bản sao lưu cục bộ"
                                        }) {
                                            Icon(ReaderIcons.Delete, "Xoá", tint = cs.onSurfaceVariantActions)
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BackupCheckboxRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    CheckboxPreference(
        title = label,
        checked = checked,
        onCheckedChange = onCheckedChange,
        insideMargin = PaddingValues(vertical = 8.dp),
    )
}

// =============================================================================
// 4. Browser & Connectivity Page (`browser`, 16_trinh_duyet_ket_noi.png)
// =============================================================================

@Composable
internal fun SettingsBrowserPage(vm: PlayerViewModel, ui: UiState) {
    val cs = MiuixTheme.colorScheme
    val context = LocalContext.current
    val adBlock by AdBlockManager.state.collectAsStateSafe()
    val dnsProvider by AppDns.provider.collectAsStateSafe()

    var activeSheet by remember { mutableStateOf<String?>(null) }
    var privacyMsg by remember { mutableStateOf<String?>(null) }

    val searchEngineLabel = when (ui.browserSearchEngine.lowercase()) {
        "duckduckgo" -> "DuckDuckGo"
        "bing" -> "Bing"
        "brave" -> "Brave"
        else -> "Google"
    }

    SettingsStatusToastEffect(message = privacyMsg, onShown = { privacyMsg = null })
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = SettingsOuterPadding,
            top = LocalSettingsHeaderInset.current + 4.dp,
            end = SettingsOuterPadding,
            bottom = 28.dp + LocalBottomBarInset.current,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {

        item("br_open") {
            SettingsGroupedTile(
                title = "Mở trình duyệt web",
                subtitle = "Dùng chung trang và phiên đăng nhập với bộ tải truyện",
                shape = RoundedCornerShape(20.dp),
                trailingContent = {
                    Icon(ReaderIcons.OpenWithOtherApp, null, tint = cs.onSurfaceVariantSummary, modifier = Modifier.size(18.dp))
                },
                onClick = {
                    context.startActivity(
                        SourceBrowserActivity.createIntent(context, vm.browserUrl(), vm),
                    )
                },
            )
        }

        // Chung
        item("br_general") {
            Column(Modifier.fillMaxWidth()) {
                SettingsSubHeader("Chung")
                SettingsPreferenceGroup {
                    SettingsGroupedTile(
                        title = "Công cụ tìm kiếm",
                        subtitle = searchEngineLabel,
                        shape = RectangleShape,
                        trailingContent = { Icon(ReaderIcons.ChevronForward, null, tint = cs.onSurfaceVariantSummary) },
                        onClick = { activeSheet = "search" },
                    )
                    SettingsGroupedTile(
                        title = "Kích thước chữ",
                        subtitle = "${ui.browserTextZoom}%",
                        shape = RectangleShape,
                        trailingContent = { Icon(ReaderIcons.ChevronForward, null, tint = cs.onSurfaceVariantSummary) },
                        onClick = { activeSheet = "zoom" },
                    )
                    SettingsToggleTile(
                        title = "Khôi phục tab",
                        subtitle = "Mở lại các tab từ lần trước. Tắt: luôn bắt đầu bằng tab mới.",
                        checked = ui.browserRestoreTabs,
                        onCheckedChange = { vm.setBrowserRestoreTabs(it) },
                        shape = RectangleShape,
                    )
                    SettingsToggleTile(
                        title = "Tự mở hộp thoại dán liên kết",
                        subtitle = "Phát hiện liên kết đã sao chép khi về Trang chủ",
                        checked = ui.autoOpenClipboardLink,
                        onCheckedChange = vm::setAutoOpenClipboardLink,
                        shape = RectangleShape,
                    )
                }
            }
        }

        // Nội dung web
        item("br_content") {
            Column(Modifier.fillMaxWidth()) {
                SettingsSubHeader("Nội dung web")
                SettingsPreferenceGroup {
                    SettingsToggleTile(
                        title = "Chặn quảng cáo",
                        subtitle = "Ẩn quảng cáo và chặn trình theo dõi trên các trang web",
                        checked = adBlock.enabled,
                        onCheckedChange = { vm.setBrowserAdBlockEnabled(it) },
                        shape = RectangleShape,
                    )
                    SettingsGroupedTile(
                        title = "Bộ lọc quảng cáo",
                        subtitle = "Thêm và quản lý danh sách lọc (${ui.browserAdFilters.size} đang bật)",
                        shape = RectangleShape,
                        trailingContent = { Icon(ReaderIcons.ChevronForward, null, tint = cs.onSurfaceVariantSummary) },
                        onClick = { activeSheet = "filters" },
                    )
                    SettingsToggleTile(
                        title = "Chế độ máy tính",
                        subtitle = "Yêu cầu phiên bản máy tính từ các trang web",
                        checked = ui.browserDesktopMode,
                        onCheckedChange = { vm.setBrowserDesktopMode(it) },
                        shape = RectangleShape,
                    )
                }
            }
        }

        // Quyền & riêng tư
        item("br_privacy") {
            Column(Modifier.fillMaxWidth()) {
                SettingsSubHeader("Quyền & riêng tư")
                SettingsPreferenceGroup {
                    SettingsGroupedTile(
                        title = "Quyền trang web",
                        subtitle = buildList {
                            if (ui.browserAllowJs) add("JavaScript")
                            if (ui.browserAllowCookies) add("Cookies")
                            if (ui.browserAllowPopups) add("Popups")
                        }.joinToString(" · ").ifBlank { "Đang tắt toàn bộ" },
                        shape = RectangleShape,
                        trailingContent = { Icon(ReaderIcons.ChevronForward, null, tint = cs.onSurfaceVariantSummary) },
                        onClick = { activeSheet = "permissions" },
                    )
                    SettingsGroupedTile(
                        title = "Xoá dữ liệu duyệt web",
                        subtitle = "Lịch sử duyệt, cookie phiên và bộ nhớ đệm",
                        titleColor = cs.error,
                        shape = RectangleShape,
                        trailingContent = { Icon(ReaderIcons.ChevronForward, null, tint = cs.error) },
                        onClick = { activeSheet = "clear_privacy" },
                    )
                }
            }
        }

        // Kết nối & DNS
        item("br_connectivity") {
            Column(Modifier.fillMaxWidth()) {
                SettingsSubHeader("Kết nối & DNS")
                SettingsPreferenceGroup {
                    SettingsGroupedTile(
                        title = "DNS tích hợp (Private DNS)",
                        subtitle = dnsProvider.label,
                        shape = RectangleShape,
                        trailingContent = { Icon(ReaderIcons.ChevronForward, null, tint = cs.onSurfaceVariantSummary) },
                        onClick = { activeSheet = "dns" },
                    )
                }
            }
        }
    }

    if (activeSheet != null) {
        ReaderBottomSheet(
            show = true,
            insideMargin = DpSize.Zero,
            onDismissRequest = { activeSheet = null },
            title = when (activeSheet) {
                "search" -> "Công cụ tìm kiếm"
                "zoom" -> "Kích thước chữ trình duyệt"
                "filters" -> "Bộ lọc quảng cáo"
                "permissions" -> "Quyền trang web"
                "clear_privacy" -> "Xoá dữ liệu duyệt web"
                "dns" -> "DNS tích hợp"
                else -> null
            },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                when (activeSheet) {
                    "search" -> {
                        val engines = listOf("google" to "Google", "duckduckgo" to "DuckDuckGo", "bing" to "Bing", "brave" to "Brave")
                        SettingsPreferenceGroup {
                            engines.forEachIndexed { idx, (id, label) ->
                                SettingsRadioTile(
                                    title = label,
                                    selected = ui.browserSearchEngine.equals(id, ignoreCase = true),
                                    shape = RectangleShape,
                                    onClick = {
                                        vm.setBrowserSearchEngine(id)
                                        activeSheet = null
                                    },
                                )
                            }
                        }
                    }
                    "zoom" -> {
                        var zoomDraft by remember(ui.browserTextZoom) {
                            mutableFloatStateOf(ui.browserTextZoom.coerceIn(70, 150).toFloat())
                        }
                        PreciseSliderPreference(
                            title = "Tỉ lệ hiển thị",
                            valueText = { "${it.roundToInt()}%" },
                            defaultValue = 100f,
                            inputUnit = "%",
                            insideMargin = PaddingValues(vertical = 8.dp),
                            value = zoomDraft,
                            onValueChange = { zoomDraft = it },
                            onValueChangeFinished = { vm.setBrowserTextZoom(zoomDraft.roundToInt()) },
                            valueRange = 70f..150f,
                            steps = 15,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(85, 100, 115, 130, 150).forEach { pct ->
                                val active = zoomDraft.roundToInt() == pct
                                Surface(
                                    onClick = {
                                        zoomDraft = pct.toFloat()
                                        vm.setBrowserTextZoom(pct)
                                    },
                                    modifier = Modifier.weight(1f).height(36.dp),
                                    shape = CircleShape,
                                    color = if (active) cs.primary else cs.surfaceVariant,
                                    contentColor = if (active) cs.onPrimary else cs.onSurface,
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text("$pct%", style = MiuixTheme.textStyles.footnote2)
                                    }
                                }
                            }
                        }
                    }
                    "filters" -> {
                        val filters = listOf(
                            Triple("easylist", "EasyList", "Chặn quảng cáo quốc tế phổ biến"),
                            Triple("easyprivacy", "EasyPrivacy", "Chặn trình theo dõi & phân tích"),
                            Triple("abpvn", "ABPVN List", "Bộ lọc quảng cáo trang web tiếng Việt"),
                            Triple("annoyances", "Annoyances", "Ẩn popup, banner cookie phiền toái"),
                        )
                        SettingsPreferenceGroup {
                            filters.forEachIndexed { idx, (id, title, sub) ->
                                SettingsToggleTile(
                                    title = title,
                                    subtitle = sub,
                                    checked = id in ui.browserAdFilters,
                                    onCheckedChange = { vm.toggleBrowserAdFilter(id) },
                                    shape = RectangleShape,
                                )
                            }
                        }
                    }
                    "permissions" -> {
                        SettingsPreferenceGroup {
                            SettingsToggleTile(
                                title = "Cho phép JavaScript",
                                subtitle = "Cần bật để đọc chương trên đa số trang truyện",
                                checked = ui.browserAllowJs,
                                onCheckedChange = { vm.setBrowserPermissions(allowJs = it) },
                                shape = RectangleShape,
                            )
                            SettingsToggleTile(
                                title = "Cho phép Cookies",
                                subtitle = "Lưu phiên đăng nhập và tuỳ chọn trang web",
                                checked = ui.browserAllowCookies,
                                onCheckedChange = { vm.setBrowserPermissions(allowCookies = it) },
                                shape = RectangleShape,
                            )
                            SettingsToggleTile(
                                title = "Cho phép cửa sổ bật lên (Popups)",
                                subtitle = "Tắt để ngăn trang web mở tab quảng cáo ngoài ý muốn",
                                checked = ui.browserAllowPopups,
                                onCheckedChange = { vm.setBrowserPermissions(allowPopups = it) },
                                shape = RectangleShape,
                            )
                        }
                    }
                    "clear_privacy" -> {
                        var clrHistory by remember { mutableStateOf(true) }
                        var clrCookies by remember { mutableStateOf(true) }
                        var clrCache by remember { mutableStateOf(true) }
                        BackupCheckboxRow("Lịch sử duyệt web", clrHistory) { clrHistory = it }
                        BackupCheckboxRow("Cookie & phiên đăng nhập", clrCookies) { clrCookies = it }
                        BackupCheckboxRow("Bộ nhớ đệm WebView", clrCache) { clrCache = it }
                        Button(
                            onClick = {
                                vm.clearBrowserPrivacyData(clrHistory, clrCookies, clrCache)
                                activeSheet = null
                                privacyMsg = "Đã xoá dữ liệu duyệt web đã chọn"
                            },
                            enabled = clrHistory || clrCookies || clrCache,
                            colors = readerModalButtonColors(GlassDialogButtonRole.Destructive),
                            modifier = Modifier.fillMaxWidth().height(46.dp),
                        ) {
                            Text("Xoá dữ liệu đã chọn")
                        }
                    }
                    "dns" -> {
                        SettingsPreferenceGroup {
                            AppDns.Provider.entries.forEachIndexed { idx, provider ->
                                SettingsRadioTile(
                                    title = provider.label,
                                    selected = dnsProvider == provider,
                                    shape = RectangleShape,
                                    onClick = {
                                        vm.selectDnsPreset(provider)
                                        activeSheet = null
                                    },
                                )
                            }
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                            TextButton(
                                colors = readerModalTextButtonColors(),
                                text = "Mở cài đặt DNS riêng tư Android",
                                onClick = {
                                    activeSheet = null
                                    runCatching { context.startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS)) }
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

// =============================================================================
// 5. Extensions Page (`extensions`, 17_tien_ich_mo_rong.png)
// =============================================================================

@Composable
internal fun SettingsExtensionsPage(
    vm: PlayerViewModel,
    ui: UiState,
    onBack: () -> Unit,
    onOpenCatalog: () -> Unit,
    navigationEnabled: Boolean = true,
) {
    val showMessage by rememberUpdatedState(LocalReaderMessage.current)

    LaunchedEffect(vm) {
        // Store snapshots are retained by the ViewModel. Do not rescan TTS voices
        // on a simple reopen unless installed extensions/config really changed.
        vm.refreshExtensionStatus(refreshVoices = false)
        vm.autoRefreshNovelBookRepos()
    }
    val novelbook = ui.novelbook
    val shownInstalled = remember(novelbook.installed, ui.videoUnlocked) {
        novelbook.installed.filter { ui.videoUnlocked || !NovelBookExtensionPolicy.isVideoType(it.metadata.type) }
    }
    val shownRepos = remember(novelbook.repos, ui.videoUnlocked) {
        novelbook.repos.filter { ui.videoUnlocked || !it.url.equals(NovelBookMahoaCodec.VIDEO_CATALOG, ignoreCase = true) }
    }

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf(InstalledExtensionCategory.TEXT) }
    val categories = remember(ui.videoUnlocked) {
        InstalledExtensionCategory.entries.filter { ui.videoUnlocked || it != InstalledExtensionCategory.VIDEO }
    }
    val activeCategory = category.takeIf { it in categories } ?: InstalledExtensionCategory.TEXT
    LaunchedEffect(categories) {
        if (category !in categories) category = InstalledExtensionCategory.TEXT
    }
    var showImportSheet by remember { mutableStateOf(false) }
    val showMoreMenu = remember { mutableStateOf(false) }
    var actionFeedback by remember { mutableStateOf<String?>(null) }

    val indexInput = InstalledExtensionIndexInput(novelbook.installed, novelbook.repoItems, ui.videoUnlocked)
    // Exact snapshot reuse on re-entry; a changed input abandons the prior result.
    // The cancelled old coroutine cannot publish over a newer input.
    var index by remember(vm, indexInput) {
        mutableStateOf(vm.installedExtensionIndexCache.get(indexInput))
    }
    LaunchedEffect(vm, indexInput) {
        if (index == null) {
            val result = withContext(Dispatchers.Default) { indexInstalledExtensions(indexInput) }
            vm.installedExtensionIndexCache.put(indexInput, result)
            index = result
        }
    }
    val currentIndex = index
    val updatableItems = currentIndex?.updates.orEmpty()

    SettingsStatusToastEffect(message = actionFeedback, onShown = { actionFeedback = null })
    LaunchedEffect(vm, navigationEnabled) {
        if (!navigationEnabled) return@LaunchedEffect
        vm.novelBookOperationNotices.collect { notice ->
            if (!notice.catalog) showMessage(notice.message, notice.isError)
        }
    }
    val installedListState = rememberLazyListState()
    val searchHeader = rememberReaderSearchHeader(MiuixScrollBehavior()) {
        installedListState.searchHeaderPosition(activeCategory)
    }
    val selectInstalledTab: (Int) -> Unit = { category = categories[it] }
    LaunchedEffect(navigationEnabled) {
        if (!navigationEnabled) showMoreMenu.value = false
    }
    val overflowActions = listOf(
        ReaderMenuAction("Nhập tiện ích mở rộng", ReaderIcons.Link) {
            showImportSheet = true
        },
        ReaderMenuAction("Kiểm tra tiện ích", ReaderIcons.UpdateFill) {
            vm.refreshExtensionStatus()
            shownRepos.forEach { repo ->
                vm.refreshNovelBookRepo(repo.url) { message, isError ->
                    if (isError) vm.postInstalledExtensionNotice(message, true)
                }
            }
            actionFeedback = when {
                shownRepos.isEmpty() ->
                    "Đã kiểm tra ${shownInstalled.size} tiện ích cục bộ (chưa thêm kho để kiểm tra cập nhật)."
                updatableItems.isNotEmpty() ->
                    "Đang làm mới ${shownRepos.size} kho · phát hiện ${updatableItems.size} bản cập nhật mới."
                else -> "Đang kiểm tra ${shownInstalled.size} tiện ích từ ${shownRepos.size} kho…"
            }
        },
        ReaderMenuAction(
            if (updatableItems.isEmpty()) "Cập nhật tất cả" else "Cập nhật tất cả (${updatableItems.size})",
            ReaderIcons.Download,
        ) {
            if (currentIndex == null) {
                actionFeedback = "Đang đối chiếu phiên bản tiện ích…"
            } else if (updatableItems.isEmpty()) {
                actionFeedback = "Tất cả tiện ích đều đang ở phiên bản mới nhất."
            } else {
                updatableItems.forEach { item ->
                    vm.installNovelBookRepoItem(item) { message, isError ->
                        if (isError) vm.postInstalledExtensionNotice(message, true)
                    }
                }
                actionFeedback = "Đang cập nhật ${updatableItems.size} tiện ích…"
            }
        },
    )
    SettingsPageFrame(
        title = "Tiện ích mở rộng",
        onBack = onBack,
        navigationEnabled = navigationEnabled,
        expandable = true,
        scrollBehavior = searchHeader.scrollBehavior,
        actions = {
            ReaderSearchHeaderAction(searchHeader) { open ->
                ReaderGlassHeaderButton(onClick = open, modifier = Modifier.size(44.dp)) {
                    Icon(ReaderIcons.Search, "Tìm tiện ích mở rộng", Modifier.size(22.dp))
                }
            }
            BadgedBox(
                badge = {
                    if (updatableItems.isNotEmpty()) {
                        Badge { Text(updatableItems.size.coerceAtMost(99).toString()) }
                    }
                },
            ) {
                ReaderGlassHeaderButton(onClick = onOpenCatalog) {
                    Icon(ReaderIcons.Download, "Kho tiện ích mở rộng")
                }
            }
            InstalledExtensionMenu(showMoreMenu, navigationEnabled, overflowActions)
        },
        bottomContent = {
            Column(
                modifier = Modifier.fillMaxWidth()
                    .padding(horizontal = SettingsOuterPadding)
                    .padding(top = 4.dp, bottom = 8.dp),
            ) {
                ReaderFilterTabs(
                    tabs = categories.map { it.label },
                    selectedTabIndex = categories.indexOf(activeCategory),
                    onTabSelected = selectInstalledTab,
                    modifier = Modifier.fillMaxWidth(),
                )
                ReaderSearchHeaderField(searchHeader) {
                    ReaderSearchField(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        label = "Tìm tiện ích mở rộng",
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                        headerState = searchHeader,
                    )
                }
            }
        },
    ) {
        val matchedRepoByExtId = index?.matches.orEmpty()
        val categoryItems = index?.groups?.get(activeCategory).orEmpty()
        val visibleItems = remember(categoryItems, searchQuery) {
            val q = searchQuery.trim()
            if (q.isEmpty()) categoryItems else categoryItems.filter { ext ->
                ext.metadata.name.contains(q, ignoreCase = true) ||
                    ext.metadata.source.contains(q, ignoreCase = true) ||
                    ext.metadata.author.contains(q, ignoreCase = true) ||
                    ext.metadata.description.contains(q, ignoreCase = true)
            }
        }
        LazyColumn(
            state = installedListState,
            modifier = Modifier.fillMaxSize().readerTabSwipe(
                selectedIndex = categories.indexOf(activeCategory),
                tabCount = categories.size,
                enabled = navigationEnabled && !searchHeader.isSearching && !showMoreMenu.value && !showImportSheet,
                onSelect = selectInstalledTab,
            ),
            contentPadding = PaddingValues(
                start = SettingsOuterPadding,
                top = LocalSettingsHeaderInset.current + 4.dp,
                end = SettingsOuterPadding,
                bottom = 28.dp + LocalBottomBarInset.current,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (index == null && shownInstalled.isNotEmpty()) {
                item("extension_list_loading") {
                    Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(size = 20.dp)
                    }
                }
            } else {
                novelbookInstalledExtensionsItems(
                    vm = vm,
                    ui = ui,
                    searchQuery = searchQuery,
                    onOpenStore = onOpenCatalog,
                    onOpenImport = { showImportSheet = true },
                    categoryCount = categoryItems.size,
                    installed = visibleItems,
                    repoMatches = matchedRepoByExtId,
                )
            }
        }

        NovelBookImportExtensionDialog(
            vm = vm,
            ui = ui,
            show = showImportSheet,
            onDismiss = { showImportSheet = false },
            feedback = vm::postInstalledExtensionNotice,
        )


    }
}

/** Keep one anchor for this header. The overlay observes the tap directly, even
 * while extension indexing replaces the actions and their update counter. */
@Composable
private fun InstalledExtensionMenu(
    opened: MutableState<Boolean>,
    enabled: Boolean,
    actions: List<ReaderMenuAction>,
) {
    val label = "Tuỳ chọn tiện ích"
    if (!useMiuixGlass()) {
        ReaderOverflowMenu(label, opened.value, { opened.value = enabled && it }, actions)
        return
    }
    val anchor = rememberGlassPopupAnchor()
    val menus = LocalRootPageMenus.current ?: LocalPageMenus.current
    val backdrop by rememberUpdatedState(LocalHeaderBackdrop.current ?: LocalOverlayBackdrop.current)
    val latestActions by rememberUpdatedState(actions)
    val active by rememberUpdatedState(enabled)
    ReaderGlassHeaderButton(
        onClick = { opened.value = true },
        enabled = enabled,
        modifier = Modifier.glassPopupAnchor(anchor, cornerRadius = GlassTopAppBarDefaults.ButtonSize / 2, floating = true),
    ) {
        Box(Modifier.glassPopupAnchorContent(anchor)) { Icon(ReaderIcons.More, label) }
    }
    DisposableEffect(menus, anchor, opened) {
        menus[anchor] = {
            GlassTransformPopup(
                show = opened.value && active,
                onDismissRequest = { opened.value = false },
                anchor = anchor,
                anchorContent = { Icon(ReaderIcons.More, label) },
                backdrop = backdrop,
                sizing = GlassPopupSizing(maxHeight = 240.dp),
            ) {
                latestActions.forEach { action ->
                    GlassPopupItem(text = action.title, icon = action.icon, onClick = {
                        opened.value = false
                        action.onClick()
                    })
                }
            }
        }
        onDispose { menus.remove(anchor) }
    }
}
