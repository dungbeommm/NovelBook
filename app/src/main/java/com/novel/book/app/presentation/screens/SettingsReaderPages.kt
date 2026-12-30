package com.novel.book.app.presentation.screens
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.rememberPagerState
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novel.book.app.presentation.LocalBottomBarInset
import com.novel.book.app.presentation.PlayerViewModel
import com.novel.book.app.presentation.UiState
import com.novel.book.app.presentation.components.ReaderFilterTabs
import com.novel.book.app.presentation.components.ReaderTabPager
import com.novel.book.app.presentation.components.rememberReaderTabSelection
import com.novel.book.app.presentation.components.ReaderIcons
import com.novel.book.app.presentation.components.ReaderSearchField
import com.novel.book.app.presentation.ReaderGlassHeaderButton
import com.novel.book.app.presentation.components.ReaderSearchHeaderAction
import com.novel.book.app.presentation.components.ReaderSearchHeaderField
import com.novel.book.app.presentation.components.rememberReaderSearchHeader
import com.novel.book.app.presentation.components.searchHeaderPosition
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import com.novel.book.app.presentation.setKaraokeAutoScroll
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import com.novel.book.app.presentation.components.ReaderBasicComponent as BasicComponent
import com.novel.book.app.presentation.components.ReaderButton as Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import com.novel.book.app.presentation.components.ReaderIconButton as IconButton
import com.novel.book.app.presentation.components.PreciseSliderPreference
import top.yukonga.miuix.kmp.basic.Surface
import com.novel.book.app.presentation.components.ReaderMaterialSurface
import com.novel.book.app.presentation.components.ReaderDenseInnerCard
import top.yukonga.miuix.kmp.basic.Text
import com.novel.book.app.presentation.components.ReaderTextButton as TextButton
import com.novel.book.app.presentation.components.ReaderThemedTextField as TextField
import com.novel.book.app.presentation.components.readerCardMaterial
import com.novel.book.app.presentation.components.WallpaperCard as Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import com.novel.book.app.presentation.components.ReaderArrowPreference as ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import com.novel.book.app.presentation.ReaderDropdownPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.novel.book.app.presentation.ReaderBottomSheet
import com.novel.book.app.presentation.components.readerModalTextButtonColors
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole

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
    ReaderSourceDescriptor("piper", "Piper", "local", "Local", "Mô hình ngoại tuyến Piper", ReaderIcons.MicFill),
    ReaderSourceDescriptor("vifast", "ViFast", "local", "Local", "Mô hình ngoại tuyến ViFast", ReaderIcons.MicFill),
    ReaderSourceDescriptor("vieneu", "VieNeu", "local", "Local", "Mô hình ngoại tuyến VieNeu", ReaderIcons.MicFill),
    ReaderSourceDescriptor("vieneu_nano", "VieNeu Nano", "local", "Local", "Mô hình ngoại tuyến VieNeu Nano", ReaderIcons.MicFill),
    ReaderSourceDescriptor("supertonic", "Supertonic", "local", "Local", "Mô hình ngoại tuyến Supertonic", ReaderIcons.MicFill),
    ReaderSourceDescriptor("korva", "Korva", "local", "Local", "Mô hình ngoại tuyến Korva", ReaderIcons.MicFill),
    ReaderSourceDescriptor("exttts", "Tiện ích TTS", "extension", "Tiện ích", "Giọng đọc từ tiện ích mở rộng", ReaderIcons.HtmlViewer),
)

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
    val pager = rememberPagerState(pageCount = { 2 })
    val tabSelection = rememberReaderTabSelection(pager, ui.smoothAnimations)

    val enabledSourceCount = remember(ui.disabledTtsSources) {
        AVAILABLE_TTS_SOURCES.count { it.key !in ui.disabledTtsSources }
    }
    val showAiLocal = listOf("piper", "vifast", "vieneu", "vieneu_nano", "supertonic", "korva").any { it !in ui.disabledTtsSources }

    val tabScrollStates = listOf(rememberLazyListState(), rememberLazyListState())
    Column(
        modifier = Modifier.fillMaxSize()
            .padding(top = LocalSettingsHeaderInset.current + 4.dp),
    ) {
        ReaderFilterTabs(
            tabs = listOf("Trình đọc", "Giọng AI"),
            selectedTabIndex = tabSelection.selectedIndex,
            onTabSelected = tabSelection.onSelect,
            modifier = Modifier.fillMaxWidth().padding(horizontal = SettingsOuterPadding),
            maxWidth = 170.dp,
        )
        ReaderTabPager(
            pager = pager,
            selection = tabSelection,
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) { selectedTab ->
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = tabScrollStates[selectedTab],
                contentPadding = PaddingValues(
                    start = SettingsOuterPadding,
                    top = 16.dp,
                    end = SettingsOuterPadding,
                    bottom = 28.dp + LocalBottomBarInset.current,
                ),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (selectedTab == 0) item("reader_reading") {
                    Column {
                        SettingsSubHeader("Cỡ chữ lời truyện")
                        Card(Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                            PreciseSliderPreference(
                                title = "Cỡ chữ",
                                valueText = { "${it.roundToInt()} sp" },
                                defaultValue = 24f,
                                inputUnit = "sp",
                                value = fontDraft,
                                onValueChange = { fontDraft = it },
                                onValueChangeFinished = { vm.setKaraokeFont(fontDraft.roundToInt()) },
                                valueRange = 14f..34f,
                                steps = 19,
                            )
                            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                                Text(
                                    text = "Chương 1: Khởi đầu hành trình giữa trời đất bao la…",
                                    modifier = Modifier.fillMaxWidth()
                                        .readerCardMaterial(cs.surfaceContainerHigh, 12.dp).padding(12.dp),
                                    fontSize = fontDraft.sp,
                                    lineHeight = (fontDraft * 1.4f).sp,
                                    color = cs.onSurfaceContainerHigh,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                if (selectedTab == 0) item("reader_autoplay") {
                    Column {
                        SettingsSubHeader("Cuộn trang & chuyển chương")
                        Card(Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                            SwitchPreference(
                                title = "Cuộn theo câu đang đọc",
                                summary = "Tự cuộn tới lời truyện đang phát",
                                checked = ui.karaokeAutoScroll,
                                onCheckedChange = vm::setKaraokeAutoScroll,
                            )
                            SwitchPreference(
                                title = "Tự động chuyển chương",
                                summary = "Phát tiếp khi hết chương hiện tại",
                                checked = ui.autoNextChapter,
                                onCheckedChange = { if (it != ui.autoNextChapter) vm.toggleAutoNext() },
                            )
                        }
                    }
                }

                if (selectedTab == 1) item("reader_tts_sources") {
                    Column(Modifier.fillMaxWidth()) {
                        SettingsSubHeader("Nguồn TTS & mô hình")
                        SettingsPreferenceGroup {
                            SwitchPreference(
                                title = "Nhớ giọng theo từng truyện",
                                summary = "Dùng lại giọng đã chọn khi mở truyện",
                                checked = ui.voiceProfileEnabled,
                                onCheckedChange = { if (it != ui.voiceProfileEnabled) vm.toggleVoiceProfile() },
                            )
                            ArrowPreference(
                                title = "Nguồn giọng đọc",
                                summary = "$enabledSourceCount/${AVAILABLE_TTS_SOURCES.size} nguồn đang bật",
                                onClick = { sourcesSheetOpen = true },
                            )
                            if (showAiLocal) {
                                ArrowPreference(
                                    title = "Mô hình giọng AI",
                                    summary = "Tải mô hình ngoại tuyến và nhân bản giọng",
                                    onClick = { onNavigate(SettingsRoute.VOICE_MODELS) },
                                )
                            }
                            ArrowPreference(
                                title = "Giọng tiện ích & nghe thử",
                                summary = "Tìm kiếm, nghe thử giọng tiện ích và hệ thống",
                                onClick = { onNavigate(SettingsRoute.VOICE_API) },
                            )
                        }
                    }
                }

                if (selectedTab == 1) item("reader_pronunciation") {
                    Column(Modifier.fillMaxWidth()) {
                        SettingsSubHeader("Phát âm")
                        SettingsPreferenceGroup {
                            ArrowPreference(
                                title = "Quy tắc phát âm",
                                summary = "Thay cách đọc từ viết tắt, tên riêng và thuật ngữ",
                                onClick = { onNavigate(SettingsRoute.PRONUNCIATION) },
                            )
                        }
                    }
                }
            }
        }
    }

    if (sourcesSheetOpen) {
        val groups = remember {
            listOf(
                "extension" to "Tiện ích mở rộng",
                "local" to "Ngoại tuyến",
            )
        }
        val allEnabled = enabledSourceCount == AVAILABLE_TTS_SOURCES.size

        ReaderBottomSheet(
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
                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                        style = MiuixTheme.textStyles.body2,
                        color = cs.onSurfaceVariantSummary,
                    )
                    TextButton(
                        colors = readerModalTextButtonColors(),
                        text = if (allEnabled) "Chỉ giữ cơ bản" else "Bật tất cả",
                        onClick = {
                            if (allEnabled) {
                                AVAILABLE_TTS_SOURCES.forEach { src ->
                                    if (src.key != "exttts" && src.key != "android" && src.key !in ui.disabledTtsSources) {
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
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    groups.forEach { (groupKey, groupTitle) ->
                        Column {
                            SettingsSubHeader(groupTitle)
                            SettingsPreferenceGroup {
                                AVAILABLE_TTS_SOURCES.filter { it.group == groupKey }.forEach { source ->
                                    SwitchPreference(
                                        title = source.name,
                                        summary = source.desc,
                                        checked = source.key !in ui.disabledTtsSources,
                                        onCheckedChange = { vm.toggleTtsSource(source.key, it) },
                                    )
                                }
                            }
                        }
                    }
                }

                TextButton(
                    colors = readerModalTextButtonColors(GlassDialogButtonRole.Primary),
                    text = "Xong",
                    onClick = { sourcesSheetOpen = false },
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                )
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
internal fun SettingsVoiceApiPage(
    vm: PlayerViewModel,
    ui: UiState,
    onBack: (() -> Unit)? = null,
    navigationEnabled: Boolean = true,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val voiceGroups = remember(ui.voiceGroups) {
        ui.voiceGroups
            .map { group -> group.copy(voices = group.voices.filterNot { it.id.startsWith("novelbook:") }) }
            .filter { it.voices.isNotEmpty() }
    }
    val selected = remember(voiceGroups, ui.selectedVoice) {
        voiceGroups.firstNotNullOfOrNull { group ->
            group.voices.firstOrNull { it.id == ui.selectedVoice }?.let { group.name to it }
        }
    }
    val visibleGroups = remember(voiceGroups, query) {
        val term = voiceSearchKey(query.trim())
        if (term.isEmpty()) voiceGroups else voiceGroups.mapNotNull { group ->
            val voices = if (voiceSearchKey(group.name).contains(term)) group.voices else group.voices.filter {
                voiceSearchKey(it.label).contains(term) || voiceSearchKey(it.sub).contains(term)
            }
            if (voices.isEmpty()) null else group.copy(voices = voices)
        }
    }

    val apiVoiceListState = rememberLazyListState()
    val searchHeader = rememberReaderSearchHeader(MiuixScrollBehavior()) {
        apiVoiceListState.searchHeaderPosition()
    }
    SettingsPageFrame(
        title = "Giọng tiện ích & nghe thử",
        onBack = onBack,
        navigationEnabled = navigationEnabled,
        expandable = true,
        scrollBehavior = searchHeader.scrollBehavior,
        actions = {
            if (voiceGroups.isNotEmpty()) {
                ReaderSearchHeaderAction(searchHeader) { onClick ->
                    ReaderGlassHeaderButton(onClick = onClick, enabled = navigationEnabled) {
                        Icon(ReaderIcons.Search, "Tìm giọng đọc hoặc nhà cung cấp")
                    }
                }
            }
        },
        bottomContent = {
            if (voiceGroups.isNotEmpty()) {
                ReaderSearchHeaderField(searchHeader) {
                    ReaderSearchField(
                        query = query,
                        onQueryChange = { query = it },
                        label = "Tìm giọng đọc hoặc nhà cung cấp",
                        modifier = Modifier.fillMaxWidth().padding(horizontal = SettingsOuterPadding),
                        headerState = searchHeader,
                    )
                }
            }
        },
    ) { pageModifier ->
        LazyColumn(
            state = apiVoiceListState,
            modifier = pageModifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = SettingsOuterPadding,
                top = LocalSettingsHeaderInset.current + 4.dp,
                end = SettingsOuterPadding,
                bottom = 28.dp + LocalBottomBarInset.current,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (selected != null) {
                val (provider, voice) = selected
                item("api_current_voice") {
                    Column {
                        SettingsSubHeader("Giọng đang dùng")
                        SettingsPreferenceGroup {
                            BasicComponent(
                                title = voice.label,
                                summary = provider,
                                endActions = {
                                    ApiVoicePreviewButton(voice.label, onClick = { vm.previewVoice(voice.id) })
                                },
                            )
                        }
                    }
                }
            }

            if (visibleGroups.isEmpty()) {
                item("api_no_voices") {
                    SettingsPreferenceGroup {
                        BasicComponent(
                            title = if (voiceGroups.isEmpty()) "Chưa có giọng đọc khả dụng" else "Không tìm thấy giọng đọc",
                            summary = if (voiceGroups.isEmpty()) null else "Thử tên giọng hoặc nhà cung cấp khác",
                        )
                    }
                }
            }

            visibleGroups.forEach { group ->
                item("api_grp_${group.name}") {
                    Column {
                        SettingsSubHeader(group.name)
                        var draftVoiceId by rememberSaveable(group.name, ui.selectedVoice) {
                            mutableStateOf(ui.selectedVoice)
                        }
                        val draftIndex = group.voices.indexOfFirst { it.id == draftVoiceId }.coerceAtLeast(0)
                        val draftVoice = group.voices[draftIndex]
                        val active = draftVoice.id == ui.selectedVoice
                        SettingsPreferenceGroup {
                            ReaderDropdownPreference(
                                title = "Giọng đọc",
                                items = group.voices.map { it.label },
                                selectedIndex = draftIndex,
                                summary = draftVoice.sub.ifBlank { draftVoice.provider }.ifBlank { null },
                                onSelectedIndexChange = { index ->
                                    group.voices.getOrNull(index)?.let { draftVoiceId = it.id }
                                },
                            )
                            Row(
                                Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                TextButton(
                                    text = "Nghe thử",
                                    onClick = { vm.previewVoice(draftVoice.id) },
                                    modifier = Modifier.weight(1f),
                                    minWidth = 0.dp,
                                )
                                TextButton(
                                    text = if (active) "Đang dùng" else "Dùng giọng này",
                                    onClick = { vm.setVoice(draftVoice.id) },
                                    enabled = !active,
                                    modifier = Modifier.weight(1f),
                                    minWidth = 0.dp,
                                    colors = ButtonDefaults.textButtonColorsPrimary(),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ApiVoicePreviewButton(label: String, onClick: () -> Unit) {
    val colors = MiuixTheme.colorScheme
    IconButton(
        onClick = onClick,
        minWidth = 44.dp,
        minHeight = 44.dp,
        cornerRadius = 22.dp,
        backgroundColor = colors.secondaryContainer,
    ) {
        Icon(
            ReaderIcons.Play,
            "Nghe thử $label",
            modifier = Modifier.size(20.dp),
            tint = colors.onSecondaryContainer,
        )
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
        onShown = onClearExternalFeedback,
    )
    SettingsStatusToastEffect(message = localMsg, onShown = { localMsg = null })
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
            ReaderDenseInnerCard(Modifier.fillMaxWidth(), insideMargin = PaddingValues(16.dp)) {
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
            item("pron_empty", contentType = "pron_empty") {
                SettingsPreferenceGroup {
                    BasicComponent(
                        title = "Chưa có quy tắc phát âm",
                    )
                }
            }
        } else {
            val rules = ui.pronunciationRules
            itemsIndexed(
                rules,
                key = { _, r -> r.id },
                contentType = { _, _ -> "pronunciation_rule" },
            ) { idx, rule ->
                val shape = nbGroupedTileShape(idx, rules.size, innerCorner = 0.dp)
                ReaderMaterialSurface(modifier = Modifier.fillMaxWidth(), shape = shape, color = cs.surfaceContainer) {
                    Column {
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
