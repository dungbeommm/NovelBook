package com.novel.book.app.presentation

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.novel.book.app.engine.AppLogger
import com.novel.book.app.model.BackPreviewStyle
import com.novel.book.app.model.ColorMode
import com.novel.book.app.model.CoverRadiusStyle
import com.novel.book.app.model.DriveBackupEntry
import java.io.File
import java.io.IOException
import com.novel.book.app.model.DEFAULT_ACCENT
import com.novel.book.app.model.FrameRateMode
import com.novel.book.app.model.miuixMonetSeed
import com.novel.book.app.model.DynamicFlowColorMode
import com.novel.book.app.model.PlayerBackdropStyle
import com.novel.book.app.model.PlayerSeekStyle
import com.novel.book.app.model.TaskbarStyle
import com.novel.book.app.model.UiStyle
import com.novel.book.app.model.UiTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import org.json.JSONObject

private val Context.dataStore by preferencesDataStore(name = "nr_md3_v1")

data class PersistedSettings(
    val uiTheme: UiTheme,
    val colorMode: ColorMode,
    val monetSeed: String,
    val accentColor: String,
    val selectedVoice: String,
    val autoNextChapter: Boolean,
    val karaokeFontSize: Int,
    val playerVolume: Float,
    val frameRateMode: FrameRateMode,
    val playerBlur: Int,
    val appBlur: Int,
    val hapticEnabled: Boolean,
    val hapticIntensity: Int,
    val voiceProfileEnabled: Boolean,
    val contentLanguage: String,
    val contentExtractionMode: String,
    val disabledTtsSources: Set<String> = emptySet(),
    val uiStyle: UiStyle = UiStyle.MIUIX,
    val taskbarStyle: TaskbarStyle = TaskbarStyle.FIXED,
    val amoledDark: Boolean = false,
    val coverRadius: CoverRadiusStyle = CoverRadiusStyle.SOFT,
    val showCoverProgress: Boolean = true,
    val smoothAnimations: Boolean = true,
    val backPreviewStyle: BackPreviewStyle = BackPreviewStyle.MIUIX,
    val miuixAppearance: MiuixAppearance = MiuixAppearance(),
    val keepScreenAwake: Boolean = false,
    val dynamicFlowColorMode: DynamicFlowColorMode = DynamicFlowColorMode.DARK,
    val playerBackdropStyle: PlayerBackdropStyle = PlayerBackdropStyle.BLURRED,
    val audioMiniProgress: Boolean = false,
    val playerSeekStyle: PlayerSeekStyle = PlayerSeekStyle.LINEAR,
    val pitch: Float = 1.0f,
    val speed: Float = 1.0f,
    val karaokeAutoScroll: Boolean = true,
    val audioLyrics: AudioLyricsStyle = AudioLyricsStyle(),
    val autoGoogleSignIn: Boolean = true,
    val googleProfileJson: String = "",
    val browserAccountsJson: String = "[]",
    val driveAutoSync: Boolean = true,
    val driveBackupsJson: String = "[]",
    val backupRetentionCount: Int = 5,
    val lastBackupAt: Long = 0L,
    val lastDriveSyncAt: Long = 0L,
    val browserSearchEngine: String = "google",
    val browserTextZoom: Int = 100,
    val browserRestoreTabs: Boolean = true,
    val browserDesktopMode: Boolean = false,
    val browserAdBlockEnabled: Boolean = true,
    val browserAdFilters: Set<String> = setOf("easylist", "easyprivacy", "abpvn", "annoyances"),
    val browserAllowJs: Boolean = true,
    val browserAllowCookies: Boolean = true,
    val browserAllowPopups: Boolean = false,
    val comicReadingMode: com.novel.book.app.model.ComicReadingMode = com.novel.book.app.model.ComicReadingMode.WEBTOON,
    val comicScaleMode: com.novel.book.app.model.ComicImageScaleMode = com.novel.book.app.model.ComicImageScaleMode.FIT_WIDTH,
    val comicDimNightImages: Boolean = true,
    val comicKeepScreenOn: Boolean = true,
    val comicShowProgress: Boolean = true,
    val comicDoubleTapZoom: Boolean = true,
    val comicAutoScrollSpeed: Float = 1.0f,
    val comicBrightness: Float = -1f,
    val comicOrientation: com.novel.book.app.model.ComicScreenOrientation = com.novel.book.app.model.ComicScreenOrientation.AUTO,
    val comicImageSpacingDp: Int = 0,
    val comicHideStatusBar: Boolean = false,
    val autoOpenClipboardLink: Boolean = false,
    val videoUnlocked: Boolean = false,
)

