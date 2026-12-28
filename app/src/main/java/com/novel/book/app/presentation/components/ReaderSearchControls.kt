package com.novel.book.app.presentation.components

import top.yukonga.miuix.kmp.glass.LocalModalGlassContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.LayoutModifier
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.novel.book.app.presentation.useGlassCards
import com.novel.book.app.presentation.readerGlassPanel
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon
import com.novel.book.app.presentation.components.ReaderIconButton as IconButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.TextFieldDefaults
import top.yukonga.miuix.kmp.basic.SearchBar
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassRenderer
import top.yukonga.miuix.kmp.glass.LocalGlassRenderer
import top.yukonga.miuix.kmp.glass.GlassSegmentedTabRow
import top.yukonga.miuix.kmp.glass.GlassSegmentedTabRowDefaults
import top.yukonga.miuix.kmp.glass.LocalModalSurfaceBackdrop
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.roundToInt

/**
 * The title is the only vertical scroll owner. The field and its compact action
 * are two presentations of its native collapsedFraction (Miuix IconPage).
 * As in Melox's SearchTopBarScrollBehavior, temporarily pin the same state while
 * entering a query; closing search resumes the previous native title position.
 */
internal class ReaderSearchHeaderState(private val behavior: ScrollBehavior) {
    private var focused by mutableStateOf(false)
    internal var focusRequested by mutableStateOf(false)
        private set
    val isSearching: Boolean get() = focused || focusRequested
    val fraction: Float get() = if (isSearching) 0f else behavior.state.collapsedFraction.coerceIn(0f, 1f)

    fun open() { focusRequested = true }

    internal fun onFocusChange(value: Boolean) {
        focused = value
        if (value) focusRequested = false
    }

    internal fun finishFocusRequest() { focusRequested = false }

    val scrollBehavior: ScrollBehavior = object : ScrollBehavior by behavior {
        override val isPinned: Boolean
            get() = isSearching || behavior.isPinned

        override val nestedScrollConnection = object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset =
                if (isSearching) Offset.Zero else behavior.nestedScrollConnection.onPreScroll(available, source)

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset =
                if (isSearching) Offset.Zero else behavior.nestedScrollConnection.onPostScroll(consumed, available, source)

            override suspend fun onPreFling(available: Velocity): Velocity =
                if (isSearching) Velocity.Zero else behavior.nestedScrollConnection.onPreFling(available)

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity =
                if (isSearching) Velocity.Zero else behavior.nestedScrollConnection.onPostFling(consumed, available)
        }
    }
}

@Composable
internal fun rememberReaderSearchHeader(scrollBehavior: ScrollBehavior): ReaderSearchHeaderState =
    remember(scrollBehavior) { ReaderSearchHeaderState(scrollBehavior) }

/** Keep the native action slot width stable while the title and field collapse. */
@Composable
internal fun ReaderSearchHeaderAction(
    state: ReaderSearchHeaderState,
    content: @Composable (onClick: () -> Unit) -> Unit,
) {
    val visible by remember(state) { derivedStateOf { state.fraction > 0.01f } }
    Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
        if (visible) {
            Box(Modifier.graphicsLayer { alpha = state.fraction }) {
                content(state::open)
            }
        }
    }
}

/** Measure the native search field normally and expose only its current fraction. */
@Composable
internal fun ReaderSearchHeaderField(
    state: ReaderSearchHeaderState,
    content: @Composable () -> Unit,
) {
    val visible by remember(state) { derivedStateOf { state.fraction < 0.999f } }
    if (visible) {
        Box(
            Modifier.fillMaxWidth()
                .clipToBounds()
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints.copy(minHeight = 0))
                    val height = (placeable.height * (1f - state.fraction)).roundToInt()
                        .coerceIn(constraints.minHeight, constraints.maxHeight)
                    layout(placeable.width, height) { placeable.placeRelative(0, 0) }
                }
                .graphicsLayer { alpha = 1f - state.fraction },
        ) { content() }
    }
}

