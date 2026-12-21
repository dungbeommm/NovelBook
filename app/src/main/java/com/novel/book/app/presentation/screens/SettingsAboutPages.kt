package com.novel.book.app.presentation.screens

import android.os.Build
import android.system.Os
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.sp
import com.novel.book.app.presentation.ReaderPageBackdrop
import com.novel.book.app.presentation.ReaderGlassHeaderButton
import com.novel.book.app.presentation.components.ReaderIcons
import com.novel.book.app.presentation.components.abouteffect.BgEffectBackground
import com.novel.book.app.presentation.components.wallpaperSurfaceColor
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.utils.overScrollVertical
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.novel.book.app.presentation.LocalBottomBarInset
import com.novel.book.app.presentation.ReaderDropdownPreference
import com.novel.book.app.presentation.useMiuixGlass
import com.novel.book.app.presentation.components.LocalReaderWallpaper
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.glassPress
import top.yukonga.miuix.kmp.squircle.squircleBorder
import top.yukonga.miuix.kmp.squircle.squircleBackground
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun SettingsAboutPage(
    onBack: () -> Unit,
    onOpenUpdate: () -> Unit,
    onOpenNotices: () -> Unit,
    onOpenCredits: () -> Unit,
    onOpenEnvironment: () -> Unit,
    animateBackground: Boolean,
) {
    val context = LocalContext.current
    val uri = LocalUriHandler.current
    val version = LocalAppUpdateState.current.versionSummary
    val scroll = rememberScrollState()
    var heroHeight by remember { mutableIntStateOf(0) }
    val progress = { if (heroHeight > 0) (scroll.value.toFloat() / heroHeight).coerceIn(0f, 1f) else 0f }
    val showTitle by remember { derivedStateOf { heroHeight > 0 && scroll.value >= heroHeight * 0.45f } }
    val heroCollapsed by remember { derivedStateOf { heroHeight > 0 && scroll.value >= heroHeight } }
    val titleAlpha by animateFloatAsState(if (showTitle) 1f else 0f, tween(200), label = "About title")
    val barAlpha by animateFloatAsState(if (heroCollapsed) 1f else 0f, tween(200), label = "About bar")
    val colors = MiuixTheme.colorScheme
    val heroBrush = Brush.linearGradient(
        if (colors.surface.luminance() < 0.5f) listOf(Color(0xFF85DCEA), Color(0xFFA9A4FF))
        else listOf(Color(0xFF155D7B), Color(0xFF5044A6)),
    )
    fun Modifier.heroFade(start: Float) = graphicsLayer {
        val fraction = ((progress() - start) / 0.28f).coerceIn(0f, 1f)
        alpha = 1f - fraction
        scaleX = 1f - fraction * 0.05f
        scaleY = scaleX
    }
    val bottomInset = LocalBottomBarInset.current
    ReaderPageBackdrop { backdropModifier ->
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            containerColor = wallpaperSurfaceColor(colors.surface),
            topBar = {
                Box(
                    Modifier.fillMaxWidth().drawBehind { drawRect(colors.surface.copy(alpha = barAlpha)) }
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                        .height(56.dp).padding(horizontal = 12.dp),
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterStart)) {
                        Icon(ReaderIcons.ChevronBackward, "Quay lại", Modifier.size(28.dp))
                    }
                    Text(
                        "NovelBook",
                        style = MiuixTheme.textStyles.title3,
                        modifier = Modifier.align(Alignment.Center).graphicsLayer { alpha = titleAlpha },
                    )
                    IconButton(
                        modifier = Modifier.align(Alignment.CenterEnd),
                        onClick = {
                            context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(
                                ClipData.newPlainText("NovelBook", "NovelBook $version\n${context.packageName}"),
                            )
                        },
                    ) {
                        Icon(ReaderIcons.Copy, "Sao chép phiên bản")
                    }
                }
            },
        ) { insets ->
            BoxWithConstraints(Modifier.fillMaxSize().then(backdropModifier), contentAlignment = Alignment.TopCenter) {
                if (LocalReaderWallpaper.current?.background == null) {
                    BgEffectBackground(
                        modifier = Modifier.matchParentSize().graphicsLayer { alpha = 1f - progress() },
                        dynamicBackground = animateBackground,
                        isFullSize = true,
                    ) {}
                }
                val heroSize = (maxHeight * 0.36f).coerceIn(210.dp, 300.dp)
                Column(
                    Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                        .widthIn(max = 600.dp).fillMaxSize()
                        .overScrollVertical()
                        .verticalScroll(scroll, overscrollEffect = null)
                        .padding(
                            start = SettingsOuterPadding,
                            end = SettingsOuterPadding,
                            top = insets.calculateTopPadding(),
                            bottom = bottomInset + 32.dp,
                        ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        Modifier.fillMaxWidth().height(heroSize).onSizeChanged { heroHeight = it.height },
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SelectedLauncherAppIcon(Modifier.size(96.dp).heroFade(0.32f))
                            Text(
                                "NovelBook",
                                modifier = Modifier.heroFade(0.18f),
                                style = MiuixTheme.textStyles.title1.copy(brush = heroBrush, fontSize = 36.sp),
                            )
                            Text(
                                version,
                                modifier = Modifier.heroFade(0.05f).padding(horizontal = 12.dp),
                                color = colors.onSurfaceSecondary,
                                style = MiuixTheme.textStyles.footnote1,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                    InformationCard {
                        AboutRow("Mã nguồn dự án", ReaderIcons.Link, AboutIconColor.Indigo, trailing = "GitHub", external = true) {
                            uri.openUri("https://github.com/dungbeommm/NovelBook")
                        }
                        AboutDivider(60.dp)
                        AboutRow("Kênh cập nhật", ReaderIcons.Share, AboutIconColor.Blue, onClick = onOpenUpdate)
                        AboutDivider(60.dp)
                        AboutRow("Thông báo mã nguồn mở", ReaderIcons.Log, AboutIconColor.Teal, onClick = onOpenNotices)
                        AboutDivider(60.dp)
                        AboutRow("Ghi công", ReaderIcons.Info, AboutIconColor.Pink, onClick = onOpenCredits)
                    }
                    InformationCard {
                        AboutRow(
                            "Thiết bị và phiên bản",
                            ReaderIcons.Device,
                            AboutIconColor.Purple,
                            summary = "${Build.VERSION.INCREMENTAL.substringBeforeLast('.', Build.VERSION.INCREMENTAL)} · Android ${Build.VERSION.RELEASE}",
                            onClick = onOpenEnvironment,
                        )
                    }
                }
            }
        }
    }
}

