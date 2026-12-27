package com.novel.book.app.presentation.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.novel.book.app.presentation.LocalReaderBlurEnabled
import com.novel.book.app.presentation.LocalReaderPageHorizontalInsets
import com.novel.book.app.presentation.theme.LocalUiStyleConfig
import com.novel.book.app.presentation.useMiuixGlass
import top.yukonga.miuix.kmp.glass.GlassSearchOverlay
import top.yukonga.miuix.kmp.glass.GlassSearchOverlayDefaults

@Composable
internal fun ReaderSearchOverlay(
    expanded: Boolean,
    label: String,
    onDismiss: () -> Unit,
    scrollOffset: () -> Float,
    modifier: Modifier = Modifier,
    inputState: TextFieldState? = null,
    onSubmit: ((String) -> Unit)? = null,
    handleBack: Boolean = true,
    animate: Boolean = true,
    focusOnOpen: Boolean = true,
    content: @Composable (String, Dp) -> Unit,
) {
    val horizontal = LocalReaderPageHorizontalInsets.current
        ?: WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() +
        GlassSearchOverlayDefaults.BarHeight + GlassSearchOverlayDefaults.VerticalPadding * 2 + 8.dp
    GlassSearchOverlay(
        expanded = expanded,
        onDismissRequest = onDismiss,
        scrollMaterialThreshold = Dp.Unspecified,
        modifier = modifier,
        horizontalInsetsModifier = Modifier.windowInsetsPadding(horizontal),
        label = label,
        scrollOffset = scrollOffset,
        blurEnabled = useMiuixGlass() && LocalReaderBlurEnabled.current,
        inputState = inputState,
        onSubmit = onSubmit,
        handleBack = handleBack,
        animate = animate && LocalUiStyleConfig.current.smoothAnimations,
        focusOnOpen = focusOnOpen,
        dismissLabel = "Đóng tìm kiếm",
    ) { query ->
        Box(Modifier.fillMaxSize().windowInsetsPadding(horizontal)) {
            content(query, top)
        }
    }
}
