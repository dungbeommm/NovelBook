package com.novel.book.app.presentation.components

import top.yukonga.miuix.kmp.glass.LocalModalGlassContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon
import com.novel.book.app.presentation.components.ReaderIconButton as IconButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.TextFieldDefaults
import top.yukonga.miuix.kmp.basic.SearchBar
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TabRowDefaults
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassRenderer
import top.yukonga.miuix.kmp.glass.LocalGlassRenderer
import top.yukonga.miuix.kmp.glass.GlassSegmentedTabRow
import top.yukonga.miuix.kmp.glass.GlassScrollableTabRow
import top.yukonga.miuix.kmp.glass.GlassTabRowDefaults
import top.yukonga.miuix.kmp.glass.GlassSegmentedTabRowDefaults
import top.yukonga.miuix.kmp.glass.LocalModalSurfaceBackdrop
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.abs

@Composable
internal fun Modifier.collapseHeaderOnScroll(
    scrollBehavior: ScrollBehavior,
    controlExpanded: Boolean,
    smooth: Boolean,
    onCollapse: () -> Unit,
    onExpand: () -> Unit,
): Modifier {
    val collapse = rememberUpdatedState(onCollapse)
    val expand = rememberUpdatedState(onExpand)
    val expanded = rememberUpdatedState(controlExpanded)
    val animateOpening = rememberUpdatedState(smooth)
    val scope = rememberCoroutineScope()
    val connection = remember(scrollBehavior, scope) {
        val appBar = scrollBehavior.nestedScrollConnection
        object : NestedScrollConnection {
            private var opening: Job? = null

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && available.y < -maxOf(0.5f, abs(available.x))) {
                    opening?.cancel()
                    collapse.value()
                }
                if (opening?.isActive == true) return Offset.Zero
                return appBar.onPreScroll(available, source)
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (opening?.isActive == true) return Offset(0f, available.y.coerceAtLeast(0f))
                if (!expanded.value && source == NestedScrollSource.UserInput &&
                    available.y > maxOf(0.5f, abs(available.x))
                ) {
                    expand.value()
                    if (animateOpening.value) {
                        appBar.onPostScroll(consumed, Offset.Zero, source)
                        // Hold the app bar still while the control morphs out of its action slot.
                        opening = scope.launch {
                            withFrameNanos { }
                            delay(ReaderHeaderMorphMillis.toLong())
                            val state = scrollBehavior.state
                            if (state.heightOffset < 0f) {
                                animate(
                                    initialValue = state.heightOffset,
                                    targetValue = 0f,
                                    animationSpec = tween(180, easing = FastOutSlowInEasing),
                                ) { height, _ -> state.heightOffset = height }
                            }
                        }
                        return Offset(0f, available.y)
                    }
                }
                return appBar.onPostScroll(consumed, available, source)
            }

            override suspend fun onPreFling(available: Velocity): Velocity =
                if (opening?.isActive == true) Velocity.Zero else appBar.onPreFling(available)

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity =
                if (opening?.isActive == true) Velocity.Zero else appBar.onPostFling(consumed, available)
        }
    }
    return nestedScroll(connection)
}

internal const val ReaderHeaderMorphMillis = 260