internal fun resolveColorMode(storedName: String?, legacyMonet: Boolean): ColorMode = when (storedName) {
    ColorMode.MIUIX_DEFAULT.name -> ColorMode.MIUIX_DEFAULT
    ColorMode.CUSTOM_SEED.name -> ColorMode.CUSTOM_SEED
    ColorMode.COVER_ART.name -> ColorMode.COVER_ART
    ColorMode.SYSTEM_WALLPAPER.name -> ColorMode.SYSTEM_WALLPAPER
    "DEFAULT" -> if (legacyMonet) ColorMode.CUSTOM_SEED else ColorMode.SYSTEM_WALLPAPER
    else -> if (legacyMonet) ColorMode.CUSTOM_SEED else ColorMode.MIUIX_DEFAULT
}

private const val HOME_CATEGORY_KEY_PREFIX = "homeRecommendationCategory."

internal data class HomeRecommendationSources(
    val audioId: String? = null,
    val comicId: String? = null,
    val categoryBySource: Map<String, String> = emptyMap(),
)

class SettingsStore(private val context: Context) {
    private object Keys {
        val homeAudioSource = stringPreferencesKey("homeAudioRecommendationSource")
        val homeComicSource = stringPreferencesKey("homeComicRecommendationSource")
        val theme = stringPreferencesKey("uiTheme")
        val monet = booleanPreferencesKey("monetTheme") // legacy
        val colorMode = stringPreferencesKey("colorMode")
        val seed = stringPreferencesKey("monetSeed")
        val accent = stringPreferencesKey("accentColor")
        val voice = stringPreferencesKey("selectedVoice")
        val autoNext = booleanPreferencesKey("autoNextChapter")
        val karaokeFont = intPreferencesKey("karaokeFontSize")
        val playerVolume = floatPreferencesKey("playerVolume")
        val frameRate = stringPreferencesKey("frameRateMode")
        val playerBlur = intPreferencesKey("playerBlur")
        val appBlur = intPreferencesKey("appBlur")
        val hapticEnabled = booleanPreferencesKey("hapticEnabled")
        val hapticIntensity = intPreferencesKey("hapticIntensity")
        val voiceProfile = booleanPreferencesKey("voiceProfileEnabled")
        val contentLanguage = stringPreferencesKey("contentLanguage")
        val contentExtractionMode = stringPreferencesKey("contentExtractionMode")
        val disabledSources = stringSetPreferencesKey("disabledTtsSources")
        val uiStyle = stringPreferencesKey("uiStyle")
        val taskbarStyle = stringPreferencesKey("taskbarStyle")
        val amoledDark = booleanPreferencesKey("amoledDark")
        val coverRadius = stringPreferencesKey("coverRadius")
        val showCoverProgress = booleanPreferencesKey("showCoverProgress")
        val smoothAnimations = booleanPreferencesKey("smoothAnimations")
        val backPreviewStyle = stringPreferencesKey("backPreviewStyle")
        val miuixAppearance = stringPreferencesKey("miuixAppearance")
        val keepScreenAwake = booleanPreferencesKey("keepScreenAwake")
        val autoOpenClipboardLink = booleanPreferencesKey("autoOpenClipboardLink")
        val videoUnlocked = booleanPreferencesKey("videoUnlocked")
        val dynamicFlowColorMode = stringPreferencesKey("dynamicFlowColorMode")
        val playerBackdropStyle = stringPreferencesKey("playerBackdropStyle")
        val audioMiniProgress = booleanPreferencesKey("audioMiniProgress")
        val playerSeekStyle = stringPreferencesKey("playerSeekStyle")
        val pitch = floatPreferencesKey("pitch")
        val speed = floatPreferencesKey("speed")
        val karaokeAutoScroll = booleanPreferencesKey("karaokeAutoScroll")
        val karaokeWeight = intPreferencesKey("karaokeWeight")
        val karaokeLineHeight = intPreferencesKey("karaokeLineHeightPercent")
        val karaokeFade = booleanPreferencesKey("karaokeFadeInactive")
        val karaokeHideControls = booleanPreferencesKey("karaokeHideControls")
        val autoGoogleSignIn = booleanPreferencesKey("autoGoogleSignIn")
        val googleProfileJson = stringPreferencesKey("googleProfileJson")
        val browserAccountsJson = stringPreferencesKey("browserAccountsJson")
        val driveAutoSync = booleanPreferencesKey("driveAutoSync")
        val driveBackupsJson = stringPreferencesKey("driveBackupsJson")
        val backupRetentionCount = intPreferencesKey("backupRetentionCount")
        val lastBackupAt = longPreferencesKey("lastBackupAt")
        val lastDriveSyncAt = longPreferencesKey("lastDriveSyncAt")
        val browserSearchEngine = stringPreferencesKey("browserSearchEngine")
        val browserTextZoom = intPreferencesKey("browserTextZoom")
        val browserRestoreTabs = booleanPreferencesKey("browserRestoreTabs")
        val browserDesktopMode = booleanPreferencesKey("browserDesktopMode")
        val browserAdBlockEnabled = booleanPreferencesKey("browserAdBlockEnabled")
        val browserAdFilters = stringSetPreferencesKey("browserAdFilters")
        val browserAllowJs = booleanPreferencesKey("browserAllowJs")
        val browserAllowCookies = booleanPreferencesKey("browserAllowCookies")
        val browserAllowPopups = booleanPreferencesKey("browserAllowPopups")
        val comicReadingMode = stringPreferencesKey("comicReadingMode")
        val comicScaleMode = stringPreferencesKey("comicScaleMode")
        val comicDimNightImages = booleanPreferencesKey("comicDimNightImages")
        val comicKeepScreenOn = booleanPreferencesKey("comicKeepScreenOn")
        val comicHideStatusBar = booleanPreferencesKey("comicHideStatusBar")
        val comicShowProgress = booleanPreferencesKey("comicShowProgress")
        val comicDoubleTapZoom = booleanPreferencesKey("comicDoubleTapZoom")
        val comicAutoScrollSpeed = floatPreferencesKey("comicAutoScrollSpeed")
        val comicBrightness = floatPreferencesKey("comicBrightness")
        val comicOrientation = stringPreferencesKey("comicOrientation")
        val comicImageSpacingDp = intPreferencesKey("comicImageSpacingDp")
    }