internal val LocalSearchSheetBackdrop = staticCompositionLocalOf<Backdrop?> { null }

@Composable
internal fun Modifier.readerSearchBackground(opacity: Float = 1f): Modifier {
    val color = CardDefaults.defaultColors().color
    val sheetBackdrop = LocalSearchSheetBackdrop.current
    val shape = tunedMaterialShape(RoundedCornerShape(24.dp))
    val clipped = clip(shape)
    return if (useGlassCards()) {
        clipped.then(wallpaperMaterial(color, shape, explicitBackdrop = sheetBackdrop))
    } else clipped.background(color.copy(alpha = color.alpha * opacity))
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
    headerState: ReaderSearchHeaderState? = null,
) {
    var expanded by remember { mutableStateOf(false) }
    val requestFocus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(headerState, headerState?.focusRequested) {
        if (headerState?.focusRequested == true) {
            try {
                requestFocus.requestFocus()
                keyboard?.show()
            } finally {
                headerState.finishFocusRequest()
            }
        }
    }
    DisposableEffect(headerState) {
        onDispose { headerState?.onFocusChange(false) }
    }
    var input by remember { mutableStateOf(TextFieldValue(query, TextRange(query.length))) }
    LaunchedEffect(query) {
        // Results only need the string, while the editor owns the selection and IME composition.
        if (query != input.text) input = TextFieldValue(query, TextRange(query.length))
    }
    fun updateInput(value: TextFieldValue) {
        val textChanged = input.text != value.text
        input = value
        if (textChanged) onQueryChange(value.text)
    }
    val colors = MiuixTheme.colorScheme
    val focusManager = LocalFocusManager.current
    val collapse = {
        expanded = false
        focusManager.clearFocus(force = true)
        headerState?.onFocusChange(false)
    }
    val iconStart = 12.dp
    val iconSize = 20.dp
    val iconEnd = 8.dp
    val textMargin = 12.dp
    SearchBar(
        modifier = modifier,
        insideMargin = DpSize.Zero,
        expanded = expanded,
        onExpandedChange = { if (it) expanded = true else collapse() },
        inputField = {
            Box(Modifier.fillMaxWidth()) {
                TextField(
                    value = input,
                    onValueChange = ::updateInput,
                    modifier = Modifier.fillMaxWidth()
                        .then(inputModifier)
                        .semantics { contentDescription = label }
                        .focusRequester(requestFocus)
                        .onFocusChanged {
                            expanded = it.isFocused
                            headerState?.onFocusChange(it.isFocused)
                        }
                        .readerSearchBackground(),
                    singleLine = true,
                    cornerRadius = 24.dp,
                    insideMargin = DpSize(textMargin, 10.dp),
                    colors = TextFieldDefaults.textFieldColors(
                        backgroundColor = Color.Transparent,
                    ),
                    leadingIcon = {
                        Box(
                            modifier = Modifier.height(44.dp).padding(start = iconStart, end = iconEnd),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(ReaderIcons.Search, null, Modifier.size(iconSize), tint = colors.onSurfaceContainerHigh)
                        }
                    },
                    trailingIcon = if (input.text.isNotEmpty()) {
                        {
                            IconButton(
                                onClick = { updateInput(TextFieldValue()) },
                                modifier = Modifier.padding(end = 4.dp),
                            ) {
                                Icon(ReaderIcons.Close1, "Xóa nội dung tìm kiếm", Modifier.size(20.dp), tint = colors.onSurfaceContainerHigh)
                            }
                        }
                    } else null,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = {
                        val value = input.text
                        collapse()
                        onSearch(value)
                    }),
                )
                if (input.text.isEmpty()) {
                    // The Miuix label wraps independently of singleLine. Keep the hint out of measurement.
                    Box(
                        modifier = Modifier.matchParentSize().padding(start = iconStart + iconSize + iconEnd, end = textMargin),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Text(
                            text = label,
                            modifier = Modifier.clearAndSetSemantics {},
                            style = MiuixTheme.textStyles.main,
                            fontWeight = FontWeight.Medium,
                            color = if (LocalModalGlassContent.current && useGlassCards()) colors.onSurfaceVariantActions else colors.onSurfaceContainerHigh,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        },
        outsideEndAction = {
            Text(
                text = "Huỷ",
                modifier = Modifier.readerPressClick {
                    collapse()
                    if (clearOnCancel) updateInput(TextFieldValue())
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
    minWidth: Dp = 76.dp,
    maxWidth: Dp = 112.dp,
    height: Dp = 40.dp,
) {
    if (tabs.isEmpty()) return
    val colors = MiuixTheme.colorScheme
    val dynamic = MiuixTheme.isDynamicColor
    val renderGlass = useGlassCards() && isRuntimeShaderSupported()
    val shading = renderGlass && LocalGlassRenderer.current == GlassRenderer.Miuix
    val fallback = rememberSolidMaterialBackdrop(colors.surface)
    val live = if (LocalModalGlassContent.current) LocalModalSurfaceBackdrop.current
        else LocalPageWallpaperBackdrop.current ?: LocalFixedWallpaperBackdrop.current
    val backdrop = if (renderGlass) live ?: fallback else null
    val selectedText = if (dynamic) colors.primary else colors.onSurface
    val restingTrack = GlassSegmentedTabRowDefaults.restingTrackColor()
    val indicator = GlassSegmentedTabRowDefaults.indicatorColor()
    val tabPadding = 4.dp

    // One segmented track at every screen width, including narrow windows.
    // Respect the parent's available width so the labels have room. The old
    // contour maxWidth was an intrinsic fallback, not a segmented width cap.
    val intrinsicSafe = modifier.then(FilterTabsMeasuredBounds(tabs.size, minWidth, maxWidth, height))
    Box(intrinsicSafe, contentAlignment = Alignment.Center) {
        GlassSegmentedTabRow(
            tabs = tabs,
            selectedIndex = selectedTabIndex,
            onSelect = onTabSelected,
            backdrop = backdrop,
            modifier = Modifier.fillMaxWidth(),
            height = height,
            tabContentPadding = tabPadding,
            materialEnabled = renderGlass,
            shading = shading,
            surfaceAlpha = if (renderGlass) 1f else 0f,
            shadow = if (renderGlass) GlassShadows.Float else null,
            trackColor = if (renderGlass) Color.Transparent else restingTrack,
            indicatorColor = indicator,
            selectedContentColor = selectedText,
            contentColor = colors.onSurface,
        )
    }
}

private data class FilterTabsMeasuredBounds(
    val count: Int,
    val minTab: Dp,
    val maxTab: Dp,
    val trackHeight: Dp,
) : LayoutModifier {
    private fun width(tab: Dp): Dp = (tab * count.coerceAtLeast(1) +
        GlassSegmentedTabRowDefaults.TabGap * (count - 1).coerceAtLeast(0) +
        GlassSegmentedTabRowDefaults.TrackPadding * 2).coerceAtMost(440.dp)

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val bounded = if (constraints.hasBoundedWidth) constraints else
            constraints.copy(maxWidth = width(maxTab).roundToPx().coerceAtLeast(constraints.minWidth))
        val placeable = measurable.measure(bounded)
        return layout(placeable.width, placeable.height) { placeable.placeRelative(0, 0) }
    }

    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurable: IntrinsicMeasurable, height: Int) =
        width(minTab).roundToPx()
    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurable: IntrinsicMeasurable, height: Int) =
        width(maxTab).roundToPx()
    override fun IntrinsicMeasureScope.minIntrinsicHeight(measurable: IntrinsicMeasurable, width: Int) =
        trackHeight.roundToPx()
    override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurable: IntrinsicMeasurable, width: Int) =
        trackHeight.roundToPx()
}
