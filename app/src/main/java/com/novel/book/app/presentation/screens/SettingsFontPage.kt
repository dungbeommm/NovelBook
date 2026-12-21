package com.novel.book.app.presentation.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.novel.book.app.presentation.LocalBottomBarInset
import com.novel.book.app.presentation.ReaderDropdownPreference
import com.novel.book.app.presentation.theme.collectFontSettings
import com.novel.book.app.presentation.theme.rememberAppFontStore
import java.io.IOException
import kotlinx.coroutines.launch
import com.novel.book.app.presentation.components.WallpaperCard as Card
import top.yukonga.miuix.kmp.basic.Text
import com.novel.book.app.presentation.components.ReaderArrowPreference as ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

private const val VN_SAMPLE = "Buổi sớm, Quỳnh xách giỏ qua chợ, ghé mua mấy quả ổi, dùng bữa rồi kể chuyện cũ."
private const val VN_ALPHABET =
    "a A · ă Ă · â Â · b B · c C · d D · đ Đ · e E · ê Ê · g G · h H · i I · k K · l L · m M · " +
        "n N · o O · ô Ô · ơ Ơ · p P · q Q · r R · s S · t T · u U · ư Ư · v V · x X · y Y"

private val VN_VOWEL_FORMS = """
    a A · à À · á Á · ả Ả · ã Ã · ạ Ạ
    ă Ă · ằ Ằ · ắ Ắ · ẳ Ẳ · ẵ Ẵ · ặ Ặ
    â Â · ầ Ầ · ấ Ấ · ẩ Ẩ · ẫ Ẫ · ậ Ậ
    e E · è È · é É · ẻ Ẻ · ẽ Ẽ · ẹ Ẹ
    ê Ê · ề Ề · ế Ế · ể Ể · ễ Ễ · ệ Ệ
    i I · ì Ì · í Í · ỉ Ỉ · ĩ Ĩ · ị Ị
    o O · ò Ò · ó Ó · ỏ Ỏ · õ Õ · ọ Ọ
    ô Ô · ồ Ồ · ố Ố · ổ Ổ · ỗ Ỗ · ộ Ộ
    ơ Ơ · ờ Ờ · ớ Ớ · ở Ở · ỡ Ỡ · ợ Ợ
    u U · ù Ù · ú Ú · ủ Ủ · ũ Ũ · ụ Ụ
    ư Ư · ừ Ừ · ứ Ứ · ử Ử · ữ Ữ · ự Ự
    y Y · ỳ Ỳ · ý Ý · ỷ Ỷ · ỹ Ỹ · ỵ Ỵ
""".trimIndent()

@Composable
internal fun SettingsFontPage() {
    val store = rememberAppFontStore()
    val settings by store.collectFontSettings()
    val scope = rememberCoroutineScope()
    var importing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            importing = true
            error = null
            scope.launch {
                try {
                    store.importFont(uri)
                } catch (failure: IllegalArgumentException) {
                    error = failure.message ?: "Không nhập được phông chữ."
                } catch (_: IOException) {
                    error = "Không đọc hoặc lưu được tệp phông chữ."
                } catch (_: SecurityException) {
                    error = "Không có quyền đọc tệp phông chữ."
                } finally {
                    importing = false
                }
            }
        }
    }

    val choices = settings.choices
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
        item {
            Card(Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                Column {
                    ReaderDropdownPreference(
                        title = "Phông chữ ứng dụng",
                        items = choices.map { it.label },
                        selectedIndex = choices.indexOf(settings.selection).coerceAtLeast(0),
                        enabled = !importing,
                        onSelectedIndexChange = { index ->
                            scope.launch {
                                try {
                                    store.select(choices[index])
                                    error = null
                                } catch (_: IOException) {
                                    error = "Không lưu được phông chữ đã chọn."
                                }
                            }
                        },
                    )
                    ArrowPreference(
                        title = "Nhập phông chữ",
                        summary = if (importing) "Đang nhập…" else "Tệp TTF hoặc OTF",
                        enabled = !importing,
                        onClick = { picker.launch(arrayOf("*/*")) },
                    )
                    error?.let {
                        Text(
                            text = it,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            color = MiuixTheme.colorScheme.onSurface,
                            style = MiuixTheme.textStyles.footnote1,
                        )
                    }
                }
            }
        }
        item {
            Column {
                SettingsSubHeader("Xem trước")
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(VN_SAMPLE, style = MiuixTheme.textStyles.paragraph)
                    Text(VN_ALPHABET, style = MiuixTheme.textStyles.paragraph)
                    Text(VN_VOWEL_FORMS, style = MiuixTheme.textStyles.paragraph)
                }
            }
        }
    }
}
