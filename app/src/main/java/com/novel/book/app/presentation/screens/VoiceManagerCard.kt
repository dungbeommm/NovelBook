package com.novel.book.app.presentation.screens

import com.novel.book.app.presentation.components.ReaderTip
import com.novel.book.app.presentation.components.ReaderRichTooltip
import com.novel.book.app.presentation.components.ReaderPullToRefresh
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.novel.book.app.engine.speech.NovelBookModelRow
import com.novel.book.app.engine.speech.NovelBookTtsRuntime
import com.novel.book.app.model.VoiceOption
import com.novel.book.app.presentation.LocalBottomBarInset
import com.novel.book.app.presentation.PlayerViewModel
import com.novel.book.app.presentation.UiState
import com.novel.book.app.presentation.collectAsStateSafe
import com.novel.book.app.presentation.useGlassCards
import com.novel.book.app.presentation.components.wallpaperMaterial
import com.novel.book.app.presentation.components.ReaderFilterTabs
import com.novel.book.app.presentation.components.ReaderTabPager
import com.novel.book.app.presentation.components.rememberReaderTabSelection
import com.novel.book.app.presentation.components.ReaderIcons
import com.novel.book.app.presentation.components.ReaderSearchField
import com.novel.book.app.presentation.components.SpeakerAvatar
import com.novel.book.app.presentation.motion.Motion
import com.novel.book.app.presentation.theme.LocalUiStyleConfig
import java.util.Locale
import com.novel.book.app.presentation.components.ReaderBasicComponent as BasicComponent
import com.novel.book.app.presentation.components.ReaderButton as Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import com.novel.book.app.presentation.components.WallpaperCard as Card
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Icon
import com.novel.book.app.presentation.components.ReaderIconButton as IconButton
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import com.novel.book.app.presentation.components.ReaderTextButton as TextButton
import top.yukonga.miuix.kmp.preference.SwitchPreference
import com.novel.book.app.presentation.ReaderDropdownPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.novel.book.app.presentation.ReaderBottomSheet
import com.novel.book.app.presentation.ReaderDialog
import com.novel.book.app.presentation.components.readerModalTextButtonColors
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole

/** Compatibility wrapper for legacy references; delegates to [VoiceManagerPage]. */
@Composable
fun VoiceManagerCard(
    vm: PlayerViewModel,
    ui: UiState,
) {
    VoiceManagerPage(vm = vm, ui = ui)
}

