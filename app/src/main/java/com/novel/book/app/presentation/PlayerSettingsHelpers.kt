package com.novel.book.app.presentation

import com.novel.book.app.presentation.screens.SettingsRoute
import com.novel.book.app.UpdateCacheCleanup
import android.webkit.CookieManager
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import org.json.JSONObject
import com.novel.book.app.engine.Config
import com.novel.book.app.engine.ReadingPreferences
import com.novel.book.app.engine.Store
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import com.novel.book.app.engine.auth.DriveDownloadResult
import com.novel.book.app.engine.auth.DriveUploadResult
import com.novel.book.app.engine.auth.GoogleAccountPickOutcome
import com.novel.book.app.engine.auth.GoogleDriveAppDataClient
import com.novel.book.app.engine.auth.GoogleSignInOutcome
import com.novel.book.app.engine.auth.GoogleAuthCoordinator
import java.util.concurrent.atomic.AtomicLong
import com.novel.book.app.engine.catalog.AdBlockExtensionInstaller
import com.novel.book.app.engine.network.AppDns
import com.novel.book.app.engine.sources.AdBlockManager
import com.novel.book.app.engine.sources.BrowserHistoryManager
import com.novel.book.app.engine.sources.BrowserSession
import com.novel.book.app.model.BackPreviewStyle
import com.novel.book.app.model.BrowserAccountSession
import com.novel.book.app.model.CoverRadiusStyle
import com.novel.book.app.model.DriveBackupEntry
import com.novel.book.app.model.ExtensionStatusSummary
import com.novel.book.app.model.GoogleProfile
import com.novel.book.app.model.DynamicFlowColorMode
import com.novel.book.app.model.PlayerBackdropStyle
import com.novel.book.app.model.PlayerSeekStyle
import com.novel.book.app.model.ReadingStatsSummary
import com.novel.book.app.model.StorageStatsSummary
import com.novel.book.app.model.TaskbarStyle
import com.novel.book.app.model.UiStyle

fun PlayerViewModel.setUiStyle(style: UiStyle) {
    updateUiState { it.copy(uiStyle = style) }
    persist()
}

fun PlayerViewModel.setTaskbarStyle(style: TaskbarStyle) {
    updateUiState { it.copy(taskbarStyle = style) }
    persist()
}

fun PlayerViewModel.setAmoledDark(enabled: Boolean) {
    updateUiState { it.copy(amoledDark = enabled) }
    persist()
}

fun PlayerViewModel.setCoverRadius(style: CoverRadiusStyle) {
    updateUiState { it.copy(coverRadius = style) }
    persist()
}

fun PlayerViewModel.setShowCoverProgress(show: Boolean) {
    updateUiState { it.copy(showCoverProgress = show) }
    persist()
}

fun PlayerViewModel.setSmoothAnimations(enabled: Boolean) {
    updateUiState { it.copy(smoothAnimations = enabled) }
    persist()
}

fun PlayerViewModel.setBackPreviewStyle(style: BackPreviewStyle) {
    updateUiState { it.copy(backPreviewStyle = style) }
    persist()
}

fun PlayerViewModel.setKeepScreenAwake(enabled: Boolean) {
    updateUiState { it.copy(keepScreenAwake = enabled) }
    persist()
}

fun PlayerViewModel.setDynamicFlowColorMode(mode: DynamicFlowColorMode) {
    updateUiState { it.copy(dynamicFlowColorMode = mode) }
    persist()
}

fun PlayerViewModel.setPlayerBackdropStyle(style: PlayerBackdropStyle) {
    updateUiState { it.copy(playerBackdropStyle = style) }
    persist()
}

fun PlayerViewModel.setAudioMiniProgress(enabled: Boolean) {
    updateUiState { it.copy(audioMiniProgress = enabled) }
    persist()
}

fun PlayerViewModel.setPlayerSeekStyle(style: PlayerSeekStyle) {
    updateUiState { it.copy(playerSeekStyle = style) }
    persist()
}

