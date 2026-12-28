package com.novel.book.app.presentation.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.style.TextOverflow
import com.novel.book.app.presentation.ReaderOverflowMenu
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.novel.book.app.model.ComicScreenOrientation
import com.novel.book.app.presentation.PlayerViewModel
import com.novel.book.app.presentation.ReaderDropdownPreference
import com.novel.book.app.presentation.TextReaderSettings
import com.novel.book.app.presentation.UiState
import com.novel.book.app.presentation.screens.ReaderDockButton
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.roundToInt

internal const val TEXT_READER_TYPE = "text_reader_type"
internal const val TEXT_READER_THEME = "text_reader_theme"
internal const val TEXT_READER_MARKS = "text_reader_marks"

@Composable
internal fun TextBookmarks(vm: PlayerViewModel, ui: UiState) {
    val marks = remember(ui.readerBookmarks, ui.activeStory?.id) {
        ui.readerBookmarks.filter { it.storyId == ui.activeStory?.id }
    }
    LazyColumn(
        modifier = Modifier.fillMaxWidth().navigationBarsPadding().heightIn(max = 500.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
    ) {
        if (ui.textChapter != null) item(key = "add") {
            ReaderTextButton(
                text = "Đánh dấu vị trí này", modifier = Modifier.fillMaxWidth(),
                colors = readerModalTextButtonColors(GlassDialogButtonRole.Primary),
                onClick = { vm.bookmarkReadingPosition(); vm.closeSheet() },
            )
        }
        if (marks.isEmpty()) item(key = "empty") {
            Text("Chưa có dấu trang cho truyện này", modifier = Modifier.padding(12.dp),
                color = MiuixTheme.colorScheme.onSurfaceSecondary, style = MiuixTheme.textStyles.body2)
        }
        items(marks, key = { "${it.url}#${it.offset}" }) { mark ->
            PlayerSheetCard(modifier = Modifier.fillMaxWidth()) {
                ReaderBasicComponent(
                    title = mark.title.ifBlank { "Chương ${mark.chapter}" },
                    summary = mark.excerpt,
                    onClickLabel = "Đọc từ dấu trang",
                    onClick = { vm.closeSheet(); vm.openTextBookmark(mark) },
                    endActions = {
                        ReaderDockButton(ReaderIcons.Delete, "Xóa dấu trang", { vm.deleteTextBookmark(mark) }, Modifier)
                    },
                )
            }
        }
    }
}

@Composable
internal fun TextReaderOptions(vm: PlayerViewModel, prefs: TextReaderSettings, theme: Boolean) {
    val save = vm::setTextSettings
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(vm::setTextPhoto) }
    PlayerSheetColumn {
        if (theme) {
            SmallTitle(text = "Trang sách")
            ReaderDenseInnerCard(Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                ReadingPaperPreference(prefs.theme) {
                    if (it == PHOTO_PAPER && prefs.photo.isEmpty()) picker.launch(arrayOf("image/*"))
                    else save(prefs.copy(theme = it))
                }
                ReaderArrowPreference(title = "Chọn ảnh nền", onClick = { picker.launch(arrayOf("image/*")) })
            }
            SmallTitle(text = "Hiển thị và màn hình")
            PlayerSheetCard {
                SwitchPreference(title = "Ẩn thanh trạng thái", checked = prefs.hideStatusBar,
                    onCheckedChange = { save(prefs.copy(hideStatusBar = it)) })
                SwitchPreference(title = "Độ sáng tự động theo hệ thống", checked = prefs.brightness < 0,
                    onCheckedChange = { save(prefs.copy(brightness = if (it) -1 else 70)) })
                if (prefs.brightness >= 0) NumberSetting("Độ sáng", prefs.brightness, 5..100, 70, "%") {
                    save(prefs.copy(brightness = it))
                }
                SwitchPreference(title = "Hiển thị tiến độ và giờ", checked = prefs.showProgress,
                    onCheckedChange = { save(prefs.copy(showProgress = it)) })
                SwitchPreference(title = "Luôn bật màn hình khi đọc", checked = prefs.keepScreenOn,
                    onCheckedChange = { save(prefs.copy(keepScreenOn = it)) })
            }
            PlayerSheetCard {
                ReaderDropdownPreference("Hướng màn hình", ComicScreenOrientation.entries.map { it.label },
                    prefs.orientation, { save(prefs.copy(orientation = it)) })
            }
        } else {
            SmallTitle(text = "Chế độ đọc")
            PlayerSheetCard {
                ReaderDropdownPreference("Cách đọc", listOf("Cuộn dọc", "Lật ngang"), if (prefs.paged) 1 else 0,
                    { save(prefs.copy(paged = it == 1)) })
                SwitchPreference(title = "Tự chuyển chương", checked = prefs.autoNext,
                    onCheckedChange = { save(prefs.copy(autoNext = it)) })
                if (!prefs.paged) NumberSetting("Tốc độ cuộn", prefs.speed, 5..110, 32, "dp/s") {
                    save(prefs.copy(speed = it))
                }
            }
            SmallTitle(text = "Phông chữ")
            ReaderDenseInnerCard(Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                ReaderDropdownPreference("Phông chữ", listOf("Không chân", "Có chân", "Đơn cách", "Theo ứng dụng"),
                    prefs.font, { save(prefs.copy(font = it)) })
                SwitchPreference(title = "Chữ đậm", checked = prefs.bold, onCheckedChange = { save(prefs.copy(bold = it)) })
                SwitchPreference(title = "Căn đều hai bên", checked = prefs.justify,
                    onCheckedChange = { save(prefs.copy(justify = it)) })
                NumberSetting("Cỡ chữ", prefs.size, 12..40, 20, "sp") { save(prefs.copy(size = it)) }
            }
            SmallTitle(text = "Bố cục")
            PlayerSheetCard {
                NumberSetting("Chiều cao dòng", prefs.lineHeight, 110..220, 155, "%") { save(prefs.copy(lineHeight = it)) }
                NumberSetting("Khoảng cách đoạn", prefs.spacing, 0..36, 12, "dp") { save(prefs.copy(spacing = it)) }
                NumberSetting("Lề hai bên", prefs.margin, 6..48, 20, "dp") { save(prefs.copy(margin = it)) }
            }
        }
    }
}

