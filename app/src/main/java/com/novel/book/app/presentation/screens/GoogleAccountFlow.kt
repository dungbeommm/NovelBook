package com.novel.book.app.presentation.screens

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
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
import com.novel.book.app.presentation.components.ReaderIcons
import com.novel.book.app.presentation.restoreDriveBackupWithToken
import com.novel.book.app.presentation.signOutGoogle
import com.novel.book.app.presentation.syncDriveBackupWithToken
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Text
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
        val cs = MiuixTheme.colorScheme
        val profile = ui.googleProfile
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
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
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
                    style = MiuixTheme.textStyles.title3.copy(fontWeight = FontWeight.SemiBold),
                    color = cs.onSurface,
                )
                Text(
                    text = profile.email,
                    style = MiuixTheme.textStyles.body2,
                    color = cs.onSurfaceVariantSummary,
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
                        style = MiuixTheme.textStyles.footnote1,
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
                            colors = ButtonDefaults.buttonColorsPrimary(),
                        ) {
                            Icon(ReaderIcons.UploadCloud, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Đồng bộ Drive", maxLines = 1)
                        }
                        Button(
                            onClick = {
                                showAccountSheet = false
                                requestDriveAction(DrivePendingAction.RESTORE)
                            },
                            modifier = Modifier.weight(1f).height(46.dp),
                        ) {
                            Icon(ReaderIcons.Download, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Khôi phục", maxLines = 1)
                        }
                    }
                }

                Button(
                    onClick = {
                        showAccountSheet = false
                        startGoogleSignIn()
                    },
                    modifier = Modifier.fillMaxWidth().height(46.dp),
                ) {
                    Icon(ReaderIcons.Refresh, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Đổi tài khoản Google")
                }

                Button(
                    onClick = {
                        showAccountSheet = false
                        scope.launch { GoogleAuthCoordinator.signOutCredentialManager(context) }
                        vm.signOutGoogle()
                        latestOnFeedback("Đã đăng xuất tài khoản Google")
                    },
                    colors = ButtonDefaults.buttonColors(
                        color = cs.errorContainer,
                        contentColor = cs.onErrorContainer,
                    ),
                    modifier = Modifier.fillMaxWidth().height(44.dp),
                ) {
                    Icon(ReaderIcons.OpenWithOtherApp, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Đăng xuất")
                }
            }
        }
    }

    ReaderDialog(
        show = showAccountPicker,
        title = "Chọn tài khoản Google",
        onDismissRequest = { showAccountPicker = false },
    ) {
        Column(
            Modifier.fillMaxWidth().heightIn(max = 340.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            visibleAccounts.forEach { email ->
                ArrowPreference(
                    title = email,
                    onClick = {
                        showAccountPicker = false
                        val outcome = GoogleAccountHelpers.parsePickedAccountValues(Activity.RESULT_OK, email)
                        vm.completeGoogleAccountPick(outcome)?.let(latestOnFeedback)
                    },
                )
            }
            TextButton(
                text = if (visibleAccounts.isEmpty()) "Chọn tài khoản trên thiết bị" else "Chọn tài khoản khác",
                onClick = {
                    showAccountPicker = false
                    launchSystemAccountPicker(alwaysShowPicker = true)
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.textButtonColorsPrimary(),
            )
            TextButton(
                text = "Huỷ",
                onClick = { showAccountPicker = false },
                modifier = Modifier.fillMaxWidth(),
            )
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
