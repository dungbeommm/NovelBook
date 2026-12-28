package com.novel.book.app.engine.extensions

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import com.novel.book.app.engine.SafeJsonFiles
import java.io.File
import java.security.MessageDigest

/**
 * Persistent storage and in-memory registry for installed NovelBook extensions, subscribed repositories,
 * cached catalog items, per-extension config values, and per-extension isolated runtime storage.
 */
object NovelBookExtensionStore {

    const val VIDEO_SEARCH_KEY_PREFIX = "video:"

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val lock = Any()
    private val _state = MutableStateFlow(NovelBookStoreSnapshot())
    val state: StateFlow<NovelBookStoreSnapshot> = _state.asStateFlow()

    @Volatile
    private var rootDir: File? = null

    /** Initializes store rooted in `<filesDir>/novelbook_extensions`. Safe to call multiple times. */
    fun init(context: Context) {
        initForDir(File(context.applicationContext.filesDir, "novelbook_extensions"))
    }

    /** Initializes or rebinds store against an explicit directory (also used by JVM unit tests). */
    fun initForDir(dir: File) {
        synchronized(lock) {
            dir.mkdirs()
            if (rootDir?.canonicalFile == dir.canonicalFile) return
            rootDir = dir
            reloadLocked(dir)
        }
    }

    /** Forces a reload from disk for the currently bound directory. */
    fun reload() {
        synchronized(lock) {
            val dir = rootDir ?: return
            reloadLocked(dir)
        }
    }

    fun extensionsRootDir(): File? = rootDir?.let { File(it, "installed") }

    fun snapshot(): NovelBookStoreSnapshot = _state.value

    fun allExtensions(): List<NovelBookExtension> = _state.value.installed

    fun enabledExtensions(): List<NovelBookExtension> = _state.value.installed.filter { it.enabled }

    fun ttsExtensions(): List<NovelBookExtension> =
        enabledExtensions().filter { NovelBookExtensionPolicy.isTtsType(it.metadata.type) }

    fun videoExtensions(): List<NovelBookExtension> =
        enabledExtensions().filter { NovelBookExtensionPolicy.isVideoType(it.metadata.type) }

    private fun readingExtensions() = enabledExtensions().filterNot { NovelBookExtensionPolicy.isVideoType(it.metadata.type) }

    fun searchableExtensions(): List<NovelBookExtension> =
        readingExtensions().filter { !it.scripts.search.isNullOrBlank() }

    /** Enabled extensions that support either searching or exploring (home/genre tabs). */
    fun browsableExtensions(): List<NovelBookExtension> =
        readingExtensions().filter {
            !it.scripts.search.isNullOrBlank() ||
                !it.scripts.home.isNullOrBlank() ||
                !it.scripts.genre.isNullOrBlank()
        }

    /** Source selector keys exposed to SearchScreen (`ext:<id>`). */
    fun searchKeys(): List<String> =
        browsableExtensions().map { searchKeyFor(it) }

    fun searchKeyFor(ext: NovelBookExtension): String = "${NovelBookExtensionPolicy.SEARCH_KEY_PREFIX}${ext.id}"

    /** Source selector keys for installed video extensions in Search (`video:<id>`). */
    fun videoSearchKeys(): List<String> = videoExtensions().map { videoSearchKeyFor(it) }

    fun videoSearchKeyFor(ext: NovelBookExtension): String = "$VIDEO_SEARCH_KEY_PREFIX${ext.id}"

    fun isVideoSearchKey(key: String): Boolean =
        key.trim().startsWith(VIDEO_SEARCH_KEY_PREFIX, ignoreCase = true)

    fun findByVideoSearchKey(key: String): NovelBookExtension? {
        val clean = key.trim()
        if (!isVideoSearchKey(clean)) return null
        val id = clean.substring(VIDEO_SEARCH_KEY_PREFIX.length)
        return videoExtensions().firstOrNull { it.id.equals(id, ignoreCase = true) }
    }

