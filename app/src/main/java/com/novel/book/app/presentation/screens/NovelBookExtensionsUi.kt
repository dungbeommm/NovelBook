@file:OptIn(
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
)
package com.novel.book.app.presentation.screens
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.AddLink
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Update
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.novel.book.app.engine.extensions.NovelBookBookItem
import com.novel.book.app.engine.extensions.NovelBookConfigDiscovery
import com.novel.book.app.engine.extensions.NovelBookExtension
import com.novel.book.app.engine.extensions.NovelBookExtensionPolicy
import com.novel.book.app.engine.extensions.NovelBookJsEngine
import com.novel.book.app.engine.extensions.NovelBookRepo
import com.novel.book.app.engine.extensions.NovelBookRepoItem
import com.novel.book.app.presentation.PlayerViewModel
import com.novel.book.app.presentation.UiState
import com.novel.book.app.presentation.addOrDownloadNovelBookUrl
import com.novel.book.app.presentation.clearNovelBookBanner
import com.novel.book.app.presentation.closeNovelBookExplore
import com.novel.book.app.presentation.components.CoverArt
import com.novel.book.app.presentation.components.ReaderSwitch
import com.novel.book.app.presentation.components.SectionLabel
import com.novel.book.app.presentation.components.noGrayClick
import com.novel.book.app.presentation.importNovelBookZipUri
import com.novel.book.app.presentation.installNovelBookRepoItem
import com.novel.book.app.presentation.loadMoreNovelBookExplore
import com.novel.book.app.presentation.openNovelBookExplore
import com.novel.book.app.presentation.openStoryDetailFromExplore
import com.novel.book.app.presentation.playNovelBookExploreItem
import com.novel.book.app.presentation.refreshNovelBookRepo
import com.novel.book.app.presentation.removeNovelBookExtension
import com.novel.book.app.presentation.removeNovelBookRepo
import com.novel.book.app.presentation.selectNovelBookCatalogRepo
import com.novel.book.app.presentation.selectNovelBookExploreTab
import com.novel.book.app.presentation.setNovelBookCatalogFilter
import com.novel.book.app.presentation.theme.nbCardShape
import com.novel.book.app.presentation.toggleNovelBookExtension
import com.novel.book.app.presentation.updateNovelBookConfig
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.ProgressIndicatorDefaults
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowBottomSheet
import top.yukonga.miuix.kmp.window.WindowDialog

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
    onOpenStore: () -> Unit,
    onOpenImport: () -> Unit,
) {
    val novelbook = ui.novelbook
    val q = searchQuery.trim()
    val filteredInstalled = if (q.isEmpty()) {
        novelbook.installed
    } else {
        novelbook.installed.filter { ext ->
            ext.metadata.name.contains(q, ignoreCase = true) ||
                ext.metadata.source.contains(q, ignoreCase = true) ||
                ext.metadata.author.contains(q, ignoreCase = true) ||
                ext.metadata.description.contains(q, ignoreCase = true)
        }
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

    item("novelbook_installed_header", contentType = "section_label") {
        val label = if (q.isEmpty()) {
            "Đã cài đặt (${novelbook.installed.size})"
        } else {
            "Kết quả tìm kiếm (${filteredInstalled.size}/${novelbook.installed.size})"
        }
        SectionLabel(label)
    }

    if (novelbook.installed.isEmpty()) {
        item("novelbook_installed_empty", contentType = "empty") {
            val cs = MiuixTheme.colorScheme
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp)).background(cs.surface)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    Icons.Outlined.Extension,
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
                        Icon(Icons.Outlined.Download, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Tải tiện ích", maxLines = 1)
                    }
                    Button(
                        onClick = onOpenImport,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Outlined.AddLink, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Nhập tiện ích", maxLines = 1)
                    }
                }
            }
        }
    } else if (filteredInstalled.isEmpty()) {
        item("novelbook_search_empty", contentType = "empty") {
            val cs = MiuixTheme.colorScheme
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = cs.surfaceVariant,
            ) {
                Text(
                    text = "Không tìm thấy tiện ích đã cài khớp \"$q\".",
                    modifier = Modifier.padding(16.dp),
                    style = MiuixTheme.textStyles.body2,
                    color = cs.onSurfaceVariantSummary,
                )
            }
        }
    } else {
        items(filteredInstalled, key = { "novelbook_inst_${it.id}" }, contentType = { "installed_ext" }) { ext ->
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
}

@Composable
internal fun NovelBookImportExtensionSheet(
    vm: PlayerViewModel,
    ui: UiState,
    onDismiss: () -> Unit,
) {
    val cs = MiuixTheme.colorScheme
    WindowBottomSheet(
        show = true,
        insideMargin = DpSize.Zero,
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SettingsSheetHeader(
                title = "Nhập tiện ích mở rộng",
                onClose = onDismiss,
            )
            NovelBookImporterCard(vm = vm, ui = ui)
        }
    }
}

