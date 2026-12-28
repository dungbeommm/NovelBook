package com.novel.book.app.presentation

import android.net.Uri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import com.novel.book.app.engine.extensions.NovelBookBookItem
import com.novel.book.app.engine.extensions.NovelBookExtension
import com.novel.book.app.engine.extensions.NovelBookExtensionInstaller
import com.novel.book.app.engine.extensions.NovelBookExtensionStore
import com.novel.book.app.engine.extensions.NovelBookJsEngine
import com.novel.book.app.engine.extensions.NovelBookRepoItem
import com.novel.book.app.engine.extensions.NovelBookBulkMode
import com.novel.book.app.engine.extensions.NovelBookBulkConfirmation
import com.novel.book.app.engine.extensions.novelBookRepoBatchItems
import com.novel.book.app.engine.extensions.sameBatchArchive
import com.novel.book.app.engine.extensions.NovelBookTab
import com.novel.book.app.model.WebSearchHit

internal data class NovelBookOperationNotice(val message: String, val isError: Boolean, val catalog: Boolean)

fun PlayerViewModel.clearNovelBookBanner() {
    updateUiState {
        it.copy(novelbook = it.novelbook.copy(statusMessage = null, errorMessage = null))
    }
}

fun PlayerViewModel.selectNovelBookCatalogRepo(repoUrl: String) {
    updateUiState { it.copy(novelbook = it.novelbook.copy(catalogRepoUrl = repoUrl)) }
}

private val autoRefreshReposLock = Any()
private var lastAutoRefreshReposAtMs: Long? = null
private var autoRefreshingRepos: Boolean = false

private const val AUTO_REFRESH_REPOS_COOLDOWN_MS = 15_000L

/**
 * Tự động làm mới toàn bộ danh sách kho tiện ích ở nền khi người dùng mở mục Tiện ích mở rộng
 * để phát hiện extension mới tải lên, cập nhật icon JSON và bản cập nhật mới.
 */
fun PlayerViewModel.autoRefreshNovelBookRepos(force: Boolean = false) {
    val now = android.os.SystemClock.elapsedRealtime()
    synchronized(autoRefreshReposLock) {
        val state = ui.value.novelbook
        if (autoRefreshingRepos || state.bulkInstall?.running == true) return
        val last = lastAutoRefreshReposAtMs
        if (!force && last != null && now - last < AUTO_REFRESH_REPOS_COOLDOWN_MS) return
        autoRefreshingRepos = true
    }
    launchIoJob {
        val syncedList = runCatching {
            NovelBookExtensionInstaller.refreshAllRepos(appCtx())
        }.onFailure { if (it is CancellationException) throw it }
            .getOrNull() ?: return@launchIoJob
        updateUiState {
            val snapshot = NovelBookExtensionStore.snapshot()
            val currentRepoUrl = it.novelbook.catalogRepoUrl
            val keepCurrent = snapshot.repos.any { repo -> repo.url.equals(currentRepoUrl, ignoreCase = true) }
            it.copy(
                novelbook = it.novelbook.copy(
                    repos = snapshot.repos,
                    repoItems = snapshot.repoItems,
                    catalogRepoUrl = if (keepCurrent) currentRepoUrl
                        else com.novel.book.app.engine.extensions.NovelBookMahoaCodec.TRUYEN_CHU_CATALOG_URL,
                )
            )
        }
        if (syncedList.isNotEmpty()) refreshExtensionStatus(refreshVoices = false)
    }.invokeOnCompletion {
        // Also release on failure/cancellation before the coroutine body starts.
        // Reopening immediately after a failed refresh should not launch another.
        synchronized(autoRefreshReposLock) {
            lastAutoRefreshReposAtMs = android.os.SystemClock.elapsedRealtime()
            autoRefreshingRepos = false
        }
    }
}

fun PlayerViewModel.syncBuiltInNovelBookRepos() = syncBuiltInNovelBookRepos(null)

