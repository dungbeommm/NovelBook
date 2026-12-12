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
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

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
                Card(Modifier.fillMaxWidth()) {
                    Text(
                        text = "Chương 1 · Ánh trăng trên đỉnh núi",
                        style = MiuixTheme.textStyles.headline1,
                    )
                    Text(
                        text = "Gió nhẹ lướt qua thung lũng. Ánh đèn phía xa vẫn sáng.",
                        modifier = Modifier.padding(top = 8.dp),
                        style = MiuixTheme.textStyles.paragraph,
                    )
                }
            }
        }
    }
}
