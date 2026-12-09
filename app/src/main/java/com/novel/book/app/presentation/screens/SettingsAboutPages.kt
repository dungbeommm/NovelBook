package com.novel.book.app.presentation.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.ui.graphics.vector.ImageVector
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

    InformationPageList {
        item("about_brand") {
            Card(
                modifier = Modifier.fillMaxWidth(),
                insideMargin = PaddingValues(0.dp),
                colors = CardDefaults.defaultColors(
                    color = colors.primaryContainer,
                    contentColor = colors.onPrimaryContainer,
                ),
            ) {
                ReaderForegroundArtwork(
                    modifier = Modifier.fillMaxWidth().height(132.dp),
                    background = Brush.linearGradient(
                        listOf(colors.secondaryContainer, colors.primaryContainer, colors.surface),
                    ),
                    tint = colors.onPrimaryContainer,
                ) { foreground ->
                    AppLogo(foreground.size(98.dp), tint = colors.onPrimaryContainer)
                }
                Column(
                    modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        "NovelBook Android",
                        style = MiuixTheme.textStyles.title2,
                        color = colors.onPrimaryContainer,
                        textAlign = TextAlign.Center,
                    )
                    if (!versionName.isNullOrBlank()) {
                        Text("Phiên bản $versionName", style = MiuixTheme.textStyles.body2, color = colors.onPrimaryContainer)
                    }
                }
            }
        }

        item("about_features") {
            Column {
                SettingsSubHeader("Tính năng")
                SettingsPreferenceGroup {
                    AboutInfoRow(ReaderIcons.Earphones, "Nghe truyện bằng AI", "Giọng trực tuyến và ngoại tuyến")
                    ReaderDivider()
                    AboutInfoRow(ReaderIcons.Read, "Chế độ karaoke", "Cuộn theo câu đang phát và nhớ giọng theo từng truyện")
                    ReaderDivider()
                    AboutInfoRow(ReaderIcons.Theme, "Tuỳ chỉnh giao diện", "Kiểu Taskbar và Mini Player")
                    ReaderDivider()
                    AboutInfoRow(ReaderIcons.Backup, "Sao lưu và đồng bộ", "Khôi phục từ JSON hoặc đồng bộ qua Google Drive")
                }
            }
        }

        item("about_credits") {
            Column {
                SettingsSubHeader("Ghi công")
                SettingsPreferenceGroup {
                    AboutInfoRow(
                        ReaderIcons.ThirdPartyAppsData,
                        "vBook · Darkrai9x",
                        "Chuẩn tiện ích mở rộng và danh mục mô hình giọng đọc ngoại tuyến",
                    )
                    ReaderDivider()
                    AboutInfoRow(
                        ReaderIcons.HtmlViewer,
                        "Thư viện mã nguồn mở",
                        "Piper, ViFast, VieNeu, Korva, QuickJS và Miuix cho Jetpack Compose",
                    )
                }
            }
        }

        item("about_reset") {
            SettingsPreferenceGroup {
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
                colors = ButtonDefaults.textButtonColors(color = colors.error, textColor = colors.onError),
            )
        }
    }
}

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
private fun InformationPageList(content: LazyListScope.() -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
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
