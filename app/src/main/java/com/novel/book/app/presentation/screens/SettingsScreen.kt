package com.novel.book.app.presentation.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novel.book.app.model.Tab
import com.novel.book.app.presentation.LocalBottomBarInset
import com.novel.book.app.presentation.PlayerViewModel
import com.novel.book.app.presentation.UiState
import com.novel.book.app.presentation.clearAudioAndCoverCache
import com.novel.book.app.presentation.clearBrowserPrivacyData
import com.novel.book.app.presentation.consumePendingSettingsRoute
import com.novel.book.app.presentation.components.M3ExpressiveSwitch
import com.novel.book.app.presentation.components.SectionLabel
import com.novel.book.app.presentation.components.noGrayClick
import com.novel.book.app.presentation.motion.Motion
import com.novel.book.app.presentation.motion.rememberHaptics
import com.novel.book.app.presentation.resetReadingPreferencesToDefault
import com.novel.book.app.presentation.theme.LocalUiStyleConfig
import com.novel.book.app.presentation.theme.cardCornerForStyle
import com.novel.book.app.presentation.theme.nbAppBackground
import com.novel.book.app.presentation.theme.nbCardSurface
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

internal val SettingsOuterPadding = 16.dp
internal val SettingsCardPadding = 16.dp

internal object SettingsRoute {
    const val ACCOUNT = "account"
    const val APPEARANCE = "appearance"
    const val APPEARANCE_LAYOUT = "appearance_layout"
    const val APPEARANCE_LAYOUT_UI = "appearance_layout_ui"
    const val APPEARANCE_LAYOUT_DOCK = "appearance_layout_dock"
    const val APPEARANCE_LAYOUT_PLAYER = "appearance_layout_player"
    const val READER_VOICE = "reader_voice"
    const val VOICE_MODELS = "voice_models"
    const val VOICE_CLONE = "voice_clone"
    const val VOICE_API = "voice_api"
    const val PRONUNCIATION = "pronunciation"
    const val STATS = "stats"
    const val STORAGE = "storage"
    const val BACKUP = "backup"
    const val BROWSER = "browser"
    const val EXTENSIONS = "extensions"
    const val ABOUT = "about"
}

private data class SettingsCategory(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
)

private data class SettingsCategoryGroup(
    val title: String,
    val items: List<SettingsCategory>,
)

private val SETTINGS_CATEGORY_GROUPS = listOf(
    SettingsCategoryGroup(
        title = "Cá nhân",
        items = listOf(
            SettingsCategory(
                SettingsRoute.ACCOUNT,
                "Tài khoản",
                "Đăng nhập Google, hồ sơ, bảo mật",
                Icons.Outlined.Person,
            ),
        ),
    ),
    SettingsCategoryGroup(
        title = "Đọc & nghe",
        items = listOf(
            SettingsCategory(
                SettingsRoute.APPEARANCE,
                "Giao diện",
                "Chủ đề, màu sắc, hiệu ứng",
                Icons.Outlined.Palette,
            ),
            SettingsCategory(
                SettingsRoute.READER_VOICE,
                "Trình đọc & giọng AI",
                "Phông chữ, trích xuất chương, giọng & phát âm",
                Icons.Outlined.MenuBook,
            ),
            SettingsCategory(
                SettingsRoute.STATS,
                "Thống kê",
                "Thời gian đọc, tiến độ, chuỗi ngày",
                Icons.Outlined.BarChart,
            ),
        ),
    ),
    SettingsCategoryGroup(
        title = "Dữ liệu",
        items = listOf(
            SettingsCategory(
                SettingsRoute.STORAGE,
                "Lưu trữ",
                "Ngoại tuyến, bộ nhớ đệm, Google Drive",
                Icons.Outlined.Storage,
            ),
            SettingsCategory(
                SettingsRoute.BACKUP,
                "Đồng bộ & sao lưu",
                "Sao lưu & khôi phục Google Drive",
                Icons.Outlined.Backup,
            ),
        ),
    ),
    SettingsCategoryGroup(
        title = "Hệ thống",
        items = listOf(
            SettingsCategory(
                SettingsRoute.BROWSER,
                "Trình duyệt & kết nối",
                "Chặn quảng cáo, DNS, WARP",
                Icons.Outlined.Public,
            ),
            SettingsCategory(
                SettingsRoute.EXTENSIONS,
                "Tiện ích mở rộng",
                "Kho extension truyện chữ NovelBook",
                Icons.Outlined.Extension,
            ),
        ),
    ),
    SettingsCategoryGroup(
        title = "Thông tin",
        items = listOf(
            SettingsCategory(
                SettingsRoute.ABOUT,
                "Giới thiệu & hỗ trợ",
                "Phiên bản, hướng dẫn, báo lỗi",
                Icons.Outlined.Info,
            ),
        ),
    ),
)

