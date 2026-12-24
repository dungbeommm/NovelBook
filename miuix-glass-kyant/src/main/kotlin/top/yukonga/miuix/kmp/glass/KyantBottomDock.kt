package top.yukonga.miuix.kmp.glass

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.catalog.components.LiquidBottomTab
import com.kyant.backdrop.catalog.components.LiquidBottomTabs
import com.kyant.backdrop.catalog.components.LiquidButton
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * NovelBook integration of Kyant's actual LiquidBottomTabs and LiquidButton
 * catalog components. The existing page backdrop is a pixel input, not a
 * second glass renderer. Only the outer dock show/hide belongs to NovelBook.
 */
@Composable
fun KyantBottomDock(
    items: List<GlassNavigationItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    backdrop: Backdrop,
    searchIcon: ImageVector,
    searchDescription: String,
    searchOpen: Boolean,
    onSearch: () -> Unit,
    visible: Boolean,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return
    val source = remember(backdrop) { MiuixSourceAdapter(backdrop) }
    val colors = MiuixTheme.colorScheme
    val tuning = LocalGlassTuning.current
    val showScale = remember { Animatable(if (visible) 1f else GlassMotion.NAV_HIDE_SCALE) }
    LaunchedEffect(visible) {
        if (visible) delay(GlassMotion.NAV_SHOW_DELAY_MS)
        showScale.animateTo(if (visible) 1f else GlassMotion.NAV_HIDE_SCALE, GlassMotion.navShowHide())
    }
    val fill = (tuning.tint?.let { Color(it) } ?: if (colors.surface.luminance() >= 0.5f) Color(0xFFFAFAFA) else Color(0xFF121212))
        .copy(alpha = (0.4f * tuning.opacity / 100f).coerceIn(0f, 1f))
    Row(
        modifier.fillMaxWidth().graphicsLayer {
            val show = showScale.value
            val shown = ((show - GlassMotion.NAV_HIDE_SCALE) / (1f - GlassMotion.NAV_HIDE_SCALE)).coerceIn(0f, 1f)
            scaleX = show
            scaleY = show
            alpha = shown
            val blurPx = ((1f - shown) * GlassMotion.NAV_HIDE_BLUR_DP).dp.toPx()
            renderEffect = if (blurPx > 0.5f) BlurEffect(blurPx, blurPx, TileMode.Decal) else null
        }.then(if (visible) Modifier else Modifier.clearAndSetSemantics {}),
        horizontalArrangement = Arrangement.spacedBy(GlassNavigationBarDefaults.ActionSpacing),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LiquidBottomTabs(
            selectedTabIndex = { selectedIndex.coerceIn(0, items.lastIndex) },
            onTabSelected = onSelect,
            backdrop = source,
            tabsCount = items.size,
            enabled = visible,
            showSelection = !searchOpen,
            modifier = Modifier.weight(1f),
        ) {
            items.forEachIndexed { index, item ->
                LiquidBottomTab(
                    onClick = { if (visible) onSelect(index) },
                    enabled = visible,
                    selected = !searchOpen && selectedIndex == index,
                ) {
                    Icon(item.icon, contentDescription = if (item.label == null) item.contentDescription else null,
                        modifier = Modifier.size(28.dp), tint = colors.onSurface)
                    item.label?.let { label ->
                        BasicText(label, style = TextStyle(color = colors.onSurface, fontSize = 12.sp),
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        LiquidButton(
            onClick = { if (visible) onSearch() },
            backdrop = source,
            modifier = Modifier.size(64.dp),
            isInteractive = visible,
            surfaceColor = fill,
        ) {
            Icon(searchIcon, contentDescription = searchDescription, tint = colors.onSurface, modifier = Modifier.size(28.dp))
        }
    }
}