// Light and dark badge colors from KeiHome's Apache-licensed Os4BadgePalette.
private enum class AboutIconColor(val light: Color, val dark: Color) {
    Indigo(Color(0xFF374EC2), Color(0xFF88A2FF)),
    Blue(Color(0xFF0D5BD9), Color(0xFF56A8FF)),
    Teal(Color(0xFF0B6B65), Color(0xFF42D4CA)),
    Pink(Color(0xFFB81D52), Color(0xFFF3749E)),
    Purple(Color(0xFF5B38C8), Color(0xFFA68BFF)),
}

@Composable
private fun AboutRow(
    title: String,
    icon: ImageVector,
    accent: AboutIconColor,
    summary: String? = null,
    trailing: String? = null,
    external: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    val dark = colors.surface.luminance() < 0.5f
    val tint = if (dark) accent.dark else accent.light
    val press = remember { MutableInteractionSource() }
    BasicComponent(
        title = title,
        role = Role.Button,
        interactionSource = press,
        modifier = Modifier.glassPress(press, enabled = useMiuixGlass()),
        summary = summary,
        insideMargin = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        startAction = {
            Box(
                Modifier.padding(end = 8.dp).size(32.dp)
                    .squircleBackground(tint.copy(alpha = if (dark) 0.18f else 0.11f), 9.dp)
                    .squircleBorder(0.5.dp, tint.copy(alpha = if (dark) 0.14f else 0.20f), 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, null, Modifier.size(17.dp), tint = tint)
            }
        },
        endActions = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (trailing != null) {
                    Text(trailing, style = MiuixTheme.textStyles.footnote1, color = colors.onSurfaceSecondary)
                }
                Icon(
                    if (external) ReaderIcons.OpenWithOtherApp else ReaderIcons.ChevronForward,
                    null,
                    Modifier.size(16.dp),
                    tint = colors.onSurfaceVariantActions,
                )
            }
        },
        onClick = onClick,
    )
}

@Composable
private fun AboutDivider(start: Dp = 16.dp) {
    HorizontalDivider(Modifier.padding(start = start, end = 16.dp))
}

private data class AboutDeviceInfo(
    val device: String,
    val deviceId: String,
    val system: String,
    val android: String,
    val securityPatch: String,
    val kernel: String,
    val build: String,
)