fun PlayerViewModel.setPitch(v: Float) {
    val safePitch = v.coerceIn(0.5f, 2.0f)
    updateUiState { it.copy(pitch = safePitch) }
    clearTtsAudioCachesForSettings()
    persist()
}

internal fun PlayerViewModel.updateAudioLyrics(change: AudioLyricsStyle.() -> AudioLyricsStyle) {
    updateUiState { it.copy(audioLyrics = it.audioLyrics.change()) }
    persist()
}

fun PlayerViewModel.setKaraokeAutoScroll(enabled: Boolean) {
    updateUiState { it.copy(karaokeAutoScroll = enabled) }
    persist()
}

fun PlayerViewModel.completeGoogleAccountPick(outcome: GoogleAccountPickOutcome): String? {
    return when (outcome) {
        is GoogleAccountPickOutcome.Picked -> {
            if (!currentUi().googleProfile.email.equals(outcome.email, ignoreCase = true)) {
                GoogleAuthCoordinator.clearSavedOAuthTokens(appCtx())
            }
            updateUiState { st ->
                st.copy(
                    googleProfile = GoogleProfile(
                        signedIn = true,
                        name = outcome.name,
                        email = outcome.email,
                        photoUrl = "",
                        avatarColor = st.googleProfile.avatarColor.ifBlank { "#1A73E8" },
                        lastSignedInAt = System.currentTimeMillis(),
                    ),
                    lastDriveSyncAt = if (st.googleProfile.email.equals(outcome.email, ignoreCase = true)) st.lastDriveSyncAt else 0L,
                )
            }
            persist()
            refreshStatsAndStorage()
            "Đã đăng nhập Google: ${outcome.email}"
        }
        GoogleAccountPickOutcome.Cancelled -> null
        is GoogleAccountPickOutcome.Unavailable -> {
            outcome.message
        }
    }
}

fun PlayerViewModel.updateLocalProfile(name: String, photoUrl: String) {
    val cleanName = name.trim()
    val cleanPhoto = photoUrl.trim()
    updateUiState { st ->
        st.copy(
            googleProfile = st.googleProfile.copy(
                name = cleanName,
                photoUrl = cleanPhoto,
                avatarColor = st.googleProfile.avatarColor.ifBlank { "#1A73E8" },
            ),
        )
    }
    persist()
}

fun PlayerViewModel.completeNativeGoogleSignIn(outcome: GoogleSignInOutcome): String? {
    return when (outcome) {
        is GoogleSignInOutcome.SignedIn -> {
            updateUiState { st ->
                st.copy(
                    googleProfile = GoogleProfile(
                        signedIn = true,
                        name = outcome.name,
                        email = outcome.email,
                        photoUrl = outcome.photoUrl,
                        avatarColor = st.googleProfile.avatarColor.ifBlank { "#1A73E8" },
                        lastSignedInAt = System.currentTimeMillis(),
                    ),
                    lastDriveSyncAt = if (st.googleProfile.email.equals(outcome.email, ignoreCase = true)) st.lastDriveSyncAt else 0L,
                )
            }
            persist()
            refreshStatsAndStorage()
            "Đã đăng nhập Google: ${outcome.email}"
        }
        GoogleSignInOutcome.Cancelled -> null
        is GoogleSignInOutcome.Unavailable -> {
            outcome.message
        }
    }
}

private val driveSyncMutex = Mutex()
private val lastAutoDriveSyncAt = AtomicLong(0L)
private const val AUTO_DRIVE_SYNC_MIN_INTERVAL_MS = 120_000L

