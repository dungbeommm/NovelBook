package com.novel.book.app.presentation.screens

import android.content.Intent
import android.net.Uri
import com.novel.book.app.engine.auth.GoogleAuthCoordinator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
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
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.AddLink
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Update
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.launch
import com.novel.book.app.SourceBrowserActivity
import com.novel.book.app.engine.AppLogger
import com.novel.book.app.engine.WarpIntegration
import com.novel.book.app.engine.network.AppDns
import com.novel.book.app.engine.sources.AdBlockManager
import com.novel.book.app.model.placeholderStory
import com.novel.book.app.presentation.LocalBottomBarInset
import com.novel.book.app.presentation.PlayerViewModel
import com.novel.book.app.presentation.UiState
import com.novel.book.app.presentation.clearAudioAndCoverCache
import com.novel.book.app.presentation.clearBrowserPrivacyData
import com.novel.book.app.presentation.clearNovelBookBanner
import com.novel.book.app.presentation.components.AppLogo
import com.novel.book.app.presentation.components.GoogleSignInButton
import com.novel.book.app.presentation.components.M3ExpressiveSlider
import com.novel.book.app.presentation.components.noGrayClick
import com.novel.book.app.presentation.deleteLocalBackup
import com.novel.book.app.presentation.exportSelectiveBackupJson
import com.novel.book.app.engine.extensions.NovelBookExtensionPolicy
import com.novel.book.app.presentation.installAdBlockExtensionBundle
import com.novel.book.app.presentation.installNovelBookRepoItem
import com.novel.book.app.presentation.refreshNovelBookRepo
import com.novel.book.app.presentation.refreshExtensionStatus
import com.novel.book.app.presentation.refreshStatsAndStorage
import com.novel.book.app.presentation.resetReadingPreferencesToDefault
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
import com.novel.book.app.presentation.theme.nbCardSurface
import com.novel.book.app.presentation.toggleBrowserAdFilter
import kotlin.math.roundToInt

// =============================================================================
// 1. Stats Page (`stats`, 13_thong_ke.png)
// =============================================================================