private fun routeDepth(route: String?): Int = when (route) {
    null -> 0
    SettingsRoute.APPEARANCE_LAYOUT,
    SettingsRoute.VOICE_MODELS,
    SettingsRoute.VOICE_API,
    SettingsRoute.PRONUNCIATION -> 2
    SettingsRoute.APPEARANCE_LAYOUT_UI,
    SettingsRoute.APPEARANCE_LAYOUT_DOCK,
    SettingsRoute.APPEARANCE_LAYOUT_PLAYER,
    SettingsRoute.VOICE_CLONE -> 3
    else -> 1
}

private fun parentRoute(route: String?): String? = when (route) {
    SettingsRoute.VOICE_CLONE -> SettingsRoute.VOICE_MODELS
    SettingsRoute.APPEARANCE_LAYOUT_UI,
    SettingsRoute.APPEARANCE_LAYOUT_DOCK,
    SettingsRoute.APPEARANCE_LAYOUT_PLAYER -> SettingsRoute.APPEARANCE_LAYOUT
    SettingsRoute.APPEARANCE_LAYOUT -> SettingsRoute.APPEARANCE
    SettingsRoute.VOICE_MODELS,
    SettingsRoute.VOICE_API,
    SettingsRoute.PRONUNCIATION -> SettingsRoute.READER_VOICE
    else -> null
}

private fun routeTitle(route: String?): String = when (route) {
    null -> "Cài đặt"
    SettingsRoute.ACCOUNT -> "Tài khoản"
    SettingsRoute.APPEARANCE -> "Giao diện"
    SettingsRoute.APPEARANCE_LAYOUT -> "Bố cục & hiển thị"
    SettingsRoute.APPEARANCE_LAYOUT_UI -> "Kiểu Giao Diện"
    SettingsRoute.APPEARANCE_LAYOUT_DOCK -> "Kiểu taskbar và Mini Player"
    SettingsRoute.APPEARANCE_LAYOUT_PLAYER -> "Kiểu Player"
    SettingsRoute.READER_VOICE -> "Trình đọc & giọng AI"
    SettingsRoute.VOICE_MODELS -> "Quản lý mô hình"
    SettingsRoute.VOICE_CLONE -> "Nhân bản giọng nói"
    SettingsRoute.VOICE_API -> "Giọng API"
    SettingsRoute.PRONUNCIATION -> "Quy tắc phát âm"
    SettingsRoute.STATS -> "Thống kê"
    SettingsRoute.STORAGE -> "Lưu trữ"
    SettingsRoute.BACKUP -> "Đồng bộ & sao lưu"
    SettingsRoute.BROWSER -> "Trình duyệt & kết nối"
    SettingsRoute.EXTENSIONS -> "Tiện ích mở rộng"
    SettingsRoute.ABOUT -> "Giới thiệu & hỗ trợ"
    else -> "Cài đặt"
}