fun PlayerViewModel.syncDriveBackupWithToken(
    accessToken: String,
    accountEmail: String,
    onFinished: (String, Boolean) -> Unit,
) {
    if (!driveSyncMutex.tryLock()) {
        onFinished("Đang thực hiện đồng bộ Google Drive, vui lòng đợi…", false)
        return
    }
    launchIo {
        var authorizationFailed = false
        val msg = try {
            val payload = exportSelectiveBackupJson()
            val result = GoogleDriveAppDataClient.uploadOrUpdateBackup(
                accessToken = accessToken,
                jsonPayload = payload,
            )
            when (result) {
                is DriveUploadResult.Success -> {
                    val now = System.currentTimeMillis()
                    lastAutoDriveSyncAt.set(now)
                    updateUiState { st ->
                        if (!st.googleProfile.email.equals(accountEmail, ignoreCase = true)) return@updateUiState st
                        st.copy(
                            lastBackupAt = now,
                            lastDriveSyncAt = now,
                        )
                    }
                    persist()
                    refreshStatsAndStorage()
                    "Đã đồng bộ dữ liệu lên Google Drive"
                }
                is DriveUploadResult.Error -> {
                    authorizationFailed = result.isAuthError
                    result.message
                }
            }
        } finally {
            driveSyncMutex.unlock()
        }
        withContext(Dispatchers.Main) {
            onFinished(msg, authorizationFailed)
        }
    }
}

fun PlayerViewModel.restoreDriveBackupWithToken(
    accessToken: String,
    onFinished: (String, Boolean) -> Unit,
) {
    if (!driveSyncMutex.tryLock()) {
        onFinished("Đang thực hiện đồng bộ Google Drive, vui lòng đợi…", false)
        return
    }
    launchIo {
        var authorizationFailed = false
        val msg = try {
            val result = GoogleDriveAppDataClient.downloadLatestBackup(accessToken = accessToken)
            when (result) {
                is DriveDownloadResult.Success -> {
                    if (result.jsonPayload.isBlank()) {
                        "Bản sao lưu trên Google Drive đang trống."
                    } else {
                        val imported = importBackupJsonSuspend(result.jsonPayload)
                        if (imported.isSuccess) {
                            val now = System.currentTimeMillis()
                            lastAutoDriveSyncAt.set(now)
                            updateUiState {
                                it.copy(
                                    lastBackupAt = now,
                                )
                            }
                            persist()
                            refreshStatsAndStorage()
                            "Đã khôi phục dữ liệu từ Google Drive"
                        } else {
                            imported.exceptionOrNull()?.message?.let { "Khôi phục từ Google Drive thất bại: $it" }
                                ?: "Khôi phục từ Google Drive thất bại"
                        }
                    }
                }
                DriveDownloadResult.NotFound -> {
                    val m = "Chưa có bản sao lưu nào trong Google Drive (appDataFolder)."
                    m
                }
                is DriveDownloadResult.Error -> {
                    authorizationFailed = result.isAuthError
                    result.message
                }
            }
        } finally {
            driveSyncMutex.unlock()
        }
        withContext(Dispatchers.Main) {
            onFinished(msg, authorizationFailed)
        }
    }
}

fun PlayerViewModel.triggerAutoDriveSyncIfEligible() {
    val st = ui.value
    if (!st.googleProfile.signedIn || !st.driveAutoSync || st.standaloneSettingsRoute == SettingsRoute.QUICK_START) return
    val now = System.currentTimeMillis()
    val prev = lastAutoDriveSyncAt.get()
    if (now - prev < AUTO_DRIVE_SYNC_MIN_INTERVAL_MS) return
    if (!lastAutoDriveSyncAt.compareAndSet(prev, now)) return

    launchIo {
        if (!driveSyncMutex.tryLock()) {
            lastAutoDriveSyncAt.compareAndSet(now, prev)
            return@launchIo
        }
        try {
            val token = GoogleAuthCoordinator.getSilentDriveAccessToken(
                context = appCtx(),
                accountEmail = st.googleProfile.email,
            )
            if (token.isNullOrBlank()) {
                lastAutoDriveSyncAt.compareAndSet(now, prev)
                return@launchIo
            }
            if (currentUi().standaloneSettingsRoute == SettingsRoute.QUICK_START) {
                lastAutoDriveSyncAt.compareAndSet(now, prev)
                return@launchIo
            }
            val payload = exportSelectiveBackupJson()
            val result = GoogleDriveAppDataClient.uploadOrUpdateBackup(
                accessToken = token,
                jsonPayload = payload,
            )
            when (result) {
                is DriveUploadResult.Success -> {
                    val syncedAt = System.currentTimeMillis()
                    updateUiState { cur ->
                        if (!cur.googleProfile.email.equals(st.googleProfile.email, ignoreCase = true)) return@updateUiState cur
                        cur.copy(
                            lastBackupAt = syncedAt,
                            lastDriveSyncAt = syncedAt,
                        )
                    }
                    persist()
                }
                is DriveUploadResult.Error -> {
                    if (result.isAuthError) {
                        GoogleAuthCoordinator.clearCachedAccessToken(appCtx())
                    }
                    lastAutoDriveSyncAt.compareAndSet(now, prev)
                }
            }
        } finally {
            driveSyncMutex.unlock()
        }
    }
}

