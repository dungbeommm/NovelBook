package com.novel.book.app.presentation.screens

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.novel.book.app.engine.auth.DriveAuthOutcome
import com.novel.book.app.engine.auth.GoogleAuthCoordinator
import com.novel.book.app.engine.auth.GoogleAccountHelpers
import com.novel.book.app.engine.auth.GoogleSignInOutcome
import com.novel.book.app.presentation.PlayerViewModel
import com.novel.book.app.presentation.UiState
import com.novel.book.app.presentation.completeGoogleAccountPick
import com.novel.book.app.presentation.completeNativeGoogleSignIn
import com.novel.book.app.presentation.components.GoogleAvatar
import com.novel.book.app.presentation.restoreDriveBackupWithToken
import com.novel.book.app.presentation.signOutGoogle
import com.novel.book.app.presentation.syncDriveBackupWithToken
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.novel.book.app.presentation.ReaderBottomSheet
import com.novel.book.app.presentation.ReaderDialog

private enum class DrivePendingAction {
    SYNC,
    RESTORE,
}

@Stable
internal class GoogleAccountFlowController(
    private val onPickAccount: () -> Unit,
    private val onOpenAccountSheet: () -> Unit,
    private val onRequestSignOut: () -> Unit,
    private val onRequestRestoreConfirmation: () -> Unit,
    private val onSyncDriveNow: () -> Unit = {},
    private val onRestoreFromDrive: () -> Unit = {},
    private val isBusyProvider: () -> Boolean = { false },
) {
    val isBusy: Boolean get() = isBusyProvider()
    fun pickAccount() = onPickAccount()
    fun openAccountSheet() = onOpenAccountSheet()
    fun requestSignOut() = onRequestSignOut()
    fun requestRestoreConfirmation() = onRequestRestoreConfirmation()
    fun syncDriveNow() = onSyncDriveNow()
    fun restoreFromDrive() = onRestoreFromDrive()
}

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
    var signOutEmail by rememberSaveable { mutableStateOf<String?>(null) }
    var restoreEmail by rememberSaveable { mutableStateOf<String?>(null) }
    var showAccountPicker by remember { mutableStateOf(false) }
    var visibleAccounts by remember { mutableStateOf(emptyList<String>()) }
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
            else -> {
                visibleAccounts = GoogleAuthCoordinator.visibleGoogleAccounts(context)
                showAccountPicker = true
            }
        }
    }

    if (showAccountSheet && ui.googleProfile.signedIn) {
        val profile = ui.googleProfile
        val displayName = profile.name.ifBlank { profile.email.substringBefore('@').ifBlank { "Google" } }
        val hasCloudOAuth = GoogleAuthCoordinator.hasOAuthClientId(context) ||
            GoogleAuthCoordinator.hasWebClientId(context)
        ReaderBottomSheet(
            show = true,
            insideMargin = DpSize.Zero,
            title = "Tài khoản Google",
            onDismissRequest = { showAccountSheet = false },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SettingsPreferenceGroup {
                    BasicComponent(
                        title = displayName,
                        summary = profile.email.takeIf { it.isNotBlank() },
                        startAction = {
                            GoogleAvatar(
                                name = displayName,
                                email = profile.email,
                                photoUrl = profile.photoUrl,
                                size = 52.dp,
                                showGoogleBadge = true,
                                badgeBorderColor = MiuixTheme.colorScheme.surfaceContainer,
                            )
                        },
                    )
                    BasicComponent(
                        title = if (hasCloudOAuth) "Sẵn sàng đồng bộ Drive" else "Tài khoản Google trên thiết bị",
                        summary = if (hasCloudOAuth) null else "Chưa cấu hình đồng bộ Drive",
                    )
                }

                if (hasCloudOAuth) {
                    SettingsPreferenceGroup {
                        BasicComponent(
                            title = "Đồng bộ ngay",
                            enabled = !isBusy,
                            onClick = {
                                showAccountSheet = false
                                requestDriveAction(DrivePendingAction.SYNC)
                            },
                        )
                        BasicComponent(
                            title = "Khôi phục từ Google Drive",
                            enabled = !isBusy,
                            onClick = {
                                showAccountSheet = false
                                restoreEmail = profile.email
                            },
                        )
                    }
                }

                SettingsPreferenceGroup {
                    ArrowPreference(
                        title = "Đổi tài khoản Google",
                        onClick = {
                            showAccountSheet = false
                            startGoogleSignIn()
                        },
                    )
                    BasicComponent(
                        title = "Đăng xuất",
                        onClick = {
                            showAccountSheet = false
                            signOutEmail = profile.email
                        },
                    )
                }
            }
        }
    }

    AccountConfirmationDialog(
        show = signOutEmail != null && ui.googleProfile.signedIn,
        title = "Đăng xuất khỏi Google?",
        summary = signOutEmail.orEmpty().let { email ->
            if (email.isBlank()) "Dữ liệu cục bộ trên máy được giữ lại."
            else "$email\nDữ liệu cục bộ trên máy được giữ lại."
        },
        confirmLabel = "Đăng xuất",
        onDismiss = { signOutEmail = null },
        onConfirm = {
            val email = signOutEmail
            signOutEmail = null
            if (latestUi.googleProfile.signedIn && latestUi.googleProfile.email == email) {
                scope.launch { GoogleAuthCoordinator.signOutCredentialManager(context) }
                vm.signOutGoogle()
                latestOnFeedback("Đã đăng xuất tài khoản Google")
            }
        },
    )

    AccountConfirmationDialog(
        show = restoreEmail != null && ui.googleProfile.signedIn,
        title = "Khôi phục từ Google Drive?",
        summary = "Cài đặt và tiến độ đọc sẽ được cập nhật theo bản sao lưu trên Drive.",
        confirmLabel = "Khôi phục",
        onDismiss = { restoreEmail = null },
        onConfirm = {
            val email = restoreEmail
            restoreEmail = null
            if (latestUi.googleProfile.signedIn && latestUi.googleProfile.email == email) {
                requestDriveAction(DrivePendingAction.RESTORE)
            }
        },
    )

    ReaderDialog(
        show = showAccountPicker,
        title = "Chọn tài khoản Google",
        onDismissRequest = { showAccountPicker = false },
    ) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (visibleAccounts.isNotEmpty()) {
                Column(
                    Modifier.weight(1f, fill = false).fillMaxWidth().heightIn(max = 280.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    visibleAccounts.forEach { email ->
                        ArrowPreference(
                            title = email,
                            onClick = {
                                showAccountPicker = false
                                val result = GoogleAccountHelpers.parsePickedAccountValues(Activity.RESULT_OK, email)
                                vm.completeGoogleAccountPick(result)?.let(latestOnFeedback)
                            },
                        )
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TextButton(
                    text = "Huỷ",
                    onClick = { showAccountPicker = false },
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    text = if (visibleAccounts.isEmpty()) "Chọn tài khoản" else "Tài khoản khác",
                    onClick = {
                        showAccountPicker = false
                        launchSystemAccountPicker(alwaysShowPicker = true)
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                )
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
            onRequestSignOut = {
                if (latestUi.googleProfile.signedIn) {
                    signOutEmail = latestUi.googleProfile.email
                }
            },
            onRequestRestoreConfirmation = {
                if (latestUi.googleProfile.signedIn) {
                    restoreEmail = latestUi.googleProfile.email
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

@Composable
internal fun AccountConfirmationDialog(
    show: Boolean,
    title: String,
    summary: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    ReaderDialog(show = show, title = title, summary = summary, onDismissRequest = onDismiss) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            TextButton(text = "Huỷ", onClick = onDismiss, modifier = Modifier.weight(1f))
            TextButton(
                text = confirmLabel,
                onClick = onConfirm,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.textButtonColorsPrimary(),
            )
        }
    }
}