internal fun PlayerViewModel.syncBuiltInNovelBookRepos(feedback: ((String, Boolean) -> Unit)?) {
    synchronized(this) {
        if (ui.value.novelbook.installingUrl != null || ui.value.novelbook.bulkInstall?.running == true) return
        updateUiState {
            it.copy(
                novelbook = it.novelbook.copy(
                    installingUrl = com.novel.book.app.engine.extensions.NovelBookMahoaCodec.TRUYEN_CHU_CATALOG_URL,
                    installProgress = -1,
                    statusMessage = null,
                    errorMessage = null,
                )
            )
        }
    }
    launchIo {
        runCatching {
            NovelBookExtensionInstaller.syncBuiltInRepos(appCtx())
        }.onSuccess { syncedList ->
            refreshExtensionStatus()
            val totalItems = syncedList.sumOf { it.items.size }
            updateUiState {
                val currentRepoUrl = it.novelbook.catalogRepoUrl
                val keepCurrent = NovelBookExtensionStore.snapshot().repos.any { repo ->
                    repo.url.equals(currentRepoUrl, ignoreCase = true)
                }
                it.copy(
                    novelbook = it.novelbook.copy(
                        installingUrl = null,
                        installProgress = -1,
                        catalogRepoUrl = if (keepCurrent) currentRepoUrl else com.novel.book.app.engine.extensions.NovelBookMahoaCodec.TRUYEN_CHU_CATALOG_URL,
                        statusMessage = "Đã đồng bộ ${syncedList.size} mục kho (${totalItems} tiện ích)",
                        errorMessage = null,
                    )
                )
            }
            feedback?.invoke("Đã đồng bộ ${syncedList.size} mục kho (${totalItems} tiện ích)", false)
        }.onFailure { err ->
            updateUiState {
                it.copy(
                    novelbook = it.novelbook.copy(
                        installingUrl = null,
                        installProgress = -1,
                        errorMessage = err.message ?: "Không tải được kho tiện ích mặc định.",
                    )
                )
            }
            feedback?.invoke(err.message ?: "Không tải được kho tiện ích mặc định.", true)
        }
    }
}

fun PlayerViewModel.setNovelBookCatalogFilter(query: String) {
    updateUiState { it.copy(novelbook = it.novelbook.copy(catalogFilterQuery = query)) }
}

fun PlayerViewModel.openSettingsRoute(route: String, requireQuickStart: Boolean = false) {
    updateUiState {
        it.copy(
            sheet = null,
            pasteOpen = false,
            standaloneSettingsRoute = route,
            quickStartRequired = requireQuickStart,
        )
    }
}

internal fun PlayerViewModel.dismissStandaloneSettings() {
    updateUiState { it.copy(standaloneSettingsRoute = null) }
}

fun PlayerViewModel.openExtensionsSettings() {
    openSettingsRoute(com.novel.book.app.presentation.screens.SettingsRoute.EXTENSIONS)
}

fun PlayerViewModel.consumePendingSettingsRoute() {
    updateUiState { it.copy(pendingSettingsRoute = null) }
}

fun PlayerViewModel.addOrDownloadNovelBookUrl(rawUrl: String) = addOrDownloadNovelBookUrl(rawUrl, null)