fun PlayerViewModel.signOutGoogle() {
    val ctx = appCtx()
    GoogleAuthCoordinator.clearSavedOAuthTokens(ctx)
    launchIo { GoogleAuthCoordinator.signOutCredentialManager(ctx) }
    updateUiState {
        it.copy(
            googleProfile = GoogleProfile(),
            lastDriveSyncAt = 0L,
        )
    }
    persist()
    refreshStatsAndStorage()
}

fun PlayerViewModel.toggleAutoGoogleSignIn(enabled: Boolean) {
    updateUiState { it.copy(autoGoogleSignIn = enabled) }
    persist()
}

fun PlayerViewModel.addBrowserAccount(siteName: String, domain: String, username: String) {
    val cleanDomain = domain.trim().removePrefix("https://").removePrefix("http://").substringBefore('/')
    if (cleanDomain.isBlank()) return
    val entry = BrowserAccountSession(
        id = UUID.randomUUID().toString(),
        siteName = siteName.trim().ifBlank { cleanDomain },
        domain = cleanDomain,
        username = username.trim(),
        signedIn = true,
        updatedAt = System.currentTimeMillis(),
    )
    updateUiState { st -> st.copy(browserAccounts = listOf(entry) + st.browserAccounts) }
    persist()
}

fun PlayerViewModel.toggleBrowserAccount(id: String) {
    updateUiState { st ->
        st.copy(
            browserAccounts = st.browserAccounts.map { acc ->
                if (acc.id == id) acc.copy(signedIn = !acc.signedIn, updatedAt = System.currentTimeMillis()) else acc
            },
        )
    }
    persist()
}

fun PlayerViewModel.removeBrowserAccount(id: String) {
    updateUiState { st -> st.copy(browserAccounts = st.browserAccounts.filterNot { it.id == id }) }
    persist()
}

fun PlayerViewModel.setDriveAutoSync(enabled: Boolean) {
    updateUiState { it.copy(driveAutoSync = enabled) }
    persist()
}

fun PlayerViewModel.setBackupRetention(count: Int) {
    updateUiState { it.copy(backupRetentionCount = count.coerceIn(1, 20)) }
    persist()
}

