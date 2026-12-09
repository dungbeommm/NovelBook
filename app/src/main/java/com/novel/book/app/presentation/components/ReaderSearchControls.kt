package com.novel.book.app.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.novel.book.app.presentation.readerGlassPanel
import top.yukonga.miuix.kmp.basic.InputField
import top.yukonga.miuix.kmp.basic.SearchBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TabRowDefaults
import top.yukonga.miuix.kmp.basic.TabRowWithContour
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.abs

@Composable
internal fun Modifier.collapseHeaderOnScroll(onCollapse: () -> Unit, onExpand: () -> Unit): Modifier {
    val collapse = rememberUpdatedState(onCollapse)
    val expand = rememberUpdatedState(onExpand)
    val connection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && available.y < -maxOf(0.5f, abs(available.x))) collapse.value()
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && available.y > maxOf(0.5f, abs(available.x))) expand.value()
                return Offset.Zero
            }
        }
    }
    return nestedScroll(connection)
}

internal const val ReaderHeaderMorphMillis = 260

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun SharedTransitionScope.ReaderHeaderMorphSlot(
    visible: Boolean,
    expandedSlot: Boolean,
    smooth: Boolean,
    content: @Composable (Modifier) -> Unit,
) {
    if (!smooth) {
        if (visible) content(Modifier)
        return
    }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(160)) + if (expandedSlot) {
            expandVertically(tween(ReaderHeaderMorphMillis, easing = FastOutSlowInEasing), expandFrom = Alignment.Top)
        } else EnterTransition.None,
        exit = fadeOut(tween(140)) + if (expandedSlot) {
            shrinkVertically(tween(ReaderHeaderMorphMillis, easing = FastOutSlowInEasing), shrinkTowards = Alignment.Top)
        } else ExitTransition.None,
    ) {
        content(
            Modifier.sharedBounds(
                rememberSharedContentState("reader_header_control"),
                animatedVisibilityScope = this,
                boundsTransform = { _, _ -> tween(ReaderHeaderMorphMillis, easing = FastOutSlowInEasing) },
                zIndexInOverlay = 1f,
            ),
        )
    }
}

@Composable
internal fun ReaderSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    onSearch: (String) -> Unit = {},
    inputModifier: Modifier = Modifier,
    clearOnCancel: Boolean = true,
    glass: Boolean = false,
) {
    var expanded by remember { mutableStateOf(false) }
    val colors = MiuixTheme.colorScheme
    val focusManager = LocalFocusManager.current
    val collapse = {
        expanded = false
        focusManager.clearFocus(force = true)
    }
    SearchBar(
        modifier = modifier,
        insideMargin = DpSize.Zero,
        expanded = expanded,
        onExpandedChange = { if (it) expanded = true else collapse() },
        inputField = {
            InputField(
                query = query,
                onQueryChange = { value ->
                    // Leaving focus shouldn't erase submitted queries or the browser address.
                    if (expanded || value.isNotEmpty()) onQueryChange(value)
                },
                onSearch = { value ->
                    collapse()
                    onSearch(value)
                },
                expanded = expanded,
                onExpandedChange = { expanded = it },
                label = label,
                modifier = inputModifier.then(
                    if (glass) Modifier.readerGlassPanel(24.dp, fill = colors.surfaceContainerHigh) else Modifier,
                ),
                color = if (glass) Color.Transparent else colors.surfaceContainerHigh,
            )
        },
        outsideEndAction = {
            Text(
                text = "Huỷ",
                modifier = Modifier.clickable {
                    collapse()
                    if (clearOnCancel) onQueryChange("")
                }.padding(start = 12.dp, end = 2.dp, top = 10.dp, bottom = 10.dp),
                color = colors.primary,
            )
        },
    ) {}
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
    val dark = colors.background.luminance() < 0.5f
    val dynamic = MiuixTheme.isDynamicColor
    val indicatorTint = when {
        dynamic -> colors.primary
        dark -> Color.White
        else -> Color.Black
    }
    val trackColor = when {
        dark -> (if (dynamic) colors.onSurface else Color.White).copy(alpha = 0.133f)
            .compositeOver(colors.surface)
        dynamic -> colors.surfaceContainer
        else -> Color.White
    }

    TabRowWithContour(
        tabs = tabs,
        selectedTabIndex = selectedTabIndex,
        onTabSelected = onTabSelected,
        modifier = if (glass) modifier.readerGlassPanel(20.dp, fill = trackColor) else modifier,
        height = 40.dp,
        cornerRadius = 15.dp,
        colors = TabRowDefaults.tabRowColors(
            backgroundColor = if (glass) Color.Transparent else trackColor,
            contentColor = colors.onSurface,
            selectedBackgroundColor = indicatorTint.copy(alpha = if (dark) 0.133f else 0.06f),
            selectedContentColor = colors.onSurface,
        ),
    )
}