@Composable
fun SettingsScreen(vm: PlayerViewModel, ui: UiState) {
    val cs = MaterialTheme.colorScheme
    val context = LocalContext.current
    val haptics = rememberHaptics()
    val styleConfig = LocalUiStyleConfig.current

    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var pronMenuOpen by remember { mutableStateOf(false) }
    var pronFeedback by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    var confirmResetAll by remember { mutableStateOf(false) }
    var rootResetStatus by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(ui.pendingSettingsRoute) {
        val pending = ui.pendingSettingsRoute
        if (!pending.isNullOrBlank()) {
            selectedId = pending
            vm.consumePendingSettingsRoute()
        }
    }

    val pageStateHolder = rememberSaveableStateHolder()
    val pageTransition = updateTransition(targetState = selectedId, label = "settingsPage")
    val navigationActive = ui.currentTab == Tab.SETTINGS &&
        !ui.isPlayerOpen && ui.sheet == null && !ui.pasteOpen

    val navigateTo: (String) -> Unit = { nextId ->
        if (navigationActive && selectedId != nextId) {
            haptics.tap()
            pronMenuOpen = false
            selectedId = nextId
        }
    }

    val navigateBack: () -> Unit = {
        if (navigationActive) {
            haptics.back()
            pronMenuOpen = false
            if (selectedId == null) {
                vm.goBack()
            } else {
                selectedId = parentRoute(selectedId)
            }
        }
    }

    BackHandler(enabled = navigationActive && selectedId != null) {
        navigateBack()
    }

    val pronScope = rememberCoroutineScope()
    val pronImportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            pronScope.launch {
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                            ?: error("Không đọc được tệp JSON")
                        vm.importPronunciationRulesJson(raw)
                    }
                }
                pronFeedback = res.fold(
                    onSuccess = { added ->
                        if (added > 0) "Đã nhập $added quy tắc phát âm" to false
                        else "Tệp không có quy tắc hợp lệ" to true
                    },
                    onFailure = { (it.message ?: "Không thể đọc tệp JSON quy tắc phát âm") to true },
                )
            }
        }
    }

    val pronExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            val ruleCount = ui.pronunciationRules.size
            pronScope.launch {
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        val json = vm.exportPronunciationRulesJson()
                        context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(json) }
                            ?: error("Không thể ghi tệp")
                    }
                }
                pronFeedback = res.fold(
                    onSuccess = { "Đã xuất $ruleCount quy tắc phát âm" to false },
                    onFailure = { (it.message ?: "Xuất quy tắc phát âm thất bại") to true },
                )
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .nbAppBackground(),
    ) {
        pageTransition.AnimatedContent(
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds()
                .settingsBackSwipe(
                    enabled = navigationActive && !pageTransition.isRunning,
                    onBack = navigateBack,
                ),
            transitionSpec = {
                val returning = routeDepth(targetState) < routeDepth(initialState)
                Motion.pageTransition(
                    forward = !returning,
                    smooth = styleConfig.smoothAnimations,
                    style = styleConfig.style,
                )
            },
            contentKey = { route -> route ?: "settings_root" },
        ) { route ->
            pageStateHolder.SaveableStateProvider(route ?: "settings_root") {
                Column(
                    Modifier
                        .fillMaxSize()
                        .nbAppBackground(),
                ) {
                    SettingsTopBar(
                        title = routeTitle(route),
                        isRoot = route == null,
                        onBack = navigateBack,
                        backEnabled = navigationActive,
                        trailing = if (route == SettingsRoute.PRONUNCIATION) {
                            {
                                Box {
                                    IconButton(onClick = { pronMenuOpen = true }) {
                                        Icon(
                                            Icons.Outlined.MoreVert,
                                            contentDescription = "Tuỳ chọn quy tắc phát âm",
                                            tint = cs.onSurface,
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = pronMenuOpen,
                                        onDismissRequest = { pronMenuOpen = false },
                                    ) {
                                        DropdownMenuItem(
                                            leadingIcon = {
                                                Icon(Icons.Outlined.Download, null, tint = cs.primary)
                                            },
                                            text = { Text("Nhập JSON") },
                                            onClick = {
                                                pronMenuOpen = false
                                                pronImportLauncher.launch(arrayOf("application/json", "text/plain"))
                                            },
                                        )
                                        DropdownMenuItem(
                                            leadingIcon = {
                                                Icon(Icons.Outlined.Upload, null, tint = cs.primary)
                                            },
                                            text = { Text("Xuất JSON") },
                                            onClick = {
                                                pronMenuOpen = false
                                                pronExportLauncher.launch("novelbook-pronunciation.json")
                                            },
                                        )
                                    }
                                }
                            }
                        } else null,
                    )

                    when (route) {
                        null -> SettingsRootPage(
                            onNavigate = navigateTo,
                            statusMsg = rootResetStatus,
                            onAskResetAll = { confirmResetAll = true },
                        )
                        SettingsRoute.ACCOUNT -> SettingsAccountPage(vm, ui)
                        SettingsRoute.APPEARANCE -> SettingsAppearancePage(
                            vm = vm,
                            ui = ui,
                            onOpenLayout = { navigateTo(SettingsRoute.APPEARANCE_LAYOUT) },
                        )
                        SettingsRoute.APPEARANCE_LAYOUT -> SettingsAppearanceLayoutPage(
                            vm = vm,
                            ui = ui,
                            onNavigate = navigateTo,
                        )
                        SettingsRoute.APPEARANCE_LAYOUT_UI -> SettingsUiStylePage(vm, ui)
                        SettingsRoute.APPEARANCE_LAYOUT_DOCK -> SettingsTaskbarStylePage(vm, ui)
                        SettingsRoute.APPEARANCE_LAYOUT_PLAYER -> SettingsPlayerStylePage(vm, ui)
                        SettingsRoute.READER_VOICE -> SettingsReaderVoicePage(
                            vm = vm,
                            ui = ui,
                            onNavigate = navigateTo,
                        )
                        SettingsRoute.VOICE_MODELS -> VoiceManagerPage(vm, ui) {
                            navigateTo(SettingsRoute.VOICE_CLONE)
                        }
                        SettingsRoute.VOICE_CLONE -> VoiceClonePage(vm, ui)
                        SettingsRoute.VOICE_API -> SettingsVoiceApiPage(vm, ui)
                        SettingsRoute.PRONUNCIATION -> SettingsPronunciationPage(
                            vm = vm,
                            ui = ui,
                            externalFeedback = pronFeedback,
                            onClearExternalFeedback = { pronFeedback = null },
                        )
                        SettingsRoute.STATS -> SettingsStatsPage(vm, ui)
                        SettingsRoute.STORAGE -> SettingsStoragePage(vm, ui, onOpenVoiceModels = {
                            navigateTo(SettingsRoute.VOICE_MODELS)
                        })
                        SettingsRoute.BACKUP -> SettingsBackupPage(vm, ui)
                        SettingsRoute.BROWSER -> SettingsBrowserPage(vm, ui)
                        SettingsRoute.EXTENSIONS -> SettingsExtensionsPage(vm, ui)
                        SettingsRoute.ABOUT -> SettingsAboutPage(vm, ui)
                    }
                }
            }
        }
    }

    if (confirmResetAll) {
        AlertDialog(
            onDismissRequest = { confirmResetAll = false },
            title = { Text("Xoá bộ nhớ đệm & đặt lại?") },
            text = {
                Text(
                    "Thao tác này sẽ dọn bộ nhớ đệm âm thanh, ảnh bìa, lịch sử/cookie trình duyệt " +
                        "và khôi phục các thiết lập giao diện về mặc định. Sách trong thư viện vẫn được giữ nguyên.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmResetAll = false
                        vm.clearAudioAndCoverCache()
                        vm.clearBrowserPrivacyData(clearHistory = true, clearCookies = true, clearCache = true)
                        vm.resetReadingPreferencesToDefault()
                        rootResetStatus = "Đã dọn dữ liệu đệm và khôi phục cài đặt mặc định"
                    },
                ) {
                    Text("Xác nhận", color = cs.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmResetAll = false }) { Text("Huỷ") }
            },
        )
    }
}

