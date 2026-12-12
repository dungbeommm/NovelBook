package com.novel.book.app.engine.auth

import android.accounts.Account
import android.accounts.AccountManager
import android.app.Activity
import android.app.PendingIntent
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import androidx.activity.result.contract.ActivityResultContracts
import androidx.browser.customtabs.CustomTabsIntent
import com.novel.book.app.R
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.GoogleAuthUtil
import com.google.android.gms.common.api.ResolvableApiException
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.AccountPicker
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.common.api.Scope
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import com.novel.book.app.engine.network.AppDns
import okhttp3.Request
import org.json.JSONObject

sealed class GoogleAccountPickOutcome {
    data class Picked(
        val name: String,
        val email: String,
    ) : GoogleAccountPickOutcome()

    data object Cancelled : GoogleAccountPickOutcome()

    data class Unavailable(
        val message: String,
    ) : GoogleAccountPickOutcome()
}

sealed class GoogleSignInOutcome {
    data class SignedIn(
        val name: String,
        val email: String,
        val photoUrl: String,
        val idToken: String = "",
        val accessToken: String = "",
    ) : GoogleSignInOutcome()

    data object Cancelled : GoogleSignInOutcome()

    data class Unavailable(
        val message: String,
    ) : GoogleSignInOutcome()
}

sealed class DriveAuthOutcome {
    data class Authorized(
        val accessToken: String,
    ) : DriveAuthOutcome()

    data class NeedsConsent(
        val pendingIntent: PendingIntent,
    ) : DriveAuthOutcome()

    data class Failed(
        val message: String,
        val allowBrowserFallback: Boolean = false,
        val retryPlayServices: Boolean = false,
    ) : DriveAuthOutcome()
}

object GoogleAccountHelpers {
    private val EMAIL_REGEX = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    private val SPLIT_REGEX = Regex("[._-]+")

    fun isValidEmailAddress(email: String): Boolean {
        val clean = email.trim()
        return clean.length in 5..254 && EMAIL_REGEX.matches(clean)
    }

    fun deriveDisplayNameFromEmail(email: String): String {
        val local = email.trim().substringBefore('@')
        if (local.isBlank()) return "Người dùng Google"
        val words = local.split(SPLIT_REGEX)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { part ->
                part.replaceFirstChar { ch ->
                    if (ch.isLowerCase()) ch.titlecase() else ch.toString()
                }
            }
        return words.joinToString(" ").ifBlank { local }
    }

    fun parsePickedAccountValues(
        resultCode: Int,
        accountName: String?,
        canceledResultCode: Int = Activity.RESULT_CANCELED,
    ): GoogleAccountPickOutcome {
        if (resultCode == canceledResultCode) {
            return GoogleAccountPickOutcome.Cancelled
        }
        val cleanEmail = accountName?.trim().orEmpty()
        if (!isValidEmailAddress(cleanEmail)) {
            return GoogleAccountPickOutcome.Unavailable(
                "Không lấy được địa chỉ tài khoản Google từ thiết bị.",
            )
        }
        return GoogleAccountPickOutcome.Picked(
            name = deriveDisplayNameFromEmail(cleanEmail),
            email = cleanEmail,
        )
    }

