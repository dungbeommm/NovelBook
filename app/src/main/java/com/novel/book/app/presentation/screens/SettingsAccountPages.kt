package com.novel.book.app.presentation.screens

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
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.novel.book.app.engine.auth.GoogleAuthCoordinator
import kotlinx.coroutines.launch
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
import androidx.compose.ui.unit.sp
import com.novel.book.app.SourceBrowserActivity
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
import com.novel.book.app.presentation.components.M3ExpressiveSwitch
import com.novel.book.app.presentation.components.noGrayClick
import com.novel.book.app.presentation.deleteLocalBackup
import com.novel.book.app.presentation.removeBrowserAccount
import com.novel.book.app.presentation.restoreLocalBackup
import com.novel.book.app.presentation.saveLocalBackup
import com.novel.book.app.presentation.setDriveAutoSync
import com.novel.book.app.presentation.signOutGoogle
import com.novel.book.app.presentation.theme.nbCardSurface
import com.novel.book.app.presentation.theme.nbControlShape
import com.novel.book.app.presentation.toggleAutoGoogleSignIn
import com.novel.book.app.presentation.toggleBrowserAccount

private val QUICK_WEB_DOMAINS = listOf(
    "metruyenchu.com.vn",
    "wikicv.net",
    "truyenfull.vn",
    "sangtacviet.com",
    "truyennet.org",
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun SettingsAccountPage(vm: PlayerViewModel, ui: UiState) {
    val cs = MaterialTheme.colorScheme
    val context = LocalContext.current
    val profile = ui.googleProfile
    val signedIn = profile.signedIn

    var browserExpanded by remember { mutableStateOf(true) }
    var driveFilesExpanded by remember { mutableStateOf(false) }
    var confirmSignOut by remember { mutableStateOf(false) }
    var addWebOpen by remember { mutableStateOf(false) }
    var driveBackupName by remember { mutableStateOf("NovelBook-backup.json") }
    var pendingDriveConfirm by remember { mutableStateOf<Pair<String, DriveBackupEntry>?>(null) }
    var feedback by remember { mutableStateOf<String?>(null) }

    val googleFlow = rememberGoogleAccountFlow(vm, ui) { msg -> feedback = msg }

    val realStories = remember(ui.libraryItems) {
        ui.libraryItems.filter { it.id != placeholderStory.id }
    }
    val epubCount = remember(realStories) {
        realStories.count { it.sourceType == StorySourceType.EPUB || it.localBookId != null }
    }
    val epubBytes = remember(realStories) {
        realStories.sumOf { it.fileSizeBytes.coerceAtLeast(0L) }
    }
    val driveBackupBytes = remember(ui.driveBackups) {
        ui.driveBackups.sumOf { it.sizeBytes.coerceAtLeast(0L) }
    }
    val quotaBytes = ui.storageStats.driveQuotaBytes.coerceAtLeast(1L)
    val totalUsedBytes = epubBytes + driveBackupBytes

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
        if (!feedback.isNullOrBlank()) {
            item("acc_feedback") {
                SettingsStatusBanner(message = feedback!!)
            }
        }

        // 1. Top Profile & Google Account Card
        item("acc_profile") {
            val cardShape = RoundedCornerShape(28.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .nbCardSurface(shape = cardShape)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .noGrayClick {
                                if (signedIn) googleFlow.openAccountSheet() else googleFlow.pickAccount()
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        val displayName = profile.name.ifBlank { "Độc giả NovelBook" }
                        if (signedIn) {
                            GoogleAvatar(
                                name = displayName,
                                email = profile.email,
                                photoUrl = profile.photoUrl,
                                size = 50.dp,
                                showGoogleBadge = true,
                                badgeBorderColor = cs.surfaceContainerLow,
                            )
                        } else {
                            Box(modifier = Modifier.size(50.dp)) {
                                GoogleAvatar(
                                    name = displayName,
                                    email = profile.email,
                                    size = 50.dp,
                                    showGoogleBadge = false,
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(Color.White)
                                        .padding(2.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    GoogleGLogo(size = 12.dp)
                                }
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (signedIn) profile.name.ifBlank { profile.email.substringBefore('@') } else "Đăng nhập Google",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = cs.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (signedIn) {
                                    profile.email.ifBlank { "Tài khoản Google trên thiết bị" }
                                } else {
                                    "Chọn tài khoản Google trên thiết bị"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    if (signedIn) {
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(cs.surfaceContainerHigh)
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(cs.surfaceContainerLowest)
                                    .noGrayClick { googleFlow.openAccountSheet() },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Outlined.Edit,
                                    contentDescription = "Quản lý tài khoản Google",
                                    tint = cs.onSurface,
                                    modifier = Modifier.size(17.dp),
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(cs.errorContainer)
                                    .noGrayClick { confirmSignOut = !confirmSignOut },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Outlined.Logout,
                                    contentDescription = "Đăng xuất Google",
                                    tint = cs.error,
                                    modifier = Modifier.size(17.dp),
                                )
                            }
                        }
                    } else {
                        Surface(
                            onClick = { googleFlow.pickAccount() },
                            shape = CircleShape,
                            color = cs.surfaceContainerLowest,
                            border = BorderStroke(1.dp, cs.outlineVariant),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                            ) {
                                GoogleGLogo(size = 16.dp)
                                Text(
                                    text = "Đăng nhập",
                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                                    color = cs.onSurface,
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
                }

                AnimatedVisibility(visible = confirmSignOut && signedIn) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(cs.errorContainer)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Đăng xuất khỏi tài khoản Google ${profile.email}?",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = cs.onErrorContainer,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TextButton(onClick = { confirmSignOut = false }) {
                                Text("Huỷ", color = cs.onErrorContainer)
                            }
                            Spacer(Modifier.width(6.dp))
                            val accountSignOutContext = LocalContext.current
                            val accountSignOutScope = rememberCoroutineScope()
                            Button(
                                onClick = {
                                    confirmSignOut = false
                                    accountSignOutScope.launch { GoogleAuthCoordinator.signOutCredentialManager(accountSignOutContext) }
                                    vm.signOutGoogle()
                                    feedback = "Đã đăng xuất tài khoản Google"
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = cs.error,
                                    contentColor = cs.onError,
                                ),
                                shape = CircleShape,
                            ) {
                                Text("Đăng xuất")
                            }
                        }
                    }
                }
            }
        }

        // 2. Collapsible App Browser Card
        item("acc_browser") {
            val cardShape = RoundedCornerShape(28.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .nbCardSurface(shape = cardShape)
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
                            .background(cs.surfaceContainerLowest),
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
                            text = "Trình duyệt app",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = cs.onSurface,
                        )
                        Text(
                            text = "${ui.browserAccounts.size} web đã đăng nhập · " +
                                if (ui.autoGoogleSignIn) "Tự động Google" else "Thủ công",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = cs.surfaceContainerHigh,
                    ) {
                        Text(
                            text = "${ui.browserAccounts.size} web",
                            style = MaterialTheme.typography.labelMedium,
                            color = cs.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                    Icon(
                        imageVector = if (browserExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                        contentDescription = null,
                        tint = cs.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }

                AnimatedVisibility(visible = browserExpanded) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.55f))
                        SettingsSwitchRow(
                            title = "Tự động đăng nhập bằng Google",
                            subtitle = "Gợi ý ${profile.email.ifBlank { "tài khoản Google" }} khi mở web",
                            checked = ui.autoGoogleSignIn,
                            onCheckedChange = { vm.toggleAutoGoogleSignIn(it) },
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "ĐÃ ĐĂNG NHẬP",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.8.sp,
                                ),
                                color = cs.onSurfaceVariant,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Surface(
                                    onClick = { addWebOpen = true },
                                    shape = nbControlShape(),
                                    color = cs.primaryContainer,
                                    contentColor = cs.onPrimaryContainer,
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(Icons.Outlined.Add, null, modifier = Modifier.size(15.dp))
                                        Text("Thêm web", style = MaterialTheme.typography.labelMedium)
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
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(Icons.Outlined.ArrowOutward, null, modifier = Modifier.size(15.dp))
                                        Text("Trình duyệt", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }

                        if (ui.browserAccounts.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(cs.surfaceContainerLowest)
                                    .padding(14.dp),
                            ) {
                                Text(
                                    text = "Chưa có web nào được đăng nhập. Chạm \"+ Thêm web\" hoặc mở trình duyệt để kết nối bằng Google.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant,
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
                                        onRemove = { vm.removeBrowserAccount(session.id) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Google Drive Card
        item("acc_drive") {
            val cardShape = RoundedCornerShape(28.dp)
            val backupPct = if (totalUsedBytes > 0L) {
                (driveBackupBytes.toFloat() / quotaBytes.toFloat()).coerceIn(0.03f, 0.45f)
            } else {
                0.025f
            }
            val epubPct = if (totalUsedBytes > 0L) {
                (epubBytes.toFloat() / quotaBytes.toFloat()).coerceIn(0.04f, 0.50f)
            } else {
                0.035f
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .nbCardSurface(shape = cardShape)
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
                            .background(cs.surfaceContainerLowest),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Outlined.InsertDriveFile,
                            contentDescription = null,
                            tint = cs.primary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Sao lưu cục bộ trên máy",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = cs.onSurface,
                        )
                        Text(
                            text = if (ui.lastBackupAt > 0L) {
                                "Đã lưu trên thiết bị · ${formatRelativeTime(ui.lastBackupAt)}"
                            } else {
                                "Lưu bản chụp JSON trên thiết bị"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // Storage Summary Box
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(cs.surfaceContainerLowest)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Dữ liệu sách & sao lưu",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                        )
                        Text(
                            text = formatByteSize(totalUsedBytes),
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = cs.onSurface,
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(CircleShape)
                            .background(cs.surfaceContainerHigh)
                            .padding(2.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(backupPct)
                                .clip(CircleShape)
                                .background(cs.primary),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(epubPct)
                                .clip(CircleShape)
                                .background(Color(0xFF10B981)),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        DriveStatTile(
                            value = ui.driveBackups.size.toString(),
                            label = "Bản sao lưu",
                            modifier = Modifier.weight(1f),
                            onClick = { driveFilesExpanded = !driveFilesExpanded },
                        )
                        DriveStatTile(
                            value = epubCount.toString(),
                            label = "Tệp EPUB",
                            modifier = Modifier.weight(1f),
                        )
                        DriveStatTile(
                            value = if (ui.driveAutoSync) "Tự động" else "Thủ công",
                            label = "Chế độ lưu",
                            modifier = Modifier.weight(1f),
                            onClick = { vm.setDriveAutoSync(!ui.driveAutoSync) },
                        )
                    }

                    AnimatedVisibility(visible = driveFilesExpanded) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.55f))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                OutlinedTextField(
                                    value = driveBackupName,
                                    onValueChange = { driveBackupName = it },
                                    singleLine = true,
                                    label = { Text("Tên bản sao lưu") },
                                    modifier = Modifier.weight(1f),
                                )
                                Button(
                                    onClick = {
                                        feedback = vm.saveLocalBackup(
                                            name = driveBackupName.trim().takeIf { it.isNotBlank() },
                                        )
                                    },
                                    shape = CircleShape,
                                ) {
                                    Text("Lưu ngay", maxLines = 1)
                                }
                            }

                            pendingDriveConfirm?.let { (actionType, entry) ->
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
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                        color = if (actionType == "delete") cs.onErrorContainer else cs.onSecondaryContainer,
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End,
                                    ) {
                                        TextButton(onClick = { pendingDriveConfirm = null }) { Text("Huỷ") }
                                        Button(
                                            onClick = {
                                                pendingDriveConfirm = null
                                                if (actionType == "restore") {
                                                    vm.restoreLocalBackup(entry.id)
                                                    feedback = "Đã khôi phục từ \"${entry.name}\""
                                                } else {
                                                    vm.deleteLocalBackup(entry.id)
                                                    feedback = "Đã xoá \"${entry.name}\""
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = if (actionType == "delete") cs.error else cs.primary,
                                            ),
                                        ) { Text("Xác nhận") }
                                    }
                                }
                            }

                            if (ui.driveBackups.isEmpty()) {
                                Text(
                                    text = "Chưa có bản sao lưu cục bộ nào. Dùng \"Sao lưu & Khôi phục > Xuất dữ liệu\" để lưu file trực tiếp lên ứng dụng Drive.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant,
                                )
                            } else {
                                ui.driveBackups.forEach { entry ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(cs.surfaceContainerLow)
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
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
                                                style = MaterialTheme.typography.labelLarge,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = "${formatByteSize(entry.sizeBytes)} · ${formatRelativeTime(entry.updatedAt)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = cs.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        Surface(
                                            onClick = { pendingDriveConfirm = "restore" to entry },
                                            shape = CircleShape,
                                            color = cs.secondaryContainer,
                                            contentColor = cs.onSecondaryContainer,
                                        ) {
                                            Text(
                                                "Khôi phục",
                                                style = MaterialTheme.typography.labelSmall,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            )
                                        }
                                        IconButton(onClick = { pendingDriveConfirm = "delete" to entry }) {
                                            Icon(Icons.Outlined.DeleteOutline, "Xoá", tint = cs.error, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                SettingsSwitchRow(
                    title = "Tự động đồng bộ Google Drive",
                    subtitle = "Tự tải lên Drive (appDataFolder) ngay khi đăng nhập Google",
                    checked = ui.driveAutoSync,
                    onCheckedChange = { vm.setDriveAutoSync(it) },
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
                            Text("Đồng bộ Drive", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        FilledTonalButton(
                            onClick = { googleFlow.restoreFromDrive() },
                            modifier = Modifier.weight(1f).height(42.dp),
                            shape = CircleShape,
                        ) {
                            Text("Khôi phục Drive", maxLines = 1, overflow = TextOverflow.Ellipsis)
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

        ModalBottomSheet(
            onDismissRequest = { addWebOpen = false },
            containerColor = cs.surface,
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
                        FilterChip(
                            selected = domain.equals(d, ignoreCase = true),
                            onClick = { domain = d; domainError = null },
                            label = { Text(d, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
                OutlinedTextField(
                    value = domain,
                    onValueChange = { domain = it; domainError = null },
                    label = { Text("Tên miền (vd: metruyenchu.com.vn)") },
                    singleLine = true,
                    isError = domainError != null,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("Tài khoản / Email") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                domainError?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = cs.error)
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
                    shape = CircleShape,
                ) {
                    Text("Lưu phiên web")
                }
            }
        }
    }
}

@Composable
private fun DriveStatTile(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val cs = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(cs.surfaceContainerLow)
            .let { mod -> if (onClick != null) mod.noGrayClick(onClick = onClick) else mod }
            .padding(vertical = 10.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = cs.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = cs.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun BrowserAccountRow(
    session: BrowserAccountSession,
    isDark: Boolean,
    onToggle: () -> Unit,
    onRemove: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val badgeColors = remember(session.domain, isDark) { domainBadgeColors(session.domain, isDark) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(cs.surfaceContainerLowest)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(badgeColors.first),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = session.domain.firstOrNull()?.uppercaseChar()?.toString() ?: "W",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = badgeColors.second,
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = session.domain,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Surface(
                    shape = RoundedCornerShape(7.dp),
                    color = cs.surfaceContainerHigh,
                ) {
                    Text(
                        text = if (session.signedIn) "Hoạt động" else "Tạm dừng",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (session.signedIn) cs.primary else cs.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
            Text(
                text = "${session.username.ifBlank { session.siteName }} · ${formatRelativeTime(session.updatedAt)}",
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        M3ExpressiveSwitch(checked = session.signedIn, onCheckedChange = { onToggle() })
        IconButton(onClick = onRemove) {
            Icon(
                Icons.AutoMirrored.Outlined.Logout,
                contentDescription = "Đăng xuất ${session.domain}",
                tint = cs.onSurfaceVariant,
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