@Composable
private fun SettingsTopBar(
    title: String,
    isRoot: Boolean,
    onBack: () -> Unit,
    backEnabled: Boolean,
    trailing: (@Composable () -> Unit)? = null,
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = SettingsOuterPadding, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(cs.surfaceContainerHigh)
                .noGrayClick(enabled = backEnabled, onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = "Quay lại",
                tint = cs.onSurface,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.width(14.dp))
        Text(
            text = title,
            style = if (isRoot) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleLarge,
            fontWeight = if (isRoot) FontWeight.Bold else FontWeight.SemiBold,
            color = cs.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        trailing?.invoke()
    }
}

@Composable
private fun SettingsRootPage(
    onNavigate: (String) -> Unit,
    statusMsg: String?,
    onAskResetAll: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    LazyColumn(
        state = rememberLazyListState(),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = SettingsOuterPadding,
            top = 4.dp,
            end = SettingsOuterPadding,
            bottom = 28.dp + LocalBottomBarInset.current,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (!statusMsg.isNullOrBlank()) {
            item("root_status") {
                SettingsStatusBanner(message = statusMsg)
            }
        }
        SETTINGS_CATEGORY_GROUPS.forEach { group ->
            item(key = "group_${group.title}") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    SettingsSubHeader(group.title)
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        group.items.forEachIndexed { index, category ->
                            SettingsGroupedTile(
                                title = category.title,
                                subtitle = category.subtitle,
                                leadingIcon = category.icon,
                                shape = nbGroupedTileShape(index, group.items.size),
                                trailingContent = {
                                    Icon(
                                        Icons.Outlined.ChevronRight,
                                        contentDescription = null,
                                        tint = cs.onSurfaceVariant.copy(alpha = 0.55f),
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                onClick = { onNavigate(category.id) },
                            )
                        }
                    }
                }
            }
        }

        item(key = "root_reset") {
            Column(modifier = Modifier.fillMaxWidth()) {
                SettingsGroupedTile(
                    title = "Xoá dữ liệu đệm & đặt lại",
                    subtitle = "Dọn cache âm thanh, trình duyệt và khôi phục giao diện gốc",
                    leadingIcon = Icons.Outlined.Restore,
                    titleColor = cs.error,
                    iconTint = cs.error,
                    shape = nbGroupedTileShape(0, 1),
                    onClick = onAskResetAll,
                )
            }
        }
    }
}