private fun readAboutDeviceInfo() = AboutDeviceInfo(
    device = listOf(Build.MANUFACTURER, Build.MODEL).filter(String::isNotBlank).distinct().joinToString(" "),
    deviceId = listOf(Build.DEVICE, Build.MODEL).filter(String::isNotBlank).distinct().joinToString(" · "),
    system = Build.VERSION.INCREMENTAL,
    android = "Android ${Build.VERSION.RELEASE} · API ${Build.VERSION.SDK_INT}",
    securityPatch = Build.VERSION.SECURITY_PATCH,
    kernel = runCatching { Os.uname().release.substringBefore('-') }.getOrDefault(""),
    build = Build.DISPLAY,
)

@Composable
internal fun SettingsAboutEnvironmentScreen(onBack: () -> Unit, navigationEnabled: Boolean) {
    val version = LocalAppUpdateState.current.versionSummary
    val context = LocalContext.current
    var device by remember { mutableStateOf(readAboutDeviceInfo()) }
    SettingsPageFrame(
        title = "Thiết bị và phiên bản",
        onBack = onBack,
        navigationEnabled = navigationEnabled,
        expandable = true,
        actions = {
            ReaderGlassHeaderButton(onClick = { device = readAboutDeviceInfo() }) {
                Icon(ReaderIcons.Refresh, "Làm mới thông tin")
            }
            ReaderGlassHeaderButton(onClick = {
                val report = listOf(
                    "NovelBook $version", context.packageName,
                    "Thiết bị: ${device.device} (${device.deviceId})",
                    "Hệ thống: ${device.system} · ${device.android}",
                    "Bản vá bảo mật: ${device.securityPatch}",
                    "Kernel: ${device.kernel}", "Bản dựng: ${device.build}",
                ).joinToString("\n")
                context.getSystemService(ClipboardManager::class.java)
                    ?.setPrimaryClip(ClipData.newPlainText("NovelBook", report))
            }) {
                Icon(ReaderIcons.Copy, "Sao chép thông tin thiết bị")
            }
        },
    ) { modifier ->
        InformationPageList(modifier) {
            item("device") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    AboutSectionTitle("Thiết bị & hệ thống")
                    Card(Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                        EnvironmentRow("Thiết bị", device.device, device.deviceId)
                        AboutDivider()
                        EnvironmentRow("Phiên bản hệ thống", device.system, device.android)
                        if (device.securityPatch.isNotBlank()) {
                            AboutDivider()
                            EnvironmentRow("Bản vá bảo mật", device.securityPatch)
                        }
                        if (device.kernel.isNotBlank()) {
                            AboutDivider()
                            EnvironmentRow("Kernel", device.kernel)
                        }
                        AboutDivider()
                        EnvironmentRow("Bản dựng Android", device.build)
                    }
                }
            }
            item("application") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    AboutSectionTitle("Ứng dụng NovelBook")
                    Card(Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                        EnvironmentRow("Phiên bản", version, stacked = true)
                        AboutDivider()
                        EnvironmentRow("Tên gói", context.packageName, stacked = true)
                    }
                }
            }
        }
    }
}

@Composable
private fun AboutSectionTitle(title: String) {
    SmallTitle(text = title, insideMargin = PaddingValues(horizontal = 27.dp, vertical = 6.dp))
}

@Composable
private fun EnvironmentRow(title: String, value: String, detail: String? = null, stacked: Boolean = false) {
    val colors = MiuixTheme.colorScheme
    if (stacked || LocalDensity.current.fontScale >= 1.3f || LocalConfiguration.current.screenWidthDp < 350) {
        BasicComponent(title = title, summary = listOfNotNull(value, detail).joinToString("\n"))
    } else {
        BasicComponent(
            title = title,
            endActions = {
                Column(
                    modifier = Modifier.widthIn(max = 180.dp),
                    horizontalAlignment = Alignment.End,
                ) {
                    Text(
                        value,
                        style = MiuixTheme.textStyles.body2.copy(fontFeatureSettings = "tnum"),
                        color = colors.onSurfaceSecondary,
                        textAlign = TextAlign.End,
                    )
                    if (detail != null) {
                        Text(
                            detail,
                            style = MiuixTheme.textStyles.footnote2,
                            color = colors.onSurfaceVariantSummary,
                            textAlign = TextAlign.End,
                        )
                    }
                }
            },
        )
    }
}