fun PlayerViewModel.exportSelectiveBackupJson(
    includeLibrary: Boolean = true,
    includeHistory: Boolean = true,
    includeProgress: Boolean = true,
    includeSettings: Boolean = true,
): String {
    val fullStore = JSONObject(Store.exportBackup())
    val filteredStore = JSONObject().put("format", fullStore.optInt("format", 3))
    if (includeHistory) filteredStore.put("history", fullStore.opt("history"))
    if (includeLibrary) filteredStore.put("library", fullStore.opt("library"))
    if (includeProgress) {
        filteredStore.put("progress", fullStore.opt("progress"))
        filteredStore.put("chapterHistory", fullStore.opt("chapterHistory"))
    }
    val st = ui.value
    val root = JSONObject()
        .put("format", 3)
        .put("createdAt", System.currentTimeMillis())
        .put("store", filteredStore)
    if (includeSettings) {
        root.put("features", currentSmartStore().exportJson())
        root.put(
            "settings",
            JSONObject()
                .put("voice", st.selectedVoice)
                .put("playerBlur", st.playerBlur)
                .put("appBlur", st.appBlur)
                .put("miuixAppearance", st.miuixAppearance.toJson())
                .put("volume", st.playerVolume)
                .put("pitch", st.pitch)
                .put("speed", st.speed)
                .put("uiStyle", st.uiStyle.id)
                .put("taskbarStyle", st.taskbarStyle.id)
                .put("amoledDark", st.amoledDark)
                .put("audioMiniProgress", st.audioMiniProgress)
                .put("playerSeekStyle", st.playerSeekStyle.id)
                .put("playerBackdropStyle", st.playerBackdropStyle.id)
                .put("dynamicFlowColorMode", st.dynamicFlowColorMode.id)
                .put("voiceProfile", st.voiceProfileEnabled)
                .put("contentLanguage", st.contentLanguage)
                .put("contentExtractionMode", st.contentExtractionMode),
        )
    }
    return root.toString(2)
}

fun PlayerViewModel.saveLocalBackup(
    name: String? = null,
    includeLibrary: Boolean = true,
    includeHistory: Boolean = true,
    includeProgress: Boolean = true,
    includeSettings: Boolean = true,
): String {
    val payload = exportSelectiveBackupJson(
        includeLibrary = includeLibrary,
        includeHistory = includeHistory,
        includeProgress = includeProgress,
        includeSettings = includeSettings,
    )
    val bytes = payload.toByteArray(Charsets.UTF_8).size.toLong()
    val stamp = System.currentTimeMillis()
    val displayName = name?.trim()?.takeIf { it.isNotBlank() } ?: run {
        val dateText = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date(stamp))
        "NovelBook-$dateText.json"
    }
    val backupId = "loc_$stamp"
    SettingsStore.writeBackupPayload(appCtx(), backupId, payload)
    val entry = DriveBackupEntry(
        id = backupId,
        name = displayName,
        kind = "local_backup",
        sizeBytes = bytes,
        updatedAt = stamp,
        jsonPayload = "",
    )
    var prunedIds: List<String> = emptyList()
    updateUiState { st ->
        val limit = st.backupRetentionCount.coerceIn(1, 20)
        val merged = listOf(entry) + st.driveBackups
        prunedIds = merged.drop(limit).map { it.id }
        st.copy(
            driveBackups = merged.take(limit),
            lastBackupAt = stamp,
        )
    }
    prunedIds.forEach { SettingsStore.deleteBackupPayload(appCtx(), it) }
    persist()
    refreshStatsAndStorage()
    return "Đã tạo bản sao lưu cục bộ: $displayName"
}

fun PlayerViewModel.restoreLocalBackup(
    id: String,
    onFinished: (String) -> Unit = {},
) {
    val item = ui.value.driveBackups.firstOrNull { it.id == id } ?: run {
        onFinished("Không tìm thấy bản sao lưu cục bộ.")
        return
    }
    launchIo {
        val payload = SettingsStore.readBackupPayload(appCtx(), item)
        val msg = if (payload.isNotBlank()) {
            val imported = importBackupJsonSuspend(payload)
            if (imported.isSuccess) {
                refreshStatsAndStorage()
                "Đã khôi phục từ \"${item.name}\""
            } else {
                imported.exceptionOrNull()?.message?.let { "Khôi phục thất bại: $it" }
                    ?: "Khôi phục từ \"${item.name}\" thất bại"
            }
        } else {
            val m = "Bản sao lưu này không có dữ liệu cục bộ để khôi phục."
            m
        }
        withContext(Dispatchers.Main) {
            onFinished(msg)
        }
    }
}

