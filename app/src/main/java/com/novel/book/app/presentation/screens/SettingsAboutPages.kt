package com.novel.book.app.presentation.screens

import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.sp
import com.novel.book.app.presentation.ReaderPageBackdrop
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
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
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun SettingsAboutPage(
    onBack: () -> Unit,
    onOpenUpdate: () -> Unit,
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
                        Icon(ReaderIcons.Back, "Quay lại")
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
                                modifier = Modifier.heroFade(0.05f)
                                    .background(colors.surface.copy(alpha = 0.75f), RoundedCornerShape(14.dp))
                                    .padding(horizontal = 12.dp, vertical = 5.dp),
                                style = MiuixTheme.textStyles.footnote1,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                    InformationCard {
                        AboutRow("Mã nguồn dự án", "GitHub", ReaderIcons.Link) {
                            uri.openUri("https://github.com/dungbeommm/NovelBook")
                        }
                        AboutRow("Kênh cập nhật", null, ReaderIcons.Update, onOpenUpdate)
                        AboutRow("Mã nguồn mở và ghi công", null, ReaderIcons.Info, onOpenCredits)
                    }
                    InformationCard {
                        AboutRow(
                            "Thiết bị và phiên bản",
                            "Android ${Build.VERSION.RELEASE} · ${Build.MODEL}",
                            ReaderIcons.Settings,
                            onOpenEnvironment,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AboutRow(title: String, summary: String?, icon: ImageVector, onClick: () -> Unit) {
    ArrowPreference(
        title = title,
        summary = summary,
        startAction = {
            Icon(icon, null, Modifier.padding(end = 12.dp).size(22.dp), tint = MiuixTheme.colorScheme.primary)
        },
        onClick = onClick,
    )
}

@Composable
internal fun SettingsAboutEnvironmentPage() {
    val version = LocalAppUpdateState.current.versionSummary
    val packageName = LocalContext.current.packageName
    InformationPageList {
        item {
            InformationCard {
                BasicComponent(title = "Phiên bản NovelBook", summary = version)
                BasicComponent(title = "Tên gói", summary = packageName)
                BasicComponent(title = "Thiết bị", summary = "${Build.MANUFACTURER} ${Build.MODEL}")
                BasicComponent(title = "Android", summary = "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
                BasicComponent(title = "Bản dựng hệ thống", summary = Build.DISPLAY)
            }
        }
    }
}

@Composable
internal fun SettingsAboutCreditsPage() {
    val uri = LocalUriHandler.current
    InformationPageList {
        item {
            InformationCard {
                AboutRow("vBook", "Darkrai9x · Định dạng tiện ích và danh mục giọng đọc", ReaderIcons.Link) {
                    uri.openUri("https://github.com/Darkrai9x/vbook-settings")
                }
                AboutRow("Miuix", "Thư viện giao diện Compose Multiplatform", ReaderIcons.Link) {
                    uri.openUri("https://github.com/compose-miuix-ui/miuix")
                }
                AboutRow("Melox", "Inefy-03 và các cộng tác viên · Biểu tượng trình phát", ReaderIcons.Link) {
                    uri.openUri("https://github.com/Inefy-03/Melox")
                }
                AboutRow("KeiHome", "Giao diện và lưu nhật ký · Apache 2.0", ReaderIcons.Link) {
                    uri.openUri("https://github.com/hosizoraru/KeiHome")
                }
                BasicComponent(
                    title = "Các dự án mã nguồn mở",
                    summary = "Jetpack Compose, QuickJS, Piper, ViFast, VieNeu và Korva",
                )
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
internal fun SettingsFeedbackPage(onOpenLogs: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var categoryIndex by rememberSaveable { mutableIntStateOf(0) }
    var description by rememberSaveable { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }

    SettingsStatusToastEffect(message = status, onShown = { status = null })
    InformationPageList {
        item("app_logs") {
            InformationCard {
                AboutRow("Nhật ký ứng dụng", "Chọn thời gian, xem dung lượng và xuất tệp ZIP", ReaderIcons.Info, onOpenLogs)
            }
        }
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