    fun findBySearchKey(key: String): NovelBookExtension? {
        val clean = key.trim()
        val byPrefix = if (clean.startsWith(NovelBookExtensionPolicy.SEARCH_KEY_PREFIX, ignoreCase = true)) {
            val id = clean.substring(NovelBookExtensionPolicy.SEARCH_KEY_PREFIX.length)
            readingExtensions().firstOrNull { it.id.equals(id, ignoreCase = true) }
        } else {
            null
        }
        if (byPrefix != null) return byPrefix
        val normDomain = clean.lowercase().removePrefix("www.")
        val cfgMap = _state.value.configValues
        return browsableExtensions().firstOrNull { ext ->
            ext.effectiveDomain(cfgMap[ext.id].orEmpty()) == normDomain
        }
    }

    fun findById(id: String): NovelBookExtension? =
        _state.value.installed.firstOrNull { it.id == id }

    /**
     * Finds the highest-priority enabled text-novel extension matching [url].
     * When [preferredExtensionId] is supplied and that extension is installed & enabled,
     * it is always selected first so multiple extensions sharing a domain never collide.
     */
    fun findCandidatesForUrl(url: String, preferredExtensionId: String? = null): List<NovelBookExtension> {
        val snap = _state.value
        val enabled = snap.installed.filter { it.enabled && !NovelBookExtensionPolicy.isTtsType(it.metadata.type) && !NovelBookExtensionPolicy.isVideoType(it.metadata.type) }
        val clean = url.trim()
        val ordered = LinkedHashMap<String, NovelBookExtension>()
        val preferred = preferredExtensionId?.trim()?.takeIf { it.isNotBlank() }
        if (preferred != null) {
            enabled.firstOrNull { it.id == preferred }?.let { ordered[it.id] = it }
        }
        if (clean.isBlank()) return ordered.values.toList()

        val targetHost = NovelBookExtensionPolicy.normalizeHost(clean)
        fun isDirectSingleHostMatch(ext: NovelBookExtension): Boolean {
            if (ext.isMultiSiteBridge() || targetHost.isBlank()) return false
            val extHost = ext.effectiveDomain(snap.configValues[ext.id].orEmpty())
            val srcHost = NovelBookExtensionPolicy.normalizeHost(ext.metadata.source)
            return (extHost.isNotBlank() && (targetHost == extHost || targetHost.endsWith(".$extHost") || extHost.endsWith(".$targetHost"))) ||
                (srcHost.isNotBlank() && (targetHost == srcHost || targetHost.endsWith(".$srcHost") || srcHost.endsWith(".$targetHost")))
        }

        val matched = enabled.filter { ext ->
            ext.matchesStoryRegexp(clean) || ext.matchesUrl(clean, snap.configValues[ext.id].orEmpty())
        }
        val ranked = matched.sortedWith(
            compareByDescending<NovelBookExtension> { !it.isMultiSiteBridge() }
                .thenByDescending { isDirectSingleHostMatch(it) }
                .thenByDescending { it.matchesStoryRegexp(clean) }
                .thenByDescending { snap.configValues[it.id].orEmpty().values.any { v -> v.isNotBlank() } }
                .thenByDescending { it.updatedAt },
        )
        for (ext in ranked) {
            ordered.putIfAbsent(ext.id, ext)
        }
        // Fallback phổ quát: với mọi liên kết HTTP/HTTPS, luôn xếp tiện ích Link Bridge đang bật
        // ở cuối danh sách ứng viên để nếu không có extension riêng cho web đó (hoặc extension riêng lỗi)
        // app vẫn tự dùng Link Bridge lấy truyện thay vì báo thiếu extension.
        val isHttpUrl = clean.startsWith("http://", ignoreCase = true) ||
            clean.startsWith("https://", ignoreCase = true)
        if (isHttpUrl) {
            enabled.asSequence()
                .filter { it.isMultiSiteBridge() }
                .sortedByDescending { it.updatedAt }
                .forEach { bridge -> ordered.putIfAbsent(bridge.id, bridge) }
        }
        return ordered.values.toList()
    }

    /** Tìm tiện ích Link Bridge đang cài (ưu tiên bản đang bật). */
    fun findLinkBridge(includeDisabled: Boolean = false): NovelBookExtension? {
        val bridges = _state.value.installed
            .filter { it.isMultiSiteBridge() && !NovelBookExtensionPolicy.isTtsType(it.metadata.type) && !NovelBookExtensionPolicy.isVideoType(it.metadata.type) }
            .sortedWith(compareByDescending<NovelBookExtension> { it.enabled }.thenByDescending { it.updatedAt })
        return if (includeDisabled) bridges.firstOrNull() else bridges.firstOrNull { it.enabled }
    }

