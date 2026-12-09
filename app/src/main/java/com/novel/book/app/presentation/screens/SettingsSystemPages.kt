package com.novel.book.app.presentation.screens
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novel.book.app.SourceBrowserActivity
import com.novel.book.app.engine.auth.GoogleAuthCoordinator
import com.novel.book.app.engine.extensions.NovelBookExtensionPolicy
import com.novel.book.app.engine.network.AppDns
import com.novel.book.app.engine.sources.AdBlockManager
import com.novel.book.app.presentation.ReaderGlassHeaderButton
import com.novel.book.app.presentation.LocalBottomBarInset
import com.novel.book.app.presentation.PlayerViewModel
import com.novel.book.app.presentation.UiState
import com.novel.book.app.presentation.clearAudioAndCoverCache
import com.novel.book.app.presentation.clearBrowserPrivacyData
import com.novel.book.app.presentation.clearNovelBookBanner
import com.novel.book.app.presentation.collectAsStateSafe
import com.novel.book.app.presentation.components.GoogleSignInButton
import com.novel.book.app.presentation.components.ReaderIcons
import com.novel.book.app.presentation.components.ReaderSearchField
import com.novel.book.app.presentation.components.noGrayClick
import com.novel.book.app.presentation.deleteLocalBackup
import com.novel.book.app.presentation.exportSelectiveBackupJson
import com.novel.book.app.presentation.installNovelBookRepoItem
import com.novel.book.app.presentation.refreshExtensionStatus
import com.novel.book.app.presentation.refreshNovelBookRepo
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
import com.novel.book.app.presentation.signOutGoogle
import com.novel.book.app.presentation.toggleBrowserAdFilter
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.novel.book.app.presentation.components.readerDestructiveButtonColors
import top.yukonga.miuix.kmp.basic.Badge
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.basic.BadgedBox
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.preference.SliderPreference
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.CheckboxPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.novel.book.app.presentation.ReaderBottomSheet
import com.novel.book.app.presentation.ReaderDialog
import com.novel.book.app.presentation.ReaderOverflowMenu
import com.novel.book.app.presentation.components.ReaderMenuAction

// =============================================================================
// 2. Storage Page (`storage`, 14_luu_tru.png)
// =============================================================================

