package com.novel.book.app.presentation.screens
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.statusBarsPadding
import top.yukonga.miuix.kmp.basic.HorizontalDivider

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.foundation.clickable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novel.book.app.engine.ContentExtractionMode
import com.novel.book.app.engine.ReadingLanguage
import com.novel.book.app.model.ReaderFontFamily
import com.novel.book.app.presentation.LocalBottomBarInset
import com.novel.book.app.presentation.PlayerViewModel
import com.novel.book.app.presentation.UiState
import com.novel.book.app.presentation.components.ReaderSwitch
import com.novel.book.app.presentation.components.noGrayClick
import com.novel.book.app.presentation.setKaraokeAutoScroll
import com.novel.book.app.presentation.setReaderFontFamily
import com.novel.book.app.presentation.theme.LocalUiStyleConfig
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.window.WindowBottomSheet
import androidx.compose.ui.unit.DpSize
import top.yukonga.miuix.kmp.theme.MiuixTheme

private data class ReaderSourceDescriptor(
    val key: String,
    val name: String,
    val group: String, // "local", "online", "api"
    val badge: String,
    val desc: String,
    val icon: ImageVector,
)

private val AVAILABLE_TTS_SOURCES = listOf(
    ReaderSourceDescriptor("android", "Android (Thiết bị)", "local", "Local", "Giọng hệ thống cài sẵn", Icons.Outlined.Smartphone),
    ReaderSourceDescriptor("piper", "Piper", "local", "Local", "Mô hình ngoại tuyến Piper", Icons.Outlined.Mic),
    ReaderSourceDescriptor("vifast", "ViFast", "local", "Local", "Mô hình ngoại tuyến ViFast", Icons.Outlined.Mic),
    ReaderSourceDescriptor("vieneu", "VieNeu", "local", "Local", "Mô hình ngoại tuyến VieNeu", Icons.Outlined.Mic),
    ReaderSourceDescriptor("vieneu_nano", "VieNeu Nano", "local", "Local", "Mô hình ngoại tuyến VieNeu Nano", Icons.Outlined.Mic),
    ReaderSourceDescriptor("supertonic", "Supertonic", "local", "Local", "Mô hình ngoại tuyến Supertonic", Icons.Outlined.Mic),
    ReaderSourceDescriptor("korva", "Korva", "local", "Local", "Mô hình ngoại tuyến Korva", Icons.Outlined.Mic),
    ReaderSourceDescriptor("capcut", "CapCut", "online", "Online", "Giọng AI trực tuyến CapCut", Icons.Outlined.Public),
    ReaderSourceDescriptor("edge", "Edge TTS", "online", "Online", "Microsoft Edge Neural", Icons.Outlined.Public),
    ReaderSourceDescriptor("tiktok", "TikTok TTS", "online", "Online", "Giọng TikTok nam, nữ", Icons.Outlined.Public),
    ReaderSourceDescriptor("gtts", "Google TTS", "online", "Online", "Google Dịch cơ bản", Icons.Outlined.Public),
    ReaderSourceDescriptor("gemini", "Gemini TTS", "api", "API", "Cần API key Google Gemini", Icons.Outlined.AutoAwesome),
    ReaderSourceDescriptor("zalo", "Zalo AI TTS", "api", "API", "Cần API key Zalo AI", Icons.Outlined.Key),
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
            top = 4.dp,
            end = SettingsOuterPadding,
            bottom = 28.dp + LocalBottomBarInset.current,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // 1. Đọc truyện
        item("reader_reading") {
            Column(Modifier.fillMaxWidth()) {
                SettingsSubHeader("Đọc truyện")
                val cardShape = RoundedCornerShape(24.dp)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(cardShape).background(cs.surface)
                        .padding(SettingsCardPadding),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "Phông chữ & cỡ chữ",
                            style = MiuixTheme.textStyles.title4.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium),
                        )
                        Text(
                            "Cỡ chữ đọc / Karaoke: ${fontDraft.roundToInt()}px",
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
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(cs.surface)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            Text(
                                text = "Chương 1: Khởi đầu hành trình giữa trời đất bao la…",
                                fontSize = fontDraft.sp,
                                lineHeight = (fontDraft * 1.4f).sp,
                                fontFamily = previewFontFamily,
                                color = cs.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ReaderFontFamily.entries.forEach { font ->
                                val selected = ui.readerFontFamily == font
                                Surface(
                                    onClick = { vm.setReaderFontFamily(font) },
                                    modifier = Modifier.weight(1f).height(40.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (selected) cs.secondaryContainer else cs.surface,
                                    border = BorderStroke(1.dp, if (selected) cs.primary else cs.dividerLine),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = font.label,
                                            style = MiuixTheme.textStyles.footnote1,
                                            color = if (selected) cs.onSecondaryContainer else cs.onSurfaceVariantSummary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = cs.dividerLine.copy(alpha = 0.55f))

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "Cuộn trang & chuyển chương",
                            style = MiuixTheme.textStyles.title4.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium),
                        )
                        SettingsSwitchRow(
                            title = "Cuộn mượt theo câu đang đọc",
                            subtitle = "Tự canh giữa dòng hiện tại trong chế độ đọc",
                            checked = ui.karaokeAutoScroll,
                            onCheckedChange = { vm.setKaraokeAutoScroll(it) },
                        )
                        SettingsSwitchRow(
                            title = "Tự động chuyển sang chương tiếp theo",
                            subtitle = "Đọc liên tục khi hết chương hiện tại",
                            checked = ui.autoNextChapter,
                            onCheckedChange = { if (it != ui.autoNextChapter) vm.toggleAutoNext() },
                        )
                    }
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
                            colors = if (selected) ButtonDefaults.buttonColorsPrimary() else ButtonDefaults.buttonColors(),
                            minHeight = 36.dp,
                            insideMargin = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            if (selected) {
                                Icon(Icons.Filled.Check, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                            }
                            Text(label)
                        }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    modes.forEachIndexed { idx, (mode, meta) ->
                        SettingsRadioTile(
                            title = meta.first,
                            subtitle = meta.second,
                            selected = ui.contentExtractionMode == mode.name,
                            shape = nbGroupedTileShape(idx, modes.size),
                            onClick = { vm.setContentExtractionMode(mode.name) },
                        )
                    }
                }
            }
        }

        // 3. Nguồn TTS & mô hình
        item("reader_tts_sources") {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SettingsSubHeader("Nguồn TTS & mô hình")
                SettingsToggleTile(
                    title = "Nhớ giọng theo từng truyện",
                    subtitle = "Tự động áp dụng lại giọng đã chọn khi mở lại truyện",
                    checked = ui.voiceProfileEnabled,
                    onCheckedChange = { if (it != ui.voiceProfileEnabled) vm.toggleVoiceProfile() },
                    shape = RoundedCornerShape(24.dp),
                )

                SettingsGroupedTile(
                    title = "Chọn Nguồn Đọc Khả Dụng",
                    subtitle = "Chạm để bật hoặc tắt các nguồn giọng khả dụng",
                    shape = RoundedCornerShape(24.dp),
                    leadingContent = {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(cs.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Outlined.VolumeUp, null, tint = cs.onPrimaryContainer, modifier = Modifier.size(20.dp))
                        }
                    },
                    trailingContent = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = cs.secondaryContainer,
                                contentColor = cs.onSecondaryContainer,
                            ) {
                                Text(
                                    text = "$enabledSourceCount/${AVAILABLE_TTS_SOURCES.size}",
                                    style = MiuixTheme.textStyles.footnote2.copy(fontWeight = FontWeight.SemiBold),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                            Icon(
                                Icons.Outlined.ChevronRight,
                                null,
                                tint = cs.onSurfaceVariantSummary.copy(alpha = 0.6f),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    },
                    onClick = { sourcesSheetOpen = true },
                )

                if (showAiLocal) {
                    SettingsGroupedTile(
                        title = "Quản lý mô hình giọng AI",
                        subtitle = "Tải gói giọng ngoại tuyến (Piper, ViFast, VieNeu, Korva) & nhân bản giọng",
                        shape = RoundedCornerShape(24.dp),
                        leadingContent = {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(cs.secondaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Outlined.Mic, null, tint = cs.onSecondaryContainer, modifier = Modifier.size(20.dp))
                            }
                        },
                        trailingContent = {
                            Icon(
                                Icons.Outlined.ChevronRight,
                                null,
                                tint = cs.onSurfaceVariantSummary.copy(alpha = 0.6f),
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        onClick = { onNavigate(SettingsRoute.VOICE_MODELS) },
                    )
                }

                if (showApiConfig) {
                    val apiConnected = ui.geminiKeyOk || ui.zaloKeyOk
                    val apiSub = buildList {
                        if ("gemini" !in ui.disabledTtsSources) add("Gemini TTS")
                        if ("zalo" !in ui.disabledTtsSources) add("Zalo AI TTS")
                    }.joinToString(" · ")
                    SettingsGroupedTile(
                        title = "Chọn & cấu hình giọng API",
                        subtitle = apiSub,
                        shape = RoundedCornerShape(24.dp),
                        leadingContent = {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(cs.tertiaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Outlined.Key, null, tint = cs.onSecondaryContainer, modifier = Modifier.size(20.dp))
                            }
                        },
                        trailingContent = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                val isDark = LocalUiStyleConfig.current.isDark
                                Surface(
                                    shape = CircleShape,
                                    color = when {
                                        apiConnected && isDark -> Color(0xFF14432E)
                                        apiConnected -> Color(0xFFDCFCE7)
                                        isDark -> Color(0xFF4A3512)
                                        else -> Color(0xFFFEF3C7)
                                    },
                                    contentColor = when {
                                        apiConnected && isDark -> Color(0xFF86EFAC)
                                        apiConnected -> Color(0xFF15803D)
                                        isDark -> Color(0xFFFCD34D)
                                        else -> Color(0xFFB45309)
                                    },
                                ) {
                                    Text(
                                        text = if (apiConnected) "Đã kết nối" else "Chưa cấu hình",
                                        style = MiuixTheme.textStyles.footnote2.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    )
                                }
                                Icon(
                                    Icons.Outlined.ChevronRight,
                                    null,
                                    tint = cs.onSurfaceVariantSummary.copy(alpha = 0.6f),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        },
                        onClick = { onNavigate(SettingsRoute.VOICE_API) },
                    )
                }
            }
        }

        // 4. Phát âm
        item("reader_pronunciation") {
            Column(Modifier.fillMaxWidth()) {
                SettingsSubHeader("Phát âm")
                SettingsGroupedTile(
                    title = "Quy tắc phát âm tuỳ chỉnh",
                    subtitle = "Thay thế từ viết tắt, tên riêng hoặc thuật ngữ khi đọc AI",
                    shape = RoundedCornerShape(24.dp),
                    leadingContent = {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(cs.secondaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Outlined.MenuBook, null, tint = cs.onSecondaryContainer, modifier = Modifier.size(20.dp))
                        }
                    },
                    trailingContent = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = cs.surfaceContainerHighest,
                                contentColor = cs.onSurfaceVariantSummary,
                            ) {
                                Text(
                                    text = ui.pronunciationRules.size.toString(),
                                    style = MiuixTheme.textStyles.footnote2.copy(fontWeight = FontWeight.SemiBold),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                            Icon(
                                Icons.Outlined.ChevronRight,
                                null,
                                tint = cs.onSurfaceVariantSummary.copy(alpha = 0.6f),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    },
                    onClick = { onNavigate(SettingsRoute.PRONUNCIATION) },
                )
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
            show = true,
            insideMargin = DpSize.Zero,
            onDismissRequest = { sourcesSheetOpen = false },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 18.dp),
            ) {
                SettingsSheetHeader(
                    title = "Nguồn đọc khả dụng",
                    onClose = { sourcesSheetOpen = false },
                )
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
                                            HorizontalDivider(
                                                thickness = 0.5.dp,
                                                color = cs.dividerLine.copy(alpha = 0.4f),
                                                modifier = Modifier.padding(horizontal = 14.dp),
                                            )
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
            top = 4.dp,
            end = SettingsOuterPadding,
            bottom = 28.dp + LocalBottomBarInset.current,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        val showGemini = "gemini" !in ui.disabledTtsSources
        val showZalo = "zalo" !in ui.disabledTtsSources
        if (showGemini || showZalo) {
            item("api_keys_group") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Khoá kết nối",
                        style = MiuixTheme.textStyles.subtitle,
                        color = cs.onSurfaceVariantSummary,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = cs.surfaceVariant,
                    ) {
                        Column {
                            if (showGemini) {
                                ApiCredentialRow(
                                    title = "Gemini TTS",
                                    connected = ui.geminiKeyOk,
                                    value = ui.geminiApiKey,
                                    visible = geminiVisible,
                                    checking = ui.geminiKeyChecking,
                                    status = ui.geminiKeyStatus,
                                    placeholder = "Nhập API key Google Gemini",
                                    onToggleVisible = { geminiVisible = !geminiVisible },
                                    onValueChange = vm::onGeminiKeyChange,
                                    onSave = vm::applyGeminiApiKey,
                                    onClear = vm::clearGeminiApiKey,
                                )
                            }
                            if (showGemini && showZalo) {
                                HorizontalDivider(
                                    thickness = 0.5.dp,
                                    color = cs.dividerLine.copy(alpha = 0.45f),
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                )
                            }
                            if (showZalo) {
                                ApiCredentialRow(
                                    title = "Zalo AI TTS",
                                    connected = ui.zaloKeyOk,
                                    value = ui.zaloApiKey,
                                    visible = zaloVisible,
                                    checking = ui.zaloKeyChecking,
                                    status = ui.zaloKeyStatus,
                                    placeholder = "Nhập API key Zalo AI",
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
        }

        if (onlineGroups.isNotEmpty()) {
            item("api_voices_hdr") {
                Text(
                    text = "Giọng đọc trực tuyến · ${onlineGroups.sumOf { it.voices.size }}",
                    style = MiuixTheme.textStyles.subtitle,
                    color = cs.onSurfaceVariantSummary,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
            onlineGroups.forEach { group ->
                item("api_grp_${group.name}") {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = group.name,
                            style = MiuixTheme.textStyles.footnote1,
                            color = cs.onSurfaceVariantSummary,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            color = cs.surfaceVariant,
                        ) {
                            Column {
                                group.voices.forEachIndexed { idx, voice ->
                                    val selected = voice.id == ui.selectedVoice
                                    if (idx > 0) {
                                        HorizontalDivider(
                                            thickness = 0.5.dp,
                                            color = cs.dividerLine.copy(alpha = 0.4f),
                                            modifier = Modifier.padding(horizontal = 14.dp),
                                        )
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(if (selected) cs.primaryContainer.copy(alpha = 0.35f) else Color.Transparent)
                                            .clickable { vm.setVoice(voice.id) }
                                            .padding(horizontal = 14.dp, vertical = 11.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = voice.label,
                                                style = MiuixTheme.textStyles.main.copy(
                                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                                ),
                                                color = if (selected) cs.primary else cs.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            val sub = voice.sub.ifBlank { voice.provider }
                                            if (sub.isNotBlank()) {
                                                Text(
                                                    text = sub,
                                                    style = MiuixTheme.textStyles.body2,
                                                    color = cs.onSurfaceVariantSummary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = { vm.previewVoice(voice.id) },
                                            modifier = Modifier.size(32.dp),
                                        ) {
                                            Icon(
                                                Icons.Outlined.PlayArrow,
                                                contentDescription = "Nghe thử ${voice.label}",
                                                tint = cs.onSurfaceVariantSummary,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                        if (selected) {
                                            Icon(
                                                Icons.Filled.Check,
                                                contentDescription = "Đang dùng",
                                                tint = cs.primary,
                                                modifier = Modifier.size(18.dp),
                                            )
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
}

@Composable
private fun ApiCredentialRow(
    title: String,
    connected: Boolean,
    value: String,
    visible: Boolean,
    checking: Boolean,
    status: String?,
    placeholder: String,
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
            Text(
                text = title,
                style = MiuixTheme.textStyles.title4.copy(fontWeight = FontWeight.SemiBold),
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
                enabled = !checking,
                visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                trailingIcon = {
                    IconButton(onClick = onToggleVisible, modifier = Modifier.size(44.dp)) {
                        Icon(
                            if (visible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            "Hiện/ẩn khoá",
                            modifier = Modifier.size(18.dp),
                        )
                    }
                },
                label = placeholder,
                useLabelAsPlaceholder = true,
            )
            Button(
                onClick = onSave,
                enabled = !checking && value.isNotBlank(),
                modifier = Modifier.height(48.dp),
                insideMargin = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
            ) {
                Text(if (checking) "..." else "Lưu", maxLines = 1)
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

    SettingsStatusToastEffect(
        message = externalFeedback?.first,
        isError = externalFeedback?.second == true,
    )
    SettingsStatusToastEffect(message = localMsg)
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = SettingsOuterPadding,
            top = 4.dp,
            end = SettingsOuterPadding,
            bottom = 28.dp + LocalBottomBarInset.current,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {

        item("pron_form") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp)).background(cs.surface)
                    .padding(SettingsCardPadding),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = if (editingId != null) "Sửa quy tắc phát âm" else "Thêm quy tắc phát âm",
                        style = MiuixTheme.textStyles.title3.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TextField(
                        value = pronFrom,
                        onValueChange = { pronFrom = it },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        label = "Từ gốc",
                    )
                    TextField(
                        value = pronTo,
                        onValueChange = { pronTo = it },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        label = "Cách đọc thay thế",
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ReaderSwitch(
                            checked = storyOnly,
                            onCheckedChange = { storyOnly = it },
                            enabled = ui.activeStory != null || storyOnly,
                        )
                        Text(
                            text = "Chỉ áp dụng cho truyện đang đọc",
                            style = MiuixTheme.textStyles.body2,
                            color = cs.onSurfaceVariantSummary,
                        )
                    }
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
                    ) {
                        Text(if (editingId != null) "Lưu" else "Thêm")
                    }
                }
            }
        }

        item("pron_list_hdr") {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Danh sách quy tắc",
                    style = MiuixTheme.textStyles.subtitle.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                    color = cs.primary,
                )
                Text(
                    text = ui.pronunciationRules.size.toString(),
                    style = MiuixTheme.textStyles.subtitle.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                    color = cs.primary,
                )
            }
        }

        if (ui.pronunciationRules.isEmpty()) {
            item("pron_empty") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp)).background(cs.surface)
                        .padding(16.dp),
                ) {
                    Text(
                        text = "Chưa có quy tắc phát âm nào.",
                        style = MiuixTheme.textStyles.body2,
                        color = cs.onSurfaceVariantSummary,
                    )
                }
            }
        } else {
            val rules = ui.pronunciationRules
            itemsIndexed(rules, key = { _, r -> r.id }) { idx, rule ->
                val shape = nbGroupedTileShape(idx, rules.size)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shape).background(cs.surface)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${rule.from} → ${rule.to}",
                            style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.Medium),
                            color = cs.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (rule.storyId != null) {
                            Text(
                                text = "Chỉ áp dụng cho truyện đang nghe",
                                style = MiuixTheme.textStyles.footnote2,
                                color = cs.onSurfaceVariantSummary,
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(cs.secondaryContainer)
                            .noGrayClick {
                                editingId = rule.id
                                pronFrom = rule.from
                                pronTo = rule.to
                                storyOnly = rule.storyId != null
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Outlined.Edit,
                            contentDescription = "Sửa quy tắc",
                            tint = cs.onSecondaryContainer,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(cs.errorContainer)
                            .noGrayClick {
                                if (editingId == rule.id) {
                                    editingId = null
                                    pronFrom = ""
                                    pronTo = ""
                                    storyOnly = false
                                }
                                vm.removePronunciation(rule.id)
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Outlined.DeleteOutline,
                            contentDescription = "Xoá quy tắc",
                            tint = cs.onErrorContainer,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}