    fun findForUrl(url: String, preferredExtensionId: String? = null): NovelBookExtension? =
        findCandidatesForUrl(url, preferredExtensionId).firstOrNull()

    fun upsertExtension(extension: NovelBookExtension) {
        synchronized(lock) {
            val dir = rootDir ?: return
            val snap = _state.value
            val updated = snap.installed.filterNot { it.id == extension.id } + extension
            val sorted = updated.sortedBy { it.metadata.name.lowercase() }
            saveInstalledLocked(dir, sorted)
            _state.value = snap.copy(installed = sorted)
        }
    }

    fun setEnabled(id: String, enabled: Boolean) {
        synchronized(lock) {
            val dir = rootDir ?: return
            val snap = _state.value
            var changed = false
            val updated = snap.installed.map { ext ->
                if (ext.id == id && ext.enabled != enabled) {
                    changed = true
                    ext.copy(enabled = enabled, updatedAt = System.currentTimeMillis())
                } else {
                    ext
                }
            }
            if (!changed) return
            saveInstalledLocked(dir, updated)
            _state.value = snap.copy(installed = updated)
        }
    }

    fun removeExtension(id: String) {
        synchronized(lock) {
            val dir = rootDir ?: return
            val snap = _state.value
            val target = snap.installed.firstOrNull { it.id == id } ?: return
            val remaining = snap.installed.filterNot { it.id == id }
            saveInstalledLocked(dir, remaining)
            val newCfg = snap.configValues - id
            _state.value = snap.copy(installed = remaining, configValues = newCfg)

            val installRoot = File(dir, "installed").canonicalFile
            val targetDir = runCatching { File(target.installDirPath).canonicalFile }.getOrNull()
            if (targetDir != null && targetDir.toPath().startsWith(installRoot.toPath())) {
                targetDir.deleteRecursively()
            }
            configFileFor(dir, id).delete()
            storageFileFor(dir, id).delete()
            NovelBookHostBridge.clearVolatileCache(id)
        }
    }

    fun upsertRepo(repo: NovelBookRepo, items: List<NovelBookRepoItem>) {
        synchronized(lock) {
            val dir = rootDir ?: return
            val snap = _state.value
            val prevItems = snap.repoItems[repo.url].orEmpty()
            val prevByPath = prevItems.associateBy { it.path }
            val hadPrevious = prevItems.isNotEmpty()
            val now = System.currentTimeMillis()
            val mergedItems = items.map { incoming ->
                val prev = prevByPath[incoming.path]
                val effectiveUpdatedAt = when {
                    incoming.updatedAt > 0L -> maxOf(incoming.updatedAt, prev?.updatedAt ?: 0L)
                    prev == null -> if (hadPrevious) now else 0L
                    incoming.version > prev.version ||
                        (incoming.mahoaSha256.isNotBlank() && prev.mahoaSha256.isNotBlank() &&
                            !incoming.mahoaSha256.equals(prev.mahoaSha256, ignoreCase = true)) -> now
                    else -> prev.updatedAt
                }
                if (effectiveUpdatedAt == incoming.updatedAt) incoming
                else incoming.copy(updatedAt = effectiveUpdatedAt)
            }
            val repos = (snap.repos.filterNot { it.url == repo.url } + repo)
                .sortedBy { it.name.lowercase() }
            saveReposLocked(dir, repos)
            saveRepoItemsLocked(dir, repo.url, mergedItems)
            _state.value = snap.copy(
                repos = repos,
                repoItems = snap.repoItems + (repo.url to mergedItems),
            )
        }
    }

    fun hasLinkBridgeSeeded(minVersion: Int = 3): Boolean = synchronized(lock) {
        val dir = rootDir ?: return true
        val flag = File(dir, "link_bridge_seeded.flag")
        if (!flag.isFile) return false
        val current = runCatching { flag.readText().trim().toIntOrNull() ?: 1 }.getOrDefault(1)
        current >= minVersion
    }

    fun markLinkBridgeSeeded(version: Int = 3) {
        synchronized(lock) {
            val dir = rootDir ?: return
            runCatching { File(dir, "link_bridge_seeded.flag").writeText(version.toString()) }
        }
    }

