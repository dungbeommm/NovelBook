package com.novel.book.app.presentation.screens
import com.novel.book.app.presentation.theme.LocalUiStyleConfig
import com.novel.book.app.presentation.motion.Motion

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.novel.book.app.presentation.collectAsStateSafe
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novel.book.app.engine.speech.NovelBookModelRow
import com.novel.book.app.engine.speech.NovelBookTtsRuntime
import com.novel.book.app.engine.speech.VoiceHealthLevel
import com.novel.book.app.model.VoiceOption
import com.novel.book.app.presentation.LocalBottomBarInset
import com.novel.book.app.presentation.PlayerViewModel
import com.novel.book.app.presentation.UiState
import com.novel.book.app.presentation.components.SpeakerAvatar
import com.novel.book.app.presentation.components.noGrayClick
import com.novel.book.app.presentation.showVoiceActionStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import com.novel.book.app.presentation.theme.nbCardSurface
import com.novel.book.app.presentation.theme.tuckedCornerShape
import java.util.Locale
import java.util.UUID

/** Compatibility wrapper for legacy references; delegates to [VoiceManagerPage]. */
@Composable
fun VoiceManagerCard(
    vm: PlayerViewModel,
    ui: UiState,
) {
    VoiceManagerPage(vm = vm, ui = ui)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoiceManagerPage(
    vm: PlayerViewModel,
    ui: UiState,
) {
    val cs = MaterialTheme.colorScheme
    val context = LocalContext.current
    val catalog by NovelBookTtsRuntime.state.collectAsStateSafe()
    var query by rememberSaveable { mutableStateOf("") }
    var language by rememberSaveable { mutableStateOf(AllVoices) }
    var tool by rememberSaveable { mutableStateOf(AllVoices) }
    var gender by rememberSaveable { mutableStateOf(AllVoices) }
    var availability by rememberSaveable { mutableStateOf(AllVoices) }
    var singleVoiceDownloads by rememberSaveable { mutableStateOf(false) }
    var expanded by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    var deleteModelId by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(context) {
        NovelBookTtsRuntime.loadCatalog(context)
        vm.refreshVoiceCatalog()
    }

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

    fun matches(value: String, filter: String) = filter == AllVoices || value == filter
    val visible = groups.mapNotNull { group ->
        val filtered = group.variants.filter { variant ->
            matches(languageLabel(variant.language), language) &&
                matches(variant.tool, tool) &&
                matches(genderLabel(variant.gender), gender) &&
                matches(variant.availability, availability) &&
                (!singleVoiceDownloads || variant.availability != Downloadable || variant.model?.model?.speakerCount == 1) &&
                (search.isEmpty() || listOf(group.name, variant.label, variant.model?.model?.description.orEmpty())
                    .any { voiceSearchKey(it).contains(search) })
        }
        if (filtered.isEmpty()) null else group.copy(variants = filtered)
    }

    val sections = visible.groupBy { group ->
        when {
            group.variants.any { it.availability == Installed } -> Installed
            group.variants.any { it.availability == Downloadable } -> Downloadable
            else -> Services
        }
    }

    val firstInstalledKey = sections[Installed]?.firstOrNull()?.key

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = SettingsOuterPadding,
            top = 4.dp,
            end = SettingsOuterPadding,
            bottom = 28.dp + LocalBottomBarInset.current,
        ),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item("search_filters") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = cs.surfaceContainerLow,
                            unfocusedContainerColor = cs.surfaceContainerLow,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                        ),
                        leadingIcon = { Icon(Icons.Outlined.Search, null, tint = cs.onSurfaceVariant, modifier = Modifier.size(18.dp)) },
                        placeholder = {
                            Text(
                                if (groups.isEmpty()) "Tìm giọng đọc" else "Tìm trong ${groups.size} giọng đọc",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        },
                        trailingIcon = if (query.isEmpty()) null else {
                            { IconButton(onClick = { query = "" }) { Icon(Icons.Outlined.Close, "Xóa tìm kiếm", modifier = Modifier.size(18.dp)) } }
                        },
                    )
                }
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    VoiceFilterMenu("Ngôn ngữ", language, listOf(AllVoices) + languageOptions) { language = it }
                    VoiceFilterMenu("Công cụ", tool, listOf(AllVoices) + toolOptions) { tool = it }
                    VoiceFilterMenu("Giới tính", gender, listOf(AllVoices) + genderOptions) { gender = it }
                    VoiceFilterMenu("Trạng thái", availability, listOf(AllVoices, Installed, Downloadable, Services)) { availability = it }
                    FilterChip(
                        selected = singleVoiceDownloads,
                        onClick = { singleVoiceDownloads = !singleVoiceDownloads },
                        label = { Text("Chỉ gói 1 giọng", style = MaterialTheme.typography.labelMedium) },
                        shape = CircleShape,
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = singleVoiceDownloads,
                            borderColor = cs.outlineVariant.copy(alpha = 0.5f),
                        ),
                    )
                }
            }
        }

        val status = ui.voiceActionStatus ?: catalog.message
        if (!catalog.runtimeReady || !status.isNullOrBlank() || (catalog.loadingCatalog && catalog.models.isEmpty())) {
            item("status") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (!catalog.runtimeReady) Text("Giọng ngoại tuyến cần bản cài ARM64.", color = cs.error, style = MaterialTheme.typography.bodySmall)
                    if (!status.isNullOrBlank()) Text(status, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    if (catalog.loadingCatalog && catalog.models.isEmpty()) LinearProgressIndicator(Modifier.fillMaxWidth())
                }
            }
        }

        for (section in listOf(Installed, Downloadable, Services)) {
            val named = sections[section].orEmpty()
            if (named.isEmpty()) continue
            val sectionHeader = if (section == Downloadable) "Có sẵn" else section
            item("section:$section") { VoiceSectionTitle(sectionHeader, named.size) }
            itemsIndexed(named, key = { _, it -> "voice:${it.key}" }) { idx, group ->
                val defaultOpen = group.key == firstInstalledKey ||
                    group.variants.any { it.key == ui.selectedVoice } ||
                    search.isNotEmpty()
                val open = defaultOpen xor (group.key in expanded)
                NamedVoiceCard(
                    group = group,
                    open = open,
                    shape = nbGroupedTileShape(idx, named.size),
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
                Text("Không tìm thấy giọng phù hợp.", color = cs.onSurfaceVariant)
            }
        }
    }

    val pending = catalog.models.firstOrNull { it.model.id == deleteModelId && it.installed }
    if (pending != null) {
        val selected = ui.selectedVoice.startsWith("novelbook:${pending.model.id}:")
        AlertDialog(
            onDismissRequest = { deleteModelId = null },
            title = { Text(if (selected) "Gói giọng đang được chọn" else "Xóa ${pending.model.name}?") },
            text = {
                Text(
                    if (selected) "Chọn giọng khác trước khi xóa gói này."
                    else "Thao tác này xóa toàn bộ ${pending.voiceCount} giọng trong gói. Bạn có thể tải lại sau.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (!selected) vm.updateVoiceModel(pending.model.id, install = false)
                        deleteModelId = null
                    },
                ) { Text(if (selected) "Đóng" else "Xóa gói") }
            },
            dismissButton = if (selected) null else {
                { TextButton(onClick = { deleteModelId = null }) { Text("Hủy") } }
            },
        )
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
private const val Installed = "Đã cài"
private const val Downloadable = "Có thể tải"
private const val Services = "Nguồn giọng khác"
private val voiceDiacritics = Regex("\\p{M}+")
private val voiceNameSpace = Regex("\\s+")