@Composable
internal fun ReaderHeaderMorphSlot(
    visible: Boolean,
    expandedSlot: Boolean,
    smooth: Boolean,
    content: @Composable () -> Unit,
) {
    if (!expandedSlot) {
        // Keep the action width in the app bar so the compact title keeps its horizontal anchor.
        Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
            if (smooth) {
                AnimatedVisibility(
                    visible = visible,
                    enter = fadeIn(tween(160)) + scaleIn(tween(160), initialScale = 0.8f),
                    exit = fadeOut(tween(140)) + scaleOut(tween(140), targetScale = 0.8f),
                ) { content() }
            } else if (visible) {
                content()
            }
        }
        return
    }
    if (!smooth) {
        if (visible) content()
        return
    }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(160)) + expandVertically(
            tween(ReaderHeaderMorphMillis, easing = FastOutSlowInEasing),
            expandFrom = Alignment.Top,
        ),
        exit = fadeOut(tween(140)) + shrinkVertically(
            tween(ReaderHeaderMorphMillis, easing = FastOutSlowInEasing),
            shrinkTowards = Alignment.Top,
        ),
    ) { content() }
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
) {
    var expanded by remember { mutableStateOf(false) }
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
                        .onFocusChanged { expanded = it.isFocused }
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
    minWidth: Dp = TabRowDefaults.TabRowWithContourMinWidth,
    maxWidth: Dp = TabRowDefaults.TabRowWithContourMaxWidth,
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
    val spacing = GlassSegmentedTabRowDefaults.TabGap * (tabs.size - 1)
    val rimPadding = GlassSegmentedTabRowDefaults.TrackPadding * 2
    val preferredWidth = maxWidth * tabs.size + spacing + rimPadding
    val scrollMinWidth = minWidth

    // Measure the actual labels in the active app font/scale. A single track
    // is the default; switch only when equal slots would truncate a label.
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val labelStyle = MiuixTheme.textStyles.subtitle
    val widestLabel = remember(tabs, measurer, density, labelStyle) {
        with(density) {
            tabs.maxOf { label ->
                measurer.measure(
                    text = AnnotatedString(label), style = labelStyle,
                    maxLines = 1, softWrap = false,
                ).size.width
            }.toDp()
        }
    }
    val neededWidth = maxOf(48.dp, widestLabel + tabPadding * 2) * tabs.size + spacing + rimPadding

    // Keep intrinsic popup measurements finite; BoxWithConstraints receives
    // the actual bounded viewport rather than an infinite preflight width.
    val intrinsicSafe = modifier.then(FilterTabsMeasuredBounds(tabs.size, minWidth, maxWidth, height))
    BoxWithConstraints(intrinsicSafe, contentAlignment = Alignment.Center) {
        val trackWidth = minOf(this.maxWidth, preferredWidth)
        if (neededWidth > trackWidth) {
            // Native scrollable pills preserve long/dynamic catalog names and
            // let the user reach every tab on narrow displays.
            GlassScrollableTabRow(
                tabs = tabs,
                selectedIndex = selectedTabIndex,
                onSelect = onTabSelected,
                backdrop = backdrop,
                modifier = Modifier.widthIn(max = preferredWidth).fillMaxWidth(),
                height = height,
                minTabWidth = scrollMinWidth,
                surfaceAlpha = if (renderGlass) 1f else 0f,
                materialEnabled = renderGlass,
                shading = shading,
                stroke = if (renderGlass) GlassTabRowDefaults.stroke() else null,
                shadow = if (renderGlass) GlassShadows.Float else null,
                colors = GlassTabRowDefaults.neutralColors().copy(
                    selectedContainerColor = if (renderGlass) indicator else indicator.compositeOver(restingTrack),
                    selectedContentColor = selectedText,
                    restingContainerColor = if (renderGlass) Color.Transparent else restingTrack,
                    containerColor = Color.Transparent,
                    contentColor = colors.onSurface,
                ),
            )
        } else {
            GlassSegmentedTabRow(
                tabs = tabs,
                selectedIndex = selectedTabIndex,
                onSelect = onTabSelected,
                backdrop = backdrop,
                modifier = Modifier.widthIn(max = preferredWidth).fillMaxWidth(),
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
}

private data class FilterTabsMeasuredBounds(
    val count: Int,
    val minTab: Dp,
    val maxTab: Dp,
    val trackHeight: Dp,
) : LayoutModifier {
    private fun width(tab: Dp): Dp = (tab * count.coerceAtLeast(1) +
        5.dp * (count - 1).coerceAtLeast(0) + 10.dp).coerceAtMost(440.dp)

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
