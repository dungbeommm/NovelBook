package com.novel.book.app.presentation.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import com.novel.book.app.presentation.LocalBottomBarInset
import com.novel.book.app.presentation.ReaderDropdownPreference
import com.novel.book.app.presentation.ReaderForegroundArtwork
import com.novel.book.app.presentation.useMiuixGlass
import com.novel.book.app.presentation.components.AppLogo
import com.novel.book.app.presentation.components.abouteffect.BgEffectBackground
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun SettingsAboutPage(listState: LazyListState) {
    val context = LocalContext.current
    val versionName = remember(context) {
        @Suppress("DEPRECATION")
        context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
    }
    BgEffectBackground(
        modifier = Modifier.fillMaxSize(),
        dynamicBackground = true,
        isFullSize = true,
        alpha = {
            if (listState.firstVisibleItemIndex > 0) 0f else {
                val heroHeight = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == "about_brand" }?.size
                if (heroHeight == null || heroHeight <= 0) 1f
                else 1f - (listState.firstVisibleItemScrollOffset.toFloat() / heroHeight).coerceIn(0f, 1f)
            }
        },
    ) {
        AboutInformationPage(listState, versionName)
    }
}

@Composable
private fun AboutInformationPage(listState: LazyListState, versionName: String) {
    val uri = LocalUriHandler.current
    InformationPageList(listState = listState) {
        item("about_brand") {
            Column(
                modifier = Modifier.fillMaxWidth().padding(top = 32.dp, bottom = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Card(
                    modifier = Modifier.size(88.dp),
                    cornerRadius = 24.dp,
                    insideMargin = PaddingValues(0.dp),
                ) {
                    val logoTint = Color(0xFFFFF2ED)
                    ReaderForegroundArtwork(
                        modifier = Modifier.fillMaxSize(),
                        background = Brush.linearGradient(
                            listOf(Color(0xFFFFC494), Color(0xFFF47B82), Color(0xFFD94087)),
                        ),
                        tint = logoTint,
                    ) { foreground ->
                        AppLogo(foreground.size(60.dp), tint = logoTint)
                    }
                }
                Text("NovelBook Android", style = MiuixTheme.textStyles.title1, textAlign = TextAlign.Center)
                if (versionName.isNotBlank()) {
                    Text(
                        "Phiên bản $versionName",
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        }
        item("about_source") {
            InformationCard {
                ArrowPreference(
                    title = "Mã nguồn NovelBook",
                    summary = "tuankietcom3130-lgtm/NovelBook",
                    onClick = { uri.openUri("https://github.com/tuankietcom3130-lgtm/NovelBook") },
                )
            }
        }
        item("about_credits") {
            Column {
                SettingsSubHeader("Ghi công")
                InformationCard {
                    ArrowPreference(
                        title = "NovelBook gốc",
                        summary = "dungbeommm",
                        onClick = { uri.openUri("https://github.com/dungbeommm/NovelBook") },
                    )
                    ArrowPreference(
                        title = "vBook",
                        summary = "Darkrai9x · Định dạng tiện ích và danh mục giọng đọc",
                        onClick = { uri.openUri("https://github.com/Darkrai9x/vbook-settings") },
                    )
                    ArrowPreference(
                        title = "Miuix",
                        summary = "Thư viện giao diện Jetpack Compose",
                        onClick = { uri.openUri("https://github.com/miuix-kotlin-multiplatform/miuix") },
                    )
                    ArrowPreference(
                        title = "Melox",
                        summary = "Inefy-03 và các cộng tác viên · Biểu tượng trình phát",
                        onClick = { uri.openUri("https://github.com/Inefy-03/Melox") },
                    )
                    BasicComponent(
                        title = "Các dự án mã nguồn mở",
                        summary = "Jetpack Compose, QuickJS, Piper, ViFast, VieNeu và Korva",
                    )
                }
            }
        }
    }
}

@Composable
internal fun InformationCard(content: @Composable ColumnScope.() -> Unit) {
    if (useMiuixGlass()) {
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
            top = LocalSettingsHeaderInset.current + 8.dp,
            end = SettingsOuterPadding,
            bottom = 28.dp + LocalBottomBarInset.current,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        content = content,
    )
}
