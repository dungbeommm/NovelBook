@file:OptIn(
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
)
package com.novel.book.app.presentation.screens
import com.novel.book.app.presentation.components.ReaderPullToRefresh
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import coil.Coil
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Precision
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.novel.book.app.engine.extensions.NovelBookBookItem
import com.novel.book.app.engine.extensions.NovelBookConfigDiscovery
import com.novel.book.app.engine.extensions.NovelBookExtension
import com.novel.book.app.engine.extensions.NovelBookExtensionPolicy
import com.novel.book.app.engine.extensions.NovelBookMahoaCodec
import com.novel.book.app.engine.extensions.NovelBookJsEngine
import com.novel.book.app.engine.extensions.NovelBookRepo
import com.novel.book.app.engine.extensions.NovelBookRepoItem
import com.novel.book.app.engine.extensions.NovelBookBulkMode
import com.novel.book.app.engine.extensions.novelBookRepoBatchItems
import com.novel.book.app.engine.extensions.sameBatchArchive
import com.novel.book.app.presentation.PlayerViewModel
import com.novel.book.app.presentation.LocalBottomBarInset
import com.novel.book.app.presentation.LocalReaderBlurEnabled
import com.novel.book.app.presentation.UiState
import com.novel.book.app.presentation.addOrDownloadNovelBookUrl
import com.novel.book.app.presentation.clearNovelBookBanner
import com.novel.book.app.presentation.closeNovelBookExplore
import com.novel.book.app.presentation.components.CoverArt
import com.novel.book.app.presentation.components.LocalFixedWallpaperBackdrop
import com.novel.book.app.presentation.components.LocalPageWallpaperBackdrop
import com.novel.book.app.presentation.components.rememberSolidMaterialBackdrop
import com.novel.book.app.presentation.components.ReaderIcons
import com.novel.book.app.presentation.ReaderAnchoredPopup
import com.novel.book.app.presentation.ReaderGlassHeaderButton
import com.novel.book.app.presentation.useMiuixGlass
import com.novel.book.app.presentation.components.ReaderSearchField
import com.novel.book.app.presentation.components.ReaderSwitch
import com.novel.book.app.presentation.components.SectionLabel
import com.novel.book.app.presentation.components.noGrayClick
import com.novel.book.app.presentation.importNovelBookZipUri
import com.novel.book.app.presentation.installNovelBookRepoItem
import com.novel.book.app.presentation.installAllNovelBookRepoItems
import com.novel.book.app.presentation.stopAllNovelBookRepoItems
import com.novel.book.app.presentation.loadMoreNovelBookExplore
import com.novel.book.app.presentation.openNovelBookExplore
import com.novel.book.app.presentation.openStoryDetailFromExplore
import com.novel.book.app.presentation.playNovelBookExploreItem
import com.novel.book.app.presentation.refreshNovelBookRepo
import com.novel.book.app.presentation.removeNovelBookExtension
import com.novel.book.app.presentation.removeNovelBookRepo
import com.novel.book.app.presentation.selectNovelBookCatalogRepo
import com.novel.book.app.presentation.syncBuiltInNovelBookRepos
import com.novel.book.app.presentation.autoRefreshNovelBookRepos
import com.novel.book.app.presentation.selectNovelBookExploreTab
import com.novel.book.app.presentation.setNovelBookCatalogFilter
import com.novel.book.app.presentation.toggleNovelBookExtension
import com.novel.book.app.presentation.updateNovelBookConfig
import com.novel.book.app.presentation.components.ReaderButton as Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Button as MiuixButton
import top.yukonga.miuix.kmp.basic.BasicComponent
import com.novel.book.app.presentation.components.readerCardMaterial
import com.novel.book.app.presentation.components.WallpaperCard as Card
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Icon
import com.novel.book.app.presentation.components.ReaderIconButton as IconButton
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.Surface
import com.novel.book.app.presentation.components.ReaderMaterialSurface
import com.novel.book.app.presentation.components.ReaderFilterTabs
import top.yukonga.miuix.kmp.basic.Text
import com.novel.book.app.presentation.components.ReaderTextButton as TextButton
import com.novel.book.app.presentation.components.ReaderThemedTextField as TextField
import top.yukonga.miuix.kmp.basic.TextFieldDefaults
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.novel.book.app.presentation.ReaderBottomSheet
import com.novel.book.app.presentation.ReaderDialog
import com.novel.book.app.presentation.components.readerModalTextButtonColors
import com.novel.book.app.presentation.components.readerModalButtonColors
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassPopupItem
import top.yukonga.miuix.kmp.glass.GlassRenderer
import top.yukonga.miuix.kmp.glass.GlassTabRowDefaults
import top.yukonga.miuix.kmp.glass.GlassSegmentedTabRowDefaults
import top.yukonga.miuix.kmp.glass.LocalGlassRenderer
import top.yukonga.miuix.kmp.glass.glassPanel
import top.yukonga.miuix.kmp.glass.glassPress
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported

/**
 * Adds the NovelBook text-novel extension installer, installed manager, and repo catalog items
 * directly into the [SettingsExtensionsPage] `LazyColumn`.
 */
internal fun LazyListScope.novelbookExtensionsItems(
    vm: PlayerViewModel,
    ui: UiState,
) {
    val novelbook = ui.novelbook

    item("novelbook_section_label", contentType = "section_label") {
        Spacer(Modifier.height(6.dp))
        SectionLabel("Extension Truyện chữ (NovelBook)")
    }

    if (!novelbook.statusMessage.isNullOrBlank() || !novelbook.errorMessage.isNullOrBlank()) {
        item("novelbook_banner", contentType = "banner") {
            NovelBookBannerCard(
                message = novelbook.errorMessage ?: novelbook.statusMessage.orEmpty(),
                isError = novelbook.errorMessage != null,
                onDismiss = { vm.clearNovelBookBanner() },
            )
        }
    }

    item("novelbook_importer", contentType = "importer") {
        NovelBookImporterCard(vm = vm, ui = ui)
    }

    if (novelbook.installed.isNotEmpty()) {
        item("novelbook_installed_header", contentType = "section_label") {
            SectionLabel("Đã cài đặt (${novelbook.installed.size})")
        }
        items(novelbook.installed, key = { "novelbook_inst_${it.id}" }, contentType = { "installed_ext" }) { ext ->
            val matchingRepoItem = remember(ext, novelbook.repoItems) {
                novelbook.repoItems.values.asSequence().flatten()
                    .firstOrNull { repoItem -> NovelBookExtensionPolicy.matchesRepoItem(ext, repoItem) }
            }
            NovelBookInstalledExtensionCard(
                ext = ext,
                configValues = novelbook.configValues[ext.id].orEmpty(),
                repoUpdateItem = matchingRepoItem?.takeIf { it.version > ext.metadata.version },
                isBusy = matchingRepoItem?.path in novelbook.busyKeys,
                onToggle = { enabled -> vm.toggleNovelBookExtension(ext.id, enabled) },
                onExplore = { vm.openNovelBookExplore(ext) },
                onUpdate = { matchingRepoItem?.let { vm.installNovelBookRepoItem(it) } },
                onSaveConfig = { values -> vm.updateNovelBookConfig(ext.id, values) },
                onDelete = { vm.removeNovelBookExtension(ext.id) },
            )
        }
    }

    if (novelbook.repos.isNotEmpty()) {
        val activeRepo = novelbook.repos.firstOrNull { it.url == novelbook.catalogRepoUrl }
            ?: novelbook.repos.firstOrNull()
        val rawItems = activeRepo?.let { novelbook.repoItems[it.url].orEmpty() }.orEmpty()
        val installedByPath = rawItems.associate { item ->
            item.path to novelbook.installed.firstOrNull { ext ->
                NovelBookExtensionPolicy.matchesRepoItem(ext, item)
            }
        }
        novelbookReposCatalogItems(
            vm = vm,
            ui = ui,
            activeRepo = activeRepo,
            rawItems = rawItems,
            installedByPath = installedByPath,
            selectedTab = CatalogFilterTab.ALL,
        )
    }
}

/**
 * Renders only the installed NovelBook extensions (filtered by [searchQuery]) inside
 * [SettingsExtensionsPage], keeping the main screen compact while catalog & import live in sheets.
 */
