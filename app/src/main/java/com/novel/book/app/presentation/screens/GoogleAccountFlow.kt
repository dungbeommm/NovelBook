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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import com.novel.book.app.presentation.restoreDriveBackupWithToken
import com.novel.book.app.presentation.signOutGoogle
import com.novel.book.app.presentation.syncDriveBackupWithToken
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.novel.book.app.presentation.components.ReaderTextButton as TextButton
import com.novel.book.app.presentation.components.ReaderArrowPreference as ArrowPreference
import com.novel.book.app.presentation.ReaderDialog
import com.novel.book.app.presentation.components.readerModalTextButtonColors
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole

private enum class DrivePendingAction {
    SYNC,
    RESTORE,
}

private data class DriveRetry(val action: DrivePendingAction, val email: String, val rejectedToken: String? = null)

@Stable
internal class GoogleAccountFlowController(
    private val onPickAccount: () -> Unit,
    private val onRequestSignOut: () -> Unit,
    private val onRequestRestoreConfirmation: () -> Unit,
    private val onSyncDriveNow: () -> Unit = {},
    private val isBusyProvider: () -> Boolean = { false },
) {
    val isBusy: Boolean get() = isBusyProvider()
    fun pickAccount() = onPickAccount()
    fun requestSignOut() = onRequestSignOut()
    fun requestRestoreConfirmation() = onRequestRestoreConfirmation()
    fun syncDriveNow() = onSyncDriveNow()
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
    fun shouldSyncAfterSignIn() = latestUi.driveAutoSync &&
        latestUi.standaloneSettingsRoute != SettingsRoute.QUICK_START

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

    var pendingDriveEmail by rememberSaveable { mutableStateOf("") }
    var pendingDriveRetried by rememberSaveable { mutableStateOf(false) }
    var retry by remember { mutableStateOf<DriveRetry?>(null) }

    fun executeDriveAction(action: DrivePendingAction, accessToken: String, email: String, retried: Boolean = false) {
        isBusy = true
        val finished: (String, Boolean) -> Unit = { message, authorizationFailed ->
            if (authorizationFailed && !retried &&
                latestUi.googleProfile.email.equals(email, ignoreCase = true)
            ) {
                retry = DriveRetry(action, email, accessToken)
            } else {
                isBusy = false
                latestOnFeedback(message)
            }
        }
        when (action) {
            DrivePendingAction.SYNC -> vm.syncDriveBackupWithToken(accessToken, email, finished)
            DrivePendingAction.RESTORE -> vm.restoreDriveBackupWithToken(accessToken, finished)
        }
    }

    suspend fun authorizeInBrowser(action: DrivePendingAction, email: String, retried: Boolean, reason: String) {
        if (!GoogleAuthCoordinator.hasOAuthClientId(context)) {
            isBusy = false
            latestOnFeedback(reason)
            return
        }
        val result = try {
            GoogleAuthCoordinator.signInWithCustomTabOAuth(context, expectedEmail = email)
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            GoogleSignInOutcome.Unavailable("Không mở được màn hình cấp quyền Drive trong trình duyệt.")
        }
        when (result) {
            is GoogleSignInOutcome.SignedIn -> {
                if (latestUi.googleProfile.email.equals(email, ignoreCase = true)) {
                    executeDriveAction(action, result.accessToken, result.email, retried)
                } else {
                    isBusy = false
                }
            }
            else -> {
                isBusy = false
                latestOnFeedback(vm.completeNativeGoogleSignIn(result) ?: reason)
            }
        }
    }

    fun handleDriveAuthorizationFailure(
        failure: DriveAuthOutcome.Failed,
        action: DrivePendingAction,
        email: String,
        retried: Boolean,
    ) {
        when {
            failure.retryPlayServices && !retried -> {
                isBusy = true
                retry = DriveRetry(action, email)
            }
            failure.allowBrowserFallback -> {
                isBusy = true
                scope.launch { authorizeInBrowser(action, email, retried, failure.message) }
            }
            else -> {
                isBusy = false
                latestOnFeedback(failure.message)
            }
        }
    }

    val driveConsentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { res ->
        val action = pendingDriveActionName?.let { DrivePendingAction.valueOf(it) }
        val email = pendingDriveEmail
        val retried = pendingDriveRetried
        pendingDriveActionName = null
        pendingDriveEmail = ""
        pendingDriveRetried = false
        if (action == null || !latestUi.googleProfile.email.equals(email, ignoreCase = true)) {
            isBusy = false
            return@rememberLauncherForActivityResult
        }
        when (val outcome = GoogleAuthCoordinator.parseDriveAuthorizationResult(context, res.resultCode, res.data)) {
            is DriveAuthOutcome.Authorized -> executeDriveAction(action, outcome.accessToken, email, retried)
            is DriveAuthOutcome.Failed -> handleDriveAuthorizationFailure(outcome, action, email, retried)
            is DriveAuthOutcome.NeedsConsent -> isBusy = false
        }
    }

    suspend fun authorizeDrive(
        action: DrivePendingAction,
        email: String,
        retried: Boolean = false,
        rejectedToken: String? = null,
    ) {
        try {
            if (rejectedToken != null) GoogleAuthCoordinator.invalidateDriveAccessToken(context, rejectedToken)
            when (val auth = GoogleAuthCoordinator.authorizeGoogleDrive(context, email, useSavedToken = !retried)) {
                is DriveAuthOutcome.Authorized -> executeDriveAction(action, auth.accessToken, email, retried)
                is DriveAuthOutcome.NeedsConsent -> {
                    pendingDriveActionName = action.name
                    pendingDriveEmail = email
                    pendingDriveRetried = retried
                    driveConsentLauncher.launch(IntentSenderRequest.Builder(auth.pendingIntent.intentSender).build())
                }
                is DriveAuthOutcome.Failed -> handleDriveAuthorizationFailure(auth, action, email, retried)
            }
        } catch (err: Exception) {
            if (err is CancellationException) throw err
            pendingDriveActionName = null
            pendingDriveEmail = ""
            pendingDriveRetried = false
            isBusy = false
            latestOnFeedback("Không mở được màn hình cấp quyền Google Drive: ${err.message ?: "lỗi hệ thống"}")
        }
    }

    fun requestDriveAction(action: DrivePendingAction, preferredEmail: String = "") {
        if (isBusy || pendingDriveActionName != null) return
        val email = preferredEmail.ifBlank { latestUi.googleProfile.email }
        if (!GoogleAccountHelpers.isValidEmailAddress(email)) {
            latestOnFeedback("Chọn tài khoản Google trước khi kết nối Drive.")
            return
        }
        isBusy = true
        scope.launch { authorizeDrive(action, email) }
    }

    LaunchedEffect(retry) {
        val attempt = retry ?: return@LaunchedEffect
        delay(450)
        if (latestUi.googleProfile.email.equals(attempt.email, ignoreCase = true)) {
            authorizeDrive(attempt.action, attempt.email, retried = true, rejectedToken = attempt.rejectedToken)
        } else {
            isBusy = false
        }
        retry = null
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
                        if (fallbackOutcome is GoogleSignInOutcome.SignedIn && shouldSyncAfterSignIn()) {
                            val token = fallbackOutcome.accessToken
                            if (token.isNotBlank()) {
                                executeDriveAction(DrivePendingAction.SYNC, token, fallbackOutcome.email)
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
                    if (nativeOutcome is GoogleSignInOutcome.SignedIn && shouldSyncAfterSignIn()) {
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
                    if (outcome is GoogleSignInOutcome.SignedIn && shouldSyncAfterSignIn()) {
                        val token = outcome.accessToken
                        if (token.isNotBlank()) {
                            executeDriveAction(DrivePendingAction.SYNC, token, outcome.email)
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
                    colors = readerModalTextButtonColors(),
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
                    colors = readerModalTextButtonColors(GlassDialogButtonRole.Primary),
                )
            }
        }
    }

    return remember(context) {
        GoogleAccountFlowController(
            onPickAccount = { startGoogleSignIn() },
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
            isBusyProvider = { isBusy || pendingDriveActionName != null },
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
            TextButton(text = "Huỷ", onClick = onDismiss, modifier = Modifier.weight(1f), colors = readerModalTextButtonColors())
            TextButton(
                text = confirmLabel,
                onClick = onConfirm,
                modifier = Modifier.weight(1f),
                colors = readerModalTextButtonColors(GlassDialogButtonRole.Primary),
            )
        }
    }
}
