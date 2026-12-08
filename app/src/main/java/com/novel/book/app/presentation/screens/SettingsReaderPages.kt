package com.novel.book.app.presentation.screens
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novel.book.app.engine.ContentExtractionMode
import com.novel.book.app.engine.ReadingLanguage
import com.novel.book.app.model.ReaderFontFamily
import com.novel.book.app.presentation.LocalBottomBarInset
import com.novel.book.app.presentation.PlayerViewModel
import com.novel.book.app.presentation.UiState
import com.novel.book.app.presentation.components.ReaderDivider
import com.novel.book.app.presentation.components.ReaderIcons
import com.novel.book.app.presentation.components.ReaderSwitch
import com.novel.book.app.presentation.components.readerSheetBackground
import com.novel.book.app.presentation.setKaraokeAutoScroll
import com.novel.book.app.presentation.setReaderFontFamily
import com.novel.book.app.presentation.theme.LocalUiStyleConfig
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.preference.WindowDropdownPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowBottomSheet

private data class ReaderSourceDescriptor(
    val key: String,
    val name: String,
    val group: String, // "local", "online", "api"
    val badge: String,
    val desc: String,
    val icon: ImageVector,
)

private val AVAILABLE_TTS_SOURCES = listOf(
    ReaderSourceDescriptor("android", "Android (Thiết bị)", "local", "Local", "Giọng hệ thống cài sẵn", ReaderIcons.Phone),
    ReaderSourceDescriptor("piper", "Piper", "local", "Local", "Mô hình ngoại tuyến Piper", ReaderIcons.Mic),
    ReaderSourceDescriptor("vifast", "ViFast", "local", "Local", "Mô hình ngoại tuyến ViFast", ReaderIcons.Mic),
    ReaderSourceDescriptor("vieneu", "VieNeu", "local", "Local", "Mô hình ngoại tuyến VieNeu", ReaderIcons.Mic),
    ReaderSourceDescriptor("vieneu_nano", "VieNeu Nano", "local", "Local", "Mô hình ngoại tuyến VieNeu Nano", ReaderIcons.Mic),
    ReaderSourceDescriptor("supertonic", "Supertonic", "local", "Local", "Mô hình ngoại tuyến Supertonic", ReaderIcons.Mic),
    ReaderSourceDescriptor("korva", "Korva", "local", "Local", "Mô hình ngoại tuyến Korva", ReaderIcons.Mic),
    ReaderSourceDescriptor("capcut", "CapCut", "online", "Online", "Giọng AI trực tuyến CapCut", ReaderIcons.HtmlViewer),
    ReaderSourceDescriptor("edge", "Edge TTS", "online", "Online", "Microsoft Edge Neural", ReaderIcons.HtmlViewer),
    ReaderSourceDescriptor("tiktok", "TikTok TTS", "online", "Online", "Giọng TikTok nam, nữ", ReaderIcons.HtmlViewer),
    ReaderSourceDescriptor("gtts", "Google TTS", "online", "Online", "Google Dịch cơ bản", ReaderIcons.HtmlViewer),
    ReaderSourceDescriptor("gemini", "Gemini TTS", "api", "API", "Cần API key Google Gemini", ReaderIcons.Ai),
    ReaderSourceDescriptor("zalo", "Zalo AI TTS", "api", "API", "Cần API key Zalo AI", ReaderIcons.Key),
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SettingsReaderVoicePage(
    vm: PlayerViewModel,
    ui: UiState,
    onNavigate: (String) -> Unit,
) {
    val cs = MiuixTheme.colorScheme
    var fontDraft by remember(ui.karaokeFontSize) {
        mutableFloatStateOf(ui.karaokeFontSize.coerceIn(14, 34).toFloat())
    }
    var sourcesSheetOpen by remember { mutableStateOf(false) }

    val enabledSourceCount = remember(ui.disabledTtsSources) {
        AVAILABLE_TTS_SOURCES.count { it.key !in ui.disabledTtsSources }
    }
    val showAiLocal = listOf("piper", "vifast", "vieneu", "vieneu_nano", "supertonic", "korva").any { it !in ui.disabledTtsSources }
    val showApiConfig = ("gemini" !in ui.disabledTtsSources) || ("zalo" !in ui.disabledTtsSources)

    val previewFontFamily = when (ui.readerFontFamily) {
        ReaderFontFamily.SYSTEM -> FontFamily.Default
        ReaderFontFamily.SERIF -> FontFamily.Serif
        ReaderFontFamily.SANS -> FontFamily.SansSerif
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = SettingsOuterPadding,
            top = LocalSettingsHeaderInset.current + 4.dp,
            end = SettingsOuterPadding,
            bottom = 28.dp + LocalBottomBarInset.current,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item("reader_reading") {
            Column {
                SettingsSubHeader("Phông chữ & cỡ chữ")
                Card(Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                    val fonts = ReaderFontFamily.entries
                    WindowDropdownPreference(
                        title = "Phông chữ",
                        items = fonts.map { it.label },
                        selectedIndex = ui.readerFontFamily.ordinal,
                        onSelectedIndexChange = { vm.setReaderFontFamily(fonts[it]) },
                    )
                    ReaderDivider()
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            "Cỡ chữ · ${fontDraft.roundToInt()} sp",
                            style = MiuixTheme.textStyles.body2,
                            color = cs.onSurfaceVariantSummary,
                        )
                        Slider(
                            value = fontDraft,
                            onValueChange = { fontDraft = it },
                            onValueChangeFinished = { vm.setKaraokeFont(fontDraft.roundToInt()) },
                            valueRange = 14f..34f,
                            steps = 19,
                        )
                        Text(
                            text = "Chương 1: Khởi đầu hành trình giữa trời đất bao la…",
                            modifier = Modifier.fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp)).background(cs.surfaceContainerHigh).padding(12.dp),
                            fontSize = fontDraft.sp,
                            lineHeight = (fontDraft * 1.4f).sp,
                            fontFamily = previewFontFamily,
                            color = cs.onSurfaceContainerHigh,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        item("reader_autoplay") {
            Column {
                SettingsSubHeader("Cuộn trang & chuyển chương")
                Card(Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                    SwitchPreference(
                        title = "Cuộn theo câu đang đọc",
                        summary = "Tự cuộn tới lời truyện đang phát",
                        checked = ui.karaokeAutoScroll,
                        onCheckedChange = vm::setKaraokeAutoScroll,
                    )
                    ReaderDivider()
                    SwitchPreference(
                        title = "Tự động chuyển chương",
                        summary = "Phát tiếp khi hết chương hiện tại",
                        checked = ui.autoNextChapter,
                        onCheckedChange = { if (it != ui.autoNextChapter) vm.toggleAutoNext() },
                    )
                }
            }
        }

        // 2. Ngôn ngữ & trích xuất chương
        item("reader_extraction") {
            val languages = remember {
                listOf(
                    ReadingLanguage.AUTO to "Tự động",
                    ReadingLanguage.VIETNAMESE to "Tiếng Việt",
                    ReadingLanguage.ENGLISH to "English",
                    ReadingLanguage.CHINESE to "中文",
                )
            }
            val modes = remember {
                listOf(
                    ContentExtractionMode.SMART to Pair(
                        "Chính xác tự động",
                        "So sánh parser nguồn với DOM và chọn nội dung sạch, đầy đủ hơn",
                    ),
                    ContentExtractionMode.SOURCE_FIRST to Pair(
                        "Ưu tiên nguồn",
                        "Dùng selector riêng của website; fallback khi nội dung bị rỗng",
                    ),
                    ContentExtractionMode.GENERIC_FIRST to Pair(
                        "Ưu tiên DOM",
                        "Phân tích trang đã render; phù hợp link lạ hoặc website đổi giao diện",
                    ),
                )
            }
            Column(Modifier.fillMaxWidth()) {
                SettingsSubHeader("Trích xuất chương")
                FlowRow(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    languages.forEach { (lang, label) ->
                        val selected = ui.contentLanguage == lang.name
                        Button(
                            onClick = { vm.setContentLanguage(lang.name) },
                            colors = if (selected) {
                                ButtonDefaults.buttonColorsPrimary()
                            } else {
                                ButtonDefaults.buttonColors()
                            },
                            minHeight = 36.dp,
                            insideMargin = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            if (selected) {
                                Icon(ReaderIcons.Ok, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                            }
                            Text(label)
                        }
                    }
                }
                SettingsPreferenceGroup {
                    modes.forEachIndexed { idx, (mode, meta) ->
                        if (idx > 0) ReaderDivider()
                        SettingsRadioTile(
                            title = meta.first,
                            subtitle = meta.second,
                            selected = ui.contentExtractionMode == mode.name,
                            shape = RectangleShape,
                            onClick = { vm.setContentExtractionMode(mode.name) },
                        )
                    }
                }
            }
        }

        item("reader_tts_sources") {
            Column(Modifier.fillMaxWidth()) {
                SettingsSubHeader("Nguồn TTS & mô hình")
                SettingsPreferenceGroup {
                    SwitchPreference(
                        title = "Nhớ giọng theo từng truyện",
                        summary = "Dùng lại giọng đã chọn khi mở truyện",
                        checked = ui.voiceProfileEnabled,
                        onCheckedChange = { if (it != ui.voiceProfileEnabled) vm.toggleVoiceProfile() },
                    )
                    ReaderDivider()
                    ArrowPreference(
                        title = "Nguồn giọng đọc",
                        summary = "$enabledSourceCount/${AVAILABLE_TTS_SOURCES.size} nguồn đang bật",
                        startAction = { ReaderSettingIcon(ReaderIcons.VolumeUp) },
                        onClick = { sourcesSheetOpen = true },
                    )
                    if (showAiLocal) {
                        ReaderDivider()
                        ArrowPreference(
                            title = "Mô hình giọng AI",
                            summary = "Tải mô hình ngoại tuyến và nhân bản giọng",
                            startAction = { ReaderSettingIcon(ReaderIcons.Microphone) },
                            onClick = { onNavigate(SettingsRoute.VOICE_MODELS) },
                        )
                    }
                    if (showApiConfig) {
                        val providers = buildList {
                            if ("gemini" !in ui.disabledTtsSources) add("Gemini TTS")
                            if ("zalo" !in ui.disabledTtsSources) add("Zalo AI TTS")
                        }.joinToString(" · ")
                        val connected = ui.geminiKeyOk || ui.zaloKeyOk
                        ReaderDivider()
                        ArrowPreference(
                            title = "Giọng API",
                            summary = if (connected) providers else "$providers · Chưa cấu hình",
                            startAction = { ReaderSettingIcon(ReaderIcons.Key) },
                            onClick = { onNavigate(SettingsRoute.VOICE_API) },
                        )
                    }
                }
            }
        }

        item("reader_pronunciation") {
            Column(Modifier.fillMaxWidth()) {
                SettingsSubHeader("Phát âm")
                SettingsPreferenceGroup {
                    ArrowPreference(
                        title = "Quy tắc phát âm",
                        summary = "Thay cách đọc từ viết tắt, tên riêng và thuật ngữ",
                        startAction = { ReaderSettingIcon(ReaderIcons.Notes) },
                        onClick = { onNavigate(SettingsRoute.PRONUNCIATION) },
                    )
                }
            }
        }
    }

    if (sourcesSheetOpen) {
        val groups = remember {
            listOf(
                "local" to "Ngoại tuyến",
                "online" to "Trực tuyến",
                "api" to "Kết nối API",
            )
        }
        val allEnabled = enabledSourceCount == AVAILABLE_TTS_SOURCES.size

        WindowBottomSheet(
            backgroundColor = readerSheetBackground(),
            show = true,
            insideMargin = DpSize.Zero,
            title = "Nguồn đọc khả dụng",
            onDismissRequest = { sourcesSheetOpen = false },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 18.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Đang bật $enabledSourceCount/${AVAILABLE_TTS_SOURCES.size} nguồn",
                        style = MiuixTheme.textStyles.body2,
                        color = cs.onSurfaceVariantSummary,
                    )
                    TextButton(
                        text = if (allEnabled) "Chỉ giữ cơ bản" else "Bật tất cả",
                        onClick = {
                            if (allEnabled) {
                                AVAILABLE_TTS_SOURCES.forEach { src ->
                                    if (src.key != "gtts" && src.key != "android" && src.key !in ui.disabledTtsSources) {
                                        vm.toggleTtsSource(src.key, false)
                                    }
                                }
                            } else {
                                AVAILABLE_TTS_SOURCES.forEach { src ->
                                    if (src.key in ui.disabledTtsSources) {
                                        vm.toggleTtsSource(src.key, true)
                                    }
                                }
                            }
                        },
                        insideMargin = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        textStyle = MiuixTheme.textStyles.footnote1,
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    groups.forEach { (groupKey, groupTitle) ->
                        val items = AVAILABLE_TTS_SOURCES.filter { it.group == groupKey }
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = groupTitle,
                                style = MiuixTheme.textStyles.footnote1,
                                color = cs.onSurfaceVariantSummary,
                                modifier = Modifier.padding(horizontal = 4.dp),
                            )
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                color = cs.surfaceVariant,
                            ) {
                                Column {
                                    items.forEachIndexed { idx, src ->
                                        val checked = src.key !in ui.disabledTtsSources
                                        if (idx > 0) {
                                            ReaderDivider(Modifier.padding(horizontal = 14.dp))
                                        }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { vm.toggleTtsSource(src.key, !checked) }
                                                .padding(horizontal = 14.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = src.name,
                                                    style = MiuixTheme.textStyles.main.copy(fontWeight = FontWeight.Medium),
                                                    color = cs.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    text = src.desc,
                                                    style = MiuixTheme.textStyles.body2,
                                                    color = cs.onSurfaceVariantSummary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                            ReaderSwitch(
                                                checked = checked,
                                                onCheckedChange = { vm.toggleTtsSource(src.key, it) },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = { sourcesSheetOpen = false },
                    modifier = Modifier.fillMaxWidth().height(44.dp),
                ) {
                    Text("Xong")
                }
            }
        }
    }
}

@Composable
private fun ReaderSettingIcon(icon: ImageVector) {
    Icon(
        icon,
        contentDescription = null,
        modifier = Modifier.padding(end = 12.dp).size(22.dp),
        tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
    )
}

@Composable
internal fun SettingsVoiceApiPage(vm: PlayerViewModel, ui: UiState) {
    val cs = MiuixTheme.colorScheme
    var geminiVisible by remember { mutableStateOf(false) }
    var zaloVisible by remember { mutableStateOf(false) }

    val onlineGroups = remember(ui.voiceGroups) {
        ui.voiceGroups
            .map { grp -> grp.copy(voices = grp.voices.filterNot { it.id.startsWith("novelbook:") }) }
            .filter { it.voices.isNotEmpty() }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = SettingsOuterPadding,
            top = LocalSettingsHeaderInset.current + 4.dp,
            end = SettingsOuterPadding,
            bottom = 28.dp + LocalBottomBarInset.current,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        val showGemini = "gemini" !in ui.disabledTtsSources
        val showZalo = "zalo" !in ui.disabledTtsSources
        if (showGemini || showZalo) {
            item("api_keys_group") {
                Column {
                    SettingsSubHeader("Khoá kết nối")
                    SettingsPreferenceGroup {
                        if (showGemini) {
                            ApiCredentialRow(
                                title = "Gemini TTS",
                                connected = ui.geminiKeyOk,
                                value = ui.geminiApiKey,
                                visible = geminiVisible,
                                checking = ui.geminiKeyChecking,
                                status = ui.geminiKeyStatus,
                                onToggleVisible = { geminiVisible = !geminiVisible },
                                onValueChange = vm::onGeminiKeyChange,
                                onSave = vm::applyGeminiApiKey,
                                onClear = vm::clearGeminiApiKey,
                            )
                        }
                        if (showGemini && showZalo) {
                            ReaderDivider()
                        }
                        if (showZalo) {
                            ApiCredentialRow(
                                title = "Zalo AI TTS",
                                connected = ui.zaloKeyOk,
                                value = ui.zaloApiKey,
                                visible = zaloVisible,
                                checking = ui.zaloKeyChecking,
                                status = ui.zaloKeyStatus,
                                onToggleVisible = { zaloVisible = !zaloVisible },
                                onValueChange = vm::onZaloKeyChange,
                                onSave = vm::applyZaloApiKey,
                                onClear = vm::clearZaloApiKey,
                            )
                        }
                    }
                }
            }
        }

        if (onlineGroups.isNotEmpty()) {
            item("api_voices_hdr") {
                SettingsSubHeader("Giọng đọc trực tuyến · ${onlineGroups.sumOf { it.voices.size }}")
            }
            onlineGroups.forEach { group ->
                item("api_grp_${group.name}") {
                    Column(Modifier.fillMaxWidth()) {
                        SettingsSubHeader(group.name)
                        SettingsPreferenceGroup {
                            group.voices.forEachIndexed { index, voice ->
                                val selected = voice.id == ui.selectedVoice
                                if (index > 0) ReaderDivider()
                                BasicComponent(
                                    onClick = { vm.setVoice(voice.id) },
                                    onClickLabel = "Chọn ${voice.label}",
                                    insideMargin = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                    endActions = {
                                        IconButton(onClick = { vm.previewVoice(voice.id) }, minWidth = 44.dp, minHeight = 44.dp) {
                                            Icon(
                                                ReaderIcons.Play,
                                                "Nghe thử ${voice.label}",
                                                tint = cs.onSurfaceVariantSummary,
                                                modifier = Modifier.size(19.dp),
                                            )
                                        }
                                        Box(Modifier.size(18.dp), contentAlignment = Alignment.Center) {
                                            if (selected) {
                                                Icon(ReaderIcons.Ok, "Đang dùng", tint = cs.primary)
                                            }
                                        }
                                    },
                                ) {
                                    Text(
                                        voice.label,
                                        style = MiuixTheme.textStyles.body1,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (selected) cs.primary else cs.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val subtitle = voice.sub.ifBlank { voice.provider }
                                    if (subtitle.isNotBlank()) {
                                        Text(subtitle, style = MiuixTheme.textStyles.footnote1, color = cs.onSurfaceVariantSummary)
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
private fun ApiCredentialRow(
    title: String,
    connected: Boolean,
    value: String,
    visible: Boolean,
    checking: Boolean,
    status: String?,
    onToggleVisible: () -> Unit,
    onValueChange: (String) -> Unit,
    onSave: () -> Unit,
    onClear: () -> Unit,
) {
    val cs = MiuixTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ReaderSettingIcon(ReaderIcons.Key)
            Text(
                text = title,
                style = MiuixTheme.textStyles.body1,
                fontWeight = FontWeight.SemiBold,
                color = cs.onSurface,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = if (connected) "Đã kết nối" else "Chưa kết nối",
                style = MiuixTheme.textStyles.footnote2,
                color = if (connected) cs.primary else cs.onSurfaceVariantSummary,
            )
            if (value.isNotBlank() && !checking) {
                TextButton(
                    text = "Xoá",
                    onClick = onClear,
                    modifier = Modifier.height(26.dp),
                    insideMargin = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                    colors = ButtonDefaults.textButtonColors(textColor = cs.onSurfaceVariantSummary),
                    textStyle = MiuixTheme.textStyles.footnote2,
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.weight(1f),
                singleLine = true,
                textStyle = MiuixTheme.textStyles.body2,
                insideMargin = DpSize(12.dp, 10.dp),
                enabled = !checking,
                visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                trailingIcon = {
                    IconButton(onClick = onToggleVisible, modifier = Modifier.size(44.dp)) {
                        Icon(
                            if (visible) ReaderIcons.Hide else ReaderIcons.Show,
                            if (visible) "Ẩn khoá API" else "Hiện khoá API",
                            modifier = Modifier.size(18.dp),
                        )
                    }
                },
                label = "Khoá API",
                useLabelAsPlaceholder = true,
            )
            Button(
                onClick = onSave,
                enabled = !checking && value.isNotBlank(),
                modifier = Modifier.heightIn(min = 44.dp),
                insideMargin = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                colors = ButtonDefaults.buttonColorsPrimary(),
            ) {
                Text(if (checking) "…" else "Lưu", style = MiuixTheme.textStyles.body2, maxLines = 1)
            }
        }
        if (!status.isNullOrBlank()) {
            Text(
                text = status,
                style = MiuixTheme.textStyles.body2,
                color = if (connected) cs.primary else cs.error,
            )
        }
    }
}

@Composable
internal fun SettingsPronunciationPage(
    vm: PlayerViewModel,
    ui: UiState,
    externalFeedback: Pair<String, Boolean>? = null,
    onClearExternalFeedback: () -> Unit = {},
) {
    val cs = MiuixTheme.colorScheme
    var pronFrom by remember { mutableStateOf("") }
    var pronTo by remember { mutableStateOf("") }
    var storyOnly by remember { mutableStateOf(false) }
    var editingId by remember { mutableStateOf<String?>(null) }
    var localMsg by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    SettingsStatusToastEffect(
        message = externalFeedback?.first,
        isError = externalFeedback?.second == true,
    )
    SettingsStatusToastEffect(message = localMsg)
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = SettingsOuterPadding,
            top = LocalSettingsHeaderInset.current + 4.dp,
            end = SettingsOuterPadding,
            bottom = 28.dp + LocalBottomBarInset.current,
        ),
    ) {

        item("pron_form") {
            Card(Modifier.fillMaxWidth(), insideMargin = PaddingValues(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    ReaderSettingIcon(if (editingId != null) ReaderIcons.Edit else ReaderIcons.Add)
                    Text(
                        text = if (editingId != null) "Sửa quy tắc" else "Thêm quy tắc",
                        modifier = Modifier.weight(1f),
                        style = MiuixTheme.textStyles.body1,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (editingId != null) {
                        TextButton(
                            text = "Huỷ",
                            onClick = {
                                editingId = null
                                pronFrom = ""
                                pronTo = ""
                                storyOnly = false
                            },
                        )
                    }
                }
                Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextField(
                        value = pronFrom,
                        onValueChange = { pronFrom = it },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        textStyle = MiuixTheme.textStyles.body2,
                        insideMargin = DpSize(12.dp, 10.dp),
                        label = "Từ gốc",
                        useLabelAsPlaceholder = true,
                    )
                    TextField(
                        value = pronTo,
                        onValueChange = { pronTo = it },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        textStyle = MiuixTheme.textStyles.body2,
                        insideMargin = DpSize(12.dp, 10.dp),
                        label = "Cách đọc thay thế",
                        useLabelAsPlaceholder = true,
                    )
                }
                SwitchPreference(
                    title = "Chỉ áp dụng cho truyện đang đọc",
                    checked = storyOnly,
                    onCheckedChange = { storyOnly = it },
                    enabled = ui.activeStory != null || storyOnly,
                    insideMargin = PaddingValues(vertical = 12.dp),
                )
                Button(
                    onClick = {
                        onClearExternalFeedback()
                        val currentEdit = editingId
                        if (currentEdit != null) {
                            vm.updatePronunciation(currentEdit, pronFrom, pronTo, storyOnly)
                            localMsg = "Đã cập nhật quy tắc \"$pronFrom\""
                        } else {
                            vm.addPronunciation(pronFrom, pronTo, storyOnly)
                            localMsg = "Đã thêm quy tắc \"$pronFrom\""
                        }
                        editingId = null
                        pronFrom = ""
                        pronTo = ""
                        storyOnly = false
                    },
                    enabled = pronFrom.isNotBlank() && pronTo.isNotBlank(),
                    colors = ButtonDefaults.buttonColorsPrimary(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(if (editingId != null) "Lưu quy tắc" else "Thêm quy tắc", style = MiuixTheme.textStyles.body2)
                }
            }
        }

        item("pron_list_hdr") {
            SettingsSubHeader(
                "Quy tắc đã lưu · ${ui.pronunciationRules.size}",
                modifier = Modifier.padding(top = 12.dp),
            )
        }

        if (ui.pronunciationRules.isEmpty()) {
            item("pron_empty") {
                SettingsPreferenceGroup {
                    BasicComponent(
                        title = "Chưa có quy tắc phát âm",
                        startAction = { ReaderSettingIcon(ReaderIcons.Notes) },
                    )
                }
            }
        } else {
            val rules = ui.pronunciationRules
            itemsIndexed(rules, key = { _, r -> r.id }) { idx, rule ->
                val shape = nbGroupedTileShape(idx, rules.size, innerCorner = 0.dp)
                Surface(modifier = Modifier.fillMaxWidth(), shape = shape, color = cs.surfaceContainer) {
                    Column {
                        if (idx > 0) ReaderDivider()
                        BasicComponent(
                            insideMargin = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            endActions = {
                                IconButton(minWidth = 44.dp, minHeight = 44.dp, onClick = {
                                    editingId = rule.id
                                    pronFrom = rule.from
                                    pronTo = rule.to
                                    storyOnly = rule.storyId != null
                                    scope.launch { listState.animateScrollToItem(0) }
                                }) {
                                    Icon(ReaderIcons.Edit, "Sửa quy tắc", modifier = Modifier.size(20.dp))
                                }
                                IconButton(minWidth = 44.dp, minHeight = 44.dp, onClick = {
                                    if (editingId == rule.id) {
                                        editingId = null
                                        pronFrom = ""
                                        pronTo = ""
                                        storyOnly = false
                                    }
                                    vm.removePronunciation(rule.id)
                                }) {
                                    Icon(ReaderIcons.Delete, "Xoá quy tắc", modifier = Modifier.size(20.dp), tint = cs.error)
                                }
                            },
                        ) {
                            Text(
                                text = "${rule.from} → ${rule.to}",
                                style = MiuixTheme.textStyles.body1,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (rule.storyId != null) {
                                Text(
                                    "Chỉ áp dụng cho một truyện",
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = cs.onSurfaceVariantSummary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