@Composable
internal fun SettingsStoragePage(
    vm: PlayerViewModel,
    ui: UiState,
    onOpenVoiceModels: () -> Unit,
) {
    val cs = MiuixTheme.colorScheme
    LaunchedEffect(Unit) { vm.refreshStatsAndStorage() }
    val storage = ui.storageStats
    var message by remember { mutableStateOf<String?>(null) }
    val googleFlow = rememberGoogleAccountFlow(vm, ui) { message = it }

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
                BasicComponent(
                    title = "Bộ nhớ ứng dụng",
                    endActions = {
                        Text(formatByteSize(storage.totalLocalBytes), color = cs.onSurfaceVariantActions)
                    },
                )
            }
        }
        item("storage_items") {
            Column {
                SettingsSubHeader("Dung lượng sử dụng")
                SettingsPreferenceGroup {
                    StorageUsagePreference(
                        "Truyện và sách EPUB",
                        "${ui.readingStats.epubCount} EPUB ngoại tuyến",
                        storage.epubBytes,
                    )
                    ArrowPreference(
                        title = "Mô hình giọng AI",
                        summary = "Gói giọng đọc ngoại tuyến · ${formatByteSize(storage.voiceModelBytes)}",
                        onClick = onOpenVoiceModels,
                    )
                    StorageUsagePreference("Bộ nhớ đệm âm thanh", "Âm thanh đã tổng hợp", storage.audioCacheBytes)
                    StorageUsagePreference("Bộ nhớ đệm ảnh bìa", "Ảnh bìa đã tải", storage.coverCacheBytes)
                    StorageUsagePreference("Dữ liệu trình duyệt", "Lịch sử, cookie và bộ nhớ đệm", storage.browserDataBytes)
                    StorageUsagePreference("Dữ liệu đọc và thư viện", "Tiến độ chương, tủ sách và quy tắc", storage.databaseBytes)
                }
            }
        }
        item("storage_actions") {
            Column {
                SettingsSubHeader("Quản lý dữ liệu")
                SettingsPreferenceGroup {
                    BasicComponent(
                        title = "Xoá bộ nhớ đệm",
                        summary = "Âm thanh và ảnh bìa",
                        titleColor = BasicComponentDefaults.titleColor(color = cs.error),
                        enabled = storage.audioCacheBytes > 0L || storage.coverCacheBytes > 0L,
                        onClick = {
                            vm.clearAudioAndCoverCache()
                            message = "Đã dọn bộ nhớ đệm âm thanh và ảnh bìa"
                        },
                    )
                    BasicComponent(
                        title = "Xoá dữ liệu trình duyệt",
                        summary = "Lịch sử, cookie và bộ nhớ đệm",
                        titleColor = BasicComponentDefaults.titleColor(color = cs.error),
                        enabled = storage.browserDataBytes > 0L,
                        onClick = {
                            vm.clearBrowserPrivacyData(clearHistory = true, clearCookies = true, clearCache = true)
                            message = "Đã xoá dữ liệu trình duyệt"
                        },
                    )
                    BasicComponent(
                        title = "Cập nhật dung lượng",
                        onClick = { vm.refreshStatsAndStorage() },
                    )
                }
            }
        }
        item("storage_drive") {
            val profile = ui.googleProfile
            SettingsPreferenceGroup {
                ArrowPreference(
                    title = if (profile.signedIn) "Tài khoản Google và sao lưu" else "Đăng nhập Google",
                    summary = buildString {
                        if (profile.signedIn && profile.email.isNotBlank()) append("${profile.email} · ")
                        append("${ui.driveBackups.size} bản sao lưu cục bộ · ${formatByteSize(storage.driveUsedBytes)}")
                    },
                    onClick = {
                        if (profile.signedIn) googleFlow.openAccountSheet() else googleFlow.pickAccount()
                    },
                )
            }
        }
    }
}

@Composable
private fun StorageUsagePreference(title: String, summary: String, bytes: Long) {
    BasicComponent(
        title = title,
        summary = summary,
        endActions = {
            Text(formatByteSize(bytes), color = MiuixTheme.colorScheme.onSurfaceVariantActions)
        },
    )
}

// =============================================================================
// 3. Backup & Sync Page (`backup`, 15_dong_bo_sao_luu.png)
// =============================================================================