@Composable
internal fun SettingsAboutNoticesPage() {
    val uri = LocalUriHandler.current
    InformationPageList {
        item("libraries") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                AboutSectionTitle("Thư viện và mã nguồn")
                Card(Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                    AboutRow("Miuix", ReaderIcons.Log, AboutIconColor.Teal, summary = "Thư viện giao diện Compose Multiplatform", external = true) {
                        uri.openUri("https://github.com/compose-miuix-ui/miuix")
                    }
                    AboutDivider(60.dp)
                    AboutRow("KeiHome", ReaderIcons.Log, AboutIconColor.Indigo, summary = "Apache 2.0", external = true) {
                        uri.openUri("https://github.com/hosizoraru/KeiHome")
                    }
                    AboutDivider(60.dp)
                    BasicComponent(
                        title = "Thành phần mã nguồn mở khác",
                        summary = "Jetpack Compose, QuickJS, Piper, ViFast, VieNeu và Korva",
                    )
                }
            }
        }
    }
}

@Composable
internal fun SettingsAboutCreditsPage() {
    val uri = LocalUriHandler.current
    InformationPageList {
        item("credits") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                AboutSectionTitle("Dự án và tác giả")
                Card(Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                    AboutRow("vBook", ReaderIcons.Info, AboutIconColor.Indigo, summary = "Darkrai9x · Định dạng tiện ích và danh mục giọng đọc", external = true) {
                        uri.openUri("https://github.com/Darkrai9x/vbook-settings")
                    }
                    AboutDivider(60.dp)
                    AboutRow("Melox", ReaderIcons.Info, AboutIconColor.Pink, summary = "Inefy-03 và các cộng tác viên · Biểu tượng trình phát", external = true) {
                        uri.openUri("https://github.com/Inefy-03/Melox")
                    }
                    AboutDivider(60.dp)
                    AboutRow("KeiHome", ReaderIcons.Info, AboutIconColor.Purple, summary = "hosizoraru và các cộng tác viên · Tham chiếu giao diện và nhật ký", external = true) {
                        uri.openUri("https://github.com/hosizoraru/KeiHome")
                    }
                }
            }
        }
    }
}

@Composable
internal fun InformationCard(content: @Composable ColumnScope.() -> Unit) {
    if (useMiuixGlass() && LocalReaderWallpaper.current?.background == null) {
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            insideMargin = PaddingValues(0.dp),
            content = content,
        )
    } else {
        SettingsPreferenceGroup(content)
    }
}

private val feedbackCategories = listOf("Giọng đọc", "Tải chương", "Giao diện")

@Composable
internal fun SettingsFeedbackPage() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var categoryIndex by rememberSaveable { mutableIntStateOf(0) }
    var description by rememberSaveable { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }

    SettingsStatusToastEffect(message = status, onShown = { status = null })
    InformationPageList {
        item("feedback_form") {
            SettingsPreferenceGroup {
                ReaderDropdownPreference(
                    title = "Chủ đề",
                    items = feedbackCategories,
                    selectedIndex = categoryIndex,
                    enabled = !saving,
                    onSelectedIndexChange = { categoryIndex = it },
                )
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    TextField(
                        value = description,
                        onValueChange = { description = it },
                        enabled = !saving,
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth(),
                        label = "Mô tả lỗi hoặc góp ý",
                        useLabelAsPlaceholder = true,
                    )
                    Button(
                        onClick = {
                            val content = description.trim()
                            val category = feedbackCategories[categoryIndex]
                            val mail = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:support@novelbook.app")).apply {
                                putExtra(Intent.EXTRA_SUBJECT, "[NovelBook] $category")
                                putExtra(Intent.EXTRA_TEXT, content)
                            }
                            saving = true
                            val openedMail = runCatching { context.startActivity(mail) }.isSuccess
                            scope.launch {
                                val saved = withContext(Dispatchers.IO) {
                                    runCatching {
                                        File(context.filesDir, "feedback_log.txt")
                                            .appendText("[${System.currentTimeMillis()}] [$category] $content\n")
                                    }.isSuccess
                                }
                                if (openedMail || saved) description = ""
                                status = when {
                                    openedMail -> "Đã mở ứng dụng email để gửi phản hồi."
                                    saved -> "Đã lưu phản hồi trên thiết bị."
                                    else -> "Không thể mở email hoặc lưu phản hồi. Nội dung vẫn còn trong biểu mẫu."
                                }
                                saving = false
                            }
                        },
                        enabled = description.isNotBlank() && !saving,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp),
                        colors = ButtonDefaults.buttonColorsPrimary(),
                    ) {
                        Text("Gửi phản hồi")
                    }
                }
            }
        }
    }
}

@Composable
private fun InformationPageList(
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    content: LazyListScope.() -> Unit,
) {
    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = SettingsOuterPadding,
            top = LocalSettingsHeaderInset.current + 4.dp,
            end = SettingsOuterPadding,
            bottom = 28.dp + LocalBottomBarInset.current,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        content = content,
    )
}
