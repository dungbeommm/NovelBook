package com.novel.book.app.presentation.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.novel.book.app.presentation.LocalBottomBarInset
import com.novel.book.app.presentation.PlayerViewModel
import com.novel.book.app.presentation.ReaderDialog
import com.novel.book.app.presentation.ReaderDropdownPreference
import com.novel.book.app.presentation.ReaderForegroundArtwork
import com.novel.book.app.presentation.components.AppLogo
import com.novel.book.app.presentation.components.ReaderDivider
import com.novel.book.app.presentation.components.ReaderIcons
import com.novel.book.app.presentation.resetReadingPreferencesToDefault
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.novel.book.app.presentation.components.readerDestructiveTextButtonColors
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun SettingsAboutPage(vm: PlayerViewModel) {
    val colors = MiuixTheme.colorScheme
    val context = LocalContext.current
    val versionName = remember(context) {
        runCatching {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull()
    }
    var confirmReset by rememberSaveable { mutableStateOf(false) }

    val dark = colors.surface.luminance() < 0.5f
    val background = Brush.linearGradient(
        listOf(aboutPageTopColor(), if (dark) Color(0xFF402929) else Color(0xFFFFE1CC), colors.surface),
    )
    val titleColor = if (dark) Color(0xFFFFC9A6) else Color(0xFF873B1B)
    val logoTint = Color(0xFFFFF2ED)
    val heroSpacing = (LocalConfiguration.current.screenHeightDp * 0.1f).dp.coerceIn(28.dp, 90.dp)
    val panelColors = CardDefaults.defaultColors(
        color = colors.surface.copy(alpha = 0.84f),
        contentColor = colors.onSurface,
    )

    InformationPageList(modifier = Modifier.background(background)) {
        item("about_brand") {
            Column(
                modifier = Modifier.fillMaxWidth().padding(top = heroSpacing, bottom = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Card(
                    modifier = Modifier.size(100.dp),
                    cornerRadius = 28.dp,
                    insideMargin = PaddingValues(0.dp),
                ) {
                    ReaderForegroundArtwork(
                        modifier = Modifier.fillMaxSize(),
                        background = Brush.linearGradient(
                            listOf(Color(0xFFFFC494), Color(0xFFF47B82), Color(0xFFD94087)),
                        ),
                        tint = logoTint,
                    ) { foreground ->
                        AppLogo(foreground.size(68.dp), tint = logoTint)
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    "NovelBook Android",
                    style = MiuixTheme.textStyles.title1,
                    color = titleColor,
                    textAlign = TextAlign.Center,
                )
                if (!versionName.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text("Phiên bản $versionName", style = MiuixTheme.textStyles.body2, color = colors.onSurface)
                }
            }
        }

        item("about_features") {
            Column {
                SettingsSubHeader("Tính năng")
                Card(Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp), colors = panelColors) {
                    AboutInfoRow(ReaderIcons.Earphones, "Nghe truyện bằng AI", "Giọng trực tuyến và ngoại tuyến")
                    AboutInfoRow(ReaderIcons.Read, "Chế độ karaoke", "Cuộn theo câu đang phát và nhớ giọng theo từng truyện")
                    AboutInfoRow(ReaderIcons.Theme, "Tuỳ chỉnh giao diện", "Kiểu Taskbar và Mini Player")
                    AboutInfoRow(ReaderIcons.Backup, "Sao lưu và đồng bộ", "Khôi phục từ JSON hoặc đồng bộ qua Google Drive")
                }
            }
        }

        item("about_credits") {
            Column {
                SettingsSubHeader("Ghi công")
                Card(Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp), colors = panelColors) {
                    AboutInfoRow(
                        ReaderIcons.ThirdPartyAppsData,
                        "vBook · Darkrai9x",
                        "Chuẩn tiện ích mở rộng và danh mục mô hình giọng đọc ngoại tuyến",
                    )
                    AboutInfoRow(
                        ReaderIcons.HtmlViewer,
                        "Thư viện mã nguồn mở",
                        "Piper, ViFast, VieNeu, Korva, QuickJS và Miuix cho Jetpack Compose",
                    )
                }
            }
        }

        item("about_reset") {
            Card(Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp), colors = panelColors) {
                ArrowPreference(
                    title = "Khôi phục giao diện mặc định",
                    summary = "Giao diện, phông chữ và hiệu ứng",
                    onClick = { confirmReset = true },
                )
            }
        }
    }

    ReaderDialog(
        show = confirmReset,
        title = "Khôi phục giao diện mặc định?",
        onDismissRequest = { confirmReset = false },
    ) {
        Text("Giao diện, phông chữ, hiệu ứng và chế độ hiển thị sẽ trở về thiết lập ban đầu.")
        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        ) {
            TextButton(text = "Huỷ", onClick = { confirmReset = false })
            TextButton(
                text = "Khôi phục",
                onClick = {
                    confirmReset = false
                    vm.resetReadingPreferencesToDefault()
                },
                colors = readerDestructiveTextButtonColors(),
            )
        }
    }
}

@Composable
internal fun aboutPageTopColor(): Color =
    if (MiuixTheme.colorScheme.surface.luminance() < 0.5f) Color(0xFF352333) else Color(0xFFFBE4EF)

@Composable
private fun AboutInfoRow(icon: ImageVector, title: String, summary: String) {
    BasicComponent(
        title = title,
        summary = summary,
        startAction = { Icon(icon, null, Modifier.size(22.dp), tint = MiuixTheme.colorScheme.primary) },
    )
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
                ReaderDivider()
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
    content: LazyListScope.() -> Unit,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = SettingsOuterPadding,
            top = LocalSettingsHeaderInset.current + 8.dp,
            end = SettingsOuterPadding,
            bottom = 28.dp + LocalBottomBarInset.current,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        content = content,
    )
}
