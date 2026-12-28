package com.novel.book.app.presentation.screens

import android.os.Build
import android.system.Os
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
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
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.novel.book.app.presentation.ReaderPageBackdrop
import com.novel.book.app.presentation.ReaderTopAppBar
import com.novel.book.app.presentation.ReaderGlassHeaderButton
import com.novel.book.app.presentation.components.ReaderIcons
import com.novel.book.app.presentation.components.abouteffect.BgEffectBackground
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurBlendMode
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.utils.overScrollVertical
import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.constrainHeight
import com.novel.book.app.presentation.LocalBottomBarInset
import com.novel.book.app.presentation.useMiuixGlass
import com.novel.book.app.presentation.components.LocalReaderWallpaper
import com.novel.book.app.presentation.components.LocalPageWallpaperBackdrop
import com.novel.book.app.presentation.components.ReaderBasicComponent as BasicComponent
import com.novel.book.app.presentation.components.WallpaperCard as Card
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import com.novel.book.app.presentation.components.WallpaperCard as GlassCard
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun SettingsAboutPage(
    onBack: () -> Unit,
    onOpenCredits: () -> Unit,
    onOpenEnvironment: () -> Unit,
    animateBackground: Boolean,
    videoUnlocked: Boolean = false,
    onUnlockVideo: () -> Unit = {},
) {
    val context = LocalContext.current
    val uri = LocalUriHandler.current
    val version = LocalAppUpdateState.current.versionSummary
    val listState = rememberLazyListState()
    val topAppBarScrollBehavior = MiuixScrollBehavior()
    var logoHeight by remember { mutableIntStateOf(0) }
    val colors = MiuixTheme.colorScheme
    val scrollProgress by remember(listState) {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 1f
            else {
                val spacer = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == "about_logo_spacer" }
                if (spacer != null && spacer.size > 0) {
                    (listState.firstVisibleItemScrollOffset.toFloat() / spacer.size).coerceIn(0f, 1f)
                } else 0f
            }
        }
    }
    val showTitle by remember { derivedStateOf { scrollProgress >= 0.45f } }
    val collapsed by remember { derivedStateOf { scrollProgress >= 1f } }
    var logoTaps by remember { mutableIntStateOf(0) }
    val canTapLogo by rememberUpdatedState(!videoUnlocked && scrollProgress <= 0.35f)
    val unlockVideo by rememberUpdatedState(onUnlockVideo)
    val titleAlpha by animateFloatAsState(if (showTitle) 1f else 0f, tween(200), label = "About title")
    val barAlpha by animateFloatAsState(if (collapsed) 1f else 0f, tween(200), label = "About bar")
    val dark = colors.background.luminance() < 0.5f
    val logoBlend = remember(dark) {
        if (dark) listOf(
            BlendColorEntry(Color(0xe6a1a1a1), BlurBlendMode.ColorDodge),
            BlendColorEntry(Color(0x4de6e6e6), BlurBlendMode.LinearLight),
            BlendColorEntry(Color(0xff1af500), BlurBlendMode.Lab),
        ) else listOf(
            BlendColorEntry(Color(0xcc4a4a4a), BlurBlendMode.ColorBurn),
            BlendColorEntry(Color(0xff4f4f4f), BlurBlendMode.LinearLight),
            BlendColorEntry(Color(0xff1af200), BlurBlendMode.Lab),
        )
    }
    // About owns its OS3 background and records it separately from the logo
    // and scrolling controls, following the Miuix sample's layout.
    val shaderSupported = isRuntimeShaderSupported()
    val logoBackdrop = if (shaderSupported) rememberLayerBackdrop() else null
    val bottomInset = LocalBottomBarInset.current
    fun Modifier.heroFade(start: Float) = graphicsLayer {
        val fraction = ((scrollProgress - start) / 0.15f).coerceIn(0f, 1f)
        alpha = 1f - fraction
        scaleX = 1f - fraction * 0.05f
        scaleY = scaleX
    }

    ReaderPageBackdrop { backdropModifier ->
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            containerColor = colors.surface,
            topBar = {
                ReaderTopAppBar(
                    title = "Giới thiệu",
                    expandable = false,
                    color = colors.surface,
                    scrollBehavior = topAppBarScrollBehavior,
                    titleAlpha = { titleAlpha },
                    backgroundAlpha = { barAlpha },
                    contentScrolled = listState.canScrollBackward,
                    navigationIcon = {
                        ReaderGlassHeaderButton(onClick = onBack) {
                            Icon(ReaderIcons.Back, "Quay lại")
                        }
                    },
                    actions = {
                        ReaderGlassHeaderButton(onClick = {
                            context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(
                                ClipData.newPlainText("NovelBook", "NovelBook $version\n${context.packageName}"),
                            )
                        }) {
                            Icon(ReaderIcons.Copy, "Sao chép phiên bản")
                        }
                    },
                )
            },
        ) { insets ->
            BoxWithConstraints(Modifier.fillMaxSize().then(backdropModifier).background(colors.surface), contentAlignment = Alignment.TopCenter) {
                val shortWindow = maxHeight < 420.dp
                val logoTop = insets.calculateTopPadding() + if (shortWindow) 20.dp else 92.dp
                val spacerTail = if (shortWindow) 32.dp else 126.dp
                val density = LocalDensity.current
                BgEffectBackground(
                    modifier = Modifier.fillMaxSize(),
                    bgModifier = if (logoBackdrop != null) Modifier.layerBackdrop(logoBackdrop).background(colors.surface) else Modifier,
                    dynamicBackground = animateBackground && shaderSupported && !collapsed,
                    isOs3Effect = true,
                    isFullSize = true,
                    alpha = { 1f - scrollProgress },
                ) {
                    Box(
                        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        Layout(
                            modifier = Modifier.widthIn(max = 600.dp).fillMaxSize().pointerInput(videoUnlocked, logoTop) {
                                // The logo is drawn below the scroll list. Observe the same
                                // pointer path at the enclosing layout without consuming scrolls.
                                val iconSize = 88.dp.toPx()
                                val iconTop = logoTop.toPx()
                                fun hitsLogo(x: Float, y: Float): Boolean {
                                    val left = (size.width - iconSize) / 2f
                                    return x in left..(left + iconSize) && y in iconTop..(iconTop + iconSize)
                                }
                                if (!videoUnlocked) awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                    if (canTapLogo && hitsLogo(down.position.x, down.position.y)) {
                                        val up = waitForUpOrCancellation(PointerEventPass.Final)
                                        if (up != null && canTapLogo && hitsLogo(up.position.x, up.position.y) &&
                                            (up.position - down.position).getDistance() <= viewConfiguration.touchSlop &&
                                            up.uptimeMillis - down.uptimeMillis < viewConfiguration.longPressTimeoutMillis
                                        ) {
                                            logoTaps++
                                            if (logoTaps == 10) {
                                                logoTaps = 0
                                                unlockVideo()
                                            }
                                        }
                                    }
                                }
                            },
                            content = {
                                Column(
                                    Modifier.fillMaxWidth().padding(top = logoTop),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    SelectedLauncherAppIcon(Modifier.size(88.dp).heroFade(0.35f))
                                    Text(
                                        "NovelBook",
                                        modifier = Modifier.padding(top = 12.dp, bottom = 5.dp)
                                            .heroFade(0.20f)
                                            .then(
                                                if (logoBackdrop != null) Modifier.textureBlur(
                                                    backdrop = logoBackdrop,
                                                    shape = RoundedCornerShape(16.dp),
                                                    blurRadius = 100f,
                                                    noiseCoefficient = BlurDefaults.NoiseCoefficient,
                                                    colors = BlurDefaults.blurColors(blendColors = logoBlend),
                                                    contentBlendMode = BlendMode.DstIn,
                                                ) else Modifier,
                                            ),
                                        color = colors.onBackground,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 35.sp,
                                    )
                                    Text(
                                        version,
                                        modifier = Modifier.fillMaxWidth().heroFade(0.05f).padding(horizontal = 12.dp),
                                        color = colors.onSurfaceVariantSummary,
                                        fontSize = 14.sp,
                                        textAlign = TextAlign.Center,
                                    )
                                }

                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier.fillMaxSize()
                                        .overScrollVertical()
                                        .nestedScroll(topAppBarScrollBehavior.nestedScrollConnection),
                                    overscrollEffect = null,
                                    contentPadding = PaddingValues(
                                        top = insets.calculateTopPadding(),
                                        start = SettingsOuterPadding,
                                        end = SettingsOuterPadding,
                                    ),
                                ) {
                                    item(key = "about_logo_spacer") {
                                        val spacerHeight = with(density) {
                                            (logoHeight - insets.calculateTopPadding().roundToPx() + spacerTail.roundToPx())
                                                .coerceAtLeast(0).toDp()
                                        }
                                        Spacer(Modifier.fillMaxWidth().height(spacerHeight))
                                    }
                                    item(key = "about_content") {
                                        CompositionLocalProvider(LocalPageWallpaperBackdrop provides (logoBackdrop ?: LocalPageWallpaperBackdrop.current)) {
                                            Box {
                                                Spacer(Modifier.fillParentMaxHeight())
                                                Column(
                                                    Modifier.fillMaxWidth().padding(bottom = bottomInset + 32.dp),
                                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                                ) {
                                                    InformationCard {
                                                        AboutRow("Mã nguồn dự án", ReaderIcons.Link, AboutIconColor.Indigo, trailing = "GitHub", external = true) {
                                                            uri.openUri("https://github.com/dungbeommm/NovelBook")
                                                        }
                                                        AboutDivider(60.dp)
                                                        AboutRow("Kênh cập nhật", ReaderIcons.Share, AboutIconColor.Blue, trailing = "Telegram", external = true) {
                                                            uri.openUri("https://t.me/novelbook_app")
                                                        }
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
                            },
                        ) { measurables, constraints ->
                            val relaxed = constraints.copy(minWidth = 0, minHeight = 0)
                            val logo = measurables[0].measure(relaxed)
                            if (logoHeight != logo.height) logoHeight = logo.height
                            val list = measurables[1].measure(relaxed)
                            layout(
                                constraints.constrainWidth(maxOf(logo.width, list.width)),
                                constraints.constrainHeight(maxOf(logo.height, list.height)),
                            ) {
                                logo.placeRelative(0, 0)
                                list.placeRelative(0, 0)
                            }
                        }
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
    BasicComponent(
        title = title,
        role = Role.Button,
        summary = summary,
        insideMargin = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        startAction = { SettingsIconBadge(icon, accent.light, accent.dark) },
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
    SettingsGlassDivider(Modifier.padding(start = start, end = 16.dp))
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

private data class ProjectCredit(val name: String, val summary: String, val url: String)

private val projectCredits = listOf(
    "Dự án và tác giả" to listOf(
        ProjectCredit("NovelBook", "dungbeommm · Ứng dụng gốc", "https://github.com/dungbeommm/NovelBook"),
        ProjectCredit("vBook", "Darkrai9x · Định dạng tiện ích và danh mục giọng đọc", "https://github.com/Darkrai9x/vbook-settings"),
        ProjectCredit("Miuix", "compose-miuix-ui · Component giao diện, biểu tượng và hiệu ứng nền Giới thiệu", "https://github.com/compose-miuix-ui/miuix"),
        ProjectCredit("Melox", "Inefy-03 và các cộng tác viên · Biểu tượng trình phát, Dynamic Flow và hiệu ứng làm mờ", "https://github.com/Inefy-03/Melox"),
        ProjectCredit("KeiHome", "hosizoraru và các cộng tác viên · Giao diện, phản hồi nhấn và lưu nhật ký", "https://github.com/hosizoraru/KeiHome"),
        ProjectCredit("Android Liquid Glass", "Kyant · Bộ render Liquid Glass và khúc xạ Backdrop 2.0.2", "https://github.com/Kyant0/AndroidLiquidGlass"),
    ),
    "Bộ máy giọng đọc" to listOf(
        ProjectCredit("Piper", "Bộ máy giọng đọc ngoại tuyến", "https://github.com/OHF-Voice/piper1-gpl"),
        ProjectCredit("ViFastTTS", "vifast-oss · Giọng đọc tiếng Việt", "https://github.com/vifast-oss/ViFastTts"),
        ProjectCredit("VieNeu-TTS và VieNeu Nano", "pnnbao97 và các cộng tác viên · Giọng đọc tiếng Việt", "https://github.com/pnnbao97/VieNeu-TTS"),
        ProjectCredit("Supertonic", "Supertone · Bộ máy giọng đọc trên thiết bị", "https://github.com/supertone-oss-archive/supertonic"),
        ProjectCredit("KorvaTTS", "Dogen · Giọng đọc tiếng Việt trên thiết bị", "https://github.com/dogenthq/KorvaTTS"),
    ),
    "Thư viện" to listOf(
        ProjectCredit("Jetpack Compose và AndroidX", "Nền tảng giao diện, lưu trữ, điều hướng và tích hợp Android", "https://developer.android.com/jetpack/androidx"),
        ProjectCredit("QuickJS", "Fabrice Bellard và Charlie Gordon · Bộ máy JavaScript", "https://bellard.org/quickjs/"),
        ProjectCredit("quickjs-kt", "dokar3 · Tích hợp QuickJS với Kotlin", "https://github.com/dokar3/quickjs-kt"),
        ProjectCredit("Kotlin Coroutines", "JetBrains · Xử lý bất đồng bộ", "https://github.com/Kotlin/kotlinx.coroutines"),
        ProjectCredit("Kotlin Serialization", "JetBrains · Đọc và ghi dữ liệu", "https://github.com/Kotlin/kotlinx.serialization"),
        ProjectCredit("OkHttp", "Square · Kết nối HTTP và DNS qua HTTPS", "https://github.com/square/okhttp"),
        ProjectCredit("Cronet", "Chromium · Kết nối mạng", "https://developer.android.com/develop/connectivity/cronet"),
        ProjectCredit("jsoup", "Jonathan Hedley và các cộng tác viên · Phân tích HTML", "https://jsoup.org/"),
        ProjectCredit("Coil", "Thư viện tải ảnh", "https://github.com/coil-kt/coil"),
        ProjectCredit("Dexmaker", "LinkedIn và các cộng tác viên · Tạo mã DEX cho Android", "https://github.com/linkedin/dexmaker"),
        ProjectCredit("MNN", "Alibaba · Thư viện chạy mô hình trên thiết bị", "https://github.com/alibaba/MNN"),
        ProjectCredit("ncnn", "Tencent · Thư viện suy luận mạng nơ-ron", "https://github.com/Tencent/ncnn"),
        ProjectCredit("Google Identity và Google Play services", "Đăng nhập Google và tích hợp Google Drive", "https://developers.google.com/identity"),
    ),
    "Phông chữ" to listOf(
        ProjectCredit("Be Vietnam Pro", "Phông chữ tiếng Việt đi kèm ứng dụng", "https://github.com/bettergui/BeVietnamPro"),
        ProjectCredit("Source Serif 4", "Adobe · Phông chữ đi kèm ứng dụng", "https://github.com/adobe-fonts/source-serif"),
    ),
)

@Composable
internal fun SettingsAboutCreditsPage() {
    val uri = LocalUriHandler.current
    val accents = AboutIconColor.entries
    InformationPageList {
        projectCredits.forEach { (section, credits) ->
            item(section) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    AboutSectionTitle(section)
                    Card(Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                        credits.forEachIndexed { index, credit ->
                            if (index > 0) AboutDivider(60.dp)
                            AboutRow(
                                credit.name, ReaderIcons.Info, accents[index % accents.size],
                                summary = credit.summary, external = true,
                            ) { uri.openUri(credit.url) }
                        }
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