private fun voiceGroupKey(value: String): String =
    java.text.Normalizer.normalize(value.trim().replace(voiceNameSpace, " ").lowercase(Locale.ROOT), java.text.Normalizer.Form.NFC)

private fun voiceSearchKey(value: String): String =
    java.text.Normalizer.normalize(value.lowercase(Locale.ROOT).replace('đ', 'd'), java.text.Normalizer.Form.NFD)
        .replace(voiceDiacritics, "")

private fun languageFlag(language: String): String = when (language.lowercase().substringBefore('-')) {
    "vi", "vie" -> "\uD83C\uDDFB\uD83C\uDDF3"
    "en", "eng" -> "\uD83C\uDDFA\uD83C\uDDF8"
    "zh", "cmn" -> "\uD83C\uDDE8\uD83C\uDDF3"
    "ja", "jpn" -> "\uD83C\uDDEF\uD83C\uDDF5"
    "ko", "kor" -> "\uD83C\uDDF0\uD83C\uDDF7"
    else -> "\uD83C\uDF10"
}

@Composable
private fun VoiceSectionTitle(title: String, count: Int) {
    Text(
        text = "$title · $count",
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.labelLarge,
        modifier = Modifier.padding(top = 8.dp, bottom = 2.dp, start = 4.dp),
    )
}