    fun generateCodeVerifier(): String {
        val bytes = ByteArray(48)
        SecureRandom().nextBytes(bytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    fun generateCodeChallengeS256(verifier: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(verifier.toByteArray(Charsets.US_ASCII))
        return Base64.getUrlEncoder().withoutPadding().encodeToString(digest)
    }
}

object GoogleAuthCoordinator {
    private const val GOOGLE_ACCOUNT_TYPE = "com.google"
    private const val OAUTH_PREFS = "novelbook_google_oauth"
    private const val KEY_ACCESS_TOKEN = "access_token"
    private const val KEY_REFRESH_TOKEN = "refresh_token"
    private const val KEY_ACCESS_TOKEN_ENC = "access_token_v2"
    private const val KEY_REFRESH_TOKEN_ENC = "refresh_token_v2"
    private const val KEY_TOKEN_EMAIL = "token_email"
    private const val KEY_EXPIRES_AT = "expires_at"
    private const val KEYSTORE_ALIAS = "novelbook_google_oauth_key"
    private val tokenRefreshMutex = Mutex()

    const val DRIVE_APPDATA_SCOPE = "https://www.googleapis.com/auth/drive.appdata"
    const val OAUTH_SCOPES = "openid email profile $DRIVE_APPDATA_SCOPE"

    private const val OAUTH_AUTH_URL = "https://accounts.google.com/o/oauth2/v2/auth"
    private const val OAUTH_TOKEN_URL = "https://oauth2.googleapis.com/token"
    private const val OAUTH_USERINFO_URL = "https://www.googleapis.com/oauth2/v3/userinfo"

    private val httpClient: OkHttpClient by lazy {
        AppDns.clientBuilder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .build()
    }

    @Volatile
    private var pendingOAuthDeferred: CompletableDeferred<Uri?>? = null

    @Volatile
    private var expectedOAuthState: String = ""

    fun deliverOAuthRedirect(uri: Uri?) {
        val deferred = pendingOAuthDeferred
        pendingOAuthDeferred = null
        deferred?.complete(uri)
    }

    fun cancelPendingOAuthIfUnresolved() {
        val deferred = pendingOAuthDeferred
        if (deferred != null && !deferred.isCompleted) {
            pendingOAuthDeferred = null
            deferred.complete(null)
        }
    }

    fun hasPendingOAuth(): Boolean = pendingOAuthDeferred?.isActive == true

    fun isPlayServicesAvailable(context: Context): Boolean {
        val status = runCatching {
            GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context)
        }.getOrDefault(ConnectionResult.SERVICE_MISSING)
        return status == ConnectionResult.SUCCESS
    }

    private fun readStringRes(context: Context, directResId: Int, fallbackName: String): String {
        val direct = runCatching { context.getString(directResId).trim() }.getOrDefault("")
        if (direct.isNotBlank()) return direct
        val resId = context.resources.getIdentifier(fallbackName, "string", context.packageName)
        if (resId == 0) return ""
        return runCatching { context.getString(resId).trim() }.getOrDefault("")
    }

    fun getWebClientId(context: Context): String =
        readStringRes(context, R.string.google_web_client_id, "google_web_client_id")

    fun hasWebClientId(context: Context): Boolean = getWebClientId(context).isNotBlank()

    fun getOAuthClientId(context: Context): String =
        readStringRes(context, R.string.google_oauth_client_id, "google_oauth_client_id")

    fun hasOAuthClientId(context: Context): Boolean = getOAuthClientId(context).isNotBlank()

    fun getOAuthRedirectUri(context: Context): String {
        val scheme = readStringRes(
            context,
            R.string.google_oauth_redirect_scheme,
            "google_oauth_redirect_scheme",
        ).ifBlank { context.packageName }
        return "$scheme:/oauth2redirect"
    }

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

    /**
     * Đăng nhập Google OAuth 2.0 + PKCE qua Chrome Custom Tabs (hiển thị trang accounts.google.com
     * chọn quyền Drive `drive.appdata` và trả về access_token + refresh_token).
     */
    suspend fun signInWithCustomTabOAuth(context: Context, expectedEmail: String = ""): GoogleSignInOutcome {
        val clientId = getOAuthClientId(context)
        if (clientId.isBlank()) {
            return GoogleSignInOutcome.Unavailable(
                "Chưa cấu hình googleOAuthClientId trong Gradle/Google Cloud Console.",
            )
        }

        val redirectUri = getOAuthRedirectUri(context)
        val verifier = GoogleAccountHelpers.generateCodeVerifier()
        val challenge = GoogleAccountHelpers.generateCodeChallengeS256(verifier)
        val state = GoogleAccountHelpers.generateCodeVerifier().take(24)

        val authUri = Uri.parse(OAUTH_AUTH_URL).buildUpon()
            .appendQueryParameter("client_id", clientId)
            .appendQueryParameter("redirect_uri", redirectUri)
            .appendQueryParameter("response_type", "code")
            .appendQueryParameter("scope", OAUTH_SCOPES)
            .appendQueryParameter("code_challenge", challenge)
            .appendQueryParameter("code_challenge_method", "S256")
            .appendQueryParameter("access_type", "offline")
            .appendQueryParameter("prompt", "consent")
            .appendQueryParameter("include_granted_scopes", "true")
            .appendQueryParameter("state", state)
            .apply { if (expectedEmail.isNotBlank()) appendQueryParameter("login_hint", expectedEmail) }
            .build()

        pendingOAuthDeferred?.cancel()
        val deferred = CompletableDeferred<Uri?>()
        expectedOAuthState = state
        pendingOAuthDeferred = deferred

        val callbackUri = try {
            val launchOk = runCatching {
                val customTabs = CustomTabsIntent.Builder()
                    .setShowTitle(true)
                    .build()
                val activity = context.findActivity()
                if (activity == null) {
                    customTabs.intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                customTabs.launchUrl(activity ?: context, authUri)
            }.isSuccess

            if (!launchOk) {
                return GoogleSignInOutcome.Unavailable("Không mở được Chrome Custom Tabs để đăng nhập Google.")
            }

            deferred.await() ?: return GoogleSignInOutcome.Cancelled
        } finally {
            if (pendingOAuthDeferred === deferred) {
                pendingOAuthDeferred = null
            }
        }

        val error = callbackUri.getQueryParameter("error")
        if (!error.isNullOrBlank()) {
            expectedOAuthState = ""
            return if (error == "access_denied") {
                GoogleSignInOutcome.Cancelled
            } else {
                GoogleSignInOutcome.Unavailable("Google từ chối đăng nhập: $error")
            }
        }

        val returnedState = callbackUri.getQueryParameter("state").orEmpty()
        val expectedState = expectedOAuthState
        expectedOAuthState = ""
        if (expectedState.isBlank() || returnedState != expectedState) {
            return GoogleSignInOutcome.Unavailable("Phiên đăng nhập Google không hợp lệ (sai state).")
        }

        val code = callbackUri.getQueryParameter("code")?.trim().orEmpty()
        if (code.isBlank()) {
            return GoogleSignInOutcome.Unavailable("Không nhận được mã xác thực OAuth từ Google.")
        }

        return exchangeOAuthCodeForProfile(
            context = context,
            clientId = clientId,
            redirectUri = redirectUri,
            code = code,
            codeVerifier = verifier,
            expectedEmail = expectedEmail,
        )
    }

    private suspend fun exchangeOAuthCodeForProfile(
        context: Context,
        clientId: String,
        redirectUri: String,
        code: String,
        codeVerifier: String,
        expectedEmail: String,
    ): GoogleSignInOutcome = withContext(Dispatchers.IO) {
        val tokenJson = runCatching {
            val form = FormBody.Builder()
                .add("client_id", clientId)
                .add("code", code)
                .add("code_verifier", codeVerifier)
                .add("redirect_uri", redirectUri)
                .add("grant_type", "authorization_code")
                .build()
            val req = Request.Builder().url(OAUTH_TOKEN_URL).post(form).build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    error("Token HTTP ${resp.code}: ${body.take(180)}")
                }
                JSONObject(body)
            }
        }.getOrElse { err ->
            if (err is CancellationException) throw err
            return@withContext GoogleSignInOutcome.Unavailable(
                "Đổi token Google thất bại: ${err.message ?: "lỗi mạng"}",
            )
        }

        val accessToken = tokenJson.optString("access_token").trim()
        if (accessToken.isBlank()) {
            return@withContext GoogleSignInOutcome.Unavailable("Google không trả về access_token.")
        }
        val refreshToken = tokenJson.optString("refresh_token").trim()
        val expiresInSec = tokenJson.optLong("expires_in", 3600L)
        val idToken = tokenJson.optString("id_token").trim()

        val userInfo = runCatching {
            val req = Request.Builder()
                .url(OAUTH_USERINFO_URL)
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    if ((resp.code == 400 || resp.code == 401) &&
                        body.contains("invalid_grant", ignoreCase = true)
                    ) {
                        clearSavedOAuthTokens(context)
                    }
                    return@use null
                }
                JSONObject(body)
            }
        }.onFailure { if (it is CancellationException) throw it }.getOrNull()

        val email = userInfo?.optString("email").orEmpty().trim()
        if (email.isBlank()) {
            return@withContext GoogleSignInOutcome.Unavailable("Không lấy được email từ tài khoản Google.")
        }
        if (expectedEmail.isNotBlank() && !email.equals(expectedEmail, ignoreCase = true)) {
            return@withContext GoogleSignInOutcome.Unavailable("Hãy cấp quyền cho đúng tài khoản Google đang chọn.")
        }
        val scopes = tokenJson.optString("scope")
        if (scopes.isNotBlank() && DRIVE_APPDATA_SCOPE !in scopes.split(' ')) {
            return@withContext GoogleSignInOutcome.Unavailable("Chưa cấp quyền lưu dữ liệu ứng dụng trên Google Drive.")
        }
        saveOAuthTokens(
            context = context,
            accountEmail = email,
            accessToken = accessToken,
            refreshToken = refreshToken,
            expiresAtMs = System.currentTimeMillis() + expiresInSec * 1000L,
        )
        val name = userInfo?.optString("name").orEmpty().trim()
            .ifBlank { GoogleAccountHelpers.deriveDisplayNameFromEmail(email) }
        val photoUrl = userInfo?.optString("picture").orEmpty().trim()

        GoogleSignInOutcome.SignedIn(
            name = name,
            email = email,
            photoUrl = photoUrl,
            idToken = idToken,
            accessToken = accessToken,
        )
    }

    private fun getOrCreateOAuthSecretKey(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(KEYSTORE_ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
            init(
                KeyGenParameterSpec.Builder(
                    KEYSTORE_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setRandomizedEncryptionRequired(true)
                    .build(),
            )
            generateKey()
        }
    }

    private fun encryptOAuthToken(value: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateOAuthSecretKey())
        val payload = cipher.iv + cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        return Base64.getEncoder().encodeToString(payload)
    }

    private fun decryptOAuthToken(value: String): String {
        val payload = Base64.getDecoder().decode(value)
        require(payload.size > 12)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            Cipher.DECRYPT_MODE,
            getOrCreateOAuthSecretKey(),
            GCMParameterSpec(128, payload.copyOfRange(0, 12)),
        )
        return cipher.doFinal(payload.copyOfRange(12, payload.size)).toString(Charsets.UTF_8)
    }

    private fun readProtectedToken(
        prefs: SharedPreferences,
        encryptedKey: String,
        legacyPlainKey: String,
    ): String {
        val encrypted = prefs.getString(encryptedKey, null)?.trim().orEmpty()
        if (encrypted.isNotBlank()) {
            val decrypted = runCatching { decryptOAuthToken(encrypted).trim() }.getOrNull()
            if (!decrypted.isNullOrBlank()) return decrypted
        }
        val legacy = prefs.getString(legacyPlainKey, "").orEmpty().trim()
        if (legacy.isNotBlank()) {
            runCatching { encryptOAuthToken(legacy) }.getOrNull()?.let { migrated ->
                prefs.edit()
                    .putString(encryptedKey, migrated)
                    .remove(legacyPlainKey)
                    .apply()
            }
        }
        return legacy
    }

    private fun saveOAuthTokens(
        context: Context,
        accountEmail: String,
        accessToken: String,
        refreshToken: String,
        expiresAtMs: Long,
    ) {
        val prefs = context.getSharedPreferences(OAUTH_PREFS, Context.MODE_PRIVATE)
        val encryptedAccess = runCatching { encryptOAuthToken(accessToken) }.getOrNull()
        val encryptedRefresh = if (refreshToken.isNotBlank()) {
            runCatching { encryptOAuthToken(refreshToken) }.getOrNull()
        } else {
            null
        }
        prefs.edit().apply {
            if (!prefs.getString(KEY_TOKEN_EMAIL, "").orEmpty().equals(accountEmail, ignoreCase = true)) {
                remove(KEY_REFRESH_TOKEN)
                remove(KEY_REFRESH_TOKEN_ENC)
            }
            putString(KEY_TOKEN_EMAIL, accountEmail)
            if (encryptedAccess != null) {
                putString(KEY_ACCESS_TOKEN_ENC, encryptedAccess)
                remove(KEY_ACCESS_TOKEN)
            } else {
                putString(KEY_ACCESS_TOKEN, accessToken)
                remove(KEY_ACCESS_TOKEN_ENC)
            }
            putLong(KEY_EXPIRES_AT, expiresAtMs)
            if (refreshToken.isNotBlank()) {
                if (encryptedRefresh != null) {
                    putString(KEY_REFRESH_TOKEN_ENC, encryptedRefresh)
                    remove(KEY_REFRESH_TOKEN)
                } else {
                    putString(KEY_REFRESH_TOKEN, refreshToken)
                    remove(KEY_REFRESH_TOKEN_ENC)
                }
            }
        }.apply()
    }

    fun clearSavedOAuthTokens(context: Context) {
        context.getSharedPreferences(OAUTH_PREFS, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .apply()
    }

    /**
     * Xoá access_token tạm khi nhận HTTP 401 nhưng giữ lại refresh_token để tự làm mới ở lần gọi sau.
     */
    fun clearCachedAccessToken(context: Context) {
        context.getSharedPreferences(OAUTH_PREFS, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_ACCESS_TOKEN)
            .remove(KEY_ACCESS_TOKEN_ENC)
            .putLong(KEY_EXPIRES_AT, 0L)
            .apply()
    }

    /**
     * Lấy access_token Google Drive hoàn toàn ngầm (không hiện UI):
     * - Ưu tiên token OAuth đã lưu / tự refresh nếu có.
     * - Nếu đăng nhập Native qua Credential Manager, tự xin token ngầm từ Play Services AuthorizationClient
     *   (chỉ trả về khi người dùng đã cấp quyền trước đó; trả null nếu cần UI consent).
     */
    suspend fun getSilentDriveAccessToken(context: Context, accountEmail: String = ""): String? {
        if (!GoogleAccountHelpers.isValidEmailAddress(accountEmail.trim())) return null
        return when (val auth = authorizeGoogleDrive(context, accountEmail = accountEmail)) {
            is DriveAuthOutcome.Authorized -> auth.accessToken.takeIf { it.isNotBlank() }
            else -> null
        }
    }

    /**
     * Lấy access_token hợp lệ từ phiên OAuth Custom Tabs đã lưu (tự refresh ngầm nếu hết hạn).
     */
    private suspend fun getValidSavedDriveAccessToken(context: Context, accountEmail: String): String? = withContext(Dispatchers.IO) {
        val prefs = context.getSharedPreferences(OAUTH_PREFS, Context.MODE_PRIVATE)
        if (accountEmail.isBlank() || !accountEmail.equals(prefs.getString(KEY_TOKEN_EMAIL, ""), ignoreCase = true)) {
            return@withContext null
        }
        val cached = readProtectedToken(prefs, KEY_ACCESS_TOKEN_ENC, KEY_ACCESS_TOKEN)
        val expiresAt = prefs.getLong(KEY_EXPIRES_AT, 0L)
        if (cached.isNotBlank() && expiresAt > System.currentTimeMillis() + 60_000L) {
            return@withContext cached
        }
        tokenRefreshMutex.withLock {
            if (!accountEmail.equals(prefs.getString(KEY_TOKEN_EMAIL, ""), ignoreCase = true)) return@withLock null
            val rechecked = readProtectedToken(prefs, KEY_ACCESS_TOKEN_ENC, KEY_ACCESS_TOKEN)
            val recheckedExpiresAt = prefs.getLong(KEY_EXPIRES_AT, 0L)
            if (rechecked.isNotBlank() && recheckedExpiresAt > System.currentTimeMillis() + 60_000L) {
                return@withLock rechecked
            }
            val refreshToken = readProtectedToken(prefs, KEY_REFRESH_TOKEN_ENC, KEY_REFRESH_TOKEN)
            val clientId = getOAuthClientId(context)
            if (refreshToken.isBlank() || clientId.isBlank()) return@withLock null

            val refreshed = runCatching {
                val form = FormBody.Builder()
                    .add("client_id", clientId)
                    .add("refresh_token", refreshToken)
                    .add("grant_type", "refresh_token")
                    .build()
                val req = Request.Builder().url(OAUTH_TOKEN_URL).post(form).build()
                httpClient.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        if ((resp.code == 400 || resp.code == 401) &&
                            body.contains("invalid_grant", ignoreCase = true)
                        ) {
                            clearSavedOAuthTokens(context)
                        }
                        return@use null
                    }
                    JSONObject(body)
                }
            }.onFailure { err ->
                if (err is CancellationException) throw err
            }.getOrNull() ?: return@withLock null

            val newAccess = refreshed.optString("access_token").trim()
            if (newAccess.isBlank()) return@withLock null
            val nextRefresh = refreshed.optString("refresh_token").trim().ifBlank { refreshToken }
            val expiresIn = refreshed.optLong("expires_in", 3600L)
            if (!accountEmail.equals(prefs.getString(KEY_TOKEN_EMAIL, ""), ignoreCase = true)) return@withLock null
            saveOAuthTokens(
                context = context,
                accountEmail = accountEmail,
                accessToken = newAccess,
                refreshToken = nextRefresh,
                expiresAtMs = System.currentTimeMillis() + expiresIn * 1000L,
            )
            newAccess
        }
    }

    /**
     * Đăng nhập Google native qua Android Credential Manager (bottom sheet chuẩn Google).
     * Yêu cầu cấu hình `googleWebClientId` (Web OAuth Client ID từ Google Cloud Console).
     */
    suspend fun signInWithGoogle(context: Context): GoogleSignInOutcome {
        val webClientId = getWebClientId(context)
        if (webClientId.isBlank()) {
            return GoogleSignInOutcome.Unavailable(
                "Chưa cấu hình googleWebClientId trong Gradle/Google Cloud Console.",
            )
        }
        if (!isPlayServicesAvailable(context)) {
            return GoogleSignInOutcome.Unavailable(
                "Thiết bị chưa có hoặc cần cập nhật Google Play Services.",
            )
        }

        val uiContext: Context = context.findActivity() ?: context
        val credentialManager = CredentialManager.create(uiContext)

        val buttonOption = GetSignInWithGoogleOption.Builder(webClientId).build()
        val primaryReq = GetCredentialRequest.Builder()
            .addCredentialOption(buttonOption)
            .build()

        val firstAttempt = runCredentialSignIn(credentialManager, uiContext, primaryReq)
        if (firstAttempt !is CredentialAttempt.NoCredential) {
            return firstAttempt.toOutcome()
        }

        val oneTapOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(webClientId)
            .setAutoSelectEnabled(false)
            .build()
        val fallbackReq = GetCredentialRequest.Builder()
            .addCredentialOption(oneTapOption)
            .build()

        return runCredentialSignIn(credentialManager, uiContext, fallbackReq).toOutcome()
    }

    private sealed class CredentialAttempt {
        data class Success(val outcome: GoogleSignInOutcome) : CredentialAttempt()
        data object Cancelled : CredentialAttempt()
        data object NoCredential : CredentialAttempt()
        data class Failed(val message: String) : CredentialAttempt()

        fun toOutcome(): GoogleSignInOutcome = when (this) {
            is Success -> outcome
            Cancelled -> GoogleSignInOutcome.Cancelled
            NoCredential -> GoogleSignInOutcome.Unavailable(
                "Không tìm thấy tài khoản Google khả dụng trên thiết bị.",
            )
            is Failed -> GoogleSignInOutcome.Unavailable(message)
        }
    }

    private suspend fun runCredentialSignIn(
        credentialManager: CredentialManager,
        uiContext: Context,
        request: GetCredentialRequest,
    ): CredentialAttempt {
        return try {
            val result = credentialManager.getCredential(
                context = uiContext,
                request = request,
            )
            val cred = result.credential
            if (cred is CustomCredential &&
                cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleCred = GoogleIdTokenCredential.createFrom(cred.data)
                val email = googleCred.id.trim()
                val displayName = googleCred.displayName?.trim()
                    ?.takeIf { it.isNotBlank() }
                    ?: GoogleAccountHelpers.deriveDisplayNameFromEmail(email)
                CredentialAttempt.Success(
                    GoogleSignInOutcome.SignedIn(
                        name = displayName,
                        email = email,
                        photoUrl = googleCred.profilePictureUri?.toString().orEmpty(),
                        idToken = googleCred.idToken,
                    ),
                )
            } else {
                CredentialAttempt.Failed("Loại thông tin đăng nhập Google không được hỗ trợ.")
            }
        } catch (_: GetCredentialCancellationException) {
            CredentialAttempt.Cancelled
        } catch (_: NoCredentialException) {
            CredentialAttempt.NoCredential
        } catch (e: GoogleIdTokenParsingException) {
            CredentialAttempt.Failed("Không đọc được Google ID Token: ${e.message ?: "lỗi định dạng"}")
        } catch (c: CancellationException) {
            throw c
        } catch (e: GetCredentialException) {
            CredentialAttempt.Failed("Đăng nhập Google thất bại: ${e.message ?: "lỗi dịch vụ"}")
        } catch (t: Throwable) {
            CredentialAttempt.Failed("Không thể đăng nhập Google: ${t.message ?: "lỗi không xác định"}")
        }
    }

    suspend fun signOutCredentialManager(context: Context) {
        clearSavedOAuthTokens(context)
        runCatching {
            CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
        }
    }

    /**
     * Xin quyền truy cập thư mục dữ liệu ứng dụng qua Play Services AuthorizationClient.
     * Nếu người dùng đã từng cấp quyền, hàm trả về `Authorized(accessToken)` âm thầm không hiện UI.
     */
    suspend fun authorizeGoogleDrive(
        context: Context,
        accountEmail: String = "",
        useSavedToken: Boolean = true,
    ): DriveAuthOutcome {
        val saved = if (useSavedToken) getValidSavedDriveAccessToken(context, accountEmail.trim()) else null
        if (!saved.isNullOrBlank()) {
            return DriveAuthOutcome.Authorized(saved)
        }
        if (!isPlayServicesAvailable(context)) {
            return DriveAuthOutcome.Failed("Thiết bị chưa có Google Play Services.")
        }
        val authRequestBuilder = AuthorizationRequest.builder()
            .setRequestedScopes(listOf(Scope(DRIVE_APPDATA_SCOPE)))
        val cleanEmail = accountEmail.trim()
        if (GoogleAccountHelpers.isValidEmailAddress(cleanEmail)) {
            authRequestBuilder.setAccount(Account(cleanEmail, GOOGLE_ACCOUNT_TYPE))
        }
        val authRequest = authRequestBuilder.build()

        return suspendCancellableCoroutine { cont ->
            Identity.getAuthorizationClient(context.findActivity() ?: context)
                .authorize(authRequest)
                .addOnSuccessListener { result ->
                    if (!cont.isActive) return@addOnSuccessListener
                    val pending = result.pendingIntent
                    if (result.hasResolution() && pending != null) {
                        cont.resume(DriveAuthOutcome.NeedsConsent(pending))
                    } else {
                        val token = result.accessToken?.trim().orEmpty()
                        if (DRIVE_APPDATA_SCOPE !in result.grantedScopes.orEmpty()) {
                            cont.resume(DriveAuthOutcome.Failed("Chưa cấp quyền lưu dữ liệu ứng dụng trên Google Drive."))
                        } else if (token.isNotBlank()) {
                            cont.resume(DriveAuthOutcome.Authorized(token))
                        } else {
                            cont.resume(DriveAuthOutcome.Failed("Không nhận được access token Google Drive."))
                        }
                    }
                }
                .addOnFailureListener { err ->
                    if (!cont.isActive) return@addOnFailureListener
                    if (err is ResolvableApiException) {
                        cont.resume(DriveAuthOutcome.NeedsConsent(err.resolution))
                    } else if (err is ApiException) {
                        cont.resume(driveAuthorizationFailure(err))
                    } else {
                        cont.resume(DriveAuthOutcome.Failed(
                            "Không thể cấp quyền Google Drive: ${err.message ?: "lỗi OAuth"}. Kiểm tra cấu hình Google của bản cài.",
                        ))
                    }
                }
        }
    }

    @Suppress("DEPRECATION")
    suspend fun invalidateDriveAccessToken(context: Context, token: String) = withContext(Dispatchers.IO) {
        clearCachedAccessToken(context)
        if (isPlayServicesAvailable(context)) {
            runCatching { GoogleAuthUtil.clearToken(context, token) }
        }
        Unit
    }

    fun parseDriveAuthorizationResult(
        context: Context,
        resultCode: Int,
        data: Intent?,
    ): DriveAuthOutcome {
        if (data?.hasExtra(ActivityResultContracts.StartIntentSenderForResult.EXTRA_SEND_INTENT_EXCEPTION) == true) {
            return DriveAuthOutcome.Failed(
                "Android không mở được màn hình cấp quyền Google Drive.",
                allowBrowserFallback = true,
            )
        }
        if (data == null) {
            return DriveAuthOutcome.Failed("Google đóng yêu cầu cấp quyền Drive mà không trả kết quả.")
        }
        return try {
            val result = Identity.getAuthorizationClient(context.findActivity() ?: context)
                .getAuthorizationResultFromIntent(data)
            val token = result.accessToken?.trim().orEmpty()
            if (resultCode != Activity.RESULT_OK) {
                DriveAuthOutcome.Failed("Google kết thúc yêu cầu cấp quyền Drive mà chưa cấp quyền.")
            } else if (DRIVE_APPDATA_SCOPE !in result.grantedScopes.orEmpty()) {
                DriveAuthOutcome.Failed("Chưa cấp quyền lưu dữ liệu ứng dụng trên Google Drive.")
            } else if (token.isNotBlank()) {
                DriveAuthOutcome.Authorized(token)
            } else {
                DriveAuthOutcome.Failed("Không lấy được token Google Drive sau khi cấp quyền.")
            }
        } catch (error: ApiException) {
            driveAuthorizationFailure(error)
        } catch (_: Exception) {
            DriveAuthOutcome.Failed("Không đọc được kết quả cấp quyền Google Drive.", allowBrowserFallback = true)
        }
    }

    private fun driveAuthorizationFailure(error: ApiException): DriveAuthOutcome.Failed =
        when (error.statusCode) {
            CommonStatusCodes.CANCELED ->
                DriveAuthOutcome.Failed("Google đóng yêu cầu Drive trước khi cấp quyền.")
            CommonStatusCodes.INTERNAL_ERROR -> DriveAuthOutcome.Failed(
                "Google Play Services gặp lỗi nội bộ khi cấp quyền Drive (mã 8).",
                allowBrowserFallback = true,
                retryPlayServices = true,
            )
            CommonStatusCodes.DEVELOPER_ERROR -> DriveAuthOutcome.Failed(
                "Google từ chối cấu hình OAuth của bản cài (mã 10). Kiểm tra package và SHA-1.",
                allowBrowserFallback = true,
            )
            else -> DriveAuthOutcome.Failed(
                "Google Drive không cấp quyền (mã ${error.statusCode}).",
                allowBrowserFallback = true,
            )
        }

    fun visibleGoogleAccounts(context: Context): List<String> = runCatching {
        AccountManager.get(context).getAccountsByType(GOOGLE_ACCOUNT_TYPE)
            .map { it.name }
            .filter(GoogleAccountHelpers::isValidEmailAddress)
            .distinctBy { it.lowercase() }
    }.getOrDefault(emptyList())

    @Suppress("DEPRECATION")
    fun buildGoogleAccountPickerIntent(
        context: Context,
        currentEmail: String = "",
        alwaysShowPicker: Boolean = true,
    ): Intent {
        val selected = currentEmail.trim()
            .takeIf { GoogleAccountHelpers.isValidEmailAddress(it) }
            ?.let { Account(it, GOOGLE_ACCOUNT_TYPE) }

        if (isPlayServicesAvailable(context)) {
            val gmsIntent = runCatching {
                val options = AccountPicker.AccountChooserOptions.Builder()
                    .setAllowableAccountsTypes(listOf(GOOGLE_ACCOUNT_TYPE))
                    .setAlwaysShowAccountPicker(alwaysShowPicker)
                    .setTitleOverrideText("Chọn tài khoản Google")
                    .apply {
                        if (selected != null) {
                            setSelectedAccount(selected)
                        }
                    }
                    .build()
                AccountPicker.newChooseAccountIntent(options)
            }.getOrNull()
            if (gmsIntent != null && gmsIntent.resolveActivity(context.packageManager) != null) {
                return gmsIntent
            }
        }

        return AccountManager.newChooseAccountIntent(
            selected,
            null,
            arrayOf(GOOGLE_ACCOUNT_TYPE),
            null,
            null,
            null,
            null,
        )
    }

    fun parseAccountPickerResult(
        resultCode: Int,
        data: Intent?,
    ): GoogleAccountPickOutcome {
        if (resultCode == Activity.RESULT_CANCELED) {
            return GoogleAccountPickOutcome.Cancelled
        }
        val email = data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME)
        return GoogleAccountHelpers.parsePickedAccountValues(
            resultCode = resultCode,
            accountName = email,
            canceledResultCode = Activity.RESULT_CANCELED,
        )
    }
}