@Composable
internal fun SettingsStatsPage(vm: PlayerViewModel, ui: UiState) {
    val cs = MaterialTheme.colorScheme
    LaunchedEffect(Unit) { vm.refreshStatsAndStorage() }

    val stats = ui.readingStats
    val realStories = remember(ui.libraryItems) {
        ui.libraryItems.filter { it.id != placeholderStory.id }
    }
    val topStories = remember(stats.topStories, realStories) {
        (if (stats.topStories.isNotEmpty()) stats.topStories else realStories)
            .filter { it.id != placeholderStory.id }
            .take(5)
    }
    val avgProgress = remember(realStories) {
        if (realStories.isEmpty()) 0
        else ((realStories.sumOf { it.progress.coerceIn(0f, 1f).toDouble() } / realStories.size) * 100.0).roundToInt()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = SettingsOuterPadding,
            top = 4.dp,
            end = SettingsOuterPadding,
            bottom = 28.dp + LocalBottomBarInset.current,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item("stats_grid") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatGridCard(
                        icon = Icons.Outlined.VolumeUp,
                        value = "${stats.estimatedMinutes} phút",
                        label = "Thời gian nghe",
                        modifier = Modifier.weight(1f),
                    )
                    StatGridCard(
                        icon = Icons.Outlined.BarChart,
                        value = "$avgProgress%",
                        label = "Tiến độ trung bình",
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatGridCard(
                        icon = Icons.Outlined.MenuBook,
                        value = "${stats.completedChapters} chương",
                        label = "Chương đã nghe",
                        modifier = Modifier.weight(1f),
                    )
                    StatGridCard(
                        icon = Icons.Outlined.LocalFireDepartment,
                        value = "${stats.streakDays} ngày",
                        label = "Chuỗi ngày liên tiếp",
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        if (stats.totalStories > 0 || stats.recentDomains.isNotEmpty()) {
            item("stats_sources") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .nbCardSurface(shape = RoundedCornerShape(24.dp))
                        .padding(SettingsCardPadding),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            "Phân bổ nguồn truyện",
                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${stats.webCount} Web · ${stats.epubCount} EPUB",
                            style = MaterialTheme.typography.labelMedium,
                            color = cs.primary,
                        )
                    }
                    val totalType = (stats.webCount + stats.epubCount).coerceAtLeast(1)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(CircleShape)
                            .background(cs.surfaceContainerHighest),
                    ) {
                        if (stats.webCount > 0) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .weight(stats.webCount.toFloat() / totalType)
                                    .background(cs.primary),
                            )
                        }
                        if (stats.epubCount > 0) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .weight(stats.epubCount.toFloat() / totalType)
                                    .background(Color(0xFF10B981)),
                            )
                        }
                    }
                    stats.recentDomains.forEach { (domain, count) ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                domain,
                                modifier = Modifier.weight(1f).padding(end = 8.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                "$count truyện",
                                style = MaterialTheme.typography.labelMedium,
                                color = cs.onSurface,
                            )
                        }
                    }
                }
            }
        }

        item("stats_top_stories") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .nbCardSurface(shape = RoundedCornerShape(28.dp))
                    .padding(SettingsCardPadding),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Tiến độ theo truyện", style = MaterialTheme.typography.titleMedium)
                if (topStories.isEmpty()) {
                    Text(
                        "Chưa có dữ liệu đọc truyện.",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                } else {
                    topStories.forEach { story ->
                        val pct = (story.progress.coerceIn(0f, 1f) * 100f).roundToInt()
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = story.title,
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = cs.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                                )
                                Text(
                                    text = "Ch.${story.currentChapter}/${if (story.totalChapters > 0) story.totalChapters else "?"} · $pct%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cs.onSurfaceVariant,
                                )
                            }
                            LinearProgressIndicator(
                                progress = { story.progress.coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatGridCard(
    icon: ImageVector,
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .nbCardSurface(shape = RoundedCornerShape(22.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(cs.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = cs.onPrimaryContainer, modifier = Modifier.size(18.dp))
        }
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
            color = cs.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = cs.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

// =============================================================================
// 2. Storage Page (`storage`, 14_luu_tru.png)
// =============================================================================

private data class StorageItemSpec(
    val title: String,
    val subtitle: String,
    val bytes: Long,
    val color: Color,
    val icon: ImageVector,
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null,
)

@Composable
internal fun SettingsStoragePage(
    vm: PlayerViewModel,
    ui: UiState,
    onOpenVoiceModels: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    LaunchedEffect(Unit) { vm.refreshStatsAndStorage() }
    val st = ui.storageStats
    var storageMsg by remember { mutableStateOf<String?>(null) }
    val googleFlow = rememberGoogleAccountFlow(vm, ui) { msg -> storageMsg = msg }

    val items = listOf(
        StorageItemSpec(
            title = "Truyện & sách EPUB",
            subtitle = "${ui.readingStats.epubCount} EPUB ngoại tuyến",
            bytes = st.epubBytes,
            color = cs.primary,
            icon = Icons.Outlined.MenuBook,
        ),
        StorageItemSpec(
            title = "Mô hình giọng AI",
            subtitle = "Gói giọng đọc ngoại tuyến",
            bytes = st.voiceModelBytes,
            color = Color(0xFF8B5CF6),
            icon = Icons.Outlined.Mic,
            actionLabel = "Quản lý",
            onAction = onOpenVoiceModels,
        ),
        StorageItemSpec(
            title = "Bộ nhớ đệm âm thanh",
            subtitle = "Đệm TTS & âm thanh đã tổng hợp",
            bytes = st.audioCacheBytes,
            color = Color(0xFF0EA5E9),
            icon = Icons.Outlined.VolumeUp,
            actionLabel = "Xoá",
            onAction = {
                vm.clearAudioAndCoverCache()
                storageMsg = "Đã dọn bộ nhớ đệm âm thanh & ảnh bìa"
            },
        ),
        StorageItemSpec(
            title = "Bộ nhớ đệm ảnh bìa",
            subtitle = "Ảnh bìa đã tải trên máy",
            bytes = st.coverCacheBytes,
            color = Color(0xFF10B981),
            icon = Icons.Outlined.Storage,
            actionLabel = "Xoá",
            onAction = {
                vm.clearAudioAndCoverCache()
                storageMsg = "Đã dọn bộ nhớ đệm âm thanh & ảnh bìa"
            },
        ),
        StorageItemSpec(
            title = "Dữ liệu trình duyệt",
            subtitle = "Lịch sử, cookie & WebView cache",
            bytes = st.browserDataBytes,
            color = Color(0xFFF59E0B),
            icon = Icons.Outlined.Public,
            actionLabel = "Xoá",
            onAction = {
                vm.clearBrowserPrivacyData(clearHistory = true, clearCookies = true, clearCache = true)
                storageMsg = "Đã xoá dữ liệu trình duyệt"
            },
        ),
        StorageItemSpec(
            title = "Dữ liệu đọc & thư viện",
            subtitle = "Tiến độ chương, tủ sách & quy tắc",
            bytes = st.databaseBytes,
            color = cs.tertiary,
            icon = Icons.Outlined.Cloud,
        ),
    )

    val totalLocal = st.totalLocalBytes.coerceAtLeast(1L)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = SettingsOuterPadding,
            top = 4.dp,
            end = SettingsOuterPadding,
            bottom = 28.dp + LocalBottomBarInset.current,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (!storageMsg.isNullOrBlank()) {
            item("storage_msg") {
                SettingsStatusBanner(message = storageMsg!!)
            }
        }

        item("storage_summary") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .nbCardSurface(shape = RoundedCornerShape(24.dp))
                    .padding(SettingsCardPadding),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Bộ nhớ ứng dụng",
                        style = MaterialTheme.typography.titleSmall.copy(color = cs.primary, fontWeight = FontWeight.SemiBold),
                    )
                    Text(
                        formatByteSize(st.totalLocalBytes),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = cs.onSurface,
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(CircleShape)
                        .background(cs.surfaceContainerHighest),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    items.forEach { spec ->
                        if (spec.bytes > 0L) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .weight((spec.bytes.toFloat() / totalLocal).coerceAtLeast(0.03f))
                                    .background(spec.color),
                            )
                        }
                    }
                }
            }
        }

        item("storage_items") {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                items.forEachIndexed { idx, spec ->
                    val shape = nbGroupedTileShape(idx, items.size)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .nbCardSurface(shape = shape)
                            .padding(horizontal = 16.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(spec.color.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(spec.icon, null, tint = spec.color, modifier = Modifier.size(18.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = spec.title,
                                style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                                color = cs.onSurface,
                            )
                            Text(
                                text = "${spec.subtitle} · ${formatByteSize(spec.bytes)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (spec.actionLabel != null && spec.onAction != null) {
                            val isClear = spec.actionLabel == "Xoá"
                            Surface(
                                onClick = spec.onAction,
                                enabled = !isClear || spec.bytes > 0L,
                                shape = CircleShape,
                                color = if (isClear) cs.errorContainer else cs.secondaryContainer,
                                contentColor = if (isClear) cs.onErrorContainer else cs.onSecondaryContainer,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    if (isClear) Icon(Icons.Outlined.DeleteOutline, null, modifier = Modifier.size(14.dp))
                                    Text(spec.actionLabel, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }

        item("storage_actions") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilledTonalButton(
                    onClick = {
                        vm.clearAudioAndCoverCache()
                        storageMsg = "Đã dọn sạch bộ nhớ đệm âm thanh & ảnh bìa"
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = cs.errorContainer,
                        contentColor = cs.onErrorContainer,
                    ),
                    shape = CircleShape,
                ) {
                    Icon(Icons.Outlined.DeleteOutline, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Xoá cache", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = {
                        vm.refreshStatsAndStorage()
                        storageMsg = "Đã cập nhật dung lượng lưu trữ"
                    },
                    modifier = Modifier.weight(1f),
                    shape = CircleShape,
                ) {
                    Icon(Icons.Outlined.Refresh, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Làm mới", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        item("storage_drive") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .nbCardSurface(shape = RoundedCornerShape(24.dp))
                    .padding(SettingsCardPadding),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(cs.surfaceContainerLowest),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Outlined.Cloud, null, tint = cs.primary, modifier = Modifier.size(20.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Tài khoản Google & Bản sao lưu", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (ui.googleProfile.signedIn) {
                                "${ui.googleProfile.email} · ${ui.driveBackups.size} bản cục bộ (${formatByteSize(st.driveUsedBytes)})"
                            } else {
                                "${formatByteSize(st.driveUsedBytes)} · ${ui.driveBackups.size} bản sao lưu cục bộ"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                        )
                    }
                }
                if (!ui.googleProfile.signedIn) {
                    GoogleSignInButton(
                        onClick = { googleFlow.pickAccount() },
                        label = "Tiếp tục với Google",
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    Button(
                        onClick = { googleFlow.openAccountSheet() },
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Outlined.Refresh, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Đổi tài khoản Google")
                    }
                }
            }
        }
    }
}

// =============================================================================
// 3. Backup & Sync Page (`backup`, 15_dong_bo_sao_luu.png)
// =============================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsBackupPage(vm: PlayerViewModel, ui: UiState) {
    val cs = MaterialTheme.colorScheme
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

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = SettingsOuterPadding,
            top = 4.dp,
            end = SettingsOuterPadding,
            bottom = 28.dp + LocalBottomBarInset.current,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        val statusToShow = localMsg ?: ui.backupStatus
        if (!statusToShow.isNullOrBlank()) {
            item("backup_status") {
                SettingsStatusBanner(message = statusToShow)
            }
        }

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
                        .nbCardSurface(shape = RoundedCornerShape(24.dp))
                        .padding(SettingsCardPadding),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "Sao lưu toàn bộ dữ liệu của bạn (kệ truyện, lịch sử, tiến độ, cài đặt) vào tệp JSON và khôi phục trên thiết bị bất kỳ.",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = { exportDialogOpen = true },
                            modifier = Modifier.weight(1f).height(46.dp),
                            shape = CircleShape,
                        ) {
                            Icon(Icons.Outlined.Upload, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Xuất dữ liệu", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        FilledTonalButton(
                            onClick = { importLauncher.launch(arrayOf("application/json", "text/plain")) },
                            modifier = Modifier.weight(1f).height(46.dp),
                            shape = CircleShape,
                        ) {
                            Icon(Icons.Outlined.Download, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Nhập dữ liệu", maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                        .nbCardSurface(shape = RoundedCornerShape(24.dp))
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
                            Icon(Icons.Outlined.Cloud, null, tint = cs.onPrimaryContainer, modifier = Modifier.size(20.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Tài khoản Google trên máy", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = if (signedIn) {
                                    "Đã chọn · ${ui.googleProfile.email}"
                                } else {
                                    "Chưa chọn tài khoản Google"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (signedIn) cs.primary else cs.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { googleFlow.pickAccount() },
                            modifier = Modifier.weight(1f).height(42.dp),
                            shape = CircleShape,
                        ) {
                            Icon(Icons.Outlined.Refresh, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (signedIn) "Đổi tài khoản" else "Tiếp tục với Google",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (signedIn) {
                            FilledTonalButton(
                                onClick = {
                                    backupScope.launch { GoogleAuthCoordinator.signOutCredentialManager(context) }
                                    vm.signOutGoogle()
                                },
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = cs.errorContainer,
                                    contentColor = cs.onErrorContainer,
                                ),
                                shape = CircleShape,
                                modifier = Modifier.height(42.dp),
                            ) {
                                Text("Đăng xuất")
                            }
                        }
                    }
                }

                // Local backup actions & retention pills (3, 5, 10, 20)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .nbCardSurface(shape = RoundedCornerShape(24.dp))
                        .padding(SettingsCardPadding),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            "Sao lưu cục bộ gần nhất",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                        )
                        Text(
                            text = formatRelativeTime(ui.lastBackupAt),
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = cs.onSurface,
                        )
                    }
                    Text(
                        text = if (signedIn) {
                            "Đồng bộ trực tiếp lên Google Drive (appDataFolder) hoặc tạo bản chụp JSON cục bộ trên thiết bị."
                        } else {
                            "Đăng nhập Google để đồng bộ trực tiếp lên Drive, hoặc dùng \"Xuất dữ liệu\" để lưu file thủ công."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                    if (signedIn) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = { googleFlow.syncDriveNow() },
                                modifier = Modifier.weight(1f).height(42.dp),
                                shape = CircleShape,
                            ) {
                                Icon(Icons.Outlined.CloudUpload, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Đồng bộ Drive", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            FilledTonalButton(
                                onClick = { googleFlow.restoreFromDrive() },
                                modifier = Modifier.weight(1f).height(42.dp),
                                shape = CircleShape,
                            ) {
                                Icon(Icons.Outlined.CloudDownload, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Khôi phục Drive", maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                            modifier = Modifier.weight(1f).height(42.dp),
                            shape = CircleShape,
                        ) {
                            Icon(Icons.Outlined.CloudUpload, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Lưu bản chụp", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        FilledTonalButton(
                            onClick = { restoreSheetOpen = true },
                            enabled = ui.driveBackups.isNotEmpty(),
                            modifier = Modifier.weight(1f).height(42.dp),
                            shape = CircleShape,
                        ) {
                            Icon(Icons.Outlined.CloudDownload, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Khôi phục (${ui.driveBackups.size})", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.55f))
                    Text(
                        "Số bản sao lưu giữ lại",
                        style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp),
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
                                color = if (active) cs.primaryContainer else cs.surfaceContainerLowest,
                                border = BorderStroke(1.dp, if (active) cs.primary else cs.outlineVariant),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "$count bản",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (active) cs.onPrimaryContainer else cs.onSurfaceVariant,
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
        AlertDialog(
            onDismissRequest = { exportDialogOpen = false },
            title = { Text("Xuất dữ liệu sao lưu") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "Chọn các thành phần cần lưu trữ vào tệp .json",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(6.dp))
                    BackupCheckboxRow("Kệ truyện", includeLibrary) { includeLibrary = it }
                    BackupCheckboxRow("Lịch sử đọc", includeHistory) { includeHistory = it }
                    BackupCheckboxRow("Tiến độ chương", includeProgress) { includeProgress = it }
                    BackupCheckboxRow("Cài đặt & giao diện", includeSettings) { includeSettings = it }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        exportDialogOpen = false
                        exportLauncher.launch("NovelBook-backup.json")
                    },
                    enabled = anySelected,
                ) { Text("Xuất file") }
            },
            dismissButton = {
                TextButton(onClick = { exportDialogOpen = false }) { Text("Huỷ") }
            },
        )
    }

    if (restoreSheetOpen) {
        ModalBottomSheet(
            onDismissRequest = { restoreSheetOpen = false },
            containerColor = cs.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SettingsSheetHeader(
                    title = "Bản sao lưu cục bộ",
                    onClose = { restoreSheetOpen = false },
                )
                if (ui.driveBackups.isEmpty()) {
                    Text("Chưa có bản sao lưu nào.", color = cs.onSurfaceVariant)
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
                                    .background(cs.surfaceContainerLow)
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(entry.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${formatByteSize(entry.sizeBytes)} · ${formatRelativeTime(entry.updatedAt)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = cs.onSurfaceVariant,
                                    )
                                }
                                Button(
                                    onClick = {
                                        restoreSheetOpen = false
                                        vm.restoreLocalBackup(entry.id)
                                        localMsg = "Đã khôi phục từ \"${entry.name}\""
                                    },
                                    shape = CircleShape,
                                ) { Text("Khôi phục") }
                                IconButton(
                                    onClick = { vm.deleteLocalBackup(entry.id) },
                                ) {
                                    Icon(Icons.Outlined.DeleteOutline, "Xoá", tint = cs.error)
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
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .noGrayClick { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = onCheckedChange)
        Spacer(Modifier.width(4.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}

// =============================================================================
// 4. Browser & Connectivity Page (`browser`, 16_trinh_duyet_ket_noi.png)
// =============================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsBrowserPage(vm: PlayerViewModel, ui: UiState) {
    val cs = MaterialTheme.colorScheme
    val context = LocalContext.current
    val adBlock by AdBlockManager.state.collectAsState()
    val dnsProvider by AppDns.provider.collectAsState()

    var activeSheet by remember { mutableStateOf<String?>(null) }
    var privacyMsg by remember { mutableStateOf<String?>(null) }

    var warpInstalled by remember { mutableStateOf(WarpIntegration.installed(context)) }
    var warpVpnActive by remember { mutableStateOf(WarpIntegration.systemVpnActive(context)) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                warpInstalled = WarpIntegration.installed(context)
                warpVpnActive = WarpIntegration.systemVpnActive(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val searchEngineLabel = when (ui.browserSearchEngine.lowercase()) {
        "duckduckgo" -> "DuckDuckGo"
        "bing" -> "Bing"
        "brave" -> "Brave"
        else -> "Google"
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = SettingsOuterPadding,
            top = 4.dp,
            end = SettingsOuterPadding,
            bottom = 28.dp + LocalBottomBarInset.current,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (!privacyMsg.isNullOrBlank()) {
            item("br_msg") { SettingsStatusBanner(message = privacyMsg!!) }
        }

        item("br_open") {
            SettingsGroupedTile(
                title = "Mở trình duyệt web",
                subtitle = "Dùng chung trang và phiên đăng nhập với bộ tải truyện",
                shape = RoundedCornerShape(20.dp),
                trailingContent = {
                    Icon(Icons.Outlined.OpenInNew, null, tint = cs.onSurfaceVariant, modifier = Modifier.size(18.dp))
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
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    SettingsGroupedTile(
                        title = "Công cụ tìm kiếm",
                        subtitle = searchEngineLabel,
                        shape = nbGroupedTileShape(0, 3),
                        trailingContent = { Icon(Icons.Outlined.ChevronRight, null, tint = cs.onSurfaceVariant) },
                        onClick = { activeSheet = "search" },
                    )
                    SettingsGroupedTile(
                        title = "Kích thước chữ",
                        subtitle = "${ui.browserTextZoom}%",
                        shape = nbGroupedTileShape(1, 3),
                        trailingContent = { Icon(Icons.Outlined.ChevronRight, null, tint = cs.onSurfaceVariant) },
                        onClick = { activeSheet = "zoom" },
                    )
                    SettingsToggleTile(
                        title = "Khôi phục tab",
                        subtitle = "Mở lại các tab từ lần trước. Tắt: luôn bắt đầu bằng tab mới.",
                        checked = ui.browserRestoreTabs,
                        onCheckedChange = { vm.setBrowserRestoreTabs(it) },
                        shape = nbGroupedTileShape(2, 3),
                    )
                }
            }
        }

        // Nội dung web
        item("br_content") {
            Column(Modifier.fillMaxWidth()) {
                SettingsSubHeader("Nội dung web")
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    SettingsToggleTile(
                        title = "Chặn quảng cáo",
                        subtitle = "Ẩn quảng cáo và chặn trình theo dõi trên các trang web",
                        checked = adBlock.enabled,
                        onCheckedChange = { vm.setBrowserAdBlockEnabled(it) },
                        shape = nbGroupedTileShape(0, 3),
                    )
                    SettingsGroupedTile(
                        title = "Bộ lọc quảng cáo",
                        subtitle = "Thêm và quản lý danh sách lọc (${ui.browserAdFilters.size} đang bật)",
                        shape = nbGroupedTileShape(1, 3),
                        trailingContent = { Icon(Icons.Outlined.ChevronRight, null, tint = cs.onSurfaceVariant) },
                        onClick = { activeSheet = "filters" },
                    )
                    SettingsToggleTile(
                        title = "Chế độ máy tính",
                        subtitle = "Yêu cầu phiên bản máy tính từ các trang web",
                        checked = ui.browserDesktopMode,
                        onCheckedChange = { vm.setBrowserDesktopMode(it) },
                        shape = nbGroupedTileShape(2, 3),
                    )
                }
            }
        }

        // Quyền & riêng tư
        item("br_privacy") {
            Column(Modifier.fillMaxWidth()) {
                SettingsSubHeader("Quyền & riêng tư")
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    SettingsGroupedTile(
                        title = "Quyền trang web",
                        subtitle = buildList {
                            if (ui.browserAllowJs) add("JavaScript")
                            if (ui.browserAllowCookies) add("Cookies")
                            if (ui.browserAllowPopups) add("Popups")
                        }.joinToString(" · ").ifBlank { "Đang tắt toàn bộ" },
                        shape = nbGroupedTileShape(0, 2),
                        trailingContent = { Icon(Icons.Outlined.ChevronRight, null, tint = cs.onSurfaceVariant) },
                        onClick = { activeSheet = "permissions" },
                    )
                    SettingsGroupedTile(
                        title = "Xoá dữ liệu duyệt web",
                        subtitle = "Lịch sử duyệt, cookie phiên và bộ nhớ đệm",
                        titleColor = cs.error,
                        shape = nbGroupedTileShape(1, 2),
                        trailingContent = { Icon(Icons.Outlined.ChevronRight, null, tint = cs.error) },
                        onClick = { activeSheet = "clear_privacy" },
                    )
                }
            }
        }

        // Kết nối & DNS
        item("br_connectivity") {
            Column(Modifier.fillMaxWidth()) {
                SettingsSubHeader("Kết nối & DNS")
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    val warpShape = nbGroupedTileShape(0, 2)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .nbCardSurface(shape = warpShape)
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Cloudflare WARP (1.1.1.1)", style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp))
                                Text(
                                    text = when {
                                        warpVpnActive -> "VPN hệ thống đang bật · Đã cài 1.1.1.1"
                                        warpInstalled -> "Đã cài 1.1.1.1 · Chạm để bật WARP"
                                        else -> "Chưa cài ứng dụng 1.1.1.1 / WARP"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant,
                                )
                            }
                            FilledTonalButton(
                                onClick = { WarpIntegration.open(context) },
                                shape = CircleShape,
                            ) {
                                Text(if (warpInstalled) "Mở WARP" else "Cài WARP")
                            }
                        }
                    }

                    SettingsGroupedTile(
                        title = "DNS tích hợp (Private DNS)",
                        subtitle = dnsProvider.label,
                        shape = nbGroupedTileShape(1, 2),
                        trailingContent = { Icon(Icons.Outlined.ChevronRight, null, tint = cs.onSurfaceVariant) },
                        onClick = { activeSheet = "dns" },
                    )
                }
            }
        }
    }

    if (activeSheet != null) {
        ModalBottomSheet(
            onDismissRequest = { activeSheet = null },
            containerColor = cs.surfaceContainerHigh,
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
                        SettingsSheetHeader("Công cụ tìm kiếm") { activeSheet = null }
                        val engines = listOf("google" to "Google", "duckduckgo" to "DuckDuckGo", "bing" to "Bing", "brave" to "Brave")
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            engines.forEachIndexed { idx, (id, label) ->
                                SettingsRadioTile(
                                    title = label,
                                    selected = ui.browserSearchEngine.equals(id, ignoreCase = true),
                                    shape = nbGroupedTileShape(idx, engines.size),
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
                        SettingsSheetHeader("Kích thước chữ trình duyệt") { activeSheet = null }
                        Text(
                            text = "Tỉ lệ hiển thị: ${zoomDraft.roundToInt()}%",
                            style = MaterialTheme.typography.titleSmall,
                            color = cs.primary,
                        )
                        M3ExpressiveSlider(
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
                                    color = if (active) cs.primary else cs.surfaceContainerLow,
                                    contentColor = if (active) cs.onPrimary else cs.onSurface,
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text("$pct%", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }
                    "filters" -> {
                        SettingsSheetHeader("Bộ lọc quảng cáo") { activeSheet = null }
                        val filters = listOf(
                            Triple("easylist", "EasyList", "Chặn quảng cáo quốc tế phổ biến"),
                            Triple("easyprivacy", "EasyPrivacy", "Chặn trình theo dõi & phân tích"),
                            Triple("abpvn", "ABPVN List", "Bộ lọc quảng cáo trang web tiếng Việt"),
                            Triple("annoyances", "Annoyances", "Ẩn popup, banner cookie phiền toái"),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            filters.forEachIndexed { idx, (id, title, sub) ->
                                SettingsToggleTile(
                                    title = title,
                                    subtitle = sub,
                                    checked = id in ui.browserAdFilters,
                                    onCheckedChange = { vm.toggleBrowserAdFilter(id) },
                                    shape = nbGroupedTileShape(idx, filters.size),
                                )
                            }
                        }
                    }
                    "permissions" -> {
                        SettingsSheetHeader("Quyền trang web") { activeSheet = null }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            SettingsToggleTile(
                                title = "Cho phép JavaScript",
                                subtitle = "Cần bật để đọc chương trên đa số trang truyện",
                                checked = ui.browserAllowJs,
                                onCheckedChange = { vm.setBrowserPermissions(allowJs = it) },
                                shape = nbGroupedTileShape(0, 3),
                            )
                            SettingsToggleTile(
                                title = "Cho phép Cookies",
                                subtitle = "Lưu phiên đăng nhập và tuỳ chọn trang web",
                                checked = ui.browserAllowCookies,
                                onCheckedChange = { vm.setBrowserPermissions(allowCookies = it) },
                                shape = nbGroupedTileShape(1, 3),
                            )
                            SettingsToggleTile(
                                title = "Cho phép cửa sổ bật lên (Popups)",
                                subtitle = "Tắt để ngăn trang web mở tab quảng cáo ngoài ý muốn",
                                checked = ui.browserAllowPopups,
                                onCheckedChange = { vm.setBrowserPermissions(allowPopups = it) },
                                shape = nbGroupedTileShape(2, 3),
                            )
                        }
                    }
                    "clear_privacy" -> {
                        var clrHistory by remember { mutableStateOf(true) }
                        var clrCookies by remember { mutableStateOf(true) }
                        var clrCache by remember { mutableStateOf(true) }
                        SettingsSheetHeader("Xoá dữ liệu duyệt web") { activeSheet = null }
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
                            colors = ButtonDefaults.buttonColors(
                                containerColor = cs.error,
                                contentColor = cs.onError,
                            ),
                            modifier = Modifier.fillMaxWidth().height(46.dp),
                            shape = CircleShape,
                        ) {
                            Text("Xoá dữ liệu đã chọn")
                        }
                    }
                    "dns" -> {
                        SettingsSheetHeader("DNS tích hợp") { activeSheet = null }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            AppDns.Provider.entries.forEachIndexed { idx, provider ->
                                SettingsRadioTile(
                                    title = provider.label,
                                    selected = dnsProvider == provider,
                                    shape = nbGroupedTileShape(idx, AppDns.Provider.entries.size),
                                    onClick = {
                                        vm.selectDnsPreset(provider)
                                        activeSheet = null
                                    },
                                )
                            }
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                            TextButton(
                                onClick = {
                                    activeSheet = null
                                    runCatching { context.startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS)) }
                                },
                            ) {
                                Text("Mở cài đặt DNS riêng tư Android")
                            }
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
internal fun SettingsExtensionsPage(vm: PlayerViewModel, ui: UiState) {
    val cs = MaterialTheme.colorScheme

    LaunchedEffect(Unit) { vm.refreshExtensionStatus() }
    val ext = ui.extensionStatus
    val adBlock by AdBlockManager.state.collectAsState()
    val novelbook = ui.novelbook
    val floatingError = novelbook.errorMessage

    var searchQuery by remember { mutableStateOf("") }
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

    val showAdBlock = remember(searchQuery, ext.adBlockInstalled) {
        if (!ext.adBlockInstalled) return@remember false
        val q = searchQuery.trim()
        q.isEmpty() ||
            "adblock".contains(q, ignoreCase = true) ||
            "quảng cáo".contains(q, ignoreCase = true) ||
            "chặn".contains(q, ignoreCase = true)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = SettingsOuterPadding,
                top = 4.dp,
                end = SettingsOuterPadding,
                bottom = (if (floatingError != null) 96.dp else 28.dp) + LocalBottomBarInset.current,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Top bar: Search pill + Download Store button + 3-dot Popup Menu
            item("ext_search_actions") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .clip(CircleShape),
                        shape = CircleShape,
                        placeholder = {
                            Text(
                                "Tìm kiếm tiện ích mở rộng",
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        leadingIcon = {
                            Icon(
                                Icons.Outlined.Search,
                                contentDescription = null,
                                tint = cs.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        },
                        trailingIcon = if (searchQuery.isNotBlank()) {
                            {
                                IconButton(
                                    onClick = { searchQuery = "" },
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    Icon(
                                        Icons.Filled.Close,
                                        contentDescription = "Xoá tìm kiếm",
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        } else {
                            null
                        },
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = cs.surfaceContainerHigh,
                            unfocusedContainerColor = cs.surfaceContainerLow,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            disabledIndicatorColor = Color.Transparent,
                        ),
                    )

                    // Button to open Extension Download / Catalog sheet (with update badge)
                    Box {
                        Surface(
                            onClick = { showCatalogSheet = true },
                            shape = CircleShape,
                            color = cs.surfaceContainerHigh,
                            modifier = Modifier.size(48.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Outlined.Download,
                                    contentDescription = "Tải tiện ích mở rộng",
                                    tint = cs.onSurface,
                                    modifier = Modifier.size(21.dp),
                                )
                            }
                        }
                        if (updatableItems.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(19.dp)
                                    .clip(CircleShape)
                                    .background(cs.error),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = updatableItems.size.coerceAtMost(99).toString(),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = cs.onError,
                                )
                            }
                        }
                    }

                    // 3-dot More button with compact popup menu
                    Box {
                        Surface(
                            onClick = { showMoreMenu = true },
                            shape = CircleShape,
                            color = cs.surfaceContainerHigh,
                            modifier = Modifier.size(48.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Outlined.MoreVert,
                                    contentDescription = "Tùy chọn tiện ích",
                                    tint = cs.onSurface,
                                    modifier = Modifier.size(21.dp),
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = showMoreMenu,
                            onDismissRequest = { showMoreMenu = false },
                            shape = RoundedCornerShape(18.dp),
                            containerColor = cs.surfaceContainerHigh,
                        ) {
                            DropdownMenuItem(
                                text = { Text("Nhập tiện ích mở rộng") },
                                leadingIcon = {
                                    Icon(Icons.Outlined.AddLink, null, modifier = Modifier.size(19.dp))
                                },
                                onClick = {
                                    showMoreMenu = false
                                    showImportSheet = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Kiểm tra tiện ích") },
                                leadingIcon = {
                                    Icon(Icons.Outlined.Update, null, modifier = Modifier.size(19.dp))
                                },
                                onClick = {
                                    showMoreMenu = false
                                    vm.refreshExtensionStatus()
                                    novelbook.repos.forEach { repo -> vm.refreshNovelBookRepo(repo.url) }
                                    actionFeedback = if (novelbook.repos.isEmpty()) {
                                        "Đã kiểm tra ${novelbook.installed.size} tiện ích cục bộ (chưa thêm kho để kiểm tra cập nhật)."
                                    } else if (updatableItems.isNotEmpty()) {
                                        "Đang làm mới ${novelbook.repos.size} kho · phát hiện ${updatableItems.size} bản cập nhật mới."
                                    } else {
                                        "Đang kiểm tra ${novelbook.installed.size} tiện ích từ ${novelbook.repos.size} kho…"
                                    }
                                },
                            )
                            DropdownMenuItem(
                                text = {
                                    val label = if (updatableItems.isNotEmpty()) {
                                        "Cập nhật tất cả (${updatableItems.size})"
                                    } else {
                                        "Cập nhật tất cả"
                                    }
                                    Text(label)
                                },
                                leadingIcon = {
                                    Icon(Icons.Outlined.CloudDownload, null, modifier = Modifier.size(19.dp))
                                },
                                onClick = {
                                    showMoreMenu = false
                                    if (updatableItems.isEmpty()) {
                                        actionFeedback = "Tất cả tiện ích đều đang ở phiên bản mới nhất."
                                    } else {
                                        updatableItems.forEach { item -> vm.installNovelBookRepoItem(item) }
                                        actionFeedback = "Đang cập nhật ${updatableItems.size} tiện ích…"
                                    }
                                },
                            )
                        }
                    }
                }
            }

            actionFeedback?.takeIf { it.isNotBlank() }?.let { msg ->
                item("ext_action_feedback") {
                    SettingsStatusBanner(
                        message = msg,
                        modifier = Modifier.noGrayClick { actionFeedback = null },
                    )
                }
            }

            if (!ui.backupStatus.isNullOrBlank()) {
                item("ext_status") { SettingsStatusBanner(message = ui.backupStatus) }
            }

            // 1. AdBlock Extension
            if (showAdBlock) {
                item("ext_adblock") {
                    ExtensionModuleCard(
                        icon = Icons.Outlined.Security,
                        title = "AdBlock Extension",
                        desc = if (ext.adBlockInstalled) {
                            "Đã tải bản ${ext.adBlockVersion ?: "mới"} · ${ext.adBlockRuleCount} quy tắc"
                        } else {
                            "Tải luật URL và script ẩn quảng cáo; bộ có sẵn (${ext.adBlockRuleCount} quy tắc) vẫn hoạt động."
                        },
                        installed = ext.adBlockInstalled,
                        showToggle = true,
                        enabled = adBlock.enabled,
                        onToggle = { vm.setBrowserAdBlockEnabled(it) },
                        buttonLabel = if (ext.adBlockInstalled) "Cập nhật AdBlock Extension" else "Tải AdBlock Extension",
                        onAction = { vm.installAdBlockExtensionBundle() },
                    )
                }
            }

            // 2. Installed Extensions (filtered by searchQuery)
            novelbookInstalledExtensionsItems(
                vm = vm,
                ui = ui,
                searchQuery = searchQuery,
                onOpenStore = { showCatalogSheet = true },
                onOpenImport = { showImportSheet = true },
            )
        }

        if (showImportSheet) {
            NovelBookImportExtensionSheet(
                vm = vm,
                ui = ui,
                onDismiss = { showImportSheet = false },
            )
        }

        if (showCatalogSheet) {
            NovelBookCatalogDownloadSheet(
                vm = vm,
                ui = ui,
                onOpenImport = { showImportSheet = true },
                onDismiss = { showCatalogSheet = false },
                extraDownloadItem = if (!ext.adBlockInstalled) {
                    {
                        ExtensionModuleCard(
                            icon = Icons.Outlined.Security,
                            title = "AdBlock Extension",
                            desc = "Tải luật URL và script ẩn quảng cáo (${ext.adBlockRuleCount} quy tắc).",
                            installed = false,
                            showToggle = false,
                            enabled = adBlock.enabled,
                            onToggle = { vm.setBrowserAdBlockEnabled(it) },
                            buttonLabel = "Tải AdBlock Extension",
                            onAction = { vm.installAdBlockExtensionBundle() },
                        )
                    }
                } else {
                    null
                },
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
                        Icons.Outlined.ErrorOutline,
                        contentDescription = null,
                        tint = cs.onErrorContainer,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = floatingError,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onErrorContainer,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                    )
                    IconButton(
                        onClick = { vm.clearNovelBookBanner() },
                        modifier = Modifier.size(28.dp),
                    ) {
                        Icon(
                            Icons.Filled.Close,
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

@Composable
private fun ExtensionModuleCard(
    icon: ImageVector,
    title: String,
    desc: String,
    installed: Boolean,
    showToggle: Boolean,
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
    buttonLabel: String,
    onAction: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = cs.surfaceContainerLow,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(icon, null, tint = cs.primary, modifier = Modifier.size(22.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            title,
                            modifier = Modifier.weight(1f, fill = false),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (installed) {
                            Icon(Icons.Outlined.CheckCircle, null, tint = cs.primary, modifier = Modifier.size(15.dp))
                        }
                    }
                    Text(
                        desc,
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (showToggle) {
                    com.novel.book.app.presentation.components.M3ExpressiveSwitch(
                        checked = enabled,
                        onCheckedChange = onToggle,
                    )
                }
            }
            HorizontalDivider(thickness = 0.5.dp, color = cs.outlineVariant.copy(alpha = 0.4f))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(
                    onClick = onAction,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Icon(Icons.Outlined.CloudDownload, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(buttonLabel, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

// =============================================================================
// 6. About & Support Page (`about`)
// =============================================================================

@Composable
internal fun SettingsAboutPage(vm: PlayerViewModel, ui: UiState) {
    val cs = MaterialTheme.colorScheme
    val context = LocalContext.current
    val versionName = remember(context) {
        runCatching {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: "0.11"
    }
    var bugType by remember { mutableStateOf("Giọng đọc") }
    var bugText by remember { mutableStateOf("") }
    var feedbackSent by remember { mutableStateOf<String?>(null) }
    var confirmReset by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = SettingsOuterPadding,
            top = 4.dp,
            end = SettingsOuterPadding,
            bottom = 28.dp + LocalBottomBarInset.current,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val statusMsg = feedbackSent ?: ui.backupStatus
        if (!statusMsg.isNullOrBlank()) {
            item("about_status") { SettingsStatusBanner(message = statusMsg) }
        }

        item("about_brand") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .nbCardSurface(shape = RoundedCornerShape(28.dp))
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(cs.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    AppLogo(modifier = Modifier.size(34.dp), tint = cs.onPrimaryContainer)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "NovelBook Android",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = cs.onSurface,
                    )
                    Text(
                        "Phiên bản $versionName · Nghe & đọc truyện thông minh",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                }
            }
        }

        item("about_changelog") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .nbCardSurface(shape = RoundedCornerShape(28.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Tính năng & hướng dẫn nhanh", style = MaterialTheme.typography.titleMedium)
                Text(
                    "• Hỗ trợ 6 ngôn ngữ thiết kế UI và 9 kiểu Taskbar & Mini Player.\n" +
                        "• Nghe truyện AI ngoại tuyến (Piper, ViFast, VieNeu, Korva) và trực tuyến.\n" +
                        "• Chế độ Karaoke tự cuộn theo câu đang phát & nhớ giọng theo từng truyện.\n" +
                        "• Sao lưu, khôi phục JSON chọn lọc và đồng bộ Google Drive.",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                )
            }
        }

        item("about_credits") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .nbCardSurface(shape = RoundedCornerShape(28.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Ghi công & nguồn tham khảo", style = MaterialTheme.typography.titleMedium)
                Text(
                    "• vBook (Darkrai9x): Chuẩn hệ sinh thái tiện ích mở rộng (extension) và danh mục mô hình giọng đọc AI ngoại tuyến.\n" +
                        "• Các thư viện & thành phần mã nguồn mở: Piper, ViFast, VieNeu, Korva, QuickJS và Jetpack Compose Material 3.",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                )
            }
        }

        item("about_feedback") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .nbCardSurface(shape = RoundedCornerShape(28.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Báo lỗi & góp ý", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Giọng đọc", "Tải chương", "Giao diện").forEach { tag ->
                        val active = bugType == tag
                        Surface(
                            onClick = { bugType = tag },
                            shape = CircleShape,
                            color = if (active) cs.secondaryContainer else Color.Transparent,
                            border = BorderStroke(1.dp, if (active) Color.Transparent else cs.outlineVariant),
                        ) {
                            Text(
                                text = tag,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) cs.onSecondaryContainer else cs.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = bugText,
                    onValueChange = { bugText = it },
                    placeholder = { Text("Mô tả lỗi bạn gặp hoặc tính năng muốn đề xuất…") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(
                    onClick = {
                        val content = bugText.trim()
                        val category = bugType
                        val mailIntent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:support@novelbook.app")).apply {
                            putExtra(Intent.EXTRA_SUBJECT, "[NovelBook] $category")
                            putExtra(Intent.EXTRA_TEXT, content)
                        }
                        val openedMail = runCatching { context.startActivity(mailIntent) }.isSuccess
                        runCatching {
                            val logFile = File(context.filesDir, "feedback_log.txt")
                            logFile.appendText("[${System.currentTimeMillis()}] [$category] $content\n")
                        }
                        bugText = ""
                        feedbackSent = if (openedMail) {
                            "Đã mở ứng dụng gửi thư cho phản hồi ($category)."
                        } else {
                            "Đã lưu nhật ký phản hồi ($category) trên thiết bị."
                        }
                    },
                    enabled = bugText.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().height(44.dp),
                    shape = CircleShape,
                ) {
                    Text("Gửi phản hồi")
                }
            }
        }

        item("about_reset") {
            FilledTonalButton(
                onClick = { confirmReset = true },
                modifier = Modifier.fillMaxWidth().height(48.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = cs.errorContainer,
                    contentColor = cs.onErrorContainer,
                ),
                shape = CircleShape,
            ) {
                Icon(Icons.Outlined.Restore, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Khôi phục cài đặt giao diện mặc định")
            }
        }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Khôi phục cài đặt mặc định?") },
            text = { Text("Giao diện, phông chữ, hiệu ứng và chế độ hiển thị sẽ trở về thiết lập ban đầu.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmReset = false
                        vm.resetReadingPreferencesToDefault()
                    },
                ) { Text("Khôi phục", color = cs.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }) { Text("Huỷ") }
            },
        )
    }
}