// =============================================================================
// Shared Settings Building Blocks (used across all 4 subpage files)
// =============================================================================

@Composable
internal fun nbGroupedTileShape(
    index: Int,
    count: Int,
    outerCorner: Dp = 22.dp,
    innerCorner: Dp = 6.dp,
): RoundedCornerShape {
    val style = LocalUiStyleConfig.current.style
    val resolvedOuter = if (style == com.novel.book.app.model.UiStyle.MORNYE) {
        minOf(outerCorner, 18.dp)
    } else {
        cardCornerForStyle(style, outerCorner)
    }
    val resolvedInner = if (style == com.novel.book.app.model.UiStyle.MORNYE) 3.dp else innerCorner
    val top = if (index == 0) resolvedOuter else resolvedInner
    val bottom = if (index == count - 1) resolvedOuter else resolvedInner
    return RoundedCornerShape(
        topStart = top,
        topEnd = top,
        bottomStart = bottom,
        bottomEnd = bottom,
    )
}

@Composable
internal fun SettingsSubHeader(
    title: String,
    modifier: Modifier = Modifier,
) {
    SectionLabel(text = title, modifier = modifier)
}

@Composable
internal fun SettingsGroupedTile(
    title: String,
    subtitle: String? = null,
    leadingIcon: ImageVector? = null,
    leadingContent: (@Composable () -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    shape: Shape = nbGroupedTileShape(0, 1),
    active: Boolean = false,
    elevated: Boolean = false,
    containerColor: Color? = null,
    titleColor: Color = Color.Unspecified,
    iconTint: Color? = null,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .nbCardSurface(
                shape = shape,
                elevated = elevated,
                containerColor = containerColor,
                active = active,
            )
            .clip(shape)
            .noGrayClick {
                haptics.tap()
                onClick()
            },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (leadingContent != null) {
                leadingContent()
            } else if (leadingIcon != null) {
                val smooth = LocalUiStyleConfig.current.smoothAnimations
                val resolvedIconTint by animateColorAsState(
                    targetValue = iconTint ?: if (active) cs.primary else cs.onSurfaceVariant,
                    animationSpec = Motion.effectsColor(smooth),
                    label = "tileIconTint",
                )
                // Mornye clean M3 Expressive icon treatment: airy, unboxed leading icon.
                Box(
                    modifier = Modifier.size(28.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = leadingIcon,
                        contentDescription = null,
                        tint = resolvedIconTint,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = when {
                        titleColor != Color.Unspecified -> titleColor
                        active -> cs.onSecondaryContainer
                        else -> cs.onSurface
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (active) cs.onSecondaryContainer.copy(alpha = 0.85f) else cs.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            trailingContent?.invoke()
        }
    }
}

@Composable
internal fun SettingsSwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium),
                color = cs.onSurface,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                )
            }
        }
        M3ExpressiveSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
        )
    }
}

