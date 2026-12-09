package com.novel.book.app.presentation.screens
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.novel.book.app.SourceBrowserActivity
import com.novel.book.app.engine.auth.GoogleAuthCoordinator
import com.novel.book.app.model.BrowserAccountSession
import com.novel.book.app.model.DriveBackupEntry
import com.novel.book.app.model.StorySourceType
import com.novel.book.app.model.placeholderStory
import com.novel.book.app.presentation.LocalBottomBarInset
import com.novel.book.app.presentation.PlayerViewModel
import com.novel.book.app.presentation.UiState
import com.novel.book.app.presentation.addBrowserAccount
import com.novel.book.app.presentation.components.GoogleAvatar
import com.novel.book.app.presentation.components.GoogleGLogo
import com.novel.book.app.presentation.components.GoogleSignInButton
import com.novel.book.app.presentation.components.ReaderIcons
import com.novel.book.app.presentation.deleteLocalBackup
import com.novel.book.app.presentation.motion.Motion
import com.novel.book.app.presentation.removeBrowserAccount
import com.novel.book.app.presentation.restoreLocalBackup
import com.novel.book.app.presentation.saveLocalBackup
import com.novel.book.app.presentation.setDriveAutoSync
import com.novel.book.app.presentation.signOutGoogle
import com.novel.book.app.presentation.theme.LocalUiStyleConfig
import com.novel.book.app.presentation.toggleAutoGoogleSignIn
import com.novel.book.app.presentation.toggleBrowserAccount
import com.novel.book.app.presentation.useReaderWideLayout
import kotlinx.coroutines.launch
import com.novel.book.app.presentation.components.readerDestructiveButtonColors
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.ProgressIndicatorDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.TextFieldDefaults
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.novel.book.app.presentation.ReaderBottomSheet