internal fun LazyListScope.novelbookInstalledExtensionsItems(
    vm: PlayerViewModel,
    ui: UiState,
    searchQuery: String,
    categoryCount: Int,
    installed: List<NovelBookExtension>,
    repoMatches: Map<String, NovelBookRepoItem?>,
    onOpenStore: () -> Unit,
    onOpenImport: () -> Unit,
) {
    val novelbook = ui.novelbook
    val q = searchQuery.trim()

    if (!novelbook.statusMessage.isNullOrBlank() || !novelbook.errorMessage.isNullOrBlank()) {
        item("novelbook_banner", contentType = "banner") {
            NovelBookBannerCard(
                message = novelbook.errorMessage ?: novelbook.statusMessage.orEmpty(),
                isError = novelbook.errorMessage != null,
                onDismiss = { vm.clearNovelBookBanner() },
            )
        }
    }

    item("novelbook_installed_header", contentType = "section_label") {
        val label = if (q.isEmpty()) {
            "Đã cài đặt ($categoryCount)"
        } else {
            "Kết quả tìm kiếm (${installed.size}/$categoryCount)"
        }
        SectionLabel(label)
    }

    if (novelbook.installed.isEmpty()) {
        item("novelbook_installed_empty", contentType = "empty") {
            val cs = MiuixTheme.colorScheme
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .readerCardMaterial(cs.surface, 22.dp)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    ReaderIcons.ThirdPartyAppsData,
                    contentDescription = null,
                    tint = cs.primary,
                    modifier = Modifier.size(32.dp),
                )
                Text(
                    text = "Chưa cài tiện ích mở rộng nào",
                    style = MiuixTheme.textStyles.title4.copy(fontWeight = FontWeight.SemiBold),
                    color = cs.onSurface,
                )
                Text(
                    text = "Mở trang tải tiện ích để cài từ kho hoặc bấm nút 3 chấm để nhập file .zip / liên kết.",
                    style = MiuixTheme.textStyles.body2,
                    color = cs.onSurfaceVariantSummary,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = onOpenStore,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColorsPrimary(),
                    ) {
                        Icon(ReaderIcons.Download, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Tải tiện ích", maxLines = 1)
                    }
                    Button(
                        onClick = onOpenImport,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(ReaderIcons.Link, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Nhập tiện ích", maxLines = 1)
                    }
                }
            }
        }
    } else if (installed.isEmpty()) {
        item("novelbook_search_empty", contentType = "empty") {
            val cs = MiuixTheme.colorScheme
            ReaderMaterialSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = cs.surfaceVariant,
            ) {
                Text(
                    text = if (categoryCount == 0) "Chưa cài tiện ích nào trong mục này."
                    else "Không tìm thấy tiện ích đã cài khớp \"$q\".",
                    modifier = Modifier.padding(16.dp),
                    style = MiuixTheme.textStyles.body2,
                    color = cs.onSurfaceVariantSummary,
                )
            }
        }
    } else {
        items(installed, key = { "novelbook_inst_${it.id}" }, contentType = { "installed_ext" }) { ext ->
            val matchingRepoItem = repoMatches[ext.id]
            NovelBookInstalledExtensionCard(
                ext = ext,
                configValues = novelbook.configValues[ext.id].orEmpty(),
                repoUpdateItem = matchingRepoItem?.takeIf { it.version > ext.metadata.version },
                fallbackIconUrl = matchingRepoItem?.icon.orEmpty(),
                isBusy = matchingRepoItem?.path in novelbook.busyKeys,
                onToggle = { enabled -> vm.toggleNovelBookExtension(ext.id, enabled) },
                onExplore = { vm.openNovelBookExplore(ext) },
                onUpdate = { matchingRepoItem?.let { vm.installNovelBookRepoItem(it) } },
                onSaveConfig = { values -> vm.updateNovelBookConfig(ext.id, values) },
                onDelete = { vm.removeNovelBookExtension(ext.id) },
            )
        }
    }
}

@Composable
internal fun NovelBookImportExtensionDialog(
    vm: PlayerViewModel,
    ui: UiState,
    show: Boolean,
    onDismiss: () -> Unit,
) {
    ReaderDialog(
        show = show,
        title = "Nhập tiện ích mở rộng",
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().imePadding().heightIn(max = 320.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            NovelBookImporterForm(vm, ui)
            TextButton(
                colors = readerModalTextButtonColors(),
                text = "Đóng",
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
                minHeight = 44.dp,
                insideMargin = PaddingValues(vertical = 8.dp),
            )
        }
    }
}

private enum class CatalogFilterTab { ALL, MISSING, UPDATABLE, INSTALLED, ADDON, WEB_NOVEL }

private val ADDON_ITEM_TYPES = setOf(
    "addon", "add-on", "extra", "utility", "tool", "plugin",
    "bridge", "link-bridge", "translate", "adblock", "module", "moduleext", "extension",
    "bosung", "bo_sung", "bổ sung",
)

internal enum class InstalledExtensionCategory(val catalogUrl: String) {
    TEXT(NovelBookMahoaCodec.TRUYEN_CHU_CATALOG_URL),
    COMICS(NovelBookMahoaCodec.TRUYEN_TRANH_CATALOG_URL),
    VOICES(NovelBookMahoaCodec.ENGINE_TTS_CATALOG_URL),
    ADDONS(NovelBookMahoaCodec.MODULE_EXT_CATALOG_URL);

    val label: String
        get() = checkNotNull(NovelBookMahoaCodec.builtInCatalogForUrl(catalogUrl)).label

    companion object {
        fun classify(extension: NovelBookExtension, item: NovelBookRepoItem?): InstalledExtensionCategory {
            val type = extension.metadata.type.trim().lowercase()
            return when {
                NovelBookExtensionPolicy.isTtsType(type) -> VOICES
                NovelBookExtensionPolicy.isComicType(type) -> COMICS
                type in ADDON_ITEM_TYPES -> ADDONS
                else -> entries.firstOrNull { it.catalogUrl.equals(item?.repoUrl, ignoreCase = true) } ?: TEXT
            }
        }
    }
}

private fun isAddonCatalogItem(item: NovelBookRepoItem): Boolean {
    val t = item.type.trim().lowercase()
    if (t in ADDON_ITEM_TYPES) return true
    val text = "${item.name} ${item.description}".lowercase()
    return text.contains("link bridge") ||
        text.contains("bổ sung") ||
        text.contains("adblock") ||
        text.contains("chặn quảng cáo") ||
        text.contains("dịch thuật") ||
        text.contains("cầu nối") ||
        NovelBookExtensionPolicy.normalizeHost(item.source).isBlank()
}

private fun isBuiltInNovelBookRepo(repo: NovelBookRepo): Boolean =
    com.novel.book.app.engine.extensions.NovelBookMahoaCodec.isBuiltInCatalogUrl(repo.url) ||
        repo.url.contains("uri410/", ignoreCase = true)

private fun displayRepoName(repo: NovelBookRepo): String {
    com.novel.book.app.engine.extensions.NovelBookMahoaCodec.builtInCatalogForUrl(repo.url)?.let {
        return it.label
    }
    if (isBuiltInNovelBookRepo(repo) || repo.name.contains("uri410/", ignoreCase = true)) {
        return repo.name.takeIf { it.isNotBlank() && !it.contains("uri410/", ignoreCase = true) } ?: "Kho NovelBook"
    }
    return repo.name.substringBefore(" (http").trim().ifBlank { "Kho tiện ích" }
}

private fun catalogTabName(repo: NovelBookRepo): String = when (repo.url.lowercase()) {
    NovelBookMahoaCodec.TRUYEN_CHU_CATALOG_URL.lowercase() -> "Truyện chữ"
    NovelBookMahoaCodec.TRUYEN_TRANH_CATALOG_URL.lowercase() -> "Tranh"
    NovelBookMahoaCodec.ENGINE_TTS_CATALOG_URL.lowercase() -> "Giọng đọc"
    NovelBookMahoaCodec.MODULE_EXT_CATALOG_URL.lowercase() -> "Mở rộng"
    else -> displayRepoName(repo)
}

private fun NovelBookBulkMode.catalogActionTitle(): String = when (this) {
    NovelBookBulkMode.MISSING -> "Tải tiện ích chưa cài"
    NovelBookBulkMode.UPDATE -> "Cập nhật tất cả"
    NovelBookBulkMode.COMBINED -> "Tải mới và cập nhật"
    NovelBookBulkMode.RETRY_FAILED -> "Thử lại các mục lỗi"
}

private data class PendingCatalogBulk(
    val repo: NovelBookRepo,
    val mode: NovelBookBulkMode,
    val items: List<NovelBookRepoItem>,
)

/** A catalog chip keeps its original button geometry and native interaction.
 *  Use Miuix's filter-sort glass material only over an independent background. */