private enum class CatalogFilterTab { ALL, ADDON, WEB_NOVEL, UPDATABLE }

private val ADDON_ITEM_TYPES = setOf(
    "addon", "add-on", "extra", "utility", "tool", "plugin",
    "bridge", "link-bridge", "translate", "adblock",
    "bosung", "bo_sung", "bổ sung",
)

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
    repo.url.equals(com.novel.book.app.engine.extensions.NovelBookMahoaCodec.EXT_CATALOG_URL, ignoreCase = true) ||
        repo.url.contains("uri410/", ignoreCase = true)

private fun displayRepoName(repo: NovelBookRepo): String {
    if (isBuiltInNovelBookRepo(repo) || repo.name.contains("uri410/", ignoreCase = true)) {
        return "Kho NovelBook"
    }
    return repo.name.substringBefore(" (http").trim().ifBlank { "Kho tiện ích" }
}

@Composable
internal fun NovelBookCatalogDownloadSheet(
    vm: PlayerViewModel,
    ui: UiState,
    onOpenImport: () -> Unit,
    onDismiss: () -> Unit,
) {
    val cs = MiuixTheme.colorScheme
    val maxSheetHeight = LocalConfiguration.current.screenHeightDp.dp * 0.86f
    val novelbook = ui.novelbook
    var selectedTab by remember { mutableStateOf(CatalogFilterTab.ALL) }

    // Tự động đồng bộ kho tiện ích mặc định nếu người dùng chưa có kho nào.
    LaunchedEffect(novelbook.repos.isEmpty()) {
        if (novelbook.repos.isEmpty() && novelbook.installingUrl == null) {
            vm.addOrDownloadNovelBookUrl(com.novel.book.app.engine.extensions.NovelBookMahoaCodec.EXT_CATALOG_URL)
        }
    }

    val activeRepo = novelbook.repos.firstOrNull { it.url == novelbook.catalogRepoUrl }
        ?: novelbook.repos.firstOrNull()
    val rawItems = activeRepo?.let { novelbook.repoItems[it.url].orEmpty() }.orEmpty()
    val repoBusy = activeRepo != null && activeRepo.url in novelbook.busyKeys
    val syncingInitial = novelbook.repos.isEmpty() && novelbook.installingUrl != null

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
    val updatableCount = remember(rawItems, installedByPath) {
        rawItems.count { item ->
            val inst = installedByPath[item.path]
            inst != null && item.version > inst.metadata.version
        }
    }
    val addonCount = remember(rawItems) { rawItems.count(::isAddonCatalogItem) }
    val webNovelCount = (rawItems.size - addonCount).coerceAtLeast(0)

    LaunchedEffect(updatableCount) {
        if (selectedTab == CatalogFilterTab.UPDATABLE && updatableCount == 0) {
            selectedTab = CatalogFilterTab.ALL
        }
    }

    WindowBottomSheet(
        show = true,
        insideMargin = DpSize.Zero,
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxSheetHeight)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Header gọn gàng: tiêu đề + thống kê + nút làm mới / nhập / đóng
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Tải tiện ích mở rộng",
                        style = MiuixTheme.textStyles.title2.copy(fontWeight = FontWeight.SemiBold),
                        color = cs.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val subtitle = when {
                        syncingInitial -> "Đang đồng bộ danh sách nguồn truyện…"
                        rawItems.isNotEmpty() -> buildString {
                            append("${rawItems.size} nguồn truyện")
                            if (installedCount > 0) append(" · $installedCount đã cài")
                            if (updatableCount > 0) append(" · $updatableCount cập nhật")
                        }
                        else -> "Duyệt và cài nguồn đọc truyện trực tiếp"
                    }
                    Text(
                        text = subtitle,
                        style = MiuixTheme.textStyles.body2,
                        color = cs.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (activeRepo != null) {
                    Surface(
                        onClick = { if (!repoBusy) vm.refreshNovelBookRepo(activeRepo.url) },
                        shape = CircleShape,
                        color = cs.surfaceContainerHigh,
                        modifier = Modifier.size(38.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (repoBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    colors = ProgressIndicatorDefaults.progressIndicatorColors(foregroundColor = cs.primary),
                                )
                            } else {
                                Icon(
                                    Icons.Outlined.Refresh,
                                    contentDescription = "Làm mới danh sách",
                                    tint = cs.onSurface,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                        }
                    }
                }

                Surface(
                    onClick = {
                        onDismiss()
                        onOpenImport()
                    },
                    shape = CircleShape,
                    color = cs.surfaceContainerHigh,
                    modifier = Modifier.size(38.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Outlined.AddLink,
                            contentDescription = "Nhập tiện ích thủ công",
                            tint = cs.onSurface,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }

                Surface(
                    onClick = onDismiss,
                    shape = CircleShape,
                    color = cs.surfaceContainerHigh,
                    modifier = Modifier.size(38.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = "Đóng",
                            tint = cs.onSurface,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            if (novelbook.repos.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp)).background(cs.surface)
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
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(cs.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Outlined.Extension,
                                contentDescription = null,
                                tint = cs.onPrimaryContainer,
                                modifier = Modifier.size(24.dp),
                            )
                        }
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
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    vm.addOrDownloadNovelBookUrl(
                                        com.novel.book.app.engine.extensions.NovelBookMahoaCodec.EXT_CATALOG_URL,
                                    )
                                },
                                colors = ButtonDefaults.buttonColorsPrimary(),
                            ) {
                                Icon(Icons.Outlined.Download, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Tải kho mặc định")
                            }
                            Button(
                                onClick = {
                                    onDismiss()
                                    onOpenImport()
                                },
                            ) {
                                Icon(Icons.Outlined.AddLink, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Nhập thủ công")
                            }
                        }
                    }
                }
            } else {
                // Thanh tìm kiếm dạng pill mượt mà
                val filterQuery = novelbook.catalogFilterQuery
                if (rawItems.size >= 5) {
                    TextField(
                        value = filterQuery,
                        onValueChange = { vm.setNovelBookCatalogFilter(it) },
                        singleLine = true,
                        textStyle = MiuixTheme.textStyles.body1,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(CircleShape),
                        leadingIcon = {
                            Icon(
                                Icons.Outlined.Search,
                                contentDescription = null,
                                tint = cs.onSurfaceVariantSummary,
                                modifier = Modifier.size(19.dp),
                            )
                        },
                        trailingIcon = if (filterQuery.isNotBlank()) {
                            {
                                IconButton(
                                    onClick = { vm.setNovelBookCatalogFilter("") },
                                    modifier = Modifier.size(44.dp),
                                ) {
                                    Icon(Icons.Filled.Close, "Xoá lọc", modifier = Modifier.size(16.dp))
                                }
                            }
                        } else {
                            null
                        },
                        label = "Tìm trong ${rawItems.size} nguồn truyện…",
                        useLabelAsPlaceholder = true,
                    )
                }

                // Thanh chọn kho khi có từ 2 kho trở lên (không hiện link kho mặc định)
                if (novelbook.repos.size > 1) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        items(novelbook.repos, key = { "tab_${it.url}" }, contentType = { "repo_tab" }) { repo ->
                            val selected = repo.url == activeRepo?.url
                            Button(
                                onClick = { vm.selectNovelBookCatalogRepo(repo.url) },
                                colors = if (selected) {
                                    ButtonDefaults.buttonColorsPrimary()
                                } else {
                                    ButtonDefaults.buttonColors()
                                },
                                minHeight = 36.dp,
                                insideMargin = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                if (selected) {
                                    Icon(Icons.Filled.Check, null, Modifier.size(15.dp))
                                    Spacer(Modifier.width(6.dp))
                                }
                                Text(
                                        displayRepoName(repo),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                            }
                        }
                    }
                }

                // Cho phép gỡ kho tuỳ chỉnh nếu người dùng tự thêm (ẩn hoàn toàn kho mặc định)
                if (activeRepo != null && !isBuiltInNovelBookRepo(activeRepo)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp)).background(cs.surface)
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
                            enabled = !repoBusy,
                            modifier = Modifier.size(34.dp),
                        ) {
                            Icon(
                                Icons.Outlined.DeleteOutline,
                                contentDescription = "Xoá kho",
                                tint = cs.error,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                // Bộ lọc nhanh: Tất cả, Bổ sung, Web truyện
                if (rawItems.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item("filter_all") {
                            Button(
                                onClick = { selectedTab = CatalogFilterTab.ALL },
                                colors = if (selectedTab == CatalogFilterTab.ALL) {
                                    ButtonDefaults.buttonColorsPrimary()
                                } else {
                                    ButtonDefaults.buttonColors()
                                },
                                minHeight = 36.dp,
                                insideMargin = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Text("Tất cả (${rawItems.size})")
                            }
                        }
                        item("filter_addon") {
                            Button(
                                onClick = { selectedTab = CatalogFilterTab.ADDON },
                                colors = if (selectedTab == CatalogFilterTab.ADDON) {
                                    ButtonDefaults.buttonColorsPrimary()
                                } else {
                                    ButtonDefaults.buttonColors()
                                },
                                minHeight = 36.dp,
                                insideMargin = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Text("Bổ sung ($addonCount)")
                            }
                        }
                        item("filter_web_novel") {
                            Button(
                                onClick = { selectedTab = CatalogFilterTab.WEB_NOVEL },
                                colors = if (selectedTab == CatalogFilterTab.WEB_NOVEL) {
                                    ButtonDefaults.buttonColorsPrimary()
                                } else {
                                    ButtonDefaults.buttonColors()
                                },
                                minHeight = 36.dp,
                                insideMargin = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Text("Web truyện ($webNovelCount)")
                            }
                        }
                        if (updatableCount > 0) {
                            item("filter_updatable") {
                                Button(
                                    onClick = { selectedTab = CatalogFilterTab.UPDATABLE },
                                    colors = if (selectedTab == CatalogFilterTab.UPDATABLE) {
                                        ButtonDefaults.buttonColorsPrimary()
                                    } else {
                                        ButtonDefaults.buttonColors()
                                    },
                                    minHeight = 36.dp,
                                    insideMargin = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                ) {
                                    Text("Cập nhật ($updatableCount)")
                                }
                            }
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 12.dp),
                ) {
                    novelbookReposCatalogItems(
                        vm = vm,
                        ui = ui,
                        activeRepo = activeRepo,
                        rawItems = rawItems,
                        installedByPath = installedByPath,
                        selectedTab = selectedTab,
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
                if (isError) Icons.Outlined.ErrorOutline else Icons.Outlined.CheckCircle,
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
                Icon(Icons.Filled.Close, "Đóng", tint = content, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun NovelBookImporterCard(vm: PlayerViewModel, ui: UiState) {
    val cs = MiuixTheme.colorScheme
    val novelbook = ui.novelbook
    var urlInput by remember { mutableStateOf("") }
    val busy = novelbook.installingUrl != null

    val zipPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) vm.importNovelBookZipUri(uri)
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = cs.surfaceVariant,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    "Thêm kho hoặc gói Extension",
                    style = MiuixTheme.textStyles.title4.copy(fontWeight = FontWeight.SemiBold),
                )
                Text(
                    "Dán link plugin.json / plugin.zip hoặc chọn tệp .zip",
                    style = MiuixTheme.textStyles.body2,
                    color = cs.onSurfaceVariantSummary,
                )
            }

            TextField(
                value = urlInput,
                onValueChange = { urlInput = it },
                singleLine = true,
                enabled = !busy,
                modifier = Modifier.fillMaxWidth(),
                trailingIcon = if (urlInput.isNotBlank()) {
                    {
                        IconButton(onClick = { urlInput = "" }, modifier = Modifier.size(44.dp)) {
                            Icon(Icons.Filled.Close, "Xoá link", modifier = Modifier.size(16.dp))
                        }
                    }
                } else {
                    null
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(
                    onDone = {
                        if (urlInput.isNotBlank() && !busy) {
                            vm.addOrDownloadNovelBookUrl(urlInput)
                        }
                    },
                ),
                label = "https://.../plugin.json",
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = { vm.addOrDownloadNovelBookUrl(urlInput) },
                    enabled = !busy && urlInput.isNotBlank(),
                    modifier = Modifier.weight(1f).height(40.dp),
                ) {
                    Text(if (busy) "Đang tải..." else "Tải / Thêm", maxLines = 1)
                }
                Button(
                    onClick = {
                        zipPicker.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream", "*/*"))
                    },
                    enabled = !busy,
                    modifier = Modifier.height(40.dp),
                ) {
                    Icon(Icons.Outlined.FolderOpen, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Chọn ZIP", maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun NovelBookInstalledExtensionCard(
    ext: NovelBookExtension,
    configValues: Map<String, String>,
    repoUpdateItem: NovelBookRepoItem?,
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

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = cs.surfaceVariant,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ExtensionIconBox(
                    localIconFile = ext.localIconFile(),
                    iconUrl = ext.iconUrl,
                    fallbackLabel = ext.metadata.name,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        ext.metadata.name,
                        style = MiuixTheme.textStyles.title4.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val subtitle = buildString {
                        append("v${ext.metadata.version}")
                        if (domain.isNotBlank()) append(" · $domain")
                        if (ext.metadata.author.isNotBlank()) append(" · ${ext.metadata.author}")
                    }
                    Text(
                        subtitle,
                        style = MiuixTheme.textStyles.body2,
                        color = cs.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (ext.metadata.description.isNotBlank()) {
                        Text(
                            ext.metadata.description,
                            style = MiuixTheme.textStyles.footnote2,
                            color = cs.onSurfaceVariantSummary.copy(alpha = 0.8f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                ReaderSwitch(
                    checked = ext.enabled,
                    onCheckedChange = onToggle,
                )
            }

            HorizontalDivider(thickness = 0.5.dp, color = cs.dividerLine.copy(alpha = 0.4f))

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
                        Icon(Icons.Outlined.Explore, null, modifier = Modifier.size(16.dp))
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
                            Icon(Icons.Outlined.Update, null, modifier = Modifier.size(16.dp))
                        }
                        Spacer(Modifier.width(5.dp))
                        Text("Cập nhật v${repoUpdateItem.version}", maxLines = 1)
                    }
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { showConfigDialog = true }, modifier = Modifier.size(44.dp)) {
                    Icon(Icons.Outlined.Tune, "Cấu hình", tint = cs.onSurfaceVariantSummary, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = { confirmDelete = true }, modifier = Modifier.size(44.dp)) {
                    Icon(Icons.Outlined.DeleteOutline, "Xoá extension", tint = cs.onSurfaceVariantSummary.copy(alpha = 0.7f), modifier = Modifier.size(18.dp))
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

        WindowDialog(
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
                                                    ButtonDefaults.buttonColorsPrimary()
                                                } else {
                                                    ButtonDefaults.buttonColors()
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
                        text = "Huỷ",
                        onClick = { showConfigDialog = false },
                    )
                TextButton(
                        text = "Lưu",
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
        WindowDialog(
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
                        text = "Huỷ",
                        onClick = { confirmDelete = false },
                    )
                TextButton(
                        text = "Xoá",
                        onClick = {
                            confirmDelete = false
                            onDelete()
                        },
                        colors = ButtonDefaults.textButtonColors(textColor = cs.error),
                    )
            }
        }
    }
}

private fun LazyListScope.novelbookReposCatalogItems(
    vm: PlayerViewModel,
    ui: UiState,
    activeRepo: NovelBookRepo?,
    rawItems: List<NovelBookRepoItem>,
    installedByPath: Map<String, NovelBookExtension?>,
    selectedTab: CatalogFilterTab,
) {
    val novelbook = ui.novelbook
    val filterQuery = novelbook.catalogFilterQuery
    val k = filterQuery.trim().lowercase()
    val filteredItems = rawItems.filter { item ->
        val installed = installedByPath[item.path]
        val tabMatch = when (selectedTab) {
            CatalogFilterTab.ALL -> true
            CatalogFilterTab.ADDON -> isAddonCatalogItem(item)
            CatalogFilterTab.WEB_NOVEL -> !isAddonCatalogItem(item)
            CatalogFilterTab.UPDATABLE -> installed != null && item.version > installed.metadata.version
        }
        if (!tabMatch) return@filter false
        if (k.isBlank()) return@filter true
        item.name.lowercase().contains(k) ||
            item.author.lowercase().contains(k) ||
            item.source.lowercase().contains(k) ||
            item.description.lowercase().contains(k)
    }

    if (filteredItems.isEmpty()) {
        item("novelbook_repo_empty", contentType = "empty") {
            val cs = MiuixTheme.colorScheme
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = cs.surfaceVariant,
            ) {
                Text(
                    text = when {
                        rawItems.isEmpty() -> "Kho chưa có nguồn truyện nào."
                        filterQuery.isNotBlank() -> "Không tìm thấy tiện ích khớp \"$filterQuery\"."
                        selectedTab == CatalogFilterTab.ADDON -> "Chưa có tiện ích bổ sung nào trong kho."
                        selectedTab == CatalogFilterTab.WEB_NOVEL -> "Chưa có nguồn web truyện nào trong kho."
                        selectedTab == CatalogFilterTab.UPDATABLE -> "Tất cả tiện ích đều đang ở phiên bản mới nhất."
                        else -> "Không có tiện ích phù hợp bộ lọc hiện tại."
                    },
                    modifier = Modifier.padding(18.dp),
                    style = MiuixTheme.textStyles.body2,
                    color = cs.onSurfaceVariantSummary,
                )
            }
        }
    } else {
        itemsIndexed(
            items = filteredItems,
            key = { index, item -> "repo_item_${activeRepo?.url}_${index}_${item.path}" },
            contentType = { _, _ -> "repo_item" },
        ) { _, item ->
            val installedMatch = installedByPath[item.path]
            val itemError = novelbook.itemErrors[item.path]
            val sameHostAlternatives = remember(rawItems, item, itemError, novelbook.itemErrors) {
                val host = NovelBookExtensionPolicy.normalizeHost(item.source)
                if (host.isBlank() || !itemError.isNovelBookEncryptionError()) {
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
            .clip(RoundedCornerShape(20.dp)).background(cs.surface)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ExtensionIconBox(
                localIconFile = installed?.localIconFile(),
                iconUrl = item.icon,
                fallbackLabel = item.name,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = item.name,
                    style = MiuixTheme.textStyles.title4.copy(fontWeight = FontWeight.SemiBold),
                    color = cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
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
                        Icon(Icons.Filled.Check, null, modifier = Modifier.size(14.dp))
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
                    colors = ButtonDefaults.buttonColors(
                        color = cs.errorContainer,
                        contentColor = cs.onErrorContainer,
                    ),
                    modifier = Modifier.height(34.dp),
                    insideMargin = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Icon(Icons.Outlined.ErrorOutline, null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(errLabel, style = MiuixTheme.textStyles.footnote1, maxLines = 1, softWrap = false)
                }
            } else {
                Button(
                    onClick = onInstall,
                    enabled = !busy,
                    colors = if (needsUpdate) {
                        ButtonDefaults.buttonColors(
                            color = cs.primary,
                            contentColor = cs.onPrimary,
                        )
                    } else {
                        ButtonDefaults.buttonColors(
                            color = cs.primaryContainer,
                            contentColor = cs.onPrimaryContainer,
                        )
                    },
                    modifier = Modifier.height(34.dp),
                    insideMargin = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                ) {
                    if (busy) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(
                            if (needsUpdate) Icons.Outlined.Update else Icons.Outlined.Download,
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

@Composable
private fun ExtensionIconBox(
    localIconFile: java.io.File?,
    iconUrl: String,
    fallbackLabel: String,
) {
    val cs = MiuixTheme.colorScheme
    val context = LocalContext.current
    val model: Any? = localIconFile ?: iconUrl.takeIf { it.startsWith("https://") }
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(cs.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        if (model != null) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(model)
                    .crossfade(true)
                    .build(),
                contentDescription = fallbackLabel,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp)),
            )
        } else {
            Icon(Icons.Outlined.Extension, null, tint = cs.onPrimaryContainer, modifier = Modifier.size(20.dp))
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

    WindowBottomSheet(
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
                IconButton(onClick = { vm.closeNovelBookExplore() }) {
                    Icon(Icons.Filled.Close, "Đóng")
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
                                ButtonDefaults.buttonColorsPrimary()
                            } else {
                                ButtonDefaults.buttonColors()
                            },
                            minHeight = 36.dp,
                            insideMargin = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            if (selected) {
                                Icon(Icons.Filled.Check, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                            }
                            Text(tab.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = cs.dividerLine)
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
                                onClick = { vm.selectNovelBookExploreTab(curTab) },
                            ) {
                                Icon(Icons.Outlined.Refresh, null, modifier = Modifier.size(16.dp))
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
    val shape = nbCardShape(18.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape).background(cs.surface)
            .clip(shape)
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
                Icon(Icons.Filled.PlayArrow, "Nghe ngay", tint = cs.primary)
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