    fun removeRepo(repoUrl: String) {
        synchronized(lock) {
            val dir = rootDir ?: return
            val snap = _state.value
            val repos = snap.repos.filterNot { it.url == repoUrl }
            saveReposLocked(dir, repos)
            repoCacheFileFor(dir, repoUrl).delete()
            _state.value = snap.copy(
                repos = repos,
                repoItems = snap.repoItems - repoUrl,
            )
        }
    }

    fun configValues(extensionId: String): Map<String, String> =
        _state.value.configValues[extensionId].orEmpty()

    fun setConfigValues(extensionId: String, values: Map<String, String>) {
        synchronized(lock) {
            val dir = rootDir ?: return
            val cleaned = values.mapNotNull { (k, v) ->
                val cleanKey = k.trim()
                if (cleanKey.isBlank()) null else cleanKey to v.trim()
            }.toMap()
            SafeJsonFiles.writeAtomic(configFileFor(dir, extensionId), json.encodeToString(cleaned))
            NovelBookHostBridge.clearVolatileCache(extensionId)
            val snap = _state.value
            _state.value = snap.copy(configValues = snap.configValues + (extensionId to cleaned))
        }
    }

    fun setConfigValue(extensionId: String, key: String, value: String?) {
        val cleanKey = key.trim()
        if (cleanKey.isBlank()) return
        synchronized(lock) {
            val dir = rootDir ?: return
            val snap = _state.value
            val current = snap.configValues[extensionId].orEmpty().toMutableMap()
            if (value == null) current.remove(cleanKey) else current[cleanKey] = value.trim()
            SafeJsonFiles.writeAtomic(configFileFor(dir, extensionId), json.encodeToString(current))
            _state.value = snap.copy(configValues = snap.configValues + (extensionId to current))
        }
    }

    /** Reads a value from isolated per-extension JS storage (`localStorage` / `localConfig`). */
    fun storageGet(extensionId: String, key: String): String? {
        synchronized(lock) {
            val dir = rootDir ?: return null
            val map = readStringMap(storageFileFor(dir, extensionId))
            return map[key]
        }
    }

    fun storageSet(extensionId: String, key: String, value: String?) {
        synchronized(lock) {
            val dir = rootDir ?: return
            val file = storageFileFor(dir, extensionId)
            val map = readStringMap(file).toMutableMap()
            if (value == null) map.remove(key) else map[key] = value
            SafeJsonFiles.writeAtomic(file, json.encodeToString(map))
        }
    }

    fun <T> storageUpdate(
        extensionId: String,
        key: String,
        transform: (String?) -> Pair<String?, T>,
    ): T {
        synchronized(lock) {
            val dir = rootDir ?: return transform(null).second
            val file = storageFileFor(dir, extensionId)
            val map = readStringMap(file).toMutableMap()
            val (nextValue, result) = transform(map[key])
            if (nextValue == null) map.remove(key) else map[key] = nextValue
            SafeJsonFiles.writeAtomic(file, json.encodeToString(map))
            return result
        }
    }

    fun storageRemove(extensionId: String, key: String) = storageSet(extensionId, key, null)

    fun storageClear(extensionId: String) {
        synchronized(lock) {
            NovelBookHostBridge.clearVolatileCache(extensionId)
            val dir = rootDir ?: return
            storageFileFor(dir, extensionId).delete()
        }
    }

    private fun reloadLocked(dir: File) {
        val installed = SafeJsonFiles.readOrRecover(
            file = File(dir, "installed.json"),
            defaultValue = { emptyList() },
            parse = { text -> json.decodeFromString<List<NovelBookExtension>>(text) },
        ).filter { ext ->
            File(ext.installDirPath).isDirectory &&
                NovelBookExtensionPolicy.isSupportedType(ext.metadata.type) &&
                !ext.metadata.encrypt
        }.map { ext -> hydrateConfigMetadataFromManifest(ext) }
        // Drop the retired placeholder video catalog cached by older APKs;
        // the real Extensions/video.json catalog syncs as a built-in repo.
        val cachedRepos = SafeJsonFiles.readOrRecover(
            file = File(dir, "repos.json"),
            defaultValue = { emptyList() },
            parse = { text -> json.decodeFromString<List<NovelBookRepo>>(text) },
        ).filterNot { it.url.equals(NovelBookMahoaCodec.LEGACY_VIDEO_CATALOG, ignoreCase = true) }
        val repoItems = cachedRepos.associate { repo ->
            val cached = SafeJsonFiles.readOrRecover(
                file = repoCacheFileFor(dir, repo.url),
                defaultValue = { emptyList() },
                parse = { text -> json.decodeFromString<List<NovelBookRepoItem>>(text) },
            )
            // Hide the retired built-in demo package if an older catalog
            // cache still lists it under the video catalog.
            repo.url to if (repo.url.equals(NovelBookMahoaCodec.VIDEO_CATALOG, ignoreCase = true)) {
                cached.filterNot { it.path.equals(NovelBookMahoaCodec.VIDEO_PACKAGE, ignoreCase = true) }
            } else cached
        }
        val repos = cachedRepos
        val configs = installed.associate { ext ->
            ext.id to readStringMap(configFileFor(dir, ext.id))
        }
        _state.value = NovelBookStoreSnapshot(
            installed = installed,
            repos = repos,
            repoItems = repoItems,
            configValues = configs,
        )
    }