@Composable
private fun CatalogFilterChip(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val role = if (selected) GlassDialogButtonRole.Primary else GlassDialogButtonRole.Normal
    val renderGlass = useMiuixGlass() && LocalReaderBlurEnabled.current && isRuntimeShaderSupported()
    val selection = Modifier.semantics { this.selected = selected }
    val margin = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
    if (!renderGlass) {
        Button(
            onClick = onClick,
            modifier = selection,
            colors = readerModalButtonColors(role),
            minHeight = 36.dp,
            insideMargin = margin,
        ) {
            Text(title, style = MiuixTheme.textStyles.body2, maxLines = 1)
        }
        return
    }

    val colors = MiuixTheme.colorScheme
    // The header/page content capture contains this LazyRow and cannot be sampled
    // by its own chips. Wallpaper is recorded by a separate sibling layer;
    // without wallpaper the actual background is a uniform surface.
    val fallback = rememberSolidMaterialBackdrop(colors.surface)
    val backdrop = LocalPageWallpaperBackdrop.current ?: LocalFixedWallpaperBackdrop.current ?: fallback
    val source = remember { MutableInteractionSource() }
    // Keep the original 16dp Button corner and all original dimensions.
    val shape = remember { GlassShape(ButtonDefaults.CornerRadius) }
    val tabColors = GlassTabRowDefaults.primaryColors()
    val indicator = GlassSegmentedTabRowDefaults.indicatorColor()
    val selectedText = if (MiuixTheme.isDynamicColor) colors.primary else colors.onSurface
    MiuixButton(
        onClick = onClick,
        modifier = selection
            .glassPress(source)
            .glassPanel(
                backdrop = backdrop,
                shape = shape,
                material = GlassTabRowDefaults.material(),
                stroke = GlassTabRowDefaults.stroke(),
                shadow = null,
                shading = LocalGlassRenderer.current == GlassRenderer.Miuix,
            ),
        interactionSource = source,
        colors = ButtonDefaults.buttonColors(
            color = if (selected) indicator else Color.Transparent,
            contentColor = if (selected) selectedText else tabColors.contentColor,
        ),
        minHeight = 36.dp,
        insideMargin = margin,
    ) {
        Text(title, style = MiuixTheme.textStyles.body2, maxLines = 1)
    }
}