internal fun PlayerViewModel.addOrDownloadNovelBookUrl(rawUrl: String, feedback: ((String, Boolean) -> Unit)?) {
    val clean = rawUrl.trim()
    if (clean.isBlank()) return
    synchronized(this) {
        if (ui.value.novelbook.installingUrl != null || ui.value.novelbook.bulkInstall?.running == true) return
        updateUiState {
            it.copy(
                novelbook = it.novelbook.copy(
                    installingUrl = clean,
                    installProgress = -1,
                    statusMessage = null,
                    errorMessage = null,
                )
            )
        }
    }
    launchIo {
        runCatching {
            NovelBookExtensionInstaller.addOrInstallFromUrl(appCtx(), clean) { pct ->
                updateUiState {
                    it.copy(novelbook = it.novelbook.copy(installProgress = pct))
                }
            }
        }.onSuccess { outcome ->
            refreshExtensionStatus()
            reloadWebSearchSources()
            val msg = when (outcome) {
                is NovelBookExtensionInstaller.InstallOutcome.RepoSynced -> buildString {
                    append("Đã thêm kho \"${outcome.repo.name}\" (${outcome.items.size} tiện ích)")
                    if (outcome.skippedNonNovelCount > 0) {
                        append(" · đã bỏ qua ${outcome.skippedNonNovelCount} mục không hỗ trợ")
                    }
                }
                is NovelBookExtensionInstaller.InstallOutcome.ExtensionInstalled ->
                    "Đã cài extension \"${outcome.extension.metadata.name}\" (v${outcome.extension.metadata.version})"
            }
            updateUiState { current ->
                val imported = outcome as? NovelBookExtensionInstaller.InstallOutcome.RepoSynced
                val snapshot = if (imported != null) NovelBookExtensionStore.snapshot() else null
                val selected = imported?.repo?.url?.takeIf { url ->
                    current.videoUnlocked || !url.equals(
                        com.novel.book.app.engine.extensions.NovelBookMahoaCodec.VIDEO_CATALOG, ignoreCase = true,
                    )
                }
                val changed = selected != null && !selected.equals(current.novelbook.catalogRepoUrl, ignoreCase = true)
                current.copy(
                    novelbook = current.novelbook.copy(
                        installingUrl = null,
                        installProgress = -1,
                        repos = snapshot?.repos ?: current.novelbook.repos,
                        repoItems = snapshot?.repoItems ?: current.novelbook.repoItems,
                        catalogRepoUrl = selected ?: current.novelbook.catalogRepoUrl,
                        catalogFilterQuery = if (changed) "" else current.novelbook.catalogFilterQuery,
                        statusMessage = msg,
                        errorMessage = null,
                    )
                )
            }
            feedback?.invoke(msg, false)
        }.onFailure { err ->
            updateUiState {
                it.copy(
                    novelbook = it.novelbook.copy(
                        installingUrl = null,
                        installProgress = -1,
                        errorMessage = err.message ?: "Không tải được từ liên kết này.",
                    )
                )
            }
            feedback?.invoke(err.message ?: "Không tải được từ liên kết này.", true)
        }
    }
}

fun PlayerViewModel.importNovelBookZipUri(uri: Uri) = importNovelBookZipUri(uri, null)

internal fun PlayerViewModel.importNovelBookZipUri(uri: Uri, feedback: ((String, Boolean) -> Unit)?) {
    synchronized(this) {
        if (ui.value.novelbook.installingUrl != null || ui.value.novelbook.bulkInstall?.running == true) return
        updateUiState {
            it.copy(
                novelbook = it.novelbook.copy(
                    installingUrl = "Tệp ZIP cục bộ",
                    installProgress = -1,
                    statusMessage = null,
                    errorMessage = null,
                )
            )
        }
    }
    launchIo {
        runCatching {
            val stream = appCtx().contentResolver.openInputStream(uri)
                ?: throw IllegalStateException("Không mở được tệp ZIP đã chọn.")
            stream.use { input ->
                NovelBookExtensionInstaller.installFromZipStream(appCtx(), input, uri.toString())
            }
        }.onSuccess { ext ->
            refreshExtensionStatus()
            reloadWebSearchSources()
            updateUiState {
                it.copy(
                    novelbook = it.novelbook.copy(
                        installingUrl = null,
                        installProgress = -1,
                        statusMessage = "Đã cài extension \"${ext.metadata.name}\" (v${ext.metadata.version})",
                        errorMessage = null,
                    )
                )
            }
            feedback?.invoke("Đã cài extension \"${ext.metadata.name}\" (v${ext.metadata.version})", false)
        }.onFailure { err ->
            updateUiState {
                it.copy(
                    novelbook = it.novelbook.copy(
                        installingUrl = null,
                        installProgress = -1,
                        errorMessage = err.message ?: "Không cài được gói ZIP.",
                    )
                )
            }
            feedback?.invoke(err.message ?: "Không cài được gói ZIP.", true)
        }
    }
}

fun PlayerViewModel.refreshNovelBookRepo(repoUrl: String) = refreshNovelBookRepo(repoUrl, null)