fun PlayerViewModel.deleteLocalBackup(id: String) {
    SettingsStore.deleteBackupPayload(appCtx(), id)
    updateUiState { st ->
        st.copy(
            driveBackups = st.driveBackups.filterNot { it.id == id },
        )
    }
    persist()
    refreshStatsAndStorage()
}

private fun PlayerViewModel.syncBrowserPreferences() {
    val st = ui.value
    BrowserSession.applyBrowserPreferences(
        allowJs = st.browserAllowJs,
        allowCookies = st.browserAllowCookies,
        allowPopups = st.browserAllowPopups,
        textZoom = st.browserTextZoom,
        searchEngine = st.browserSearchEngine,
        restoreTabs = st.browserRestoreTabs,
        adFilters = st.browserAdFilters,
        desktopMode = st.browserDesktopMode,
    )
}

fun PlayerViewModel.setBrowserSearchEngine(engine: String) {
    updateUiState { it.copy(browserSearchEngine = engine) }
    syncBrowserPreferences()
    persist()
}

fun PlayerViewModel.setBrowserTextZoom(percent: Int) {
    updateUiState { it.copy(browserTextZoom = percent.coerceIn(70, 150)) }
    syncBrowserPreferences()
    persist()
}

fun PlayerViewModel.setBrowserRestoreTabs(enabled: Boolean) {
    updateUiState { it.copy(browserRestoreTabs = enabled) }
    syncBrowserPreferences()
    persist()
}

fun PlayerViewModel.setBrowserDesktopMode(enabled: Boolean) {
    updateUiState { it.copy(browserDesktopMode = enabled) }
    BrowserSession.setDesktopMode(enabled)
    syncBrowserPreferences()
    persist()
}

fun PlayerViewModel.setBrowserAdBlockEnabled(enabled: Boolean) {
    AdBlockManager.setEnabled(appCtx(), enabled)
    updateUiState { it.copy(browserAdBlockEnabled = enabled) }
    persist()
}

fun PlayerViewModel.toggleBrowserAdFilter(filterId: String) {
    updateUiState { st ->
        val next = if (filterId in st.browserAdFilters) {
            st.browserAdFilters - filterId
        } else {
            st.browserAdFilters + filterId
        }
        st.copy(browserAdFilters = next)
    }
    syncBrowserPreferences()
    persist()
}

fun PlayerViewModel.setBrowserPermissions(
    allowJs: Boolean = ui.value.browserAllowJs,
    allowCookies: Boolean = ui.value.browserAllowCookies,
    allowPopups: Boolean = ui.value.browserAllowPopups,
) {
    updateUiState {
        it.copy(
            browserAllowJs = allowJs,
            browserAllowCookies = allowCookies,
            browserAllowPopups = allowPopups,
        )
    }
    syncBrowserPreferences()
    persist()
}

fun PlayerViewModel.clearBrowserPrivacyData(
    clearHistory: Boolean,
    clearCookies: Boolean,
    clearCache: Boolean,
) {
    val ctx = appCtx()
    if (clearHistory) {
        BrowserHistoryManager.clear(ctx)
    }
    if (clearCookies) {
        runCatching { CookieManager.getInstance().removeAllCookies(null) }
        runCatching { CookieManager.getInstance().flush() }
    }
    if (clearCache) {
        runCatching {
            val view = android.webkit.WebView(ctx)
            try { view.clearCache(true) } finally { view.destroy() }
        }
        runCatching { File(ctx.cacheDir, "WebView").deleteRecursively() }
    }
    refreshStatsAndStorage()
}

fun PlayerViewModel.showVoiceActionStatus(message: String) {
    updateUiState { it.copy(voiceActionStatus = message) }
}

fun PlayerViewModel.selectDnsPreset(preset: AppDns.Provider) {
    AppDns.select(appCtx(), preset)
    refreshExtensionStatus()
}

fun PlayerViewModel.refreshExtensionStatus() = refreshExtensionStatus(refreshVoices = true)