@Composable
internal fun SettingsToggleTile(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    shape: Shape = nbGroupedTileShape(0, 1),
    leadingIcon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val cs = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .nbCardSurface(shape = shape)
            .clip(shape)
            .noGrayClick(enabled = enabled) { onCheckedChange(!checked) },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = cs.onSurfaceVariant,
                    modifier = Modifier.size(22.dp),
                )
            }
            SettingsSwitchRow(
                title = title,
                subtitle = subtitle,
                checked = checked,
                onCheckedChange = onCheckedChange,
                enabled = enabled,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
internal fun SettingsRadioTile(
    title: String,
    subtitle: String? = null,
    selected: Boolean,
    onClick: () -> Unit,
    shape: Shape = nbGroupedTileShape(0, 1),
    leadingContent: (@Composable () -> Unit)? = null,
) {
    SettingsGroupedTile(
        title = title,
        subtitle = subtitle,
        leadingContent = leadingContent,
        shape = shape,
        active = selected,
        trailingContent = {
            RadioButton(selected = selected, onClick = null)
        },
        onClick = onClick,
    )
}

@Composable
internal fun SettingsStatusBanner(
    message: String,
    isError: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val bg = if (isError) cs.errorContainer else cs.primaryContainer
    val fg = if (isError) cs.onErrorContainer else cs.onPrimaryContainer
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .nbCardSurface(shape = shape, containerColor = bg)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = if (isError) Icons.Outlined.ErrorOutline else Icons.Outlined.CheckCircle,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = fg,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
internal fun SettingsSheetHeader(
    title: String,
    onClose: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge.copy(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
            color = cs.onSurface,
            modifier = Modifier.weight(1f),
        )
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(cs.surfaceContainerHighest)
                .noGrayClick(onClick = onClose),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = "Đóng",
                tint = cs.onSurface,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

internal fun formatByteSize(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.getDefault(), "%.0f KB", kb.coerceAtLeast(1.0))
    val mb = kb / 1024.0
    if (mb < 1024.0) return String.format(Locale.getDefault(), "%.1f MB", mb)
    val gb = mb / 1024.0
    return String.format(Locale.getDefault(), "%.2f GB", gb)
}

internal fun formatRelativeTime(timestamp: Long): String {
    if (timestamp <= 0L) return "Chưa đồng bộ"
    val diffMin = ((System.currentTimeMillis() - timestamp) / 60_000L).coerceAtLeast(0L)
    if (diffMin < 1L) return "Vừa xong"
    if (diffMin < 60L) return "$diffMin phút trước"
    val diffHours = diffMin / 60L
    if (diffHours < 24L) return "$diffHours giờ trước"
    return SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date(timestamp))
}

/** Left-edge back gesture; a tap, vertical scroll or short/cancelled drag never navigates. */
@Composable
private fun Modifier.settingsBackSwipe(enabled: Boolean, onBack: () -> Unit): Modifier {
    val currentOnBack by rememberUpdatedState(onBack)
    return pointerInput(enabled) {
        if (!enabled) return@pointerInput
        val edgeWidth = 32.dp.toPx()
        val minimumDistance = 72.dp.toPx()
        val maximumDistance = 120.dp.toPx()
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            if (down.position.x > edgeWidth || down.isConsumed) return@awaitEachGesture
            val threshold = (size.width * 0.22f).coerceIn(minimumDistance, maximumDistance)
            var claimed = false
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.changes.size != 1) return@awaitEachGesture
                val change = event.changes.firstOrNull { it.id == down.id }
                    ?: return@awaitEachGesture
                if (change.isConsumed) return@awaitEachGesture
                val delta = change.position - down.position
                if (!claimed) {
                    if (abs(delta.y) > viewConfiguration.touchSlop && abs(delta.y) >= abs(delta.x)) {
                        return@awaitEachGesture
                    }
                    if (delta.x < -viewConfiguration.touchSlop) return@awaitEachGesture
                    claimed = delta.x > viewConfiguration.touchSlop && delta.x > abs(delta.y) * 1.2f
                }
                if (claimed) change.consume()
                if (!change.pressed) {
                    if (claimed && delta.x >= threshold && delta.x > abs(delta.y) * 1.2f) {
                        currentOnBack()
                    }
                    return@awaitEachGesture
                }
            }
        }
    }
}
