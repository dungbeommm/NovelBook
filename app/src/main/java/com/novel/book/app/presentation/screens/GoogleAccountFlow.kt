package com.novel.book.app.presentation.screens
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.statusBarsPadding

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.novel.book.app.engine.auth.DriveAuthOutcome
import com.novel.book.app.engine.auth.GoogleAuthCoordinator
import com.novel.book.app.engine.auth.GoogleSignInOutcome
import com.novel.book.app.presentation.PlayerViewModel
import com.novel.book.app.presentation.UiState
import com.novel.book.app.presentation.completeGoogleAccountPick
import com.novel.book.app.presentation.completeNativeGoogleSignIn
import com.novel.book.app.presentation.components.GoogleAvatar
import com.novel.book.app.presentation.restoreDriveBackupWithToken
import com.novel.book.app.presentation.signOutGoogle
import com.novel.book.app.presentation.syncDriveBackupWithToken

private enum class DrivePendingAction {
    SYNC,
    RESTORE,
}

@Stable
internal class GoogleAccountFlowController(
    private val onPickAccount: () -> Unit,
    private val onOpenAccountSheet: () -> Unit,
    private val onSyncDriveNow: () -> Unit = {},
    private val onRestoreFromDrive: () -> Unit = {},
    private val isBusyProvider: () -> Boolean = { false },
) {
    val isBusy: Boolean get() = isBusyProvider()
    fun pickAccount() = onPickAccount()
    fun openAccountSheet() = onOpenAccountSheet()
    fun syncDriveNow() = onSyncDriveNow()
    fun restoreFromDrive() = onRestoreFromDrive()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun rememberGoogleAccountFlow(
    vm: PlayerViewModel,
    ui: UiState,
    onFeedback: (String) -> Unit = {},
): GoogleAccountFlowController {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val latestOnFeedback by rememberUpdatedState(onFeedback)
    val latestUi by rememberUpdatedState(ui)

    var showAccountSheet by remember { mutableStateOf(false) }
    var isBusy by remember { mutableStateOf(false) }
    var pendingDriveActionName by rememberSaveable { mutableStateOf<String?>(null) }

    // Nếu người dùng bấm đóng (X) trình duyệt Custom Tabs mà không đăng nhập,
    // huỷ coroutine đang chờ sau 600ms để không treo trạng thái.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && GoogleAuthCoordinator.hasPendingOAuth()) {
                scope.launch {
                    delay(600)
                    GoogleAuthCoordinator.cancelPendingOAuthIfUnresolved()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun executeDriveAction(action: DrivePendingAction, accessToken: String) {
        isBusy = true
        when (action) {
            DrivePendingAction.SYNC -> vm.syncDriveBackupWithToken(accessToken) { msg ->
                isBusy = false
                latestOnFeedback(msg)
            }
            DrivePendingAction.RESTORE -> vm.restoreDriveBackupWithToken(accessToken) { msg ->
                isBusy = false
                latestOnFeedback(msg)
            }
        }
    }

    val driveConsentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { res ->
        val action = pendingDriveActionName?.let {
            runCatching { DrivePendingAction.valueOf(it) }.getOrNull()
        }
        pendingDriveActionName = null
        if (action == null) return@rememberLauncherForActivityResult
        when (val outcome = GoogleAuthCoordinator.parseDriveAuthorizationResult(context, res.resultCode, res.data)) {
            is DriveAuthOutcome.Authorized -> executeDriveAction(action, outcome.accessToken)
            is DriveAuthOutcome.Failed -> {
                isBusy = false
                latestOnFeedback(outcome.message)
            }
            is DriveAuthOutcome.NeedsConsent -> isBusy = false
        }
    }

    fun requestDriveAction(action: DrivePendingAction, preferredEmail: String = "") {
        if (isBusy) return
        isBusy = true
        scope.launch {
            val targetEmail = preferredEmail.ifBlank { latestUi.googleProfile.email }
            when (val auth = GoogleAuthCoordinator.authorizeGoogleDrive(context, accountEmail = targetEmail)) {
                is DriveAuthOutcome.Authorized -> executeDriveAction(action, auth.accessToken)
                is DriveAuthOutcome.NeedsConsent -> {
                    pendingDriveActionName = action.name
                    runCatching {
                        driveConsentLauncher.launch(
                            IntentSenderRequest.Builder(auth.pendingIntent.intentSender).build(),
                        )
                    }.onFailure { err ->
                        pendingDriveActionName = null
                        isBusy = false
                        latestOnFeedback("Không mở được màn hình cấp quyền Google Drive: ${err.message ?: "lỗi hệ thống"}")
                    }
                }
                is DriveAuthOutcome.Failed -> {
                    if (GoogleAuthCoordinator.hasOAuthClientId(context)) {
                        val oauth = GoogleAuthCoordinator.signInWithCustomTabOAuth(context)
                        val msg = vm.completeNativeGoogleSignIn(oauth)
                        if (oauth is GoogleSignInOutcome.SignedIn && oauth.accessToken.isNotBlank()) {
                            executeDriveAction(action, oauth.accessToken)
                        } else {
                            isBusy = false
                            if (!msg.isNullOrBlank()) latestOnFeedback(msg)
                        }
                    } else {
                        isBusy = false
                        latestOnFeedback(auth.message)
                    }
                }
            }
        }
    }

    val accountPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { res ->
        val outcome = GoogleAuthCoordinator.parseAccountPickerResult(res.resultCode, res.data)
        val msg = vm.completeGoogleAccountPick(outcome)
        if (!msg.isNullOrBlank()) {
            latestOnFeedback(msg)
        }
    }

    fun launchSystemAccountPicker(alwaysShowPicker: Boolean) {
        val currentEmail = latestUi.googleProfile.email.takeIf { latestUi.googleProfile.signedIn }.orEmpty()
        runCatching {
            val intent = GoogleAuthCoordinator.buildGoogleAccountPickerIntent(
                context = context,
                currentEmail = currentEmail,
                alwaysShowPicker = alwaysShowPicker,
            )
            accountPickerLauncher.launch(intent)
        }.onFailure { err ->
            latestOnFeedback(
                "Không mở được trình chọn tài khoản Google trên máy: ${err.message ?: "thiếu dịch vụ tài khoản"}",
            )
        }
    }

    fun startGoogleSignIn() {
        when {
            // Ưu tiên 1: Đăng nhập Google Native qua Credential Manager + Play Services AuthorizationClient
            GoogleAuthCoordinator.hasWebClientId(context) && GoogleAuthCoordinator.isPlayServicesAvailable(context) -> {
                scope.launch {
                    val nativeOutcome = GoogleAuthCoordinator.signInWithGoogle(context)
                    if (nativeOutcome is GoogleSignInOutcome.Unavailable &&
                        GoogleAuthCoordinator.hasOAuthClientId(context)
                    ) {
                        val fallbackOutcome = GoogleAuthCoordinator.signInWithCustomTabOAuth(context)
                        val msg = vm.completeNativeGoogleSignIn(fallbackOutcome)
                        if (!msg.isNullOrBlank()) {
                            latestOnFeedback(msg)
                        }
                        if (fallbackOutcome is GoogleSignInOutcome.SignedIn && latestUi.driveAutoSync) {
                            val token = fallbackOutcome.accessToken
                            if (token.isNotBlank()) {
                                executeDriveAction(DrivePendingAction.SYNC, token)
                            } else {
                                requestDriveAction(DrivePendingAction.SYNC, preferredEmail = fallbackOutcome.email)
                            }
                        }
                        return@launch
                    }
                    val msg = vm.completeNativeGoogleSignIn(nativeOutcome)
                    if (!msg.isNullOrBlank()) {
                        latestOnFeedback(msg)
                    }
                    if (nativeOutcome is GoogleSignInOutcome.SignedIn && latestUi.driveAutoSync) {
                        requestDriveAction(DrivePendingAction.SYNC, preferredEmail = nativeOutcome.email)
                    }
                }
            }
            // Ưu tiên 2: Fallback OAuth 2.0 + PKCE qua Chrome Custom Tabs (máy thiếu Play Services)
            GoogleAuthCoordinator.hasOAuthClientId(context) -> {
                scope.launch {
                    val outcome = GoogleAuthCoordinator.signInWithCustomTabOAuth(context)
                    val msg = vm.completeNativeGoogleSignIn(outcome)
                    if (!msg.isNullOrBlank()) {
                        latestOnFeedback(msg)
                    }
                    if (outcome is GoogleSignInOutcome.SignedIn && latestUi.driveAutoSync) {
                        val token = outcome.accessToken
                        if (token.isNotBlank()) {
                            executeDriveAction(DrivePendingAction.SYNC, token)
                        } else {
                            requestDriveAction(DrivePendingAction.SYNC, preferredEmail = outcome.email)
                        }
                    }
                }
            }
            // Fallback cuối: Trình chọn tài khoản hệ thống nếu chưa cấu hình Client ID
            else -> launchSystemAccountPicker(alwaysShowPicker = true)
        }
    }

    if (showAccountSheet && ui.googleProfile.signedIn) {
        val cs = MaterialTheme.colorScheme
        val profile = ui.googleProfile
        val hasCloudOAuth = GoogleAuthCoordinator.hasOAuthClientId(context) ||
            GoogleAuthCoordinator.hasWebClientId(context)
        ModalBottomSheet(
            onDismissRequest = { showAccountSheet = false },
            modifier = Modifier.statusBarsPadding().displayCutoutPadding(),
            containerColor = cs.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                SettingsSheetHeader(
                    title = "Tài khoản Google",
                    onClose = { showAccountSheet = false },
                )
                GoogleAvatar(
                    name = profile.name,
                    email = profile.email,
                    photoUrl = profile.photoUrl,
                    size = 80.dp,
                    showGoogleBadge = true,
                    badgeBorderColor = cs.surface,
                )
                Text(
                    text = profile.name.ifBlank { profile.email.substringBefore('@') },
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = cs.onSurface,
                )
                Text(
                    text = profile.email,
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                )
                Surface(
                    shape = CircleShape,
                    color = cs.primaryContainer,
                ) {
                    Text(
                        text = if (hasCloudOAuth) {
                            "Đã đăng nhập Google · Sẵn sàng đồng bộ Drive"
                        } else {
                            "Đã liên kết tài khoản Google trên thiết bị"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = cs.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }

                if (hasCloudOAuth) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = {
                                showAccountSheet = false
                                requestDriveAction(DrivePendingAction.SYNC)
                            },
                            modifier = Modifier.weight(1f).height(46.dp),
                            shape = CircleShape,
                        ) {
                            Icon(Icons.Outlined.CloudUpload, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Đồng bộ Drive", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                showAccountSheet = false
                                requestDriveAction(DrivePendingAction.RESTORE)
                            },
                            modifier = Modifier.weight(1f).height(46.dp),
                            shape = CircleShape,
                        ) {
                            Icon(Icons.Outlined.CloudDownload, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Khôi phục", maxLines = 1)
                        }
                    }
                }

                FilledTonalButton(
                    onClick = {
                        showAccountSheet = false
                        startGoogleSignIn()
                    },
                    modifier = Modifier.fillMaxWidth().height(46.dp),
                    shape = CircleShape,
                ) {
                    Icon(Icons.Outlined.Refresh, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Đổi tài khoản Google")
                }

                FilledTonalButton(
                    onClick = {
                        showAccountSheet = false
                        scope.launch { GoogleAuthCoordinator.signOutCredentialManager(context) }
                        vm.signOutGoogle()
                        latestOnFeedback("Đã đăng xuất tài khoản Google")
                    },
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = cs.errorContainer,
                        contentColor = cs.onErrorContainer,
                    ),
                    modifier = Modifier.fillMaxWidth().height(44.dp),
                    shape = CircleShape,
                ) {
                    Icon(Icons.AutoMirrored.Outlined.Logout, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Đăng xuất")
                }
            }
        }
    }

    return remember(context) {
        GoogleAccountFlowController(
            onPickAccount = { startGoogleSignIn() },
            onOpenAccountSheet = {
                if (latestUi.googleProfile.signedIn) {
                    showAccountSheet = true
                } else {
                    startGoogleSignIn()
                }
            },
            onSyncDriveNow = {
                if (latestUi.googleProfile.signedIn) {
                    requestDriveAction(DrivePendingAction.SYNC)
                } else {
                    startGoogleSignIn()
                }
            },
            onRestoreFromDrive = {
                if (latestUi.googleProfile.signedIn) {
                    requestDriveAction(DrivePendingAction.RESTORE)
                } else {
                    startGoogleSignIn()
                }
            },
            isBusyProvider = { isBusy },
        )
    }
}
