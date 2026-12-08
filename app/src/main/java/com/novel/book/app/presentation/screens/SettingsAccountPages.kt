package com.novel.book.app.presentation.screens
import com.novel.book.app.presentation.theme.LocalUiStyleConfig
import com.novel.book.app.presentation.motion.Motion
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.statusBarsPadding
import top.yukonga.miuix.kmp.basic.HorizontalDivider

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowOutward
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Save
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
import com.novel.book.app.presentation.components.ReaderSwitch
import com.novel.book.app.presentation.components.GoogleAvatar
import com.novel.book.app.presentation.components.GoogleGLogo
import com.novel.book.app.presentation.components.GoogleSignInButton
import com.novel.book.app.presentation.components.noGrayClick
import com.novel.book.app.presentation.deleteLocalBackup
import com.novel.book.app.presentation.removeBrowserAccount
import com.novel.book.app.presentation.restoreLocalBackup
import com.novel.book.app.presentation.saveLocalBackup
import com.novel.book.app.presentation.setDriveAutoSync
import com.novel.book.app.presentation.signOutGoogle
import com.novel.book.app.presentation.theme.nbControlShape
import com.novel.book.app.presentation.toggleAutoGoogleSignIn
import com.novel.book.app.presentation.toggleBrowserAccount
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.ProgressIndicatorDefaults
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.TextFieldDefaults
import top.yukonga.miuix.kmp.window.WindowBottomSheet
import androidx.compose.ui.unit.DpSize
import top.yukonga.miuix.kmp.theme.MiuixTheme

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

    val cardShape = RoundedCornerShape(26.dp)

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

        // 1. Google Account Card
        item("acc_profile") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape).background(cs.surface)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    val displayName = profile.name.ifBlank {
                        profile.email.substringBefore('@').ifBlank { "Tài khoản Google" }
                    }
                    if (signedIn) {
                        Box(
                            modifier = Modifier.noGrayClick { onEditProfile() },
                        ) {
                            GoogleAvatar(
                                name = displayName,
                                email = profile.email,
                                photoUrl = profile.photoUrl,
                                size = 52.dp,
                                showGoogleBadge = true,
                                badgeBorderColor = cs.surfaceVariant,
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(cs.surfaceContainerHigh)
                                .noGrayClick { onEditProfile() },
                            contentAlignment = Alignment.Center,
                        ) {
                            GoogleGLogo(size = 24.dp)
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = if (signedIn) displayName else "Đăng nhập Google",
                            style = MiuixTheme.textStyles.title3.copy(fontWeight = FontWeight.SemiBold),
                            color = cs.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (signedIn) {
                                profile.email.ifBlank { "Tài khoản Google trên thiết bị" }
                            } else {
                                "Đồng bộ thư viện, tiến độ đọc và cài đặt giữa các thiết bị"
                            },
                            style = MiuixTheme.textStyles.body2,
                            color = cs.onSurfaceVariantSummary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (signedIn) {
                            Surface(
                                shape = CircleShape,
                                color = if (hasCloudOAuth) cs.primaryContainer else cs.surfaceContainerHigh,
                                modifier = Modifier.padding(top = 4.dp),
                            ) {
                                Text(
                                    text = if (hasCloudOAuth) "Đã kết nối · Sẵn sàng đồng bộ" else "Chế độ thiết bị · Chưa cấu hình OAuth",
                                    style = MiuixTheme.textStyles.footnote2,
                                    color = if (hasCloudOAuth) cs.onPrimaryContainer else cs.onSurfaceVariantSummary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        }
                    }
                }

                if (!signedIn) {
                    GoogleSignInButton(
                        onClick = { googleFlow.pickAccount() },
                        label = "Tiếp tục với Google",
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = { googleFlow.pickAccount() },
                            modifier = Modifier.weight(1f).height(42.dp),
                        ) {
                            Icon(Icons.Outlined.Refresh, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Đổi tài khoản", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Button(
                            onClick = { confirmSignOut = !confirmSignOut },
                            modifier = Modifier.weight(1f).height(42.dp),
                            colors = ButtonDefaults.buttonColors(contentColor = cs.error),
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.Logout, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Đăng xuất", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }

                AnimatedVisibility(
                    visible = confirmSignOut && signedIn,
                    enter = Motion.expandFadeEnter(LocalUiStyleConfig.current.smoothAnimations),
                    exit = Motion.shrinkFadeExit(LocalUiStyleConfig.current.smoothAnimations),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(cs.errorContainer)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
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
                                colors = ButtonDefaults.textButtonColors(textColor = cs.onErrorContainer),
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
                                colors = ButtonDefaults.buttonColors(
                                    color = cs.error,
                                    contentColor = cs.onError,
                                ),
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
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape).background(cs.surface)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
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
                        Icon(
                            Icons.Outlined.CloudUpload,
                            contentDescription = null,
                            tint = cs.onPrimaryContainer,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Đồng bộ Google Drive",
                            style = MiuixTheme.textStyles.title3.copy(fontWeight = FontWeight.SemiBold),
                            color = cs.onSurface,
                        )
                        Text(
                            text = when {
                                !signedIn -> "Đăng nhập Google để bật sao lưu đám mây (appDataFolder)"
                                ui.lastBackupAt > 0L -> "Lần đồng bộ gần nhất · ${formatRelativeTime(ui.lastBackupAt)}"
                                else -> "Chưa đồng bộ lên Drive · ${realStories.size} truyện trong thư viện"
                            },
                            style = MiuixTheme.textStyles.body2,
                            color = cs.onSurfaceVariantSummary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                SettingsSwitchRow(
                    title = "Tự động đồng bộ khi đăng nhập",
                    subtitle = "Tự đẩy bản sao lưu mới nhất lên thư mục ẩn appDataFolder",
                    checked = ui.driveAutoSync,
                    onCheckedChange = { vm.setDriveAutoSync(it) },
                )

                if (signedIn) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = {
                                confirmDriveRestore = false
                                googleFlow.syncDriveNow()
                            },
                            enabled = !googleFlow.isBusy,
                            modifier = Modifier.weight(1f).height(44.dp),
                            colors = ButtonDefaults.buttonColorsPrimary(),
                        ) {
                            if (googleFlow.isBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    colors = ProgressIndicatorDefaults.progressIndicatorColors(foregroundColor = cs.onPrimary),
                                )
                            } else {
                                Icon(Icons.Outlined.CloudUpload, null, modifier = Modifier.size(17.dp))
                            }
                            Spacer(Modifier.width(6.dp))
                            Text(if (googleFlow.isBusy) "Đang xử lý…" else "Đồng bộ ngay", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Button(
                            onClick = { confirmDriveRestore = !confirmDriveRestore },
                            enabled = !googleFlow.isBusy,
                            modifier = Modifier.weight(1f).height(44.dp),
                        ) {
                            Icon(Icons.Outlined.CloudDownload, null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Khôi phục", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    AnimatedVisibility(
                    visible = confirmDriveRestore,
                    enter = Motion.expandFadeEnter(LocalUiStyleConfig.current.smoothAnimations),
                    exit = Motion.shrinkFadeExit(LocalUiStyleConfig.current.smoothAnimations),
                ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(cs.secondaryContainer)
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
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
                                    colors = ButtonDefaults.textButtonColors(textColor = cs.onSecondaryContainer),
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
                    Surface(
                        onClick = { googleFlow.pickAccount() },
                        shape = RoundedCornerShape(16.dp),
                        color = cs.surface,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Chạm để đăng nhập Google và bật đồng bộ Drive",
                            style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Medium),
                            color = cs.primary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        )
                    }
                }
            }
        }

        // 3. Local Device Backups Card (Collapsible, dedicated to local snapshots)
        item("acc_local_backups") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape).background(cs.surface)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .noGrayClick { localBackupsExpanded = !localBackupsExpanded },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(cs.surfaceContainerHigh),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Outlined.InsertDriveFile,
                            contentDescription = null,
                            tint = cs.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Sao lưu cục bộ trên máy",
                            style = MiuixTheme.textStyles.title3.copy(fontWeight = FontWeight.SemiBold),
                            color = cs.onSurface,
                        )
                        Text(
                            text = "${ui.driveBackups.size} bản chụp · ${formatByteSize(localBackupBytes)} · $epubCount tệp EPUB",
                            style = MiuixTheme.textStyles.body2,
                            color = cs.onSurfaceVariantSummary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Icon(
                        imageVector = if (localBackupsExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                        contentDescription = if (localBackupsExpanded) "Thu gọn" else "Mở rộng",
                        tint = cs.onSurfaceVariantSummary,
                        modifier = Modifier.size(20.dp),
                    )
                }

                AnimatedVisibility(
                    visible = localBackupsExpanded,
                    enter = Motion.expandFadeEnter(LocalUiStyleConfig.current.smoothAnimations),
                    exit = Motion.shrinkFadeExit(LocalUiStyleConfig.current.smoothAnimations),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        HorizontalDivider(color = cs.dividerLine.copy(alpha = 0.55f))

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
                                Icon(Icons.Outlined.Save, null, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Lưu", maxLines = 1)
                            }
                        }

                        pendingLocalConfirm?.let { (actionType, entry) ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(if (actionType == "delete") cs.errorContainer else cs.secondaryContainer)
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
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
                                        colors = ButtonDefaults.buttonColors(
                                            color = if (actionType == "delete") cs.error else cs.primary,
                                        ),
                                    ) {
                                        Text("Xác nhận")
                                    }
                                }
                            }
                        }

                        if (ui.driveBackups.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(cs.surface)
                                    .padding(14.dp),
                            ) {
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
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(cs.surface)
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(
                                            Icons.Outlined.InsertDriveFile,
                                            contentDescription = null,
                                            tint = cs.primary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = entry.name,
                                                style = MiuixTheme.textStyles.subtitle,
                                                color = cs.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = "${formatByteSize(entry.sizeBytes)} · ${formatRelativeTime(entry.updatedAt)}",
                                                style = MiuixTheme.textStyles.footnote2,
                                                color = cs.onSurfaceVariantSummary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        Surface(
                                            onClick = { pendingLocalConfirm = "restore" to entry },
                                            shape = CircleShape,
                                            color = cs.secondaryContainer,
                                            contentColor = cs.onSecondaryContainer,
                                        ) {
                                            Text(
                                                "Khôi phục",
                                                style = MiuixTheme.textStyles.footnote2,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            )
                                        }
                                        IconButton(
                                            onClick = { pendingLocalConfirm = "delete" to entry },
                                            modifier = Modifier.size(34.dp),
                                        ) {
                                            Icon(
                                                Icons.Outlined.DeleteOutline,
                                                contentDescription = "Xoá",
                                                tint = cs.error,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Collapsible App Browser Sessions Card
        item("acc_browser") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape).background(cs.surface)
                    .padding(16.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .noGrayClick { browserExpanded = !browserExpanded },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(cs.surfaceContainerHigh),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Outlined.Public,
                            contentDescription = null,
                            tint = cs.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Tài khoản trình duyệt web",
                            style = MiuixTheme.textStyles.title3.copy(fontWeight = FontWeight.SemiBold),
                            color = cs.onSurface,
                        )
                        Text(
                            text = "${ui.browserAccounts.size} trang đã lưu · " +
                                if (ui.autoGoogleSignIn) "Tự gợi ý Google" else "Thủ công",
                            style = MiuixTheme.textStyles.body2,
                            color = cs.onSurfaceVariantSummary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Icon(
                        imageVector = if (browserExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                        contentDescription = if (browserExpanded) "Thu gọn" else "Mở rộng",
                        tint = cs.onSurfaceVariantSummary,
                        modifier = Modifier.size(20.dp),
                    )
                }

                AnimatedVisibility(
                    visible = browserExpanded,
                    enter = Motion.expandFadeEnter(LocalUiStyleConfig.current.smoothAnimations),
                    exit = Motion.shrinkFadeExit(LocalUiStyleConfig.current.smoothAnimations),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        HorizontalDivider(color = cs.dividerLine.copy(alpha = 0.55f))
                        SettingsSwitchRow(
                            title = "Tự động gợi ý Google trên web",
                            subtitle = "Dùng ${profile.email.ifBlank { "tài khoản Google" }} khi mở trang nguồn truyện",
                            checked = ui.autoGoogleSignIn,
                            onCheckedChange = { vm.toggleAutoGoogleSignIn(it) },
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Surface(
                                onClick = { addWebOpen = true },
                                shape = nbControlShape(),
                                color = cs.primaryContainer,
                                contentColor = cs.onPrimaryContainer,
                                modifier = Modifier.weight(1f),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                ) {
                                    Icon(Icons.Outlined.Add, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("Thêm web", style = MiuixTheme.textStyles.footnote1)
                                }
                            }
                            Surface(
                                onClick = {
                                    context.startActivity(
                                        Intent(context, SourceBrowserActivity::class.java)
                                            .putExtra(SourceBrowserActivity.EXTRA_URL, vm.browserUrl()),
                                    )
                                },
                                shape = nbControlShape(),
                                color = cs.surfaceContainerHigh,
                                contentColor = cs.onSurface,
                                modifier = Modifier.weight(1f),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                ) {
                                    Icon(Icons.Outlined.ArrowOutward, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("Mở trình duyệt", style = MiuixTheme.textStyles.footnote1)
                                }
                            }
                        }

                        pendingRemoveWeb?.let { target ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(cs.errorContainer)
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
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
                                        colors = ButtonDefaults.textButtonColors(textColor = cs.onErrorContainer),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Button(
                                        onClick = {
                                            pendingRemoveWeb = null
                                            vm.removeBrowserAccount(target.id)
                                            feedback = "Đã xoá phiên ${target.domain}"
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            color = cs.error,
                                            contentColor = cs.onError,
                                        ),
                                    ) {
                                        Text("Xoá")
                                    }
                                }
                            }
                        }

                        if (ui.browserAccounts.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(cs.surface)
                                    .padding(14.dp),
                            ) {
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
                                        isDark = cs.surface.luminance() < 0.5f,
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

        WindowBottomSheet(
            show = true,
            insideMargin = DpSize.Zero,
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
                SettingsSheetHeader(
                    title = "Thêm phiên đăng nhập web",
                    onClose = { addWebOpen = false },
                )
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
private fun BrowserAccountRow(
    session: BrowserAccountSession,
    isDark: Boolean,
    onToggle: () -> Unit,
    onRemove: () -> Unit,
) {
    val cs = MiuixTheme.colorScheme
    val badgeColors = remember(session.domain, isDark) { domainBadgeColors(session.domain, isDark) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(cs.surface)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(badgeColors.first),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = session.domain.firstOrNull()?.uppercaseChar()?.toString() ?: "W",
                style = MiuixTheme.textStyles.title4.copy(fontWeight = FontWeight.Bold),
                color = badgeColors.second,
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = session.domain,
                style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.SemiBold),
                color = cs.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = buildString {
                    append(if (session.signedIn) "Hoạt động" else "Tạm dừng")
                    val accountLabel = session.username.ifBlank { session.siteName }
                    if (accountLabel.isNotBlank()) append(" · $accountLabel")
                },
                style = MiuixTheme.textStyles.body2,
                color = if (session.signedIn) cs.onSurfaceVariantSummary else cs.outline,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        ReaderSwitch(checked = session.signedIn, onCheckedChange = { onToggle() })
        IconButton(
            onClick = onRemove,
            modifier = Modifier.size(34.dp),
        ) {
            Icon(
                Icons.Outlined.DeleteOutline,
                contentDescription = "Xoá ${session.domain}",
                tint = cs.onSurfaceVariantSummary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

private fun domainBadgeColors(domain: String, isDark: Boolean): Pair<Color, Color> {
    val palette = if (isDark) {
        listOf(
            Color(0xFF1E3A5F) to Color(0xFF93C5FD),
            Color(0xFF14432E) to Color(0xFF86EFAC),
            Color(0xFF4A3512) to Color(0xFFFCD34D),
            Color(0xFF3B2459) to Color(0xFFD8B4FE),
        )
    } else {
        listOf(
            Color(0xFFDBEAFE) to Color(0xFF1D4ED8),
            Color(0xFFD1FAE5) to Color(0xFF047857),
            Color(0xFFFEF3C7) to Color(0xFFB45309),
            Color(0xFFEDE9FE) to Color(0xFF6D28D9),
        )
    }
    val idx = (domain.sumOf { it.code } and 0x7FFFFFFF) % palette.size
    return palette[idx]
}