    private fun hydrateConfigMetadataFromManifest(ext: NovelBookExtension): NovelBookExtension {
        if (!ext.scripts.config.isNullOrBlank() && !ext.scripts.action.isNullOrBlank()) return ext
        val root = File(ext.installDirPath)
        val manifestFile = File(root, "plugin.json")
        if (!manifestFile.isFile) return ext
        val manifest = runCatching {
            json.parseToJsonElement(manifestFile.readText(Charsets.UTF_8).removePrefix("\uFEFF")).jsonObject
        }.getOrNull() ?: return ext
        val scriptObj = manifest.optObj("script")
        fun validScript(raw: String?): String? {
            val clean = raw?.trim()?.removePrefix("./")?.removePrefix("/") ?: return null
            if (clean.isBlank() || clean.contains("..")) return null
            return clean.takeIf { File(root, "src/$clean").isFile || File(root, clean).isFile }
        }
        val configScript = ext.scripts.config ?: validScript(
            scriptObj?.optStr("config")?.ifBlank { scriptObj.optStr("setting") },
        )
        val actionScript = ext.scripts.action ?: validScript(scriptObj?.optStr("action"))
        val refreshedFields = if (ext.configFields.isNotEmpty()) ext.configFields else {
            NovelBookExtensionInstaller.parseConfigFields(
                manifest.optObj("config") ?: manifest.optObj("setting") ?: manifest.optObj("settings"),
            )
        }
        if (configScript == ext.scripts.config && actionScript == ext.scripts.action && refreshedFields == ext.configFields) {
            return ext
        }
        return ext.copy(
            scripts = ext.scripts.copy(config = configScript, action = actionScript),
            configFields = refreshedFields,
        )
    }

    private fun saveInstalledLocked(dir: File, list: List<NovelBookExtension>) {
        SafeJsonFiles.writeAtomic(File(dir, "installed.json"), json.encodeToString(list))
    }

    private fun saveReposLocked(dir: File, list: List<NovelBookRepo>) {
        SafeJsonFiles.writeAtomic(File(dir, "repos.json"), json.encodeToString(list))
    }

    private fun saveRepoItemsLocked(dir: File, repoUrl: String, items: List<NovelBookRepoItem>) {
        SafeJsonFiles.writeAtomic(repoCacheFileFor(dir, repoUrl), json.encodeToString(items))
    }

    private fun readStringMap(file: File): Map<String, String> =
        SafeJsonFiles.readOrRecover(
            file = file,
            defaultValue = { emptyMap() },
            parse = { text -> json.decodeFromString<Map<String, String>>(text) },
        )

    private fun configFileFor(dir: File, extensionId: String): File =
        File(dir, "config/${sanitizeId(extensionId)}.json")

    private fun storageFileFor(dir: File, extensionId: String): File =
        File(dir, "storage/${sanitizeId(extensionId)}.json")

    private fun repoCacheFileFor(dir: File, repoUrl: String): File =
        File(dir, "repo_cache/${sha1Hex(repoUrl)}.json")

    internal fun sanitizeId(raw: String): String =
        raw.lowercase().replace(Regex("[^a-z0-9._-]+"), "_").trim('_').ifBlank { "ext" }

    private fun sha1Hex(text: String): String =
        MessageDigest.getInstance("SHA-1").digest(text.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
}