@Composable
internal fun NovelBookCatalogPage(
    vm: PlayerViewModel,
    ui: UiState,
    onBack: () -> Unit,
    navigationEnabled: Boolean,
) {
    val cs = MiuixTheme.colorScheme
    val novelbook = ui.novelbook
    var recentFirst by rememberSaveable { mutableStateOf(false) }
    var importOpen by rememberSaveable { mutableStateOf(false) }
    var pendingBulk by remember { mutableStateOf<PendingCatalogBulk?>(null) }
    var downloadExpanded by remember { mutableStateOf(false) }

    // Tự động đồng bộ 4 mục kho mặc định (Truyện Chữ, Truyện Tranh, Giọng Đọc, Mở Rộng)
    // nếu chưa có hoặc còn dùng kho ext.json cũ.
    val needsBuiltInSync = remember(novelbook.repos) {
        val urls = novelbook.repos.map { it.url.lowercase() }.toSet()
        val hasLegacy = com.novel.book.app.engine.extensions.NovelBookMahoaCodec.LEGACY_EXT_CATALOG_URL.lowercase() in urls
        val missingAny = com.novel.book.app.engine.extensions.NovelBookMahoaCodec.BUILTIN_CATALOG_REPOS.any {
            it.url.lowercase() !in urls
        }
        hasLegacy || missingAny
    }
    LaunchedEffect(needsBuiltInSync) {
        if (needsBuiltInSync && novelbook.installingUrl == null) {
            vm.syncBuiltInNovelBookRepos()
        } else {
            vm.autoRefreshNovelBookRepos()
        }
    }

    val orderedRepos = remember(novelbook.repos) {
        val builtInOrder = com.novel.book.app.engine.extensions.NovelBookMahoaCodec.BUILTIN_CATALOG_REPOS
            .mapIndexed { index, spec -> spec.url.lowercase() to index }
            .toMap()
        novelbook.repos.sortedWith(
            compareBy<NovelBookRepo> { builtInOrder[it.url.lowercase()] ?: Int.MAX_VALUE }
                .thenBy { it.name.lowercase() }
        )
    }
    val activeRepo = orderedRepos.firstOrNull { it.url == novelbook.catalogRepoUrl }
        ?: orderedRepos.firstOrNull()
    var selectedTab by rememberSaveable(activeRepo?.url) { mutableStateOf(CatalogFilterTab.ALL) }
    val rawItems = activeRepo?.let { novelbook.repoItems[it.url].orEmpty() }.orEmpty()
    val repoBusy = activeRepo != null && activeRepo.url in novelbook.busyKeys
    val syncingInitial = novelbook.repos.isEmpty() && novelbook.installingUrl != null
    val batchItems = remember(rawItems, novelbook.installed, novelbook.itemErrors) {
        NovelBookBulkMode.entries.associateWith { mode ->
            novelBookRepoBatchItems(rawItems, novelbook.installed, mode, novelbook.itemErrors.keys)
        }
    }
    val retryItems = batchItems.getValue(NovelBookBulkMode.RETRY_FAILED)
    val eligibleUpdatePaths = batchItems.getValue(NovelBookBulkMode.UPDATE).mapTo(HashSet()) { it.path }
    val bulk = novelbook.bulkInstall
    val bulkRunning = bulk?.running == true
    val canBulkStart = activeRepo != null && !bulkRunning &&
        novelbook.installingUrl == null && novelbook.busyKeys.isEmpty()
    val canBulkInstall = canBulkStart && (batchItems.getValue(NovelBookBulkMode.COMBINED).isNotEmpty() || retryItems.isNotEmpty())
    LaunchedEffect(activeRepo?.url) {
        downloadExpanded = false
        pendingBulk = null
    }
    LaunchedEffect(navigationEnabled) {
        if (!navigationEnabled) downloadExpanded = false
    }

    val installedByPath = remember(rawItems, novelbook.installed) {
        rawItems.associate { item ->
            item.path to novelbook.installed.firstOrNull { ext ->
                NovelBookExtensionPolicy.matchesRepoItem(ext, item)
            }
        }
    }
    val installedCount = remember(installedByPath) {
        installedByPath.values.count { it != null }
    }
    val addonCount = remember(rawItems) { rawItems.count(::isAddonCatalogItem) }
    val webNovelCount = (rawItems.size - addonCount).coerceAtLeast(0)

    LaunchedEffect(addonCount, webNovelCount) {
        if ((selectedTab == CatalogFilterTab.ADDON && addonCount == 0) ||
            (selectedTab == CatalogFilterTab.WEB_NOVEL && (addonCount == 0 || webNovelCount == 0))
        ) {
            selectedTab = CatalogFilterTab.ALL
        }
    }

    val filteredCatalogItems = remember(rawItems, installedByPath, selectedTab, novelbook.catalogFilterQuery, recentFirst, eligibleUpdatePaths) {
        filterAndSortCatalogItems(
            rawItems = rawItems,
            installedByPath = installedByPath,
            selectedTab = selectedTab,
            filterQuery = novelbook.catalogFilterQuery,
            recentFirst = recentFirst,
            eligibleUpdatePaths = eligibleUpdatePaths,
        )
    }

    val catalogContext = LocalContext.current
    LaunchedEffect(filteredCatalogItems, installedByPath) {
        if (filteredCatalogItems.isEmpty()) return@LaunchedEffect
        withContext(Dispatchers.IO) {
            val loader = Coil.imageLoader(catalogContext)
            for (item in filteredCatalogItems) {
                val model: Any = installedByPath[item.path]?.localIconFileFast()
                    ?: normalizeIconUrl(item.icon)
                    ?: continue
                loader.enqueue(buildExtensionIconRequest(catalogContext, model))
            }
        }
    }

    SettingsPageFrame(
        title = "Kho tiện ích",
        onBack = onBack,
        navigationEnabled = navigationEnabled,
        expandable = true,
        actions = {
            ReaderAnchoredPopup(
                show = downloadExpanded,
                onDismissRequest = { downloadExpanded = false },
                maxHeight = 240.dp,
                minWidth = 220.dp,
                anchor = {
                    ReaderGlassHeaderButton(
                        onClick = { downloadExpanded = true },
                        enabled = canBulkInstall && navigationEnabled,
                    ) {
                        if (bulkRunning) {
                            CircularProgressIndicator(modifier = Modifier.size(17.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(ReaderIcons.Download, "Tải tiện ích", Modifier.size(21.dp))
                        }
                    }
                },
            ) {
                val modes = buildList {
                    add(NovelBookBulkMode.MISSING)
                    add(NovelBookBulkMode.UPDATE)
                    add(NovelBookBulkMode.COMBINED)
                    if (retryItems.isNotEmpty()) add(NovelBookBulkMode.RETRY_FAILED)
                }
                modes.forEach { mode ->
                    val items = batchItems.getValue(mode)
                    val title = "${mode.catalogActionTitle()} (${items.size})"
                    val enabled = canBulkStart && items.isNotEmpty()
                    val onClick = {
                        downloadExpanded = false
                        activeRepo?.let { pendingBulk = PendingCatalogBulk(it, mode, items) }
                        Unit
                    }
                    if (useMiuixGlass()) GlassPopupItem(text = title, enabled = enabled, onClick = onClick)
                    else BasicComponent(title = title, enabled = enabled, onClick = onClick)
                }
            }
        },
    ) { pageModifier ->
        pendingBulk?.let { pending ->
            val stillEligible = activeRepo?.url == pending.repo.url &&
                pending.items.isNotEmpty() &&
                pending.items.all { item ->
                    batchItems.getValue(pending.mode).any { it.sameBatchArchive(item) }
                }
            ReaderDialog(
                show = true,
                title = pending.mode.catalogActionTitle(),
                onDismissRequest = { pendingBulk = null },
                summary = "${pending.mode.catalogActionTitle()} ${pending.items.size} tiện ích trong kho ${displayRepoName(pending.repo)}. Không thao tác trên kho khác.",
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        text = "Huỷ", onClick = { pendingBulk = null },
                        modifier = Modifier.weight(1f), colors = readerModalTextButtonColors(),
                    )
                    TextButton(
                        text = "Xác nhận", onClick = {
                            pendingBulk = null
                            vm.installAllNovelBookRepoItems(pending.repo.url, pending.items, pending.mode)
                        },
                        enabled = canBulkStart && stillEligible,
                        modifier = Modifier.weight(1f), colors = readerModalTextButtonColors(GlassDialogButtonRole.Primary),
                    )
                }
            }
        }

        NovelBookImportExtensionDialog(
            vm = vm,
            ui = ui,
            show = importOpen,
            onDismiss = { importOpen = false },
        )

        val headerInset = LocalSettingsHeaderInset.current
        // A single native lazy list keeps all existing controls reachable on
        // compact landscape screens and when the keyboard reduces the viewport.
        ReaderPullToRefresh(
            modifier = pageModifier.fillMaxSize().imePadding(),
            enabled = activeRepo != null,
            busy = repoBusy || bulkRunning,
            headerInset = headerInset,
            onRefresh = { activeRepo?.let { vm.refreshNovelBookRepo(it.url) } },
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = SettingsOuterPadding,
                    top = headerInset + 4.dp,
                    end = SettingsOuterPadding,
                    bottom = 28.dp + LocalBottomBarInset.current,
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item("catalog_controls", contentType = "catalog_controls") {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (novelbook.repos.isEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .readerCardMaterial(cs.surface, 22.dp)
                                    .padding(horizontal = 20.dp, vertical = 24.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                if (syncingInitial) {
                                    CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
                                    Text(
                                        text = "Đang tải danh sách tiện ích…",
                                        style = MiuixTheme.textStyles.title4.copy(fontWeight = FontWeight.Medium),
                                        color = cs.onSurface,
                                    )
                                } else {
                                    Icon(
                                        ReaderIcons.ThirdPartyAppsData,
                                        contentDescription = null,
                                        tint = cs.onSurfaceVariantSummary,
                                        modifier = Modifier.size(32.dp),
                                    )
                                    Text(
                                        text = "Chưa có kho tiện ích nào",
                                        style = MiuixTheme.textStyles.title4.copy(fontWeight = FontWeight.SemiBold),
                                        color = cs.onSurface,
                                    )
                                    Text(
                                        text = "Tải danh sách nguồn truyện mặc định hoặc nhập tệp .zip / liên kết thủ công.",
                                        style = MiuixTheme.textStyles.body2,
                                        color = cs.onSurfaceVariantSummary,
                                    )
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Button(
                                            onClick = { vm.syncBuiltInNovelBookRepos() },
                                            modifier = Modifier.fillMaxWidth(),
                                            minHeight = 48.dp,
                                            colors = readerModalButtonColors(GlassDialogButtonRole.Primary),
                                        ) {
                                            Icon(ReaderIcons.Download, null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Tải kho mặc định")
                                        }
                                        Button(
                                            colors = readerModalButtonColors(),
                                            onClick = { importOpen = true },
                                            modifier = Modifier.fillMaxWidth(),
                                            minHeight = 48.dp,
                                        ) {
                                            Icon(ReaderIcons.Link, null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Nhập thủ công")
                                        }
                                    }
                                }
                            }
                        } else {
                            if (orderedRepos.size > 1) {
                                val labels = orderedRepos.map(::catalogTabName)
                                val textMeasurer = rememberTextMeasurer()
                                val selectedStyle = MiuixTheme.textStyles.subtitle
                                val normalStyle = MiuixTheme.textStyles.body2
                                val textWidthPx = labels.maxOf { label ->
                                    maxOf(textMeasurer.measure(label, selectedStyle).size.width,
                                        textMeasurer.measure(label, normalStyle).size.width)
                                }
                                val minimumTabWidth = with(LocalDensity.current) {
                                    textWidthPx.toDp() + 8.dp
                                }
                                BoxWithConstraints(Modifier.fillMaxWidth()) {
                                    // Four built-in tabs occupy the available width when possible;
                                    // extra/custom repositories remain reachable without crushing labels.
                                    val minimumTrackWidth = minimumTabWidth * labels.size +
                                        8.dp * (labels.size - 1) + 6.dp
                                    val needsScroll = minimumTrackWidth > maxWidth
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Box(if (needsScroll) Modifier.weight(1f).horizontalScroll(rememberScrollState()) else Modifier.fillMaxWidth()) {
                                            ReaderFilterTabs(
                                                tabs = labels,
                                                selectedTabIndex = orderedRepos.indexOf(activeRepo).coerceAtLeast(0),
                                                onTabSelected = { vm.selectNovelBookCatalogRepo(orderedRepos[it].url) },
                                                modifier = if (needsScroll) Modifier.width(minimumTrackWidth) else Modifier.fillMaxWidth(),
                                                minWidth = minimumTabWidth,
                                                maxWidth = minimumTabWidth,
                                            )
                                        }
                                        if (needsScroll) {
                                            var repoPickerExpanded by remember { mutableStateOf(false) }
                                            ReaderAnchoredPopup(
                                                show = repoPickerExpanded,
                                                onDismissRequest = { repoPickerExpanded = false },
                                                maxHeight = 280.dp,
                                                anchor = {
                                                    IconButton(onClick = { repoPickerExpanded = true }, modifier = Modifier.size(36.dp)) {
                                                        Icon(ReaderIcons.ArrowDown, "Đổi kho", modifier = Modifier.size(18.dp))
                                                    }
                                                },
                                            ) {
                                                orderedRepos.forEach { repo ->
                                                    val chooseRepo = { repoPickerExpanded = false; vm.selectNovelBookCatalogRepo(repo.url); Unit }
                                                    if (useMiuixGlass()) GlassPopupItem(text = catalogTabName(repo), selected = repo.url == activeRepo?.url, onClick = chooseRepo)
                                                    else BasicComponent(title = catalogTabName(repo), onClick = chooseRepo)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            ReaderSearchField(
                                query = novelbook.catalogFilterQuery,
                                onQueryChange = vm::setNovelBookCatalogFilter,
                                label = "Tên tiện ích hoặc địa chỉ web",
                                modifier = Modifier.fillMaxWidth(),
                            )

                            // Cho phép gỡ kho tuỳ chỉnh nếu người dùng tự thêm (ẩn hoàn toàn kho mặc định)
                            if (activeRepo != null && !isBuiltInNovelBookRepo(activeRepo)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .readerCardMaterial(cs.surface, 16.dp)
                                        .padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            displayRepoName(activeRepo),
                                            style = MiuixTheme.textStyles.subtitle.copy(fontWeight = FontWeight.SemiBold),
                                            color = cs.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            "${activeRepo.itemCount} nguồn truyện",
                                            style = MiuixTheme.textStyles.footnote2,
                                            color = cs.onSurfaceVariantSummary,
                                        )
                                    }
                                    IconButton(
                                        onClick = { vm.removeNovelBookRepo(activeRepo.url) },
                                        enabled = !repoBusy && !bulkRunning,
                                        modifier = Modifier.size(34.dp),
                                    ) {
                                        Icon(
                                            ReaderIcons.Delete,
                                            contentDescription = "Xoá kho",
                                            tint = cs.error,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }

                            if (rawItems.isNotEmpty()) {
                                val isBuiltInCategory = activeRepo != null &&
                                    com.novel.book.app.engine.extensions.NovelBookMahoaCodec.builtInCatalogForUrl(activeRepo.url) != null
                                val filters = buildList {
                                    add(CatalogFilterTab.ALL to "Tất cả")
                                    add(CatalogFilterTab.MISSING to "Chưa cài")
                                    add(CatalogFilterTab.UPDATABLE to "Cập nhật")
                                    add(CatalogFilterTab.INSTALLED to "Đã cài")
                                    if (!isBuiltInCategory && addonCount > 0) add(CatalogFilterTab.ADDON to "Bổ sung")
                                    if (!isBuiltInCategory && addonCount > 0 && webNovelCount > 0) add(CatalogFilterTab.WEB_NOVEL to "Web truyện")
                                }
                                if (filters.size > 1) {
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(filters, key = { it.first.name }, contentType = { "catalog_filter_chip" }) { (filter, title) ->
                                            CatalogFilterChip(
                                                title = title,
                                                selected = selectedTab == filter,
                                                onClick = { selectedTab = filter },
                                            )
                                        }
                                        item(key = "catalog_recent_sort") {
                                            CatalogFilterChip(
                                                title = "Mới cập nhật",
                                                selected = recentFirst,
                                                onClick = { recentFirst = !recentFirst },
                                            )
                                        }
                                    }
                                }
                            }

                            if (bulk != null && (bulk.running || bulk.repoUrl == activeRepo?.url)) {
                                Column(
                                    modifier = Modifier.fillMaxWidth()
                                        .readerCardMaterial(cs.surfaceContainer, 14.dp)
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Text(
                                        when {
                                            bulk.running && bulk.cancelRequested -> "Đang dừng sau tiện ích hiện tại…"
                                            bulk.running -> "Đang tải ${bulk.repoName} · ${bulk.completed}/${bulk.total}"
                                            bulk.cancelRequested -> "Đã dừng · ${bulk.total - bulk.completed} chưa tải"
                                            else -> "Đã hoàn tất ${bulk.repoName}"
                                        },
                                        style = MiuixTheme.textStyles.body1, color = cs.onSurface,
                                    )
                                    if (bulk.running) {
                                        Text(bulk.currentName.orEmpty(), style = MiuixTheme.textStyles.body2, color = cs.onSurfaceVariantSummary,
                                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    Text(
                                        "${bulk.installed} đã cài · ${bulk.failed} lỗi · ${bulk.skipped} bỏ qua",
                                        style = MiuixTheme.textStyles.footnote2,
                                        color = if (bulk.failed > 0) cs.error else cs.onSurfaceVariantSummary,
                                    )
                                    if (bulk.running) {
                                        TextButton(
                                            text = "Dừng tải", onClick = vm::stopAllNovelBookRepoItems,
                                            enabled = !bulk.cancelRequested, modifier = Modifier.fillMaxWidth(),
                                            colors = readerModalTextButtonColors(),
                                        )
                                    }
                                }
                            }

                            Text(
                                if (repoBusy) "Đang làm mới kho…" else
                                    "${rawItems.size} tiện ích · $installedCount đã cài",
                                style = MiuixTheme.textStyles.footnote2,
                                color = cs.onSurfaceVariantSummary,
                            )
                        }
                    }
                }
                if (novelbook.repos.isNotEmpty()) {
                    novelbookReposCatalogItems(
                        vm = vm,
                        ui = ui,
                        activeRepo = activeRepo,
                        rawItems = rawItems,
                        installedByPath = installedByPath,
                        selectedTab = selectedTab,
                        precomputedItems = filteredCatalogItems,
                    )
                }
            }
        }
    }
}

@Composable
private fun NovelBookBannerCard(
    message: String,
    isError: Boolean,
    onDismiss: () -> Unit,
) {
    val cs = MiuixTheme.colorScheme
    val container = if (isError) cs.errorContainer else cs.secondaryContainer
    val content = if (isError) cs.onErrorContainer else cs.onSecondaryContainer
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = container,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                if (isError) ReaderIcons.Error1 else ReaderIcons.AuthenticityCheck,
                contentDescription = null,
                tint = content,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = message,
                modifier = Modifier.weight(1f),
                style = MiuixTheme.textStyles.body2,
                color = content,
            )
            IconButton(onClick = onDismiss, modifier = Modifier.size(44.dp)) {
                Icon(ReaderIcons.Close1, "Đóng", tint = content, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun NovelBookImporterCard(vm: PlayerViewModel, ui: UiState) {
    ReaderMaterialSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MiuixTheme.colorScheme.surfaceVariant,
    ) {
        NovelBookImporterForm(vm, ui, Modifier.padding(16.dp))
    }
}

@Composable
private fun NovelBookImporterForm(
    vm: PlayerViewModel,
    ui: UiState,
    modifier: Modifier = Modifier,
) {
    val cs = MiuixTheme.colorScheme
    val novelbook = ui.novelbook
    var urlInput by remember { mutableStateOf("") }
    val busy = novelbook.installingUrl != null
    val inputFill = cs.onSurface.copy(alpha = 0.10f)
    val zipPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importNovelBookZipUri(uri)
    }
    val submit = {
        if (urlInput.isNotBlank() && !busy) vm.addOrDownloadNovelBookUrl(urlInput.trim())
    }

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            "Dán liên kết plugin.json, plugin.zip hoặc chọn tệp ZIP trên thiết bị.",
            style = MiuixTheme.textStyles.body2,
            color = cs.onSurfaceSecondary,
        )
        TextField(
            value = urlInput,
            onValueChange = { urlInput = it },
            singleLine = true,
            enabled = !busy,
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 22.dp,
            insideMargin = DpSize(14.dp, 10.dp),
            textStyle = MiuixTheme.textStyles.body2,
            colors = TextFieldDefaults.textFieldColors(
                backgroundColor = inputFill,
                labelColor = cs.onSurfaceSecondary,
            ),
            trailingIcon = if (urlInput.isBlank()) null else {
                {
                    IconButton(onClick = { urlInput = "" }, enabled = !busy, modifier = Modifier.size(44.dp)) {
                        Icon(ReaderIcons.Close1, "Xoá liên kết", modifier = Modifier.size(16.dp))
                    }
                }
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { submit() }),
            label = "Liên kết tiện ích",
            useLabelAsPlaceholder = true,
        )
        if (busy) {
            if (novelbook.installProgress in 0..100) {
                LinearProgressIndicator(
                    progress = { novelbook.installProgress / 100f },
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                colors = readerModalButtonColors(),
                onClick = {
                    zipPicker.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream", "*/*"))
                },
                enabled = !busy,
                modifier = Modifier.weight(1f),
                minHeight = 48.dp,
                insideMargin = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
            ) {
                Text("Chọn ZIP", style = MiuixTheme.textStyles.body2)
            }
            Button(
                onClick = submit,
                enabled = !busy && urlInput.isNotBlank(),
                modifier = Modifier.weight(1f),
                minHeight = 48.dp,
                insideMargin = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                colors = readerModalButtonColors(GlassDialogButtonRole.Primary),
            ) {
                Text(if (busy) "Đang tải…" else "Thêm từ link", style = MiuixTheme.textStyles.body2)
            }
        }
    }
}

@Composable
private fun NovelBookInstalledExtensionCard(
    ext: NovelBookExtension,
    configValues: Map<String, String>,
    repoUpdateItem: NovelBookRepoItem?,
    fallbackIconUrl: String = "",
    isBusy: Boolean,
    onToggle: (Boolean) -> Unit,
    onExplore: () -> Unit,
    onUpdate: () -> Unit,
    onSaveConfig: (Map<String, String>) -> Unit,
    onDelete: () -> Unit,
) {
    val cs = MiuixTheme.colorScheme
    val domain = remember(ext, configValues) { ext.effectiveDomain(configValues) }
    var showConfigDialog by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(0.dp),
    ) {
        val summaryText = remember(ext.metadata.version, domain, ext.metadata.author) {
            buildString {
                append("v${ext.metadata.version}")
                if (domain.isNotBlank()) append(" · $domain")
                if (ext.metadata.author.isNotBlank()) append(" · ${ext.metadata.author}")
            }
        }
        val localIcon = remember(ext.id, ext.hasLocalIcon, ext.installDirPath) {
            ext.localIconFileFast()
        }
        SwitchPreference(
            title = ext.metadata.name,
            summary = summaryText,
            checked = ext.enabled,
            onCheckedChange = onToggle,
            startAction = {
                ExtensionIconBox(
                    localIconFile = localIcon,
                    iconUrl = ext.iconUrl.ifBlank { fallbackIconUrl },
                    fallbackLabel = ext.metadata.name,
                )
            },
        )
        if (ext.metadata.description.isNotBlank()) {
            Text(
                ext.metadata.description,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                style = MiuixTheme.textStyles.footnote2,
                color = cs.onSurfaceVariantSummary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp).padding(bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (!ext.scripts.home.isNullOrBlank() || !ext.scripts.genre.isNullOrBlank()) {
                    Button(
                        onClick = onExplore,
                        enabled = ext.enabled && !isBusy,
                        insideMargin = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Icon(ReaderIcons.Compass, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Khám phá", maxLines = 1)
                    }
                }
                if (repoUpdateItem != null) {
                    Button(
                        onClick = onUpdate,
                        enabled = !isBusy,
                        insideMargin = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(ReaderIcons.Update, null, modifier = Modifier.size(16.dp))
                        }
                        Spacer(Modifier.width(5.dp))
                        Text("Cập nhật v${repoUpdateItem.version}", maxLines = 1)
                    }
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { showConfigDialog = true }, modifier = Modifier.size(44.dp)) {
                    Icon(ReaderIcons.Tune, "Cấu hình", tint = cs.onSurfaceVariantSummary, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = { confirmDelete = true }, modifier = Modifier.size(44.dp)) {
                    Icon(ReaderIcons.Delete, "Xoá extension", tint = cs.onSurfaceVariantSummary.copy(alpha = 0.7f), modifier = Modifier.size(18.dp))
                }
            }
        }
    }

    if (showConfigDialog) {
        var resolvedFields by remember(ext.id, ext.configFields) { mutableStateOf(ext.configFields) }
        var loadingFields by remember(ext.id) { mutableStateOf(true) }
        var loadError by remember(ext.id) { mutableStateOf<String?>(null) }
        val draft = remember(ext.id, configValues) {
            mutableStateMapOf<String, String>().apply {
                for ((k, v) in configValues) put(k, v)
                for (field in ext.configFields) {
                    if (!containsKey(field.key)) put(field.key, field.defaultValue)
                }
            }
        }
        val revealedPasswords = remember(ext.id) { mutableStateMapOf<String, Boolean>() }

        LaunchedEffect(showConfigDialog, ext.id) {
            loadingFields = true
            loadError = null
            runCatching { NovelBookJsEngine.configFields(ext) }
                .onSuccess { found ->
                    resolvedFields = found
                    for (field in found) {
                        if (!draft.containsKey(field.key)) {
                            draft[field.key] = configValues[field.key] ?: field.defaultValue
                        }
                    }
                }
                .onFailure { err ->
                    loadError = err.message ?: "Không tải được cấu hình của extension."
                    // Static + scanned fields never need the network/script, keep them usable.
                    runCatching {
                        NovelBookConfigDiscovery.fromSettingFiles(ext) +
                            NovelBookConfigDiscovery.fromScriptScan(ext, ext.configFields.map { it.key }.toSet())
                    }.getOrNull()?.takeIf { it.isNotEmpty() }?.let { extra ->
                        resolvedFields = (ext.configFields + extra).distinctBy { it.key }
                        for (field in resolvedFields) {
                            if (!draft.containsKey(field.key)) draft[field.key] = field.defaultValue
                        }
                    }
                }
            loadingFields = false
        }

        ReaderDialog(
            show = true,
            title = "Cấu hình ${ext.metadata.name}",
            onDismissRequest = { showConfigDialog = false },
        ) {
            Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (loadingFields) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text("Đang tải tuỳ chọn cài đặt...", style = MiuixTheme.textStyles.body2)
                        }
                    }
                    if (!loadError.isNullOrBlank()) {
                        Text(
                            text = loadError.orEmpty(),
                            style = MiuixTheme.textStyles.body2,
                            color = cs.error,
                        )
                    }
                    if (!loadingFields && resolvedFields.isEmpty()) {
                        Text(
                            text = "Extension không khai báo trường cấu hình nào.",
                            style = MiuixTheme.textStyles.body2,
                            color = cs.onSurfaceVariantSummary,
                        )
                    }
                    for (field in resolvedFields) {
                        val modeLower = field.mode.trim().lowercase()
                        val formatLower = field.format.trim().lowercase()
                        when {
                            modeLower in setOf("switch", "checkbox", "boolean", "toggle") -> {
                                val checked = draft[field.key].orEmpty().equals("true", ignoreCase = true) ||
                                    draft[field.key].orEmpty() == "1"
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                        Text(field.title, style = MiuixTheme.textStyles.body1)
                                        if (field.description.isNotBlank()) {
                                            Text(
                                                field.description,
                                                style = MiuixTheme.textStyles.footnote2,
                                                color = cs.onSurfaceVariantSummary,
                                            )
                                        }
                                    }
                                    ReaderSwitch(
                                        checked = checked,
                                        onCheckedChange = { draft[field.key] = if (it) "true" else "false" },
                                    )
                                }
                            }
                            field.options.isNotEmpty() || modeLower == "select" -> {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(field.title, style = MiuixTheme.textStyles.subtitle)
                                    if (field.description.isNotBlank()) {
                                        Text(
                                            field.description,
                                            style = MiuixTheme.textStyles.footnote2,
                                            color = cs.onSurfaceVariantSummary,
                                        )
                                    }
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        val selectedVal = draft[field.key].orEmpty()
                                        for (opt in field.options) {
                                            Button(
                                                onClick = { draft[field.key] = opt.value },
                                                colors = if (selectedVal == opt.value) {
                                                    readerModalButtonColors(GlassDialogButtonRole.Primary)
                                                } else {
                                                    readerModalButtonColors()
                                                },
                                                minHeight = 36.dp,
                                                insideMargin = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                            ) {
                                                Text(opt.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                    }
                                }
                            }
                            else -> {
                                val isPassword = formatLower == "password" || modeLower == "password" ||
                                    field.key.contains("pass", ignoreCase = true) ||
                                    field.key.contains("secret", ignoreCase = true)
                                val visible = revealedPasswords[field.key] == true
                                TextField(
                                    value = draft[field.key].orEmpty(),
                                    onValueChange = { draft[field.key] = it },
                                    singleLine = true,
                                    visualTransformation = if (isPassword && !visible) {
                                        PasswordVisualTransformation()
                                    } else {
                                        VisualTransformation.None
                                    },
                                    trailingIcon = if (isPassword) {
                                        {
                                            TextButton(
                                                colors = readerModalTextButtonColors(),
                                                text = if (visible) "Ẩn" else "Hiện",
                                                onClick = { revealedPasswords[field.key] = !visible },
                                                textStyle = MiuixTheme.textStyles.footnote2,
                                            )
                                        }
                                    } else null,
                                    modifier = Modifier.fillMaxWidth(),
                                    label = field.title,
                                )
                                if (field.description.isNotBlank()) {
                                    Text(
                                        field.description,
                                        style = MiuixTheme.textStyles.footnote2,
                                        color = cs.onSurfaceVariantSummary,
                                    )
                                }
                            }
                        }
                    }
                }
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            ) {
                TextButton(
                        colors = readerModalTextButtonColors(),
                        text = "Huỷ",
                        onClick = { showConfigDialog = false },
                    )
                TextButton(
                        text = "Lưu",
                        colors = readerModalTextButtonColors(GlassDialogButtonRole.Primary),
                        enabled = !loadingFields,
                        onClick = {
                            onSaveConfig(draft.toMap())
                            showConfigDialog = false
                        },
                    )
            }
        }
    }

    if (confirmDelete) {
        ReaderDialog(
            show = true,
            title = "Xoá extension?",
            onDismissRequest = { confirmDelete = false },
        ) {
            Text("Gỡ bỏ \"${ext.metadata.name}\" và dữ liệu lưu trữ riêng của extension này?")
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            ) {
                TextButton(
                        colors = readerModalTextButtonColors(),
                        text = "Huỷ",
                        onClick = { confirmDelete = false },
                    )
                TextButton(
                        text = "Xoá",
                        onClick = {
                            confirmDelete = false
                            onDelete()
                        },
                        colors = readerModalTextButtonColors(GlassDialogButtonRole.Destructive),
                    )
            }
        }
    }
}

private fun filterAndSortCatalogItems(
    rawItems: List<NovelBookRepoItem>,
    installedByPath: Map<String, NovelBookExtension?>,
    selectedTab: CatalogFilterTab,
    filterQuery: String,
    recentFirst: Boolean = false,
    eligibleUpdatePaths: Set<String>? = null,
): List<NovelBookRepoItem> {
    val k = filterQuery.trim().lowercase()
    return rawItems.withIndex().filter { (_, item) ->
        val installed = installedByPath[item.path]
        val tabMatch = when (selectedTab) {
            CatalogFilterTab.ALL -> true
            CatalogFilterTab.MISSING -> installed == null
            CatalogFilterTab.INSTALLED -> installed != null
            CatalogFilterTab.ADDON -> isAddonCatalogItem(item)
            CatalogFilterTab.WEB_NOVEL -> !isAddonCatalogItem(item)
            CatalogFilterTab.UPDATABLE -> eligibleUpdatePaths?.contains(item.path) ?:
                (installed != null && item.version > installed.metadata.version)
        }
        if (!tabMatch) return@filter false
        if (k.isBlank()) return@filter true
        item.name.lowercase().contains(k) ||
            item.author.lowercase().contains(k) ||
            item.source.lowercase().contains(k) ||
            item.description.lowercase().contains(k)
    }.let { matched ->
        when {
            recentFirst -> matched.sortedWith(
                compareByDescending<IndexedValue<NovelBookRepoItem>> { (_, item) -> item.updatedAt }
                    .thenBy { (idx, _) -> idx }
            )
            selectedTab == CatalogFilterTab.ALL -> matched.sortedWith(
                compareBy<IndexedValue<NovelBookRepoItem>> { (_, item) ->
                    val inst = installedByPath[item.path]
                    when {
                        (eligibleUpdatePaths?.contains(item.path) ?: (inst != null && item.version > inst.metadata.version)) -> 0
                        inst == null -> 1
                        else -> 2
                    }
                }.thenByDescending { (_, item) -> item.updatedAt }
                    .thenBy { (idx, _) -> idx }
            )
            else -> matched
        }
    }.map { it.value }
}

private fun LazyListScope.novelbookReposCatalogItems(
    vm: PlayerViewModel,
    ui: UiState,
    activeRepo: NovelBookRepo?,
    rawItems: List<NovelBookRepoItem>,
    installedByPath: Map<String, NovelBookExtension?>,
    selectedTab: CatalogFilterTab,
    precomputedItems: List<NovelBookRepoItem>? = null,
) {
    val novelbook = ui.novelbook
    val filterQuery = novelbook.catalogFilterQuery
    val filteredItems = precomputedItems ?: filterAndSortCatalogItems(
        rawItems = rawItems,
        installedByPath = installedByPath,
        selectedTab = selectedTab,
        filterQuery = filterQuery,
    )

    if (filteredItems.isEmpty()) {
        item("novelbook_repo_empty", contentType = "empty") {
            val cs = MiuixTheme.colorScheme
            ReaderMaterialSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = cs.surfaceVariant,
            ) {
                Text(
                    text = when {
                        rawItems.isEmpty() -> "Chưa có tiện ích nào trong mục này."
                        filterQuery.isNotBlank() -> "Không tìm thấy tiện ích khớp \"$filterQuery\"."
                        selectedTab == CatalogFilterTab.ADDON -> "Chưa có tiện ích bổ sung nào trong kho."
                        selectedTab == CatalogFilterTab.WEB_NOVEL -> "Chưa có nguồn web truyện nào trong kho."
                        selectedTab == CatalogFilterTab.UPDATABLE -> "Tất cả tiện ích đều đang ở phiên bản mới nhất."
                        selectedTab == CatalogFilterTab.MISSING -> "Không còn tiện ích chưa cài trong kho."
                        selectedTab == CatalogFilterTab.INSTALLED -> "Chưa cài tiện ích nào trong kho."
                        else -> "Không có tiện ích phù hợp bộ lọc hiện tại."
                    },
                    modifier = Modifier.padding(18.dp),
                    style = MiuixTheme.textStyles.body2,
                    color = cs.onSurfaceVariantSummary,
                )
            }
        }
    } else {
        val seenKeys = HashMap<String, Int>(filteredItems.size)
        val stableKeys = ArrayList<String>(filteredItems.size)
        val repoPrefix = activeRepo?.url.orEmpty()
        for (item in filteredItems) {
            val base = "repo_item_${repoPrefix}_${item.path}"
            val dup = seenKeys[base] ?: 0
            seenKeys[base] = dup + 1
            stableKeys.add(if (dup == 0) base else "${base}_$dup")
        }
        itemsIndexed(
            items = filteredItems,
            key = { index, _ -> stableKeys[index] },
            contentType = { _, _ -> "repo_item" },
        ) { _, item ->
            val installedMatch = installedByPath[item.path]
            val itemError = novelbook.itemErrors[item.path]
            val sameHostAlternatives = if (itemError == null || !itemError.isNovelBookEncryptionError()) {
                emptyList()
            } else {
                remember(rawItems, item.path, item.source, itemError, novelbook.itemErrors) {
                    val host = NovelBookExtensionPolicy.normalizeHost(item.source)
                    if (host.isBlank()) {
                        emptyList()
                    } else {
                        rawItems.asSequence()
                            .filter { other ->
                                other.path != item.path &&
                                    NovelBookExtensionPolicy.normalizeHost(other.source) == host &&
                                    (novelbook.itemErrors[other.path]?.let {
                                        !it.isNovelBookEncryptionError() && "HTTP 404" !in it
                                    } != false)
                            }
                            .map { "${it.name} v${it.version}" + if (it.author.isNotBlank()) " (${it.author})" else "" }
                            .take(2)
                            .toList()
                    }
                }
            }
            NovelBookRepoCatalogItemRow(
                item = item,
                installed = installedMatch,
                busy = item.path in novelbook.busyKeys,
                errorText = itemError,
                alternativeNames = sameHostAlternatives,
                onInstall = { vm.installNovelBookRepoItem(item) },
            )
        }
    }
}

@Composable
private fun NovelBookRepoCatalogItemRow(
    item: NovelBookRepoItem,
    installed: NovelBookExtension?,
    busy: Boolean,
    errorText: String?,
    alternativeNames: List<String>,
    onInstall: () -> Unit,
) {
    val cs = MiuixTheme.colorScheme
    val needsUpdate = installed != null && item.version > installed.metadata.version
    val upToDate = installed != null && !needsUpdate
    val sourceHost = remember(item.source) { NovelBookExtensionPolicy.normalizeHost(item.source) }
    val subtitleText = remember(item.version, item.author, sourceHost) {
        listOfNotNull(
            sourceHost.takeIf { it.isNotBlank() },
            "v${item.version}",
            item.author.takeIf { it.isNotBlank() && !it.equals(sourceHost, ignoreCase = true) },
        ).joinToString(" · ")
    }
    val extraDesc = remember(item.description, sourceHost) {
        val desc = item.description.trim()
        val normalizedDesc = NovelBookExtensionPolicy.normalizeHost(desc)
        if (desc.isBlank() || desc.equals(sourceHost, ignoreCase = true) || normalizedDesc.equals(sourceHost, ignoreCase = true)) {
            ""
        } else {
            desc
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .readerCardMaterial(cs.surfaceContainer, 16.dp)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val localIcon = remember(installed?.id, installed?.hasLocalIcon, installed?.installDirPath) {
                installed?.localIconFileFast()
            }
            ExtensionIconBox(
                localIconFile = localIcon,
                iconUrl = item.icon,
                fallbackLabel = item.name,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = item.name,
                        modifier = Modifier.weight(1f, fill = false),
                        style = MiuixTheme.textStyles.title4.copy(fontWeight = FontWeight.SemiBold),
                        color = cs.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (item.updatedAt > 0L && !upToDate) {
                        Surface(
                            shape = CircleShape,
                            color = cs.primaryContainer,
                            contentColor = cs.onPrimaryContainer,
                        ) {
                            Text(
                                text = "Mới",
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                style = MiuixTheme.textStyles.footnote2.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                            )
                        }
                    }
                }
                if (subtitleText.isNotBlank()) {
                    Text(
                        text = subtitleText,
                        style = MiuixTheme.textStyles.body2,
                        color = cs.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (extraDesc.isNotBlank()) {
                    Text(
                        text = extraDesc,
                        style = MiuixTheme.textStyles.footnote2,
                        color = cs.onSurfaceVariantSummary.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (upToDate) {
                Surface(
                    shape = CircleShape,
                    color = cs.secondaryContainer,
                    contentColor = cs.onSecondaryContainer,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(ReaderIcons.Ok, null, modifier = Modifier.size(14.dp))
                        Text(
                            "Đã cài",
                            style = MiuixTheme.textStyles.footnote1.copy(fontWeight = FontWeight.Medium),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            } else if (!errorText.isNullOrBlank() && !busy) {
                val errLabel = when {
                    errorText.isNovelBookEncryptionError() -> "Lỗi giải mã"
                    "HTTP 404" in errorText -> "Link 404"
                    else -> "Thử lại"
                }
                Button(
                    onClick = onInstall,
                    colors = readerModalButtonColors(GlassDialogButtonRole.Destructive),
                    modifier = Modifier.height(34.dp),
                    insideMargin = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Icon(ReaderIcons.Error1, null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(errLabel, style = MiuixTheme.textStyles.footnote1, maxLines = 1, softWrap = false)
                }
            } else {
                Button(
                    onClick = onInstall,
                    enabled = !busy,
                    colors = if (needsUpdate) {
                        readerModalButtonColors(GlassDialogButtonRole.Primary)
                    } else {
                        readerModalButtonColors()
                    },
                    modifier = Modifier.height(34.dp),
                    insideMargin = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                ) {
                    if (busy) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(
                            if (needsUpdate) ReaderIcons.Update else ReaderIcons.Download,
                            null,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    Text(
                        if (needsUpdate) "Cập nhật" else "Tải",
                        style = MiuixTheme.textStyles.footnote1.copy(fontWeight = FontWeight.Medium),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }

        if (!errorText.isNullOrBlank()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = cs.errorContainer.copy(alpha = 0.72f),
            ) {
                val hint = if (alternativeNames.isNotEmpty()) {
                    "$errorText\nCó thể thử bản khác cùng web: ${alternativeNames.joinToString(", ")}"
                } else {
                    errorText
                }
                Text(
                    text = hint,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    style = MiuixTheme.textStyles.footnote2,
                    color = cs.onErrorContainer,
                )
            }
        }
    }
}

internal fun normalizeIconUrl(iconUrl: String): String? =
    iconUrl.trim().takeIf {
        it.startsWith("https://", ignoreCase = true) || it.startsWith("http://", ignoreCase = true)
    }

internal fun buildExtensionIconRequest(
    context: android.content.Context,
    data: Any,
): ImageRequest {
    val cacheKey = "ext_icon_$data"
    return ImageRequest.Builder(context)
        .data(data)
        .size(96)
        .precision(Precision.INEXACT)
        .memoryCacheKey(cacheKey)
        .diskCacheKey(cacheKey)
        .memoryCachePolicy(CachePolicy.ENABLED)
        .diskCachePolicy(CachePolicy.ENABLED)
        .allowHardware(true)
        .crossfade(false)
        .build()
}

@Composable
private fun ExtensionIconBox(
    localIconFile: java.io.File?,
    iconUrl: String,
    fallbackLabel: String,
) {
    val cs = MiuixTheme.colorScheme
    val context = LocalContext.current
    val resolvedUrl = remember(iconUrl) { normalizeIconUrl(iconUrl) }
    val model: Any? = localIconFile ?: resolvedUrl
    var loadFailed by remember(model) { mutableStateOf(false) }
    val request = remember(context, model) {
        model?.let { buildExtensionIconRequest(context, it) }
    }
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center,
    ) {
        if (request != null && !loadFailed) {
            AsyncImage(
                model = request,
                contentDescription = fallbackLabel,
                contentScale = ContentScale.Fit,
                onError = { loadFailed = true },
                modifier = Modifier.size(40.dp),
            )
        } else {
            Icon(
                ReaderIcons.ThirdPartyAppsData,
                contentDescription = null,
                tint = cs.onSurfaceVariantSummary,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

/**
 * Interactive category & home feed browser modal for any installed NovelBook text-novel extension.
 */
@Composable
fun NovelBookExploreModal(vm: PlayerViewModel, ui: UiState) {
    val novelbook = ui.novelbook
    val ext = novelbook.exploreExt ?: return
    val cs = MiuixTheme.colorScheme
    val maxHeight = LocalConfiguration.current.screenHeightDp.dp * 0.86f
    val allTabs = remember(novelbook.exploreTabs, novelbook.exploreGenreTabs) {
        novelbook.exploreTabs + novelbook.exploreGenreTabs
    }

    ReaderBottomSheet(
        show = true,
        insideMargin = DpSize.Zero,
        onDismissRequest = { vm.closeNovelBookExplore() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxHeight)
                .navigationBarsPadding()
                .padding(horizontal = 18.dp)
                .padding(bottom = 16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        ext.metadata.name,
                        style = MiuixTheme.textStyles.title2,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        ext.effectiveDomain().ifBlank { ext.metadata.source },
                        style = MiuixTheme.textStyles.body2,
                        color = cs.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (allTabs.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(allTabs, key = { "${it.script}|${it.input}|${it.title}" }, contentType = { "explore_tab" }) { tab ->
                        val selected = tab == novelbook.exploreSelectedTab
                        Button(
                            onClick = { vm.selectNovelBookExploreTab(tab) },
                            colors = if (selected) {
                                readerModalButtonColors(GlassDialogButtonRole.Primary)
                            } else {
                                readerModalButtonColors()
                            },
                            minHeight = 36.dp,
                            insideMargin = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            if (selected) {
                                Icon(ReaderIcons.Ok, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                            }
                            Text(tab.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Spacer(Modifier.height(10.dp))

            when {
                novelbook.exploreLoading -> {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                }
                novelbook.exploreError != null && novelbook.exploreItems.isEmpty() -> {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            novelbook.exploreError,
                            style = MiuixTheme.textStyles.body1,
                            color = cs.onSurfaceVariantSummary,
                        )
                        novelbook.exploreSelectedTab?.let { curTab ->
                            Button(
                                colors = readerModalButtonColors(),
                                onClick = { vm.selectNovelBookExploreTab(curTab) },
                            ) {
                                Icon(ReaderIcons.Refresh, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Thử lại")
                            }
                        }
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 12.dp),
                    ) {
                        itemsIndexed(novelbook.exploreItems, key = { index, it -> "$index:${it.link}" }, contentType = { _, _ -> "explore_item" }) { _, item ->
                            ExploreBookRow(
                                item = item,
                                opening = ui.webOpeningUrl == item.link,
                                onClick = { vm.openStoryDetailFromExplore(item, novelbook.exploreExt) },
                                onPlay = { vm.playNovelBookExploreItem(item) },
                            )
                        }
                        if (!novelbook.exploreNextPage.isNullOrBlank()) {
                            item("load_more", contentType = "load_more") {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Button(
                                        colors = readerModalButtonColors(),
                                        onClick = { vm.loadMoreNovelBookExplore() },
                                        enabled = !novelbook.exploreLoadingMore,
                                    ) {
                                        if (novelbook.exploreLoadingMore) {
                                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                            Spacer(Modifier.width(8.dp))
                                        }
                                        Text(if (novelbook.exploreLoadingMore) "Đang tải..." else "Tải thêm")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExploreBookRow(
    item: NovelBookBookItem,
    opening: Boolean,
    onPlay: () -> Unit,
    onClick: () -> Unit = onPlay,
) {
    val cs = MiuixTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .readerCardMaterial(cs.surface, 18.dp)
            .noGrayClick(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CoverArt(
            colorHex = "#2B5B84",
            imageUrl = item.cover,
            modifier = Modifier.size(width = 52.dp, height = 72.dp),
            corner = 10.dp,
            label = item.name,
            sizeHintPx = 160,
            fallbackKey = item.link,
            shape = RoundedCornerShape(10.dp),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                item.name,
                style = MiuixTheme.textStyles.title4,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (item.description.isNotBlank()) {
                Text(
                    item.description,
                    style = MiuixTheme.textStyles.body2,
                    color = cs.onSurfaceVariantSummary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (item.tag.isNotBlank()) {
                Surface(
                    shape = CircleShape,
                    color = cs.primaryContainer.copy(alpha = 0.7f),
                    contentColor = cs.onPrimaryContainer,
                ) {
                    Text(
                        item.tag,
                        style = MiuixTheme.textStyles.footnote2,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        if (opening) {
            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
        } else {
            IconButton(onClick = onPlay, modifier = Modifier.size(36.dp)) {
                Icon(ReaderIcons.Play, "Nghe ngay", tint = cs.primary)
            }
        }
    }
}

private fun String?.isNovelBookEncryptionError(): Boolean =
    this != null && (
        "encrypt=true" in this ||
            "mã hoá" in this ||
            "mã hóa" in this ||
            "giải mã" in this ||
            "giai ma" in this
    )