internal fun PlayerViewModel.refreshExtensionStatus(refreshVoices: Boolean) {
    launchIo {
        val ctx = appCtx()
        com.novel.book.app.engine.extensions.NovelBookExtensionStore.init(ctx)
        val adblock = AdBlockExtensionInstaller.installedInfo(ctx)
        val observed = com.novel.book.app.engine.extensions.NovelBookExtensionStore.snapshot()
        val previous = ui.value.novelbook
        if (refreshVoices || !previous.installedLoaded ||
            previous.installed != observed.installed || previous.configValues != observed.configValues
        ) {
            launchIo {
                com.novel.book.app.engine.speech.TtsManager.refreshExtensionVoices()
                refreshVoiceCatalog()
            }
        }
        updateUiState {
            // Read the latest registry during the state update rather than publishing
            // a snapshot captured before concurrent installs/config updates.
            val novelbookSnap = com.novel.book.app.engine.extensions.NovelBookExtensionStore.snapshot()
            it.copy(
                extensionStatus = ExtensionStatusSummary(
                    adBlockInstalled = adblock != null,
                    adBlockVersion = adblock?.version,
                    adBlockRuleCount = adblock?.ruleCount ?: AdBlockManager.state.value.ruleCount,
                    dnsLabel = AppDns.provider.value.label,
                    novelbookInstalledCount = novelbookSnap.installed.size,
                    novelbookEnabledCount = novelbookSnap.installed.count { ext -> ext.enabled },
                    novelbookRepoCount = novelbookSnap.repos.size,
                ),
                novelbook = it.novelbook.copy(
                    installed = novelbookSnap.installed,
                    installedLoaded = true,
                    repos = novelbookSnap.repos,
                    repoItems = novelbookSnap.repoItems,
                    configValues = novelbookSnap.configValues,
                ),
            )
        }
    }
}

fun PlayerViewModel.installAdBlockExtensionBundle() {
    launchIo {
        runCatching {
            AdBlockExtensionInstaller.downloadAndInstall(appCtx())
        }.onSuccess {
            refreshExtensionStatus()
            postReaderNotice("Đã cập nhật bộ lọc quảng cáo")
        }.onFailure { err ->
            postReaderNotice(err.message ?: "Không tải được tiện ích chặn quảng cáo", isError = true)
        }
    }
}