private val QUICK_WEB_DOMAINS = listOf(
    "metruyenchu.com.vn",
    "wikicv.net",
    "truyenfull.vn",
    "sangtacviet.com",
    "truyennet.org",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SettingsAccountPage(
    vm: PlayerViewModel,
    ui: UiState,
    onEditProfile: () -> Unit = {},
) {
    val cs = MiuixTheme.colorScheme
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val profile = ui.googleProfile
    val signedIn = profile.signedIn
    val hasCloudOAuth = remember(context) {
        GoogleAuthCoordinator.hasWebClientId(context) || GoogleAuthCoordinator.hasOAuthClientId(context)
    }

    var localBackupsExpanded by remember { mutableStateOf(false) }
    var browserExpanded by remember { mutableStateOf(ui.browserAccounts.isNotEmpty()) }
    var confirmSignOut by remember { mutableStateOf(false) }
    var confirmDriveRestore by remember { mutableStateOf(false) }
    var addWebOpen by remember { mutableStateOf(false) }
    var localBackupName by remember { mutableStateOf("NovelBook-backup.json") }
    var pendingLocalConfirm by remember { mutableStateOf<Pair<String, DriveBackupEntry>?>(null) }
    var pendingRemoveWeb by remember { mutableStateOf<BrowserAccountSession?>(null) }
    var feedback by remember { mutableStateOf<String?>(null) }

    val googleFlow = rememberGoogleAccountFlow(vm, ui) { msg -> feedback = msg }

    val realStories = remember(ui.libraryItems) {
        ui.libraryItems.filter { it.id != placeholderStory.id }
    }
    val epubCount = remember(realStories) {
        realStories.count { it.sourceType == StorySourceType.EPUB || it.localBookId != null }
    }
    val localBackupBytes = remember(ui.driveBackups) {
        ui.driveBackups.sumOf { it.sizeBytes.coerceAtLeast(0L) }
    }

    val feedbackIsError = feedback?.let { msg ->
        msg.startsWith("Không", ignoreCase = true) ||
            msg.startsWith("Lỗi", ignoreCase = true) ||
            msg.contains("thất bại", ignoreCase = true) ||
            msg.contains("huỷ", ignoreCase = true)
    } == true
    SettingsStatusToastEffect(
        message = feedback,
        isError = feedbackIsError,
        onShown = { feedback = null },
    )
    val wide = useReaderWideLayout()
    LazyVerticalGrid(
        columns = if (wide) GridCells.Adaptive(280.dp) else GridCells.Fixed(1),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = SettingsOuterPadding,
            top = LocalSettingsHeaderInset.current + 4.dp,
            end = SettingsOuterPadding,
            bottom = 28.dp + LocalBottomBarInset.current,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {

        // 1. Google Account Card
        item("acc_profile") {
            SettingsPreferenceGroup {
                val displayName = profile.name.ifBlank {
                    profile.email.substringBefore('@').ifBlank { "Tài khoản Google" }
                }
                BasicComponent(
                    title = if (signedIn) displayName else "Đăng nhập Google",
                    summary = if (signedIn) {
                        profile.email.ifBlank { "Tài khoản Google trên thiết bị" }
                    } else {
                        "Đồng bộ thư viện, tiến độ đọc và cài đặt"
                    },
                    startAction = {
                        if (signedIn) {
                            GoogleAvatar(
                                name = displayName,
                                email = profile.email,
                                photoUrl = profile.photoUrl,
                                size = 52.dp,
                                showGoogleBadge = true,
                                badgeBorderColor = cs.surfaceVariant,
                            )
                        } else {
                            GoogleGLogo(size = 24.dp)
                        }
                    },
                    onClick = if (signedIn) onEditProfile else ({ googleFlow.pickAccount() }),
                )
                if (signedIn) {
                    Text(
                        text = if (hasCloudOAuth) "Sẵn sàng đồng bộ" else "Chế độ thiết bị · Chưa cấu hình OAuth",
                        style = MiuixTheme.textStyles.footnote2,
                        color = cs.onSurfaceVariantSummary,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                    )
                }

                if (!signedIn) {
                    GoogleSignInButton(
                        onClick = { googleFlow.pickAccount() },
                        label = "Tiếp tục với Google",
                        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = { googleFlow.pickAccount() },
                            modifier = Modifier.weight(1f),
                            minHeight = 44.dp,
                            insideMargin = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        ) {
                            Icon(ReaderIcons.Refresh, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Đổi tài khoản", style = MiuixTheme.textStyles.body2, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        Button(
                            onClick = { confirmSignOut = !confirmSignOut },
                            modifier = Modifier.weight(1f),
                            minHeight = 44.dp,
                            insideMargin = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            colors = ButtonDefaults.buttonColors(color = cs.errorContainer, contentColor = cs.onErrorContainer),
                        ) {
                            Icon(ReaderIcons.OpenWithOtherApp, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Đăng xuất", style = MiuixTheme.textStyles.body2, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }

                AnimatedVisibility(
                    visible = confirmSignOut && signedIn,
                    enter = Motion.expandFadeEnter(LocalUiStyleConfig.current.smoothAnimations),
                    exit = Motion.shrinkFadeExit(LocalUiStyleConfig.current.smoothAnimations),
                ) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.defaultColors(color = cs.errorContainer),
                        insideMargin = PaddingValues(12.dp),
                    ) {
                        Text(
                            text = "Đăng xuất khỏi ${profile.email.ifBlank { "tài khoản Google" }}? Dữ liệu cục bộ trên máy vẫn được giữ nguyên.",
                            style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Medium),
                            color = cs.onErrorContainer,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TextButton(
                                text = "Huỷ",
                                onClick = { confirmSignOut = false },
                            )
                            Spacer(Modifier.width(6.dp))
                            Button(
                                onClick = {
                                    confirmSignOut = false
                                    confirmDriveRestore = false
                                    scope.launch { GoogleAuthCoordinator.signOutCredentialManager(context) }
                                    vm.signOutGoogle()
                                    feedback = "Đã đăng xuất tài khoản Google"
                                },
                                colors = readerDestructiveButtonColors(),
                            ) {
                                Text("Đăng xuất")
                            }
                        }
                    }
                }
            }
        }

        // 2. Google Drive Cloud Sync Card (Separated cleanly from Local Backups)
        item("acc_drive_sync") {
            SettingsPreferenceGroup {
                BasicComponent(
                    title = "Đồng bộ Google Drive",
                    summary = when {
                        !signedIn -> "Đăng nhập Google để bật sao lưu đám mây"
                        ui.lastBackupAt > 0L -> "Lần đồng bộ gần nhất · ${formatRelativeTime(ui.lastBackupAt)}"
                        else -> "Chưa đồng bộ · ${realStories.size} truyện"
                    },
                )
                SwitchPreference(
                    title = "Tự động đồng bộ khi đăng nhập",
                    summary = "Lưu bản sao mới nhất vào thư mục riêng của ứng dụng trên Drive",
                    checked = ui.driveAutoSync,
                    onCheckedChange = vm::setDriveAutoSync,
                )

                if (signedIn) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = {
                                confirmDriveRestore = false
                                googleFlow.syncDriveNow()
                            },
                            enabled = !googleFlow.isBusy,
                            modifier = Modifier.weight(1f),
                            minHeight = 44.dp,
                            insideMargin = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            colors = ButtonDefaults.buttonColorsPrimary(),
                        ) {
                            if (googleFlow.isBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    colors = ProgressIndicatorDefaults.progressIndicatorColors(foregroundColor = cs.onPrimary),
                                )
                            } else {
                                Icon(ReaderIcons.UploadCloud, null, modifier = Modifier.size(17.dp))
                            }
                            Spacer(Modifier.width(6.dp))
                            Text(if (googleFlow.isBusy) "Đang xử lý…" else "Đồng bộ ngay", style = MiuixTheme.textStyles.body2, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        Button(
                            onClick = { confirmDriveRestore = !confirmDriveRestore },
                            enabled = !googleFlow.isBusy,
                            modifier = Modifier.weight(1f),
                            minHeight = 44.dp,
                            insideMargin = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        ) {
                            Icon(ReaderIcons.Download, null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Khôi phục", style = MiuixTheme.textStyles.body2, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    AnimatedVisibility(
                        visible = confirmDriveRestore,
                        enter = Motion.expandFadeEnter(LocalUiStyleConfig.current.smoothAnimations),
                        exit = Motion.shrinkFadeExit(LocalUiStyleConfig.current.smoothAnimations),
                    ) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.defaultColors(color = cs.secondaryContainer),
                            insideMargin = PaddingValues(12.dp),
                        ) {
                            Text(
                                text = "Khôi phục dữ liệu từ Google Drive? Các cài đặt và tiến độ đọc hiện tại sẽ được cập nhật theo bản sao lưu trên Drive.",
                                style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Medium),
                                color = cs.onSecondaryContainer,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                            ) {
                                TextButton(
                                    text = "Huỷ",
                                    onClick = { confirmDriveRestore = false },
                                )
                                Spacer(Modifier.width(6.dp))
                                Button(
                                    onClick = {
                                        confirmDriveRestore = false
                                        googleFlow.restoreFromDrive()
                                    },
                                    colors = ButtonDefaults.buttonColorsPrimary(),
                                ) {
                                    Text("Khôi phục ngay")
                                }
                            }
                        }
                    }
                } else {
                    ArrowPreference(
                        title = "Đăng nhập Google",
                        onClick = { googleFlow.pickAccount() },
                    )
                }
            }
        }

        // 3. Local Device Backups Card (Collapsible, dedicated to local snapshots)
        item("acc_local_backups") {
            SettingsPreferenceGroup {
                AccountExpandablePreference(
                    title = "Sao lưu cục bộ trên máy",
                    summary = "${ui.driveBackups.size} bản sao lưu · ${formatByteSize(localBackupBytes)} · $epubCount EPUB",
                    expanded = localBackupsExpanded,
                    onClick = { localBackupsExpanded = !localBackupsExpanded },
                )

                AnimatedVisibility(
                    visible = localBackupsExpanded,
                    enter = Motion.expandFadeEnter(LocalUiStyleConfig.current.smoothAnimations),
                    exit = Motion.shrinkFadeExit(LocalUiStyleConfig.current.smoothAnimations),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TextField(
                                value = localBackupName,
                                onValueChange = { localBackupName = it },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                                label = "Tên bản sao lưu",
                            )
                            Button(
                                onClick = {
                                    feedback = vm.saveLocalBackup(
                                        name = localBackupName.trim().takeIf { it.isNotBlank() },
                                    )
                                },
                                modifier = Modifier.height(48.dp),
                                colors = ButtonDefaults.buttonColorsPrimary(),
                            ) {
                                Icon(ReaderIcons.Save, null, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Lưu", maxLines = 1)
                            }
                        }

                        pendingLocalConfirm?.let { (actionType, entry) ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.defaultColors(color = if (actionType == "delete") cs.errorContainer else cs.secondaryContainer),
                                insideMargin = PaddingValues(12.dp),
                            ) {
                                Text(
                                    text = if (actionType == "restore") {
                                        "Khôi phục dữ liệu từ \"${entry.name}\"?"
                                    } else {
                                        "Xoá bản sao lưu \"${entry.name}\"?"
                                    },
                                    style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Medium),
                                    color = if (actionType == "delete") cs.onErrorContainer else cs.onSecondaryContainer,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                ) {
                                    TextButton(
                                        text = "Huỷ",
                                        onClick = { pendingLocalConfirm = null },
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Button(
                                        onClick = {
                                            pendingLocalConfirm = null
                                            if (actionType == "restore") {
                                                vm.restoreLocalBackup(entry.id) { msg -> feedback = msg }
                                            } else {
                                                vm.deleteLocalBackup(entry.id)
                                                feedback = "Đã xoá \"${entry.name}\""
                                            }
                                        },
                                        colors = if (actionType == "delete") readerDestructiveButtonColors()
                                        else ButtonDefaults.buttonColorsPrimary(),
                                    ) {
                                        Text("Xác nhận")
                                    }
                                }
                            }
                        }

                        if (ui.driveBackups.isEmpty()) {
                            Card(Modifier.fillMaxWidth(), insideMargin = PaddingValues(14.dp)) {
                                Text(
                                    text = "Chưa có bản sao lưu cục bộ nào. Nhập tên rồi bấm \"Lưu\" để tạo bản chụp ngay trên máy.",
                                    style = MiuixTheme.textStyles.body2,
                                    color = cs.onSurfaceVariantSummary,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                ui.driveBackups.forEach { entry ->
                                    BasicComponent(
                                        title = entry.name,
                                        summary = "${formatByteSize(entry.sizeBytes)} · ${formatRelativeTime(entry.updatedAt)}",
                                        insideMargin = PaddingValues(horizontal = 0.dp, vertical = 10.dp),
                                        endActions = {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                TextButton(
                                                    text = "Khôi phục",
                                                    onClick = { pendingLocalConfirm = "restore" to entry },
                                                    insideMargin = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                                )
                                                IconButton(onClick = { pendingLocalConfirm = "delete" to entry }) {
                                                    Icon(
                                                        ReaderIcons.Delete,
                                                        contentDescription = "Xoá ${entry.name}",
                                                        tint = cs.error,
                                                        modifier = Modifier.size(18.dp),
                                                    )
                                                }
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

        // 4. Collapsible App Browser Sessions Card
        item("acc_browser") {
            SettingsPreferenceGroup {
                AccountExpandablePreference(
                    title = "Tài khoản trình duyệt web",
                    summary = "${ui.browserAccounts.size} trang đã lưu · " + if (ui.autoGoogleSignIn) "Tự gợi ý Google" else "Thủ công",
                    expanded = browserExpanded,
                    onClick = { browserExpanded = !browserExpanded },
                )

                AnimatedVisibility(
                    visible = browserExpanded,
                    enter = Motion.expandFadeEnter(LocalUiStyleConfig.current.smoothAnimations),
                    exit = Motion.shrinkFadeExit(LocalUiStyleConfig.current.smoothAnimations),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        SwitchPreference(
                            title = "Tự động gợi ý Google trên web",
                            summary = "Dùng ${profile.email.ifBlank { "tài khoản Google" }} khi mở trang nguồn truyện",
                            checked = ui.autoGoogleSignIn,
                            onCheckedChange = { vm.toggleAutoGoogleSignIn(it) },
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            TextButton(
                                text = "Thêm web",
                                onClick = { addWebOpen = true },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.textButtonColorsPrimary(),
                            )
                            TextButton(
                                text = "Mở trình duyệt",
                                onClick = {
                                    context.startActivity(
                                        Intent(context, SourceBrowserActivity::class.java)
                                            .putExtra(SourceBrowserActivity.EXTRA_URL, vm.browserUrl()),
                                    )
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }

                        pendingRemoveWeb?.let { target ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.defaultColors(color = cs.errorContainer),
                                insideMargin = PaddingValues(12.dp),
                            ) {
                                Text(
                                    text = "Xoá phiên đăng nhập \"${target.domain}\"?",
                                    style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Medium),
                                    color = cs.onErrorContainer,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                ) {
                                    TextButton(
                                        text = "Huỷ",
                                        onClick = { pendingRemoveWeb = null },
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Button(
                                        onClick = {
                                            pendingRemoveWeb = null
                                            vm.removeBrowserAccount(target.id)
                                            feedback = "Đã xoá phiên ${target.domain}"
                                        },
                                        colors = readerDestructiveButtonColors(),
                                    ) {
                                        Text("Xoá")
                                    }
                                }
                            }
                        }

                        if (ui.browserAccounts.isEmpty()) {
                            Card(Modifier.fillMaxWidth(), insideMargin = PaddingValues(14.dp)) {
                                Text(
                                    text = "Chưa có phiên web nào được lưu. Chạm \"Thêm web\" hoặc mở trình duyệt để đăng nhập nguồn truyện.",
                                    style = MiuixTheme.textStyles.body2,
                                    color = cs.onSurfaceVariantSummary,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                ui.browserAccounts.forEach { session ->
                                    BrowserAccountRow(
                                        session = session,
                                        onToggle = { vm.toggleBrowserAccount(session.id) },
                                        onRemove = { pendingRemoveWeb = session },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Add Web Session Bottom Sheet
    if (addWebOpen) {
        var domain by remember(addWebOpen) { mutableStateOf("metruyenchu.com.vn") }
        var username by remember(addWebOpen) { mutableStateOf(profile.email.ifBlank { "" }) }
        var domainError by remember { mutableStateOf<String?>(null) }

        ReaderBottomSheet(
            show = true,
            insideMargin = DpSize.Zero,
            title = "Thêm phiên đăng nhập web",
            onDismissRequest = { addWebOpen = false },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    QUICK_WEB_DOMAINS.forEach { d ->
                        Button(
                            onClick = { domain = d; domainError = null },
                            colors = if (domain.equals(d, ignoreCase = true)) ButtonDefaults.buttonColorsPrimary() else ButtonDefaults.buttonColors(),
                            minHeight = 36.dp,
                            insideMargin = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text(d, style = MiuixTheme.textStyles.footnote2)
                        }
                    }
                }
                TextField(
                    value = domain,
                    onValueChange = { domain = it; domainError = null },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    label = "Tên miền (vd: metruyenchu.com.vn)",
                    colors = if (domainError != null) {
                        TextFieldDefaults.textFieldColors(borderColor = cs.error, labelColor = cs.error)
                    } else {
                        TextFieldDefaults.textFieldColors()
                    },
                )
                TextField(
                    value = username,
                    onValueChange = { username = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    label = "Tài khoản / Email",
                )
                domainError?.let {
                    Text(it, style = MiuixTheme.textStyles.body2, color = cs.error)
                }
                Button(
                    onClick = {
                        val clean = domain.trim().removePrefix("https://").removePrefix("http://").substringBefore('/')
                        if (clean.isBlank() || '.' !in clean) {
                            domainError = "Vui lòng nhập tên miền hợp lệ"
                            return@Button
                        }
                        val siteLabel = clean.substringBefore('.').replaceFirstChar { it.uppercaseChar() }
                        vm.addBrowserAccount(siteLabel, clean, username.ifBlank { "Google" })
                        addWebOpen = false
                        feedback = "Đã thêm phiên $clean"
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    colors = ButtonDefaults.buttonColorsPrimary(),
                ) {
                    Text("Lưu phiên web")
                }
            }
        }
    }
}

@Composable
private fun AccountExpandablePreference(
    title: String,
    summary: String,
    expanded: Boolean,
    onClick: () -> Unit,
) {
    BasicComponent(
        title = title,
        summary = summary,
        onClick = onClick,
        onClickLabel = if (expanded) "Thu gọn" else "Mở rộng",
        endActions = {
            Icon(
                if (expanded) ReaderIcons.ExpandLess else ReaderIcons.ExpandMore1,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
            )
        },
    )
}

@Composable
private fun BrowserAccountRow(
    session: BrowserAccountSession,
    onToggle: () -> Unit,
    onRemove: () -> Unit,
) {
    val accountLabel = session.username.ifBlank { session.siteName }
    SwitchPreference(
        title = session.domain,
        summary = accountLabel.ifBlank { null },
        checked = session.signedIn,
        onCheckedChange = { onToggle() },
        insideMargin = PaddingValues(horizontal = 0.dp, vertical = 12.dp),
        endActions = {
            IconButton(onClick = onRemove, modifier = Modifier.size(36.dp)) {
                Icon(
                    ReaderIcons.Delete,
                    contentDescription = "Xoá ${session.domain}",
                    tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
                    modifier = Modifier.size(18.dp),
                )
            }
        },
    )
}