internal fun PlayerViewModel.refreshNovelBookRepo(repoUrl: String, feedback: ((String, Boolean) -> Unit)?) {
    val current = ui.value.novelbook
    if (current.bulkInstall?.running == true || repoUrl in current.busyKeys) return
    // Claim the active tab before dispatching so the toolbar and pull share a single request.
    updateUiState {
        it.copy(
            novelbook = it.novelbook.copy(
                busyKeys = it.novelbook.busyKeys + repoUrl,
                errorMessage = null,
            ),
        )
    }
    launchIo {
        val prevPaths = current.repoItems[repoUrl].orEmpty().mapTo(HashSet()) { it.path }
        runCatching {
            NovelBookExtensionInstaller.refreshRepo(appCtx(), repoUrl)
        }.onSuccess { synced ->
            val snapshot = NovelBookExtensionStore.snapshot()
            val eligiblePaths = novelBookRepoBatchItems(
                synced.items, snapshot.installed, NovelBookBulkMode.COMBINED,
            ).mapTo(HashSet()) { it.path }
            val otherRepoPaths = snapshot.repoItems.filterKeys { it != repoUrl }
                .values.flatten().mapTo(HashSet()) { it.path }
            val staleErrorPaths = prevPaths - eligiblePaths - otherRepoPaths
            updateUiState {
                it.copy(
                    novelbook = it.novelbook.copy(
                        repos = snapshot.repos,
                        repoItems = snapshot.repoItems,
                        busyKeys = it.novelbook.busyKeys - repoUrl,
                        itemErrors = it.novelbook.itemErrors - staleErrorPaths,
                        statusMessage = "Đã làm mới kho \"${synced.repo.name}\" (${synced.items.size} tiện ích)",
                    )
                )
            }
            refreshExtensionStatus()
            feedback?.invoke("Đã làm mới kho \"${synced.repo.name}\" (${synced.items.size} tiện ích)", false)
        }.onFailure { err ->
            updateUiState {
                it.copy(
                    novelbook = it.novelbook.copy(
                        busyKeys = it.novelbook.busyKeys - repoUrl,
                        errorMessage = err.message ?: "Không làm mới được kho.",
                    )
                )
            }
            feedback?.invoke(err.message ?: "Không làm mới được kho.", true)
        }
    }
}

fun PlayerViewModel.removeNovelBookRepo(repoUrl: String) {
    synchronized(this) {
        val state = ui.value.novelbook
        if (state.bulkInstall?.running == true || repoUrl in state.busyKeys) return
        updateUiState { it.copy(novelbook = it.novelbook.copy(busyKeys = it.novelbook.busyKeys + repoUrl)) }
    }
    launchIo {
        try {
            NovelBookExtensionStore.init(appCtx())
            NovelBookExtensionStore.removeRepo(repoUrl)
            refreshExtensionStatus()
        } finally {
            updateUiState { it.copy(novelbook = it.novelbook.copy(busyKeys = it.novelbook.busyKeys - repoUrl)) }
        }
    }
}

fun PlayerViewModel.installNovelBookRepoItem(item: NovelBookRepoItem) = installNovelBookRepoItem(item, null)

internal fun PlayerViewModel.installNovelBookRepoItem(item: NovelBookRepoItem, feedback: ((String, Boolean) -> Unit)?) {
    val itemKey = item.path
    synchronized(this) {
        if (itemKey in ui.value.novelbook.busyKeys || ui.value.novelbook.bulkInstall?.running == true) return
        updateUiState {
            it.copy(
                novelbook = it.novelbook.copy(
                    busyKeys = it.novelbook.busyKeys + itemKey,
                    itemErrors = it.novelbook.itemErrors - itemKey,
                    statusMessage = null,
                    errorMessage = null,
                )
            )
        }
    }
    launchIo {
        runCatching {
            NovelBookExtensionInstaller.installRepoItem(appCtx(), item)
        }.onSuccess { ext ->
            val snapshot = NovelBookExtensionStore.snapshot()
            updateUiState {
                it.copy(
                    novelbook = it.novelbook.copy(
                        installed = snapshot.installed,
                        configValues = snapshot.configValues,
                        busyKeys = it.novelbook.busyKeys - itemKey,
                        itemErrors = it.novelbook.itemErrors - itemKey,
                        statusMessage = "Đã cài \"${ext.metadata.name}\" (v${ext.metadata.version})",
                    )
                )
            }
            refreshExtensionStatus()
            reloadWebSearchSources()
            feedback?.invoke("Đã cài \"${ext.metadata.name}\" (v${ext.metadata.version})", false)
        }.onFailure { err ->
            val reason = err.message?.takeIf { it.isNotBlank() }
                ?: "Tải extension \"${item.name}\" thất bại."
            updateUiState {
                it.copy(
                    novelbook = it.novelbook.copy(
                        busyKeys = it.novelbook.busyKeys - itemKey,
                        itemErrors = it.novelbook.itemErrors + (itemKey to reason),
                        errorMessage = "${item.name}: $reason",
                    )
                )
            }
            feedback?.invoke("${item.name}: $reason", true)
        }
    }
}

