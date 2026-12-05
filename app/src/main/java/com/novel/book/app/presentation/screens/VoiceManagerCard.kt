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
import androidx.compose.material.icons.outlined.UploadFile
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
import androidx.compose.runtime.collectAsState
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
import com.novel.book.app.model.VoiceCloneRecording
import com.novel.book.app.model.VoiceOption
import com.novel.book.app.presentation.LocalBottomBarInset
import com.novel.book.app.presentation.PlayerViewModel
import com.novel.book.app.presentation.UiState
import com.novel.book.app.presentation.addCustomVoice
import com.novel.book.app.presentation.components.SpeakerAvatar
import com.novel.book.app.presentation.components.noGrayClick
import com.novel.book.app.presentation.deleteCustomVoice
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
    onOpenClone: () -> Unit = {},
) {
    VoiceManagerPage(vm = vm, ui = ui, onOpenClone = onOpenClone)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoiceManagerPage(
    vm: PlayerViewModel,
    ui: UiState,
    onOpenClone: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val context = LocalContext.current
    val catalog by NovelBookTtsRuntime.state.collectAsState()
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
                TextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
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

        item("my_voices") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                VoiceSectionTitle("Giọng của tôi", ui.customVoices.size)
                Surface(
                    onClick = onOpenClone,
                    shape = RoundedCornerShape(16.dp),
                    color = cs.surfaceContainerLow,
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(Icons.Outlined.Mic, null, tint = cs.primary, modifier = Modifier.size(20.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Tạo giọng từ bản ghi", style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium))
                            Text("Chọn một đoạn ghi âm làm mẫu", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                        }
                        Icon(Icons.Outlined.ChevronRight, null, tint = cs.onSurfaceVariant.copy(alpha = 0.6f), modifier = Modifier.size(18.dp))
                    }
                }
                if (ui.customVoices.isNotEmpty()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = cs.surfaceContainerLow,
                    ) {
                        Column {
                            ui.customVoices.forEachIndexed { idx, rec ->
                                if (idx > 0) {
                                    HorizontalDivider(
                                        thickness = 0.5.dp,
                                        color = cs.outlineVariant.copy(alpha = 0.4f),
                                        modifier = Modifier.padding(horizontal = 14.dp),
                                    )
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    SpeakerAvatar(name = rec.name, gender = rec.gender, size = 38.dp)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            rec.name,
                                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            "${languageFlag(rec.language)} ${languageLabel(rec.language)} · ${rec.durationSec}s",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = cs.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    val localFile = rec.audioPath?.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.isFile }
                                    IconButton(
                                        onClick = {
                                            if (localFile != null) {
                                                vm.previewVoiceModel(localFile.absolutePath)
                                            } else {
                                                vm.showVoiceActionStatus("Không tìm thấy tệp âm thanh cho giọng \"${rec.name}\".")
                                            }
                                        },
                                        modifier = Modifier.size(32.dp),
                                    ) {
                                        Icon(Icons.Outlined.PlayArrow, "Nghe thử ${rec.name}", tint = cs.onSurfaceVariant, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = { vm.deleteCustomVoice(rec.id) },
                                        modifier = Modifier.size(32.dp),
                                    ) {
                                        Icon(Icons.Outlined.DeleteOutline, "Xoá mẫu giọng", tint = cs.onSurfaceVariant.copy(alpha = 0.7f), modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoiceClonePage(
    vm: PlayerViewModel? = null,
    ui: UiState? = null,
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    var recording by rememberSaveable { mutableStateOf("") }
    var selectedUriText by rememberSaveable { mutableStateOf<String?>(null) }
    var voiceName by rememberSaveable { mutableStateOf("") }
    var voiceGender by rememberSaveable { mutableStateOf("Nữ") }
    var showTips by rememberSaveable { mutableStateOf(true) }
    var saving by remember { mutableStateOf(false) }
    var savedMsg by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val name = displayName(context, uri)
            recording = name
            selectedUriText = uri.toString()
            if (voiceName.isBlank()) {
                voiceName = name.substringBeforeLast('.').ifBlank { "Giọng mẫu của tôi" }
            }
            savedMsg = null
        }
    }

    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (!savedMsg.isNullOrBlank()) {
                SettingsStatusBanner(message = savedMsg!!)
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp, bottomStart = 10.dp, bottomEnd = 28.dp),
                color = cs.tertiaryContainer,
                contentColor = cs.onTertiaryContainer,
            ) {
                Column(
                    Modifier.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        Modifier.height(48.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        listOf(12, 22, 34, 46, 30, 18, 26, 12).forEach { size ->
                            Box(Modifier.width(5.dp).height(size.dp).background(cs.tertiary, CircleShape))
                        }
                    }
                    Text("Dùng một đoạn ghi âm rõ tiếng làm mẫu cho giọng đọc.", textAlign = TextAlign.Center)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        listOf("10–30 giây", "Một người nói", "Nơi yên tĩnh").forEach { tip ->
                            Surface(shape = CircleShape, color = cs.surface, contentColor = cs.onSurface) {
                                Text(tip, Modifier.padding(horizontal = 10.dp, vertical = 5.dp), style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }

            Text("Bản ghi âm", color = cs.primary, style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold))

            Surface(
                onClick = { picker.launch(arrayOf("audio/*")) },
                shape = RoundedCornerShape(18.dp),
                color = cs.surfaceContainerHigh,
            ) {
                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(tuckedCornerShape(15.dp, tuck = 4.dp))
                            .background(cs.tertiary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Outlined.UploadFile, null, tint = cs.onTertiary)
                    }
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(
                            recording.ifBlank { "Chọn tệp ghi âm" },
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            if (recording.isEmpty()) "MP3, WAV, M4A, FLAC" else "Chạm để đổi bản ghi",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                        )
                    }
                    Icon(Icons.Outlined.ChevronRight, null, tint = cs.primary)
                }
            }

            if (recording.isNotBlank() && vm != null) {
                OutlinedTextField(
                    value = voiceName,
                    onValueChange = { voiceName = it },
                    label = { Text("Tên giọng mẫu") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Nữ", "Nam").forEach { g ->
                        val active = voiceGender == g
                        Surface(
                            onClick = { voiceGender = g },
                            shape = CircleShape,
                            color = if (active) cs.secondaryContainer else Color.Transparent,
                            border = BorderStroke(1.dp, if (active) Color.Transparent else cs.outlineVariant),
                        ) {
                            Text(
                                text = g,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) cs.onSecondaryContainer else cs.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                            )
                        }
                    }
                }
            }

            Surface(shape = RoundedCornerShape(18.dp), color = cs.surfaceContainerLow) {
                Column {
                    Row(
                        Modifier.fillMaxWidth().clickable { showTips = !showTips }.padding(15.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(Icons.Outlined.Info, null, tint = cs.primary)
                        Text("Mẹo thu âm", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        Icon(
                            if (showTips) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                            contentDescription = if (showTips) "Ẩn mẹo" else "Hiện mẹo",
                        )
                    }
                    AnimatedVisibility(
                    visible = showTips,
                    enter = Motion.expandFadeEnter(LocalUiStyleConfig.current.smoothAnimations),
                    exit = Motion.shrinkFadeExit(LocalUiStyleConfig.current.smoothAnimations),
                ) {
                        Column(
                            Modifier.padding(start = 16.dp, end = 16.dp, bottom = 15.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text("• Đọc một đoạn ngắn với tốc độ và giọng nói tự nhiên.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                            Text("• Tắt nhạc, tránh tiếng quạt và tiếng vọng.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                            Text("• Giữ khoảng cách với micro để tiếng rõ và không bị vỡ.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        Surface(color = cs.surfaceContainer) {
            val canSave = recording.isNotBlank() && !selectedUriText.isNullOrBlank() && vm != null && !saving
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(
                        start = 20.dp,
                        end = 20.dp,
                        top = 10.dp,
                        bottom = 12.dp + LocalBottomBarInset.current,
                    ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = if (canSave) {
                        "Lưu bản ghi mẫu vào danh sách Giọng của tôi."
                    } else {
                        "Chọn tệp ghi âm mẫu (MP3, WAV, M4A, FLAC) để tạo giọng."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                )
                Button(
                    onClick = {
                        val rawUri = selectedUriText ?: return@Button
                        if (vm == null || recording.isBlank() || saving) return@Button
                        val id = UUID.randomUUID().toString()
                        val label = voiceName.trim().ifBlank { recording }
                        val ext = recording.substringAfterLast('.', "").lowercase()
                            .takeIf { it.matches(Regex("[a-z0-9]{1,8}")) } ?: "m4a"
                        saving = true
                        scope.launch {
                            val copied = withContext(Dispatchers.IO) {
                                runCatching {
                                    val dir = File(context.filesDir, "voice_clones").apply { mkdirs() }
                                    val dest = File(dir, "$id.$ext")
                                    val uri = Uri.parse(rawUri)
                                    context.contentResolver.openInputStream(uri)?.use { input ->
                                        dest.outputStream().use { output -> input.copyTo(output) }
                                    } ?: error("Không đọc được tệp ghi âm đã chọn")
                                    val durationSec = runCatching {
                                        val retriever = MediaMetadataRetriever()
                                        try {
                                            retriever.setDataSource(dest.absolutePath)
                                            val ms = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                                            ((ms + 500L) / 1000L).toInt().coerceAtLeast(1)
                                        } finally {
                                            runCatching { retriever.release() }
                                        }
                                    }.getOrDefault(0)
                                    dest.absolutePath to durationSec
                                }
                            }
                            saving = false
                            copied.onSuccess { (path, durationSec) ->
                                vm.addCustomVoice(
                                    VoiceCloneRecording(
                                        id = id,
                                        name = label,
                                        language = "vi",
                                        gender = voiceGender,
                                        durationSec = durationSec,
                                        audioPath = path,
                                    ),
                                )
                                savedMsg = "Đã lưu bản ghi giọng \"$label\""
                                recording = ""
                                selectedUriText = null
                                voiceName = ""
                            }.onFailure { err ->
                                savedMsg = "Không lưu được tệp ghi âm: ${err.message}"
                            }
                        }
                    },
                    enabled = canSave,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = CircleShape,
                ) {
                    Text(if (saving) "Đang lưu..." else if (canSave) "Lưu mẫu giọng" else "Tạo giọng")
                }
            }
        }
    }
}

private fun displayName(context: Context, uri: Uri): String {
    return runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/') ?: "Tệp ghi âm"
}