@Composable
fun VoiceManagerPage(
    vm: PlayerViewModel,
    ui: UiState,
) {
    val cs = MiuixTheme.colorScheme
    val focusManager = LocalFocusManager.current
    val catalog by NovelBookTtsRuntime.state.collectAsStateSafe()
    val tabs = listOf(Installed, Downloadable, Services)
    val pager = rememberPagerState(pageCount = { tabs.size })
    val tabSelection = rememberReaderTabSelection(pager, ui.smoothAnimations)
    val selectedTab = tabSelection.selectedIndex
    var query by rememberSaveable { mutableStateOf("") }
    var language by rememberSaveable { mutableStateOf(AllVoices) }
    var tool by rememberSaveable { mutableStateOf(AllVoices) }
    var gender by rememberSaveable { mutableStateOf(AllVoices) }
    var singleVoiceDownloads by rememberSaveable { mutableStateOf(false) }
    var filtersOpen by remember { mutableStateOf(false) }
    var deleteModelId by rememberSaveable { mutableStateOf<String?>(null) }
    val tabScrollStates = listOf(rememberLazyListState(), rememberLazyListState(), rememberLazyListState())
    val tabExpandedStates = listOf(
        rememberSaveable { mutableStateOf<List<String>>(emptyList()) },
        rememberSaveable { mutableStateOf<List<String>>(emptyList()) },
        rememberSaveable { mutableStateOf<List<String>>(emptyList()) },
    )

    LaunchedEffect(vm) { vm.reloadVoiceCatalog() }

    val groups = remember(catalog.models, ui.voiceGroups) {
        val voices = ui.voiceGroups.flatMap { it.voices }
        val byId = voices.associateBy { it.id }
        val modelVariants = catalog.models.flatMap { row ->
            val model = row.model
            val engine = NovelBookTtsRuntime.engineLabel(model.modelType)
            val label = if (model.speakerCount > 1) "$engine · ${model.name}" else engine
            val knownNames = model.catalogSpeakerNames
            (0 until row.voiceCount).mapNotNull { index ->
                val key = "novelbook:${model.id}:$index"
                val voice = byId[key]
                val name = voice?.label?.removePrefix("${model.name} · ")
                    ?: knownNames.getOrNull(index)
                    ?: model.name.takeIf { row.voiceCount == 1 }
                name?.let {
                    VoiceVariant(it, label, engine, model.language, model.gender, key, voice, row)
                }
            }.ifEmpty {
                listOf(VoiceVariant(model.name, label, engine, model.language, model.gender, model.id, null, row))
            }
        }
        val serviceVariants = voices.filterNot { it.id.startsWith("novelbook:") }.map {
            VoiceVariant(it.label, it.provider, it.provider, it.language, it.gender, it.id, it, null)
        }
        (modelVariants + serviceVariants)
            .groupBy { voiceGroupKey(it.name) }
            .map { (key, variants) -> NamedVoiceGroup(key, variants.first().name, variants) }
            .sortedWith(compareBy(java.text.Collator.getInstance(Locale.forLanguageTag("vi"))) { it.name })
    }

    val variants = groups.flatMap { it.variants }
    val languageOptions = variants.map { languageLabel(it.language) }.distinct().sorted()
    val toolOptions = variants.map { it.tool }.distinct().sorted()
    val genderOptions = variants.map { genderLabel(it.gender) }.distinct().sorted()
    val search = voiceSearchKey(query.trim())
    val activeFilterCount = listOf(language, tool, gender).count { it != AllVoices } +
        if (singleVoiceDownloads) 1 else 0

    fun matches(value: String, filter: String) = filter == AllVoices || value == filter
    val visibleBySection = remember(groups, language, tool, gender, singleVoiceDownloads, search) {
        tabs.associateWith { section ->
            groups.mapNotNull { group ->
                val filtered = group.variants.filter { variant ->
                    // Filter each variant before showing its group: one named voice may appear in
                    // multiple tabs (e.g. one installed model plus a downloadable version).
                    matches(languageLabel(variant.language), language) &&
                        matches(variant.tool, tool) &&
                        matches(genderLabel(variant.gender), gender) &&
                        variant.availability == section &&
                        (!singleVoiceDownloads || variant.availability != Downloadable || variant.model?.model?.speakerCount == 1) &&
                        (search.isEmpty() || listOf(group.name, variant.label, variant.model?.model?.description.orEmpty())
                            .any { voiceSearchKey(it).contains(search) })
                }
                if (filtered.isEmpty()) null else group.copy(variants = filtered)
            }

        }
    }
    val visible = visibleBySection[tabs[selectedTab]].orEmpty()

    Column(
        modifier = Modifier.fillMaxSize()
            .padding(top = LocalSettingsHeaderInset.current + 4.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = SettingsOuterPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ReaderFilterTabs(
                tabs = tabs,
                selectedTabIndex = selectedTab,
                onTabSelected = {
                    focusManager.clearFocus()
                    tabSelection.onSelect(it)
                },
                modifier = Modifier.fillMaxWidth(),
                minWidth = 112.dp,
                maxWidth = 170.dp,
            )
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ReaderSearchField(
                    query = query,
                    onQueryChange = { query = it },
                    label = "Tìm giọng đọc",
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "${visible.size} giọng đọc",
                        Modifier.weight(1f).padding(start = 8.dp),
                        style = MiuixTheme.textStyles.body2,
                        color = cs.onSurfaceVariantSummary,
                    )
                    val filterActive = activeFilterCount > 0
                    val filterGlass = useGlassCards()
                    val filterShape = RoundedCornerShape(18.dp)
                    val filterModifier = if (filterGlass) {
                        val tint = if (filterActive) cs.primary.copy(alpha = 0.24f) else cs.surfaceContainer
                        Modifier.clip(filterShape).then(
                            wallpaperMaterial(tint, filterShape, cardTuning = false),
                        )
                    } else Modifier
                    Button(
                        onClick = {
                            focusManager.clearFocus()
                            filtersOpen = true
                        },
                        modifier = filterModifier,
                        colors = when {
                            filterGlass -> ButtonDefaults.buttonColors(
                                color = Color.Transparent,
                                contentColor = if (filterActive) cs.primary else cs.onSurface,
                            )
                            filterActive -> ButtonDefaults.buttonColorsPrimary()
                            else -> ButtonDefaults.buttonColors()
                        },
                        cornerRadius = 18.dp,
                        minHeight = 36.dp,
                        insideMargin = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Icon(ReaderIcons.Tune, null, Modifier.size(17.dp))
                        Text(
                            if (activeFilterCount > 0) "Bộ lọc ($activeFilterCount)" else "Bộ lọc",
                            modifier = Modifier.padding(start = 6.dp),
                            style = MiuixTheme.textStyles.body2,
                        )
                    }
                }
            }
        }
        ReaderTabPager(
            pager = pager,
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) { page ->
            val section = tabs[page]
            val visible = visibleBySection[section].orEmpty()
            val firstInstalledKey = if (section == Installed) visible.firstOrNull()?.key else null
            var expanded by tabExpandedStates[page]
            ReaderPullToRefresh(
                busy = catalog.loadingCatalog || catalog.models.any { it.progress != null },
                onRefresh = { vm.reloadVoiceCatalog(manual = true) },
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    state = tabScrollStates[page],
                    contentPadding = PaddingValues(
                        start = SettingsOuterPadding,
                        top = 8.dp,
                        end = SettingsOuterPadding,
                        bottom = 28.dp + LocalBottomBarInset.current,
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val status = ui.voiceActionStatus ?: catalog.message
                    if (!catalog.runtimeReady || !status.isNullOrBlank() || (catalog.loadingCatalog && catalog.models.isEmpty())) {
                        item("status") {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (!catalog.runtimeReady) Text("Giọng ngoại tuyến cần bản cài ARM64.", color = cs.error, style = MiuixTheme.textStyles.body2)
                                if (!status.isNullOrBlank()) Text(status, style = MiuixTheme.textStyles.body2, color = cs.onSurfaceVariantSummary)
                                if (catalog.loadingCatalog && catalog.models.isEmpty()) LinearProgressIndicator(Modifier.fillMaxWidth())
                            }
                        }
                    }

                    if (visible.isNotEmpty()) {
                        item("section:$section") { VoiceSectionTitle(section, visible.size) }
                        items(visible, key = { "voice:$section:${it.key}" }, contentType = { "voice_group_card" }) { group ->
                            val defaultOpen = group.key == firstInstalledKey ||
                                group.variants.any { it.key == ui.selectedVoice } ||
                                search.isNotEmpty()
                            val open = defaultOpen xor (group.key in expanded)
                            NamedVoiceCard(
                                group = group,
                                open = open,
                                selectedVoice = ui.selectedVoice,
                                runtimeReady = catalog.runtimeReady,
                                vm = vm,
                                onToggle = {
                                    expanded = if (group.key in expanded) expanded - group.key else expanded + group.key
                                },
                                onDelete = { deleteModelId = it },
                            )
                        }
                    }

                    if (visible.isEmpty() && !catalog.loadingCatalog) {
                        item("empty") {
                            Text(
                                if (section == Installed && search.isEmpty() && activeFilterCount == 0) {
                                    "Chưa tải mô hình giọng nào."
                                } else "Không tìm thấy giọng phù hợp.",
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
                                style = MiuixTheme.textStyles.body2,
                                color = cs.onSurfaceVariantSummary,
                            )
                        }
                    }
                }
            }
        }
    }

    if (filtersOpen) {
        ReaderBottomSheet(
            show = true,
            title = "Bộ lọc giọng đọc",
            onDismissRequest = { filtersOpen = false },
            insideMargin = DpSize(16.dp, 8.dp),
        ) {
            Column(
                Modifier.fillMaxWidth().navigationBarsPadding()
                    .verticalScroll(rememberScrollState()).padding(bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Card(Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                    VoiceFilterPreference("Ngôn ngữ", language, listOf(AllVoices) + languageOptions) { language = it }
                    VoiceFilterPreference("Công cụ", tool, listOf(AllVoices) + toolOptions) { tool = it }
                    VoiceFilterPreference("Giới tính", gender, listOf(AllVoices) + genderOptions) { gender = it }
                    SwitchPreference(
                        title = "Chỉ gói tải về có một giọng",
                        endActions = { ReaderRichTooltip(ReaderTip.SingleVoice) },
                        checked = singleVoiceDownloads,
                        onCheckedChange = { singleVoiceDownloads = it },
                    )
                }
                if (activeFilterCount > 0) {
                    TextButton(
                        colors = readerModalTextButtonColors(),
                        text = "Đặt lại bộ lọc",
                        onClick = {
                            language = AllVoices
                            tool = AllVoices
                            gender = AllVoices
                            singleVoiceDownloads = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                TextButton(
                    text = "Xem ${visible.size} giọng đọc",
                    onClick = { filtersOpen = false },
                    modifier = Modifier.fillMaxWidth(),
                    colors = readerModalTextButtonColors(GlassDialogButtonRole.Primary),
                )
            }
        }
    }

    val pending = catalog.models.firstOrNull { it.model.id == deleteModelId && it.installed }
    if (pending != null) {
        val selected = ui.selectedVoice.startsWith("novelbook:${pending.model.id}:")
        ReaderDialog(
            show = true,
            title = if (selected) "Gói giọng đang được chọn" else "Xóa ${pending.model.name}?",
            onDismissRequest = { deleteModelId = null },
        ) {
            Text(
                    if (selected) "Chọn giọng khác trước khi xóa gói này."
                    else "Thao tác này xóa toàn bộ ${pending.voiceCount} giọng trong gói. Bạn có thể tải lại sau.",
                )
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            ) {
                if (!selected) {
                    TextButton(
                        colors = readerModalTextButtonColors(),
                        text = "Hủy",
                        onClick = { deleteModelId = null },
                    )
                }
                TextButton(
                        text = if (selected) "Đóng" else "Xóa gói",
                        colors = if (selected) readerModalTextButtonColors(GlassDialogButtonRole.Primary) else
                            readerModalTextButtonColors(GlassDialogButtonRole.Destructive),
                        onClick = {
                            if (!selected) vm.updateVoiceModel(pending.model.id, install = false)
                            deleteModelId = null
                        },
                    )
            }
        }
    }
}

private data class VoiceVariant(
    val name: String,
    val label: String,
    val tool: String,
    val language: String,
    val gender: String,
    val key: String,
    val voice: VoiceOption?,
    val model: NovelBookModelRow?,
) {
    val availability: String
        get() = when (model?.installed) {
            true -> Installed
            false -> Downloadable
            null -> Services
        }
}

private data class NamedVoiceGroup(val key: String, val name: String, val variants: List<VoiceVariant>)

private const val AllVoices = "Tất cả"
private const val Installed = "Đã tải"
private const val Downloadable = "Có sẵn"
private const val Services = "Nguồn giọng khác"
private val voiceDiacritics = Regex("\\p{M}+")
private val voiceNameSpace = Regex("\\s+")

private fun voiceGroupKey(value: String): String =
    java.text.Normalizer.normalize(value.trim().replace(voiceNameSpace, " ").lowercase(Locale.ROOT), java.text.Normalizer.Form.NFC)

internal fun voiceSearchKey(value: String): String =
    java.text.Normalizer.normalize(value.lowercase(Locale.ROOT).replace('đ', 'd'), java.text.Normalizer.Form.NFD)
        .replace(voiceDiacritics, "")

@Composable
private fun VoiceSectionTitle(title: String, count: Int) {
    SmallTitle(
        text = "$title ($count)",
        insideMargin = PaddingValues(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 2.dp),
    )
}

@Composable
private fun NamedVoiceCard(
    group: NamedVoiceGroup,
    open: Boolean,
    selectedVoice: String,
    runtimeReady: Boolean,
    vm: PlayerViewModel,
    onToggle: () -> Unit,
    onDelete: (String) -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    val versions = group.variants.sortedBy { if (it.availability == Installed) 0 else 1 }
    val primary = versions.first()
    val single = versions.size == 1
    val summary = if (single) {
        listOfNotNull(
            primary.label,
            languageLabel(primary.language),
            primary.model?.model?.sizeBytes?.let(::formatModelSize),
        ).joinToString(" · ")
    } else {
        "${versions.size} phiên bản · ${versions.map { it.tool }.distinct().joinToString(", ")}"
    }

    Card(Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
        BasicComponent(
            title = group.name,
            summary = summary,
            insideMargin = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            startAction = {
                SpeakerAvatar(
                    name = group.name,
                    gender = primary.gender,
                    size = 34.dp,
                )
            },
            endActions = {
                if (single) {
                    VoiceActionCluster(primary, selectedVoice, runtimeReady, vm, onDelete)
                } else {
                    Icon(
                        if (open) ReaderIcons.ExpandLess else ReaderIcons.PageDown,
                        contentDescription = if (open) "Thu gọn" else "Mở phiên bản",
                        tint = colors.onSurfaceVariantSummary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            },
            onClick = if (single) null else onToggle,
        )
        if (!single) {
            AnimatedVisibility(
                visible = open,
                enter = Motion.expandFadeEnter(LocalUiStyleConfig.current.smoothAnimations),
                exit = Motion.shrinkFadeExit(LocalUiStyleConfig.current.smoothAnimations),
            ) {
                Column(Modifier.padding(horizontal = 14.dp).padding(bottom = 6.dp)) {
                    versions.forEach { variant ->
                        key(variant.key) {
                            VoiceVariantRow(variant, selectedVoice, runtimeReady, vm, onDelete)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VoiceActionCluster(
    variant: VoiceVariant,
    selectedVoice: String,
    runtimeReady: Boolean,
    vm: PlayerViewModel,
    onDelete: (String) -> Unit,
) {
    val cs = MiuixTheme.colorScheme
    val row = variant.model
    val voice = variant.voice
    val current = voice?.id == selectedVoice
    val onlineSample = row?.model?.previewUrl?.takeIf { row.model.speakerCount == 1 }
    val preview: (() -> Unit)? = when {
        voice != null -> { { vm.previewVoice(voice.id) } }
        onlineSample != null -> { { vm.previewVoiceModel(onlineSample) } }
        else -> null
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        if (preview != null) {
            IconButton(onClick = preview, modifier = Modifier.size(32.dp)) {
                Icon(ReaderIcons.Play, "Nghe thử ${variant.name}", tint = cs.onSurfaceVariantSummary, modifier = Modifier.size(18.dp))
            }
        }
        if (voice != null) {
            IconButton(
                onClick = { vm.setVoice(voice.id) },
                modifier = Modifier.size(32.dp),
            ) {
                Icon(
                    ReaderIcons.Ok,
                    contentDescription = "Dùng ${variant.name}",
                    tint = if (current) cs.primary else cs.onSurfaceVariantSummary.copy(alpha = 0.35f),
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        if (row != null) {
            when {
                row.progress != null -> CircularProgressIndicator(
                    progress = { row.progress.coerceIn(0f, 1f) },
                    modifier = Modifier.padding(horizontal = 6.dp).size(18.dp),
                    strokeWidth = 2.dp,
                )
                row.installed -> IconButton(
                    onClick = { onDelete(row.model.id) },
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(ReaderIcons.Delete, "Xóa gói ${row.model.name}", tint = cs.onSurfaceVariantSummary.copy(alpha = 0.7f), modifier = Modifier.size(18.dp))
                }
                else -> IconButton(
                    onClick = { if (runtimeReady) vm.updateVoiceModel(row.model.id, install = true) },
                    enabled = runtimeReady,
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        ReaderIcons.Download,
                        "Tải gói ${row.model.name}",
                        tint = if (runtimeReady) cs.primary else cs.onSurfaceVariantSummary.copy(alpha = 0.35f),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun VoiceVariantRow(
    variant: VoiceVariant,
    selectedVoice: String,
    runtimeReady: Boolean,
    vm: PlayerViewModel,
    onDelete: (String) -> Unit,
) {
    val cs = MiuixTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                variant.label,
                style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.Medium),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val details = listOfNotNull(
                languageLabel(variant.language),
                variant.model?.model?.sizeBytes?.let(::formatModelSize),
                variant.model?.model?.speakerCount?.takeIf { it > 1 }?.let { "$it giọng" },
                if (variant.voice?.id == selectedVoice) "Đang dùng" else null,
            ).joinToString(" · ")
            Text(
                details,
                style = MiuixTheme.textStyles.body2,
                color = cs.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        VoiceActionCluster(variant, selectedVoice, runtimeReady, vm, onDelete)
    }
}

private fun formatModelSize(bytes: Long): String = when {
    bytes >= 1024L * 1024L -> String.format(Locale.getDefault(), "%.1f MB", bytes / (1024.0 * 1024.0))
    bytes >= 1024L -> "${bytes / 1024L} KB"
    else -> "$bytes B"
}

@Composable
private fun VoiceFilterPreference(
    title: String,
    selected: String,
    options: List<String>,
    onSelected: (String) -> Unit,
) {
    // Keep a previously selected value visible if a catalog refresh removes its last match.
    val availableOptions = if (selected in options) options else options + selected
    ReaderDropdownPreference(
        title = title,
        items = availableOptions,
        selectedIndex = availableOptions.indexOf(selected).coerceAtLeast(0),
        onSelectedIndexChange = { index -> availableOptions.getOrNull(index)?.let(onSelected) },
    )
}

private fun languageLabel(language: String): String = when (language.lowercase().substringBefore('-')) {
    "vi", "vie" -> "Tiếng Việt"
    "en", "eng" -> "Tiếng Anh"
    "zh", "cmn" -> "Tiếng Trung"
    "ja", "jpn" -> "Tiếng Nhật"
    "ko", "kor" -> "Tiếng Hàn"
    "mul" -> "Đa ngôn ngữ"
    "khác", "" -> "Khác"
    else -> language
}

private fun genderLabel(gender: String): String = when (gender.uppercase()) {
    "MALE" -> "Nam"
    "FEMALE" -> "Nữ"
    "NEUTRAL" -> "Trung tính"
    "MULTI" -> "Nhiều giọng"
    else -> "Khác"
}