@Composable
private fun NamedVoiceCard(
    group: NamedVoiceGroup,
    open: Boolean,
    shape: RoundedCornerShape,
    selectedVoice: String,
    runtimeReady: Boolean,
    vm: PlayerViewModel,
    onToggle: () -> Unit,
    onDelete: (String) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val versions = group.variants.sortedBy { if (it.availability == Installed) 0 else 1 }
    val primary = versions.first()
    val isSingle = versions.size == 1

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = cs.surfaceContainerLow,
    ) {
        if (isSingle) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SpeakerAvatar(name = group.name, gender = primary.gender, size = 38.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "${languageFlag(primary.language)} ${group.name}",
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val meta = listOfNotNull(
                        primary.label,
                        primary.model?.model?.sizeBytes?.let(::formatModelSize),
                    ).joinToString(" · ")
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                VoiceActionCluster(primary, selectedVoice, runtimeReady, vm, onDelete)
            }
        } else {
            Column {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onToggle)
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SpeakerAvatar(name = group.name, gender = primary.gender, size = 38.dp)
                    Column(Modifier.weight(1f)) {
                        Text(
                            "${languageFlag(primary.language)} ${group.name}",
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            "${versions.size} phiên bản · ${versions.map { it.tool }.distinct().joinToString(", ")}",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Icon(
                        if (open) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                        contentDescription = if (open) "Thu gọn" else "Mở phiên bản",
                        tint = cs.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
                AnimatedVisibility(
                    visible = open,
                    enter = Motion.expandFadeEnter(LocalUiStyleConfig.current.smoothAnimations),
                    exit = Motion.shrinkFadeExit(LocalUiStyleConfig.current.smoothAnimations),
                ) {
                    Column(Modifier.padding(horizontal = 14.dp).padding(bottom = 8.dp)) {
                        versions.forEach { variant ->
                            key(variant.key) {
                                HorizontalDivider(thickness = 0.5.dp, color = cs.outlineVariant.copy(alpha = 0.4f))
                                VoiceVariantRow(variant, selectedVoice, runtimeReady, vm, onDelete)
                            }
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
    val cs = MaterialTheme.colorScheme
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
                Icon(Icons.Outlined.PlayArrow, "Nghe thử ${variant.name}", tint = cs.onSurfaceVariant, modifier = Modifier.size(18.dp))
            }
        }
        if (voice != null) {
            IconButton(
                onClick = { vm.setVoice(voice.id) },
                modifier = Modifier.size(32.dp),
            ) {
                Icon(
                    Icons.Filled.Check,
                    contentDescription = "Dùng ${variant.name}",
                    tint = if (current) cs.primary else cs.onSurfaceVariant.copy(alpha = 0.35f),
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
                    Icon(Icons.Outlined.DeleteOutline, "Xóa gói ${row.model.name}", tint = cs.onSurfaceVariant.copy(alpha = 0.7f), modifier = Modifier.size(18.dp))
                }
                else -> IconButton(
                    onClick = { if (runtimeReady) vm.updateVoiceModel(row.model.id, install = true) },
                    enabled = runtimeReady,
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        Icons.Outlined.Download,
                        "Tải gói ${row.model.name}",
                        tint = if (runtimeReady) cs.primary else cs.onSurfaceVariant.copy(alpha = 0.35f),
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
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                variant.label,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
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
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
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
private fun VoiceFilterMenu(
    label: String,
    selected: String,
    options: List<String>,
    onSelected: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val active = selected != AllVoices
    Box {
        FilterChip(
            selected = active,
            onClick = { expanded = true },
            shape = CircleShape,
            border = FilterChipDefaults.filterChipBorder(
                enabled = true,
                selected = active,
                borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
            ),
            label = {
                Text(
                    if (active) selected else label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelMedium,
                )
            },
            trailingIcon = { Icon(Icons.Outlined.KeyboardArrowDown, null, modifier = Modifier.size(16.dp)) },
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(if (option == AllVoices) "Tất cả $label" else option) },
                    trailingIcon = { if (option == selected) Icon(Icons.Filled.Check, null) },
                    onClick = {
                        onSelected(option)
                        expanded = false
                    },
                )
            }
        }
    }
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