    internal val homeRecommendationSources get() = context.dataStore.data.map { preferences ->
        val categories = preferences.asMap().mapNotNull { (key, category) ->
            if (key.name.startsWith(HOME_CATEGORY_KEY_PREFIX) && category is String) {
                key.name.removePrefix(HOME_CATEGORY_KEY_PREFIX) to category
            } else null
        }.toMap()
        HomeRecommendationSources(preferences[Keys.homeAudioSource], preferences[Keys.homeComicSource], categories)
    }.distinctUntilChanged()

    internal suspend fun saveHomeRecommendationCategory(sourceId: String, category: String?) {
        val key = stringPreferencesKey(HOME_CATEGORY_KEY_PREFIX + sourceId)
        context.dataStore.edit { preferences ->
            if (category == null) preferences.remove(key) else preferences[key] = category
        }
    }

    internal suspend fun saveHomeRecommendationSource(comic: Boolean, sourceId: String?) {
        val key = if (comic) Keys.homeComicSource else Keys.homeAudioSource
        context.dataStore.edit { preferences ->
            if (sourceId == null) preferences.remove(key) else preferences[key] = sourceId
        }
    }

    suspend fun load(): PersistedSettings {
        val p = context.dataStore.data.first()
        val colorMode = resolveColorMode(
            storedName = p[Keys.colorMode],
            legacyMonet = p[Keys.monet] == true,
        )
        // Old releases saved card controls under wallpaper preferences. Migrate
        // their numeric values once into the independent interface appearance.
        val oldCards = context.getSharedPreferences("main_wallpaper", Context.MODE_PRIVATE)
        val legacyCardBlur = oldCards.getInt("cardBlur", 35).coerceIn(0, 100)
        val legacyCardOpacity = oldCards.getInt("cardOpacity", 80).coerceIn(0, 80)
        val encodedAppearance = p[Keys.miuixAppearance]
        val appearanceJson = encodedAppearance?.let { runCatching { JSONObject(it) }.getOrNull() }
        val appearance = appearanceJson?.let {
            runCatching { MiuixAppearance.fromJson(it, legacyCardBlur, legacyCardOpacity) }.getOrNull()
        } ?: MiuixAppearance(frostedCardBlur = legacyCardBlur, frostedCardOpacity = legacyCardOpacity)
        val storedAppBlur = p[Keys.appBlur] ?: DEFAULT_GLOBAL_BLUR_DP
        val appBlur = restoreLegacyGlobalBlurDp(
            storedAppBlur,
            appearance.backdropBlur.takeIf { appearanceJson != null },
            appearanceJson?.has(GLOBAL_BLUR_RESUME_KEY) == true,
        )
        if (storedAppBlur == 0 && appBlur > 0 && appearanceJson != null) {
            // Mark only this legacy pair once, preserving every other saved appearance field.
            val migratedAppearance = appearanceJson.put(GLOBAL_BLUR_RESUME_KEY, appBlur).toString()
            try {
                context.dataStore.edit { current ->
                    if (current[Keys.appBlur] == p[Keys.appBlur] && current[Keys.miuixAppearance] == encodedAppearance) {
                        current[Keys.appBlur] = appBlur
                        current[Keys.miuixAppearance] = migratedAppearance
                    }
                }
            } catch (error: IOException) {
                // Do not discard readable settings just because migration could not be saved.
                AppLogger.w("Settings", "Không lưu được cài đặt làm mờ đã tách", error)
            }
        }
        return PersistedSettings(
            uiTheme = runCatching { UiTheme.valueOf(p[Keys.theme] ?: "SYSTEM") }.getOrDefault(UiTheme.SYSTEM),
            colorMode = colorMode,
            monetSeed = miuixMonetSeed(p[Keys.seed]),
            accentColor = p[Keys.accent] ?: DEFAULT_ACCENT,
            selectedVoice = com.novel.book.app.engine.speech.TtsVoicePolicy.migrate(p[Keys.voice]),
            autoNextChapter = p[Keys.autoNext] ?: true,
            karaokeFontSize = p[Keys.karaokeFont] ?: 24,
            playerVolume = (p[Keys.playerVolume] ?: 1f).coerceIn(0f, 1f),
            frameRateMode = runCatching {
                FrameRateMode.valueOf(p[Keys.frameRate] ?: "AUTO")
            }.getOrDefault(FrameRateMode.AUTO),
            playerBlur = (p[Keys.playerBlur] ?: 8).coerceIn(0, 60),
            appBlur = appBlur,
            hapticEnabled = p[Keys.hapticEnabled] ?: true,
            hapticIntensity = (p[Keys.hapticIntensity] ?: 55).coerceIn(1, 100),
            voiceProfileEnabled = p[Keys.voiceProfile] ?: true,
            contentLanguage = p[Keys.contentLanguage] ?: "AUTO",
            contentExtractionMode = p[Keys.contentExtractionMode] ?: "SMART",
            disabledTtsSources = (p[Keys.disabledSources] ?: emptySet())
                .filterNot { it.equals("offline", ignoreCase = true) }.toSet(),
            uiStyle = UiStyle.fromId(p[Keys.uiStyle]),
            taskbarStyle = TaskbarStyle.fromId(p[Keys.taskbarStyle]),
            amoledDark = p[Keys.amoledDark] ?: false,
            coverRadius = CoverRadiusStyle.fromId(p[Keys.coverRadius]),
            showCoverProgress = p[Keys.showCoverProgress] ?: true,
            smoothAnimations = p[Keys.smoothAnimations] ?: true,
            backPreviewStyle = BackPreviewStyle.fromId(p[Keys.backPreviewStyle]),
            miuixAppearance = appearance,
            keepScreenAwake = p[Keys.keepScreenAwake] ?: false,
            autoOpenClipboardLink = p[Keys.autoOpenClipboardLink] ?: false,
            videoUnlocked = p[Keys.videoUnlocked] ?: false,
            dynamicFlowColorMode = DynamicFlowColorMode.fromId(p[Keys.dynamicFlowColorMode]),
            playerBackdropStyle = PlayerBackdropStyle.fromId(p[Keys.playerBackdropStyle]),
            audioMiniProgress = p[Keys.audioMiniProgress] ?: false,
            playerSeekStyle = PlayerSeekStyle.fromId(p[Keys.playerSeekStyle]),
            pitch = (p[Keys.pitch] ?: 1.0f).coerceIn(0.5f, 2.0f),
            speed = (p[Keys.speed] ?: 1.0f).coerceIn(0.5f, 3.0f),
            karaokeAutoScroll = p[Keys.karaokeAutoScroll] ?: true,
            audioLyrics = AudioLyricsStyle(
                weight = (p[Keys.karaokeWeight] ?: 400).coerceIn(100, 900),
                lineHeightPercent = (p[Keys.karaokeLineHeight] ?: 144).coerceIn(100, 200),
                fadeInactive = p[Keys.karaokeFade] ?: true,
                hideControls = p[Keys.karaokeHideControls] ?: false,
            ),
            autoGoogleSignIn = p[Keys.autoGoogleSignIn] ?: true,
            googleProfileJson = p[Keys.googleProfileJson] ?: "",
            browserAccountsJson = p[Keys.browserAccountsJson] ?: "[]",
            driveAutoSync = p[Keys.driveAutoSync] ?: true,
            driveBackupsJson = p[Keys.driveBackupsJson] ?: "[]",
            backupRetentionCount = (p[Keys.backupRetentionCount] ?: 5).coerceIn(1, 20),
            lastBackupAt = p[Keys.lastBackupAt] ?: 0L,
            lastDriveSyncAt = p[Keys.lastDriveSyncAt] ?: 0L,
            browserSearchEngine = p[Keys.browserSearchEngine] ?: "google",
            browserTextZoom = (p[Keys.browserTextZoom] ?: 100).coerceIn(70, 150),
            browserRestoreTabs = p[Keys.browserRestoreTabs] ?: true,
            browserDesktopMode = p[Keys.browserDesktopMode] ?: false,
            browserAdBlockEnabled = p[Keys.browserAdBlockEnabled] ?: true,
            browserAdFilters = p[Keys.browserAdFilters] ?: setOf("easylist", "easyprivacy", "abpvn", "annoyances"),
            browserAllowJs = p[Keys.browserAllowJs] ?: true,
            browserAllowCookies = p[Keys.browserAllowCookies] ?: true,
            browserAllowPopups = p[Keys.browserAllowPopups] ?: false,
            comicReadingMode = com.novel.book.app.model.ComicReadingMode.fromId(p[Keys.comicReadingMode]),
            comicScaleMode = com.novel.book.app.model.ComicImageScaleMode.fromId(p[Keys.comicScaleMode]),
            comicDimNightImages = p[Keys.comicDimNightImages] ?: true,
            comicKeepScreenOn = p[Keys.comicKeepScreenOn] ?: true,
            comicHideStatusBar = p[Keys.comicHideStatusBar] ?: false,
            comicShowProgress = p[Keys.comicShowProgress] ?: true,
            comicDoubleTapZoom = p[Keys.comicDoubleTapZoom] ?: true,
            comicAutoScrollSpeed = (p[Keys.comicAutoScrollSpeed] ?: 1.0f).coerceIn(0.4f, 3.0f),
            comicBrightness = p[Keys.comicBrightness] ?: -1f,
            comicOrientation = com.novel.book.app.model.ComicScreenOrientation.fromId(p[Keys.comicOrientation]),
            comicImageSpacingDp = (p[Keys.comicImageSpacingDp] ?: 0).coerceIn(0, 24),
        )
    }