/** A deliberate catalog-only batch. Stop requests finish the active ZIP safely. */
fun PlayerViewModel.installAllNovelBookRepoItems(
    repoUrl: String,
    confirmedItems: List<NovelBookRepoItem>,
    mode: NovelBookBulkMode = NovelBookBulkMode.MISSING,
) {
    val items: List<NovelBookRepoItem>
    synchronized(this) {
        val state = ui.value.novelbook
        if (state.bulkInstall?.running == true || state.installingUrl != null || state.busyKeys.isNotEmpty()) return
        val repo = state.repos.firstOrNull { it.url == repoUrl } ?: return
        items = novelBookRepoBatchItems(
            state.repoItems[repoUrl].orEmpty().filter { item ->
                item.repoUrl == repoUrl && confirmedItems.any { it.sameBatchArchive(item) }
            },
            state.installed, mode, state.itemErrors.keys,
        )
        if (items.isEmpty()) return
        updateUiState {
            it.copy(novelbook = it.novelbook.copy(
                bulkInstall = NovelBookBulkInstallState(repoName = repo.name, total = items.size, repoUrl = repoUrl, mode = mode),
                busyKeys = it.novelbook.busyKeys + items.map { item -> item.path },
                statusMessage = null, errorMessage = null,
            ))
        }
    }
    launchIo {
        var installedCount = 0
        var failedCount = 0
        var skippedCount = 0
        try {
            NovelBookExtensionStore.init(appCtx())
            for (item in items) {
                if (ui.value.novelbook.bulkInstall?.cancelRequested == true) break
                updateUiState {
                    it.copy(novelbook = it.novelbook.copy(
                        bulkInstall = it.novelbook.bulkInstall?.copy(currentName = item.name),
                    ))
                }
                var failure: String? = null
                try {
                    val result = NovelBookExtensionInstaller.installBulkRepoItem(
                        appCtx(), NovelBookBulkConfirmation(repoUrl, item, mode),
                    )
                    if (result == null) skippedCount++ else installedCount++
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    failedCount++
                    failure = e.message?.takeIf { it.isNotBlank() } ?: "Tải tiện ích thất bại."
                }
                val snapshot = NovelBookExtensionStore.snapshot()
                updateUiState {
                    val book = it.novelbook
                    it.copy(novelbook = book.copy(
                        installed = snapshot.installed,
                        configValues = snapshot.configValues,
                        busyKeys = book.busyKeys - item.path,
                        itemErrors = if (failure != null) book.itemErrors + (item.path to failure!!) else book.itemErrors - item.path,
                        bulkInstall = book.bulkInstall?.copy(
                            installed = installedCount, failed = failedCount, skipped = skippedCount,
                            currentName = null,
                        ),
                    ))
                }
            }
        } finally {
            val progress = ui.value.novelbook.bulkInstall
            val stopped = progress?.cancelRequested == true || installedCount + failedCount + skippedCount < items.size
            val message = buildString {
                append(if (stopped) "Đã dừng tải" else "Đã tải xong")
                append(" · $installedCount đã cài · $failedCount lỗi")
                if (skippedCount > 0) append(" · $skippedCount bỏ qua")
                val remaining = items.size - installedCount - failedCount - skippedCount
                if (remaining > 0) append(" · $remaining chưa tải")
            }
            updateUiState {
                val book = it.novelbook
                it.copy(novelbook = book.copy(
                    busyKeys = book.busyKeys - items.map { item -> item.path }.toSet(),
                    bulkInstall = book.bulkInstall?.copy(
                        installed = installedCount, failed = failedCount, skipped = skippedCount,
                        currentName = null, running = false, cancelRequested = stopped,
                    ),
                    statusMessage = message,
                ))
            }
            postCatalogNotice(message, failedCount > 0)
            // Refresh only once for the whole batch, not after every archive.
            refreshExtensionStatus()
            reloadWebSearchSources()
        }
    }
}

