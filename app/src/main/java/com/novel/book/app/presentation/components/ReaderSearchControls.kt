package com.novel.book.app.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.novel.book.app.presentation.readerGlassPanel
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.TabRowDefaults
import top.yukonga.miuix.kmp.basic.TabRowWithContour
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun ReaderSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    onSearch: (String) -> Unit = {},
    keyboardOptions: KeyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
    glass: Boolean = false,
) {
    val colors = MiuixTheme.colorScheme
    val focusManager = LocalFocusManager.current
    val textStyle = MiuixTheme.textStyles.body1
    val background = colors.onBackground.copy(alpha = 0.08f).compositeOver(colors.background)
    val supportingColor = colors.onBackground.copy(alpha = 0.75f).compositeOver(background)
    val submit: () -> Unit = {
        onSearch(query)
        focusManager.clearFocus()
    }

    BasicTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier,
        singleLine = true,
        textStyle = textStyle.copy(color = colors.onBackground),
        cursorBrush = SolidColor(colors.primary),
        keyboardOptions = keyboardOptions,
        keyboardActions = KeyboardActions(onSearch = { submit() }, onGo = { submit() }),
        decorationBox = { innerTextField ->
            Row(
                modifier = Modifier.fillMaxWidth()
                    .heightIn(min = 44.dp)
                    .then(
                        if (glass) Modifier.readerGlassPanel(24.dp, fill = background, tintOpacity = 0.82f)
                        else Modifier.background(background, CircleShape),
                    )
                    .padding(start = 16.dp, end = if (query.isEmpty()) 16.dp else 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    ReaderIcons.Search,
                    contentDescription = null,
                    modifier = Modifier.padding(end = 10.dp).size(20.dp),
                    tint = supportingColor,
                )
                Box(Modifier.weight(1f).padding(vertical = 8.dp)) {
                    if (query.isEmpty()) {
                        Text(
                            text = label,
                            style = textStyle,
                            color = supportingColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    innerTextField()
                }
                if (query.isNotEmpty()) {
                    IconButton(
                        onClick = { onQueryChange("") },
                        modifier = Modifier.size(44.dp),
                    ) {
                        Icon(ReaderIcons.Close1, "Xoá tìm kiếm", Modifier.size(18.dp), tint = supportingColor)
                    }
                }
            }
        },
    )
}

@Composable
internal fun ReaderFilterTabs(
    tabs: List<String>,
    selectedTabIndex: Int,
    onTabSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    glass: Boolean = false,
) {
    val colors = MiuixTheme.colorScheme
    val accentLuminance = colors.primary.luminance()
    val labelLuminance = colors.onPrimary.compositeOver(colors.primary).luminance()
    val contrast = (maxOf(accentLuminance, labelLuminance) + 0.05f) /
        (minOf(accentLuminance, labelLuminance) + 0.05f)
    val selectedText = when {
        contrast >= 4.5f -> colors.onPrimary
        accentLuminance >= 0.179f -> Color.Black
        else -> Color.White
    }

    TabRowWithContour(
        tabs = tabs,
        selectedTabIndex = selectedTabIndex,
        onTabSelected = onTabSelected,
        modifier = if (glass) modifier.readerGlassPanel(15.dp) else modifier.clip(RoundedCornerShape(15.dp)),
        cornerRadius = 10.dp,
        colors = TabRowDefaults.tabRowColors(
            backgroundColor = if (glass) Color.Transparent else
                colors.onBackground.copy(alpha = 0.08f).compositeOver(colors.background),
            contentColor = colors.onBackground,
            selectedBackgroundColor = colors.primary,
            selectedContentColor = selectedText,
        ),
    )
}