    // A local, one-way opt-in. Generic settings saves and backup imports must not
    // accidentally enable or erase the hidden movie entry.
    internal suspend fun unlockVideo() {
        context.dataStore.edit { it[Keys.videoUnlocked] = true }
    }

    internal suspend fun isVideoUnlocked(): Boolean =
        context.dataStore.data.first()[Keys.videoUnlocked] ?: false

    suspend fun save(s: UiState) {
        context.dataStore.edit { e ->
            e[Keys.theme] = s.uiTheme.name
            e[Keys.colorMode] = s.colorMode.name
            e[Keys.monet] = s.colorMode != ColorMode.MIUIX_DEFAULT
            e[Keys.seed] = miuixMonetSeed(s.monetSeed)
            e[Keys.accent] = s.accentColor
            e[Keys.voice] = s.selectedVoice
            e[Keys.autoNext] = s.autoNextChapter
            e[Keys.karaokeFont] = s.karaokeFontSize
            e[Keys.playerVolume] = s.playerVolume.coerceIn(0f, 1f)
            e[Keys.frameRate] = s.frameRateMode.name
            e[Keys.playerBlur] = s.playerBlur.coerceIn(0, 60)
            e[Keys.appBlur] = s.appBlur.coerceIn(0, 32)
            e[Keys.hapticEnabled] = s.hapticEnabled
            e[Keys.hapticIntensity] = s.hapticIntensity.coerceIn(1, 100)
            e[Keys.voiceProfile] = s.voiceProfileEnabled
            e[Keys.contentLanguage] = s.contentLanguage
            e[Keys.contentExtractionMode] = s.contentExtractionMode
            e[Keys.disabledSources] = s.disabledTtsSources
            e[Keys.uiStyle] = s.uiStyle.id
            e[Keys.taskbarStyle] = s.taskbarStyle.id
            e[Keys.amoledDark] = s.amoledDark
            e[Keys.coverRadius] = s.coverRadius.id
            e[Keys.showCoverProgress] = s.showCoverProgress
            e[Keys.smoothAnimations] = s.smoothAnimations
            e[Keys.backPreviewStyle] = s.backPreviewStyle.name
            e[Keys.miuixAppearance] = s.miuixAppearance.toJson().toString()
            e[Keys.keepScreenAwake] = s.keepScreenAwake
            e[Keys.autoOpenClipboardLink] = s.autoOpenClipboardLink
            e[Keys.dynamicFlowColorMode] = s.dynamicFlowColorMode.id
            e[Keys.playerBackdropStyle] = s.playerBackdropStyle.id
            e[Keys.audioMiniProgress] = s.audioMiniProgress
            e[Keys.playerSeekStyle] = s.playerSeekStyle.id
            e[Keys.pitch] = s.pitch.coerceIn(0.5f, 2.0f)
            e[Keys.speed] = s.speed.coerceIn(0.5f, 3.0f)
            e[Keys.karaokeAutoScroll] = s.karaokeAutoScroll
            e[Keys.karaokeWeight] = s.audioLyrics.weight
            e[Keys.karaokeLineHeight] = s.audioLyrics.lineHeightPercent
            e[Keys.karaokeFade] = s.audioLyrics.fadeInactive
            e[Keys.karaokeHideControls] = s.audioLyrics.hideControls
            e[Keys.autoGoogleSignIn] = s.autoGoogleSignIn
            e[Keys.googleProfileJson] = encodeGoogleProfile(s.googleProfile)
            e[Keys.browserAccountsJson] = encodeBrowserAccounts(s.browserAccounts)
            e[Keys.driveAutoSync] = s.driveAutoSync
            val metadataOnlyBackups = s.driveBackups.map { entry ->
                if (entry.jsonPayload.isNotBlank()) {
                    writeBackupPayload(context, entry.id, entry.jsonPayload)
                }
                entry.copy(jsonPayload = "")
            }
            e[Keys.driveBackupsJson] = encodeDriveBackups(metadataOnlyBackups)
            e[Keys.backupRetentionCount] = s.backupRetentionCount.coerceIn(1, 20)
            e[Keys.lastBackupAt] = s.lastBackupAt
            e[Keys.lastDriveSyncAt] = s.lastDriveSyncAt
            e[Keys.browserSearchEngine] = s.browserSearchEngine
            e[Keys.browserTextZoom] = s.browserTextZoom.coerceIn(70, 150)
            e[Keys.browserRestoreTabs] = s.browserRestoreTabs
            e[Keys.browserDesktopMode] = s.browserDesktopMode
            e[Keys.browserAdBlockEnabled] = s.browserAdBlockEnabled
            e[Keys.browserAdFilters] = s.browserAdFilters
            e[Keys.browserAllowJs] = s.browserAllowJs
            e[Keys.browserAllowCookies] = s.browserAllowCookies
            e[Keys.browserAllowPopups] = s.browserAllowPopups
            e[Keys.comicReadingMode] = s.comicReadingMode.id
            e[Keys.comicScaleMode] = s.comicScaleMode.id
            e[Keys.comicDimNightImages] = s.comicDimNightImages
            e[Keys.comicKeepScreenOn] = s.comicKeepScreenOn
            e[Keys.comicHideStatusBar] = s.comicHideStatusBar
            e[Keys.comicShowProgress] = s.comicShowProgress
            e[Keys.comicDoubleTapZoom] = s.comicDoubleTapZoom
            e[Keys.comicAutoScrollSpeed] = s.comicAutoScrollSpeed.coerceIn(0.4f, 3.0f)
            e[Keys.comicBrightness] = s.comicBrightness
            e[Keys.comicOrientation] = s.comicOrientation.id
            e[Keys.comicImageSpacingDp] = s.comicImageSpacingDp.coerceIn(0, 24)
        }
    }

    companion object {
        private val SAFE_BACKUP_ID_REGEX = Regex("[^a-zA-Z0-9._-]")
        private fun safeBackupId(id: String): String =
            id.replace(SAFE_BACKUP_ID_REGEX, "_").ifBlank { "backup" }

        fun backupFile(context: Context, id: String): File =
            File(File(context.filesDir, "backups"), "${safeBackupId(id)}.json")

        fun writeBackupPayload(context: Context, id: String, payload: String) {
            runCatching {
                val target = backupFile(context, id)
                target.parentFile?.mkdirs()
                target.writeText(payload, Charsets.UTF_8)
            }
        }

        fun readBackupPayload(context: Context, entry: DriveBackupEntry): String {
            val file = backupFile(context, entry.id)
            val fromFile = runCatching {
                if (file.isFile) file.readText(Charsets.UTF_8) else ""
            }.getOrDefault("")
            return fromFile.ifBlank { entry.jsonPayload }
        }

        fun deleteBackupPayload(context: Context, id: String) {
            runCatching { backupFile(context, id).delete() }
        }
    }
}