@Composable
private fun ReadingPaperPreference(selected: Int, onSelect: (Int) -> Unit) {
    var show by remember { mutableStateOf(false) }
    val selectedLabel = readingPapers.getOrElse(selected) { readingPapers[1] }.label
    fun leaf(index: Int) = ReaderMenuAction(
        title = readingPapers[index].label,
        selected = selected == index,
        onClick = { onSelect(index) },
    )
    val groups = listOf(
        ReaderMenuAction("Màu trơn", children = (0 until PHOTO_PAPER).map(::leaf)),
        ReaderMenuAction("Giả giấy", children = readingPapers.indices.drop(PHOTO_PAPER + 1).map(::leaf)),
        leaf(PHOTO_PAPER),
    )
    ReaderBasicComponent(
        title = "Nền đọc",
        holdDownState = show,
        onClick = { show = !show },
        endActions = {
            Text(
                text = selectedLabel,
                modifier = Modifier.padding(end = 8.dp),
                color = MiuixTheme.colorScheme.onSurfaceVariantActions,
                style = MiuixTheme.textStyles.body2,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            ReaderOverflowMenu(
                description = "Nền đọc",
                show = show,
                onShowChange = { show = it },
                actions = groups,
                inlineTrigger = true,
            )
        },
    )
}

@Composable
private fun NumberSetting(title: String, value: Int, range: IntRange, default: Int, unit: String, change: (Int) -> Unit) {
    PreciseSliderPreference(
        title = title, valueText = { "${it.roundToInt()} $unit" },
        value = value.toFloat(), valueRange = range.first.toFloat()..range.last.toFloat(),
        defaultValue = default.toFloat(), inputUnit = unit,
        onValueChange = { change(it.roundToInt()) },
    )
}