fun PlayerViewModel.refreshStatsAndStorage() {
    launchIo {
        // The startup cleanup removes the staged old-version cache and obsolete
        // OTA APKs in the background. Measure only after that job has settled.
        UpdateCacheCleanup.awaitCompletion()
        val ctx = appCtx()
        val st = ui.value
        val library = st.libraryItems
        val epubStories = library.count { it.sourceType == com.novel.book.app.model.StorySourceType.EPUB }
        val webStories = library.size - epubStories
        val listeningCount = library.count { it.currentChapter > 1 || it.progress > 0.02f }
        val chaptersCount = library.sumOf { (it.currentChapter - 1).coerceAtLeast(0) }
        val all = (st.historyItems + library).distinctBy { it.id }
        val domainCounts = all
            .groupBy { it.source?.ifBlank { null } ?: "Web" }
            .mapValues { it.value.size }
            .toList()
            .sortedByDescending { it.second }
            .take(5)

        val epubBytes = directorySizeBytes(File(ctx.filesDir, "epubs"))
        val voiceBytes = directorySizeBytes(File(ctx.filesDir, "tts"))
        val cacheBytes = directorySizeBytes(ctx.cacheDir)
        val coverBytes = directorySizeBytes(File(ctx.cacheDir, "coil_covers"))
        val webCacheBytes = directorySizeBytes(File(ctx.cacheDir, "WebView"))
        val webBytes = webCacheBytes +
            (ctx.filesDir.parentFile?.let { directorySizeBytes(File(it, "app_webview")) } ?: 0L)
        val dbBytes = directorySizeBytes(Config.dataDir)
        // Device audio belongs to the user. Only private files participate in the app quota.
        val musicBytes = directorySizeBytes(File(ctx.filesDir, "local_music_lyrics")) +
            File(ctx.applicationInfo.dataDir, "shared_prefs/local_music_v1.xml").length() +
            File(ctx.applicationInfo.dataDir, "shared_prefs/${MediaStats.MUSIC.file}.xml").length()
        val driveBytes = st.driveBackups.sumOf { it.sizeBytes.coerceAtLeast(0L) }

        updateUiState { cur ->
            cur.copy(
                readingStats = ReadingStatsSummary(
                    totalStories = library.size,
                    listeningStories = listeningCount,
                    completedChapters = chaptersCount,
                    epubCount = epubStories,
                    webCount = webStories,
                    estimatedMinutes = (chaptersCount * 8).coerceAtLeast(st.historyItems.size * 5),
                    streakDays = if (st.historyItems.isNotEmpty()) 1.coerceAtLeast(st.historyItems.size.coerceAtMost(14)) else 0,
                    recentDomains = domainCounts,
                    topStories = library.sortedByDescending { it.currentChapter }.take(4),
                ),
                storageStats = StorageStatsSummary(
                    epubBytes = epubBytes,
                    audioCacheBytes = (cacheBytes - coverBytes - webCacheBytes).coerceAtLeast(0L),
                    coverCacheBytes = coverBytes,
                    voiceModelBytes = voiceBytes,
                    browserDataBytes = webBytes,
                    databaseBytes = dbBytes,
                    localMusicBytes = musicBytes,
                    driveUsedBytes = driveBytes,
                    measuredAtMillis = System.currentTimeMillis(),
                ),
            )
        }
    }
}

fun PlayerViewModel.clearAudioAndCoverCache() {
    launchIo {
        val deleted = runCatching {
            clearTtsAudioCachesForSettings()
            appCtx().cacheDir.listFiles().orEmpty()
                .filterNot { it.name == "WebView" }
                .map { it.deleteRecursively() }
                .all { it }
        }.getOrDefault(false)
        refreshStatsAndStorage()
        if (deleted) {
            postReaderNotice("Đã dọn bộ nhớ đệm âm thanh và ảnh bìa")
        } else {
            postReaderNotice("Chưa dọn được toàn bộ bộ nhớ đệm", isError = true)
        }
    }
}

fun PlayerViewModel.resetReadingPreferencesToDefault() {
    updateUiState {
        it.copy(
            uiTheme = com.novel.book.app.model.UiTheme.SYSTEM,
            colorMode = com.novel.book.app.model.ColorMode.SYSTEM_WALLPAPER,
            uiStyle = UiStyle.MIUIX,
            taskbarStyle = TaskbarStyle.FIXED,
            amoledDark = false,
            coverRadius = CoverRadiusStyle.SOFT,
            showCoverProgress = true,
            smoothAnimations = true,
            backPreviewStyle = BackPreviewStyle.MIUIX,
            miuixAppearance = MiuixAppearance(),
            keepScreenAwake = false,
            audioMiniProgress = false,
            playerSeekStyle = PlayerSeekStyle.LINEAR,
            playerBackdropStyle = PlayerBackdropStyle.BLURRED,
            dynamicFlowColorMode = DynamicFlowColorMode.DARK,
            pitch = 1.0f,
            karaokeFontSize = 24,
            karaokeAutoScroll = true,
            audioLyrics = AudioLyricsStyle(),
            contentLanguage = "AUTO",
            contentExtractionMode = "SMART",
        )
    }
    ReadingPreferences.update("AUTO", "SMART")
    persist()
    postReaderNotice("Đã khôi phục mặc định giao diện")
}

private fun directorySizeBytes(file: File): Long {
    if (!file.exists()) return 0L
    if (file.isFile) return file.length()
    var sum = 0L
    file.listFiles()?.forEach { child ->
        sum += directorySizeBytes(child)
    }
    return sum
}