fun PlayerViewModel.stopAllNovelBookRepoItems() {
    updateUiState {
        val bulk = it.novelbook.bulkInstall
        if (bulk?.running != true) it
        else it.copy(novelbook = it.novelbook.copy(bulkInstall = bulk.copy(cancelRequested = true)))
    }
}

fun PlayerViewModel.toggleNovelBookExtension(id: String, enabled: Boolean) {
    launchIo {
        NovelBookExtensionStore.init(appCtx())
        NovelBookExtensionStore.setEnabled(id, enabled)
        refreshExtensionStatus()
        reloadWebSearchSources()
    }
}

fun PlayerViewModel.removeNovelBookExtension(id: String) = removeNovelBookExtension(id, null)

internal fun PlayerViewModel.removeNovelBookExtension(id: String, feedback: ((String, Boolean) -> Unit)?) {
    synchronized(this) {
        val state = ui.value.novelbook
        if (state.bulkInstall?.running == true || state.busyKeys.isNotEmpty() || state.installingUrl != null) return
        updateUiState { it.copy(novelbook = it.novelbook.copy(busyKeys = it.novelbook.busyKeys + id)) }
    }
    launchIo {
        try {
            NovelBookExtensionStore.init(appCtx())
            val name = NovelBookExtensionStore.findById(id)?.metadata?.name ?: id
            NovelBookExtensionStore.removeExtension(id)
            refreshExtensionStatus()
            reloadWebSearchSources()
            updateUiState {
                it.copy(novelbook = it.novelbook.copy(statusMessage = "Đã xoá extension \"$name\""))
            }
            feedback?.invoke("Đã xoá extension \"$name\"", false)
        } finally {
            updateUiState { it.copy(novelbook = it.novelbook.copy(busyKeys = it.novelbook.busyKeys - id)) }
        }
    }
}

fun PlayerViewModel.updateNovelBookConfig(id: String, values: Map<String, String>) = updateNovelBookConfig(id, values, null)

internal fun PlayerViewModel.updateNovelBookConfig(id: String, values: Map<String, String>, feedback: ((String, Boolean) -> Unit)?) {
    launchIo {
        NovelBookExtensionStore.init(appCtx())
        NovelBookExtensionStore.setConfigValues(id, values)
        refreshExtensionStatus()
        updateUiState {
            it.copy(novelbook = it.novelbook.copy(statusMessage = "Đã lưu cấu hình extension"))
        }
        feedback?.invoke("Đã lưu cấu hình extension", false)
    }
}

fun PlayerViewModel.openNovelBookExplore(ext: NovelBookExtension) {
    exploreJob?.cancel()
    updateUiState {
        it.copy(
            novelbook = it.novelbook.copy(
                exploreExt = ext,
                exploreTabs = emptyList(),
                exploreGenreTabs = emptyList(),
                exploreSelectedTab = null,
                exploreItems = emptyList(),
                exploreNextPage = null,
                exploreLoading = true,
                exploreLoadingMore = false,
                exploreError = null,
            )
        )
    }
    exploreJob = launchIoJob {
        runCatching {
            coroutineScope {
                val homeDef = async { runCatching { NovelBookJsEngine.home(ext) }.getOrDefault(emptyList()) }
                val genreDef = async { runCatching { NovelBookJsEngine.genre(ext) }.getOrDefault(emptyList()) }
                homeDef.await() to genreDef.await()
            }
        }.onSuccess { (homeTabs, genreTabs) ->
            if (currentUi().novelbook.exploreExt?.id != ext.id) return@onSuccess
            val firstTab = homeTabs.firstOrNull() ?: genreTabs.firstOrNull()
            updateUiState {
                it.copy(
                    novelbook = it.novelbook.copy(
                        exploreTabs = homeTabs,
                        exploreGenreTabs = genreTabs,
                        exploreSelectedTab = firstTab,
                        exploreLoading = firstTab != null,
                        exploreError = if (firstTab == null) "Extension này chưa có mục Khám phá (home/genre)." else null,
                    )
                )
            }
            if (firstTab != null) loadExploreTabPage(ext, firstTab, page = "", append = false)
        }.onFailure { err ->
            if (currentUi().novelbook.exploreExt?.id != ext.id) return@onFailure
            updateUiState {
                it.copy(
                    novelbook = it.novelbook.copy(
                        exploreLoading = false,
                        exploreError = err.message ?: "Không tải được danh mục của extension.",
                    )
                )
            }
        }
    }
}