@Composable
internal fun SettingsBackupPage(vm: PlayerViewModel, ui: UiState) {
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
                localMsg = "Đang khôi phục dữ liệu từ tệp…"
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

    SettingsStatusToastEffect(message = localMsg ?: ui.backupStatus)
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

        // Section 1: Đồng bộ tự động
        item("backup_auto") {
            Column(Modifier.fillMaxWidth()) {
                SettingsSubHeader("Đồng bộ tự động")
                SettingsToggleTile(
                    title = "Đồng bộ giữa các thiết bị",
                    subtitle = "Tiến độ đọc, kệ, dấu trang và từ điển giống nhau trên mọi máy dùng tài khoản",
                    checked = ui.driveAutoSync,
                    onCheckedChange = { vm.setDriveAutoSync(it) },
                    shape = RoundedCornerShape(24.dp),
                )
            }
        }

        // Section 2: Đồng bộ bằng file
        item("backup_file") {
            Column(Modifier.fillMaxWidth()) {
                SettingsSubHeader("Đồng bộ bằng file")
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp)).background(cs.surfaceContainer)
                        .padding(SettingsCardPadding),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "Sao lưu toàn bộ dữ liệu của bạn (kệ truyện, lịch sử, tiến độ, cài đặt) vào tệp JSON và khôi phục trên thiết bị bất kỳ.",
                        style = MiuixTheme.textStyles.body2,
                        color = cs.onSurfaceVariantSummary,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = { exportDialogOpen = true },
                            modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                            insideMargin = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            colors = ButtonDefaults.buttonColorsPrimary(),
                        ) {
                            Icon(ReaderIcons.Import, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Xuất dữ liệu", style = MiuixTheme.textStyles.body2)
                        }
                        Button(
                            onClick = { importLauncher.launch(arrayOf("application/json", "text/plain")) },
                            modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                            insideMargin = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        ) {
                            Icon(ReaderIcons.Download, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Nhập dữ liệu", style = MiuixTheme.textStyles.body2)
                        }
                    }
                }
            }
        }

        // Section 3: Google Account & Local Snapshots
        item("backup_drive") {
            val signedIn = ui.googleProfile.signedIn
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SettingsSubHeader("Tài khoản Google & Sao lưu nhanh")

                // Google account card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp)).background(cs.surfaceContainer)
                        .padding(SettingsCardPadding),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .noGrayClick {
                                if (signedIn) googleFlow.openAccountSheet() else googleFlow.pickAccount()
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(cs.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(ReaderIcons.CloudFill, null, tint = cs.onPrimaryContainer, modifier = Modifier.size(20.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Tài khoản Google trên máy", style = MiuixTheme.textStyles.title3)
                            Text(
                                text = if (signedIn) {
                                    "Đã chọn · ${ui.googleProfile.email}"
                                } else {
                                    "Chưa chọn tài khoản Google"
                                },
                                style = MiuixTheme.textStyles.body2,
                                color = if (signedIn) cs.primary else cs.onSurfaceVariantSummary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { googleFlow.pickAccount() },
                            modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                            insideMargin = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            colors = ButtonDefaults.buttonColorsPrimary(),
                        ) {
                            Icon(ReaderIcons.Refresh, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (signedIn) "Đổi tài khoản" else "Tiếp tục với Google",
                                style = MiuixTheme.textStyles.body2,
                            )
                        }
                        if (signedIn) {
                            Button(
                                onClick = {
                                    backupScope.launch { GoogleAuthCoordinator.signOutCredentialManager(context) }
                                    vm.signOutGoogle()
                                },
                                colors = ButtonDefaults.buttonColors(
                                    color = cs.errorContainer,
                                    contentColor = cs.onErrorContainer,
                                ),
                                modifier = Modifier.heightIn(min = 44.dp),
                                insideMargin = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            ) {
                                Text("Đăng xuất", style = MiuixTheme.textStyles.body2)
                            }
                        }
                    }
                }

                // Local backup actions & retention pills (3, 5, 10, 20)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp)).background(cs.surfaceContainer)
                        .padding(SettingsCardPadding),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            "Sao lưu cục bộ gần nhất",
                            style = MiuixTheme.textStyles.body2,
                            color = cs.onSurfaceVariantSummary,
                        )
                        Text(
                            text = formatRelativeTime(ui.lastBackupAt),
                            style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Medium),
                            color = cs.onSurface,
                        )
                    }
                    Text(
                        text = if (signedIn) {
                            "Đồng bộ trực tiếp lên Google Drive (appDataFolder) hoặc tạo bản chụp JSON cục bộ trên thiết bị."
                        } else {
                            "Đăng nhập Google để đồng bộ trực tiếp lên Drive, hoặc dùng \"Xuất dữ liệu\" để lưu file thủ công."
                        },
                        style = MiuixTheme.textStyles.body2,
                        color = cs.onSurfaceVariantSummary,
                    )
                    if (signedIn) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = { googleFlow.syncDriveNow() },
                                modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                                insideMargin = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                colors = ButtonDefaults.buttonColorsPrimary(),
                            ) {
                                Icon(ReaderIcons.UploadCloud, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Đồng bộ Drive", style = MiuixTheme.textStyles.body2)
                            }
                            Button(
                                onClick = { googleFlow.restoreFromDrive() },
                                modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                                insideMargin = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            ) {
                                Icon(ReaderIcons.Download, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Khôi phục Drive", style = MiuixTheme.textStyles.body2)
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = {
                                localMsg = vm.saveLocalBackup(
                                    includeLibrary = includeLibrary,
                                    includeHistory = includeHistory,
                                    includeProgress = includeProgress,
                                    includeSettings = includeSettings,
                                )
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                            insideMargin = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            colors = ButtonDefaults.buttonColorsPrimary(),
                        ) {
                            Icon(ReaderIcons.UploadCloud, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Lưu bản chụp", style = MiuixTheme.textStyles.body2)
                        }
                        Button(
                            onClick = { restoreSheetOpen = true },
                            enabled = ui.driveBackups.isNotEmpty(),
                            modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                            insideMargin = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        ) {
                            Icon(ReaderIcons.Download, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Khôi phục (${ui.driveBackups.size})", style = MiuixTheme.textStyles.body2)
                        }
                    }
                    Text(
                        "Số bản sao lưu giữ lại",
                        style = MiuixTheme.textStyles.title4.copy(fontSize = 14.sp),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(3, 5, 10, 20).forEach { count ->
                            val active = ui.backupRetentionCount == count
                            Surface(
                                onClick = { vm.setBackupRetention(count) },
                                modifier = Modifier.weight(1f).height(38.dp),
                                shape = RoundedCornerShape(14.dp),
                                color = if (active) cs.primaryContainer else cs.surface,
                                border = BorderStroke(1.dp, if (active) cs.primary else cs.dividerLine),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "$count bản",
                                        style = MiuixTheme.textStyles.footnote1,
                                        color = if (active) cs.onPrimaryContainer else cs.onSurfaceVariantSummary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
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
                        text = "Huỷ",
                        onClick = { exportDialogOpen = false },
                    )
                Button(
                        onClick = {
                            exportDialogOpen = false
                            exportLauncher.launch("NovelBook-backup.json")
                        },
                        enabled = anySelected,
                        colors = ButtonDefaults.buttonColorsPrimary(),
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
                        ui.driveBackups.forEach { entry ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(cs.surfaceVariant)
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(entry.name, style = MiuixTheme.textStyles.title4, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${formatByteSize(entry.sizeBytes)} · ${formatRelativeTime(entry.updatedAt)}",
                                        style = MiuixTheme.textStyles.body2,
                                        color = cs.onSurfaceVariantSummary,
                                    )
                                }
                                Button(
                                    onClick = {
                                        restoreSheetOpen = false
                                        vm.restoreLocalBackup(entry.id)
                                        localMsg = "Đã khôi phục từ \"${entry.name}\""
                                    },
                                    colors = ButtonDefaults.buttonColorsPrimary(),
                                ) { Text("Khôi phục") }
                                IconButton(
                                    onClick = { vm.deleteLocalBackup(entry.id) },
                                ) {
                                    Icon(ReaderIcons.Delete, "Xoá", tint = cs.error)
                                }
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

    SettingsStatusToastEffect(message = privacyMsg)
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
                        Intent(context, SourceBrowserActivity::class.java)
                            .putExtra(SourceBrowserActivity.EXTRA_URL, vm.browserUrl()),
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
                        SliderPreference(
                            title = "Tỉ lệ hiển thị",
                            valueText = "${zoomDraft.roundToInt()}%",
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
                            colors = readerDestructiveButtonColors(),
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
internal fun SettingsExtensionsPage(vm: PlayerViewModel, ui: UiState, onBack: () -> Unit) {
    val cs = MiuixTheme.colorScheme

    LaunchedEffect(Unit) { vm.refreshExtensionStatus() }
    val novelbook = ui.novelbook
    val floatingError = novelbook.errorMessage

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showCatalogSheet by remember { mutableStateOf(false) }
    var showImportSheet by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var actionFeedback by remember { mutableStateOf<String?>(null) }

    val updatableItems = remember(novelbook.installed, novelbook.repoItems) {
        val allRepoItems = novelbook.repoItems.values.asSequence().flatten().toList()
        novelbook.installed.mapNotNull { installed ->
            allRepoItems.firstOrNull { repoItem ->
                NovelBookExtensionPolicy.matchesRepoItem(installed, repoItem) &&
                    repoItem.version > installed.metadata.version
            }
        }
    }

    SettingsStatusToastEffect(message = actionFeedback, onShown = { actionFeedback = null })
    SettingsStatusToastEffect(message = ui.backupStatus)
    SettingsPageFrame(
        title = "Tiện ích mở rộng",
        onBack = onBack,
        actions = {
            BadgedBox(
                badge = {
                    if (updatableItems.isNotEmpty()) {
                        Badge { Text(updatableItems.size.coerceAtMost(99).toString()) }
                    }
                },
            ) {
                ReaderGlassHeaderButton(onClick = { showCatalogSheet = true }) {
                    Icon(ReaderIcons.Download, "Kho tiện ích mở rộng")
                }
            }
            ReaderOverflowMenu(
                description = "Tuỳ chọn tiện ích",
                show = showMoreMenu,
                onShowChange = { showMoreMenu = it },
                actions = listOf(
                    ReaderMenuAction("Nhập tiện ích mở rộng", ReaderIcons.Link) {
                        showImportSheet = true
                    },
                    ReaderMenuAction("Kiểm tra tiện ích", ReaderIcons.Update) {
                        vm.refreshExtensionStatus()
                        novelbook.repos.forEach { repo -> vm.refreshNovelBookRepo(repo.url) }
                        actionFeedback = when {
                            novelbook.repos.isEmpty() ->
                                "Đã kiểm tra ${novelbook.installed.size} tiện ích cục bộ (chưa thêm kho để kiểm tra cập nhật)."
                            updatableItems.isNotEmpty() ->
                                "Đang làm mới ${novelbook.repos.size} kho · phát hiện ${updatableItems.size} bản cập nhật mới."
                            else -> "Đang kiểm tra ${novelbook.installed.size} tiện ích từ ${novelbook.repos.size} kho…"
                        }
                    },
                    ReaderMenuAction(
                        if (updatableItems.isEmpty()) "Cập nhật tất cả" else "Cập nhật tất cả (${updatableItems.size})",
                        ReaderIcons.Download,
                    ) {
                        if (updatableItems.isEmpty()) {
                            actionFeedback = "Tất cả tiện ích đều đang ở phiên bản mới nhất."
                        } else {
                            updatableItems.forEach { item -> vm.installNovelBookRepoItem(item) }
                            actionFeedback = "Đang cập nhật ${updatableItems.size} tiện ích…"
                        }
                    },
                ),
            )
        },
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = SettingsOuterPadding,
                top = LocalSettingsHeaderInset.current + 4.dp,
                end = SettingsOuterPadding,
                bottom = (if (floatingError != null) 96.dp else 28.dp) + LocalBottomBarInset.current,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item("extension_search") {
                ReaderSearchField(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    label = "Tìm tiện ích mở rộng",
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            novelbookInstalledExtensionsItems(
                vm = vm,
                ui = ui,
                searchQuery = searchQuery,
                onOpenStore = { showCatalogSheet = true },
                onOpenImport = { showImportSheet = true },
            )
        }

        NovelBookImportExtensionDialog(
            vm = vm,
            ui = ui,
            show = showImportSheet,
            onDismiss = { showImportSheet = false },
        )

        if (showCatalogSheet) {
            NovelBookCatalogDownloadSheet(
                vm = vm,
                ui = ui,
                onOpenImport = { showImportSheet = true },
                onDismiss = { showCatalogSheet = false },
            )
        }

        if (!floatingError.isNullOrBlank()) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(
                        start = SettingsOuterPadding,
                        end = SettingsOuterPadding,
                        bottom = 12.dp + LocalBottomBarInset.current,
                    ),
                shape = RoundedCornerShape(18.dp),
                color = cs.errorContainer,
                contentColor = cs.onErrorContainer,
                shadowElevation = 6.dp,
                border = BorderStroke(1.dp, cs.error.copy(alpha = 0.35f)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        ReaderIcons.Error1,
                        contentDescription = null,
                        tint = cs.onErrorContainer,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = floatingError,
                        modifier = Modifier.weight(1f),
                        style = MiuixTheme.textStyles.body2,
                        color = cs.onErrorContainer,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                    )
                    IconButton(
                        onClick = { vm.clearNovelBookBanner() },
                        modifier = Modifier.size(28.dp),
                    ) {
                        Icon(
                            ReaderIcons.Close1,
                            contentDescription = "Đóng",
                            tint = cs.onErrorContainer,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}