fun PlayerViewModel.closeNovelBookExplore() {
    exploreJob?.cancel()
    exploreJob = null
    updateUiState {
        it.copy(
            novelbook = it.novelbook.copy(
                exploreExt = null,
                exploreTabs = emptyList(),
                exploreGenreTabs = emptyList(),
                exploreSelectedTab = null,
                exploreItems = emptyList(),
                exploreNextPage = null,
                exploreLoading = false,
                exploreLoadingMore = false,
                exploreError = null,
            )
        )
    }
}

fun PlayerViewModel.selectNovelBookExploreTab(tab: NovelBookTab) {
    val ext = currentUi().novelbook.exploreExt ?: return
    exploreJob?.cancel()
    updateUiState {
        it.copy(
            novelbook = it.novelbook.copy(
                exploreSelectedTab = tab,
                exploreItems = emptyList(),
                exploreNextPage = null,
                exploreLoading = true,
                exploreLoadingMore = false,
                exploreError = null,
            )
        )
    }
    exploreJob = launchIoJob { loadExploreTabPage(ext, tab, page = "", append = false) }
}

fun PlayerViewModel.loadMoreNovelBookExplore() {
    val st = currentUi().novelbook
    val ext = st.exploreExt ?: return
    val tab = st.exploreSelectedTab ?: return
    val nextPage = st.exploreNextPage?.takeIf { it.isNotBlank() } ?: return
    if (st.exploreLoading || st.exploreLoadingMore) return
    exploreJob?.cancel()
    updateUiState {
        it.copy(novelbook = it.novelbook.copy(exploreLoadingMore = true, exploreError = null))
    }
    exploreJob = launchIoJob { loadExploreTabPage(ext, tab, page = nextPage, append = true) }
}

fun PlayerViewModel.playNovelBookExploreItem(item: NovelBookBookItem) {
    val ext = currentUi().novelbook.exploreExt
    val sourceLabel = ext?.effectiveDomain()?.ifBlank { ext.metadata.name }
        ?: item.host.removePrefix("https://").removePrefix("www.").substringBefore('/')
    closeNovelBookExplore()
    playFirstChapter(
        WebSearchHit(
            title = item.name,
            url = item.link,
            author = item.description,
            coverUrl = item.cover,
            source = sourceLabel,
            extensionId = ext?.id,
        )
    )
}

private suspend fun PlayerViewModel.loadExploreTabPage(
    ext: NovelBookExtension,
    tab: NovelBookTab,
    page: String,
    append: Boolean,
) {
    runCatching {
        NovelBookJsEngine.browseTab(ext, tab.script, tab.input, page)
    }.onSuccess { paged ->
        val cur = currentUi().novelbook
        if (cur.exploreExt?.id != ext.id || cur.exploreSelectedTab != tab) return@onSuccess
        val combined = if (append) {
            (cur.exploreItems + paged.items).distinctBy { it.link }
        } else {
            paged.items.distinctBy { it.link }
        }
        updateUiState {
            it.copy(
                novelbook = it.novelbook.copy(
                    exploreItems = combined,
                    exploreNextPage = paged.next,
                    exploreLoading = false,
                    exploreLoadingMore = false,
                    exploreError = if (combined.isEmpty()) "Mục này chưa có truyện." else null,
                )
            )
        }
    }.onFailure { err ->
        val cur = currentUi().novelbook
        if (cur.exploreExt?.id != ext.id || cur.exploreSelectedTab != tab) return@onFailure
        updateUiState {
            it.copy(
                novelbook = it.novelbook.copy(
                    exploreLoading = false,
                    exploreLoadingMore = false,
                    exploreError = err.message ?: "Không tải được danh sách truyện.",
                )
            )
        }
    }
}
