package com.novel.book.app.presentation.screens

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import top.yukonga.miuix.kmp.glass.glassPress
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.LruCache
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import com.novel.book.app.R
import com.novel.book.app.presentation.LocalBottomBarInset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.novel.book.app.presentation.components.WallpaperCard as Card
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

private enum class LauncherIcon(val label: String, val resource: Int) {
    Jade("Xanh ngọc", R.mipmap.ic_launcher),
    Indigo("Tím chàm", R.mipmap.ic_launcher_indigo),
    Paper("Giấy kẻ", R.mipmap.ic_launcher_paper),
    Pop("Cam pop-art", R.mipmap.ic_launcher_pop),
    Glass("Kính xanh", R.mipmap.ic_launcher_glass),
    Pearl("Ngọc trai", R.mipmap.ic_launcher_pearl),
    Gold("Vàng xước", R.mipmap.ic_launcher_gold),
    Chrome("Chrome đen", R.mipmap.ic_launcher_chrome),
    Neon("Neon xanh", R.mipmap.ic_launcher_neon),
    Aurora("Cực quang", R.mipmap.ic_launcher_aurora),
    Flower("Hoa hồng", R.mipmap.ic_launcher_flower),
    Crystal("Pha lê", R.mipmap.ic_launcher_crystal);

    fun component(context: Context) = ComponentName(context, "com.novel.book.app.Launcher$name")
}

private fun selectedIcon(context: Context): LauncherIcon {
    val manager = context.packageManager
    fun state(icon: LauncherIcon) = manager.getComponentEnabledSetting(icon.component(context))
    return LauncherIcon.entries.firstOrNull { state(it) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED }
        ?: LauncherIcon.Jade
}

@RequiresApi(33)
private fun applyIconBatch(context: Context, icon: LauncherIcon) {
    context.packageManager.setComponentEnabledSettings(LauncherIcon.entries.map { entry ->
        PackageManager.ComponentEnabledSetting(
            entry.component(context),
            if (entry == icon) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP,
        )
    })
}

private fun applyIcon(context: Context, icon: LauncherIcon) {
    if (Build.VERSION.SDK_INT >= 33) {
        applyIconBatch(context, icon)
    } else {
        val manager = context.packageManager
        manager.setComponentEnabledSetting(
            icon.component(context), PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP,
        )
        LauncherIcon.entries.filter { it != icon }.forEach { entry ->
            if (entry == LauncherIcon.Jade ||
                manager.getComponentEnabledSetting(entry.component(context)) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            ) {
                manager.setComponentEnabledSetting(
                    entry.component(context), PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP,
                )
            }
        }
    }
}

@Composable
internal fun SettingsAppIconPage() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selected by remember(context) { mutableStateOf(selectedIcon(context)) }
    var applying by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val colors = MiuixTheme.colorScheme
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = SettingsOuterPadding,
            top = LocalSettingsHeaderInset.current + 4.dp,
            end = SettingsOuterPadding,
            bottom = 28.dp + LocalBottomBarInset.current,
        ),
    ) {
        item("launcher_icon_picker") {
            Card(Modifier.fillMaxWidth(), insideMargin = PaddingValues(16.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Chọn biểu tượng ứng dụng", style = MiuixTheme.textStyles.title4)
                    Text(
                        "Hình dáng biểu tượng tùy theo trình khởi chạy.",
                        style = MiuixTheme.textStyles.body2,
                        color = colors.onSurfaceVariantSummary,
                    )
                    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        LauncherIcon.entries.chunked(4).forEach { icons ->
                            Row(Modifier.fillMaxWidth()) {
                                icons.forEach { icon ->
                                    LauncherIconChoice(
                                        icon = icon,
                                        selected = selected == icon,
                                        enabled = !applying,
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        if (applying || selected == icon) return@LauncherIconChoice
                                        applying = true
                                        failed = false
                                        scope.launch {
                                            try {
                                                withContext(Dispatchers.IO) { applyIcon(context, icon) }
                                                selected = icon
                                            } catch (_: IllegalArgumentException) {
                                                selected = selectedIcon(context)
                                                failed = true
                                            } catch (_: SecurityException) {
                                                selected = selectedIcon(context)
                                                failed = true
                                            } finally {
                                                applying = false
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (failed) {
                        Text("Chưa đổi được biểu tượng. Hãy thử lại.", style = MiuixTheme.textStyles.body2)
                    }
                }
            }
        }
    }
}

private val launcherIconPreviews = LruCache<Pair<Int, Int>, ImageBitmap>(16)

@Composable
internal fun SelectedLauncherAppIcon(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val launcherIcon = remember(context) { selectedIcon(context) }
    val sizePx = with(LocalDensity.current) { 88.dp.roundToPx() }.coerceIn(144, 384)
    LauncherIconArtwork(launcherIcon, sizePx, modifier)
}

@Composable
private fun LauncherIconArtwork(icon: LauncherIcon, sizePx: Int, modifier: Modifier) {
    val context = LocalContext.current
    val cacheKey = icon.resource to sizePx
    val image by produceState(launcherIconPreviews.get(cacheKey), context, cacheKey) {
        value = withContext(Dispatchers.Default) {
            launcherIconPreviews.get(cacheKey)
                ?: ContextCompat.getDrawable(context, icon.resource)?.toBitmap(sizePx, sizePx)?.asImageBitmap()
                    ?.also { launcherIconPreviews.put(cacheKey, it) }
        }
    }
    image?.let { Image(it, contentDescription = null, modifier = modifier) }
}

@Composable
private fun LauncherIconChoice(
    icon: LauncherIcon,
    selected: Boolean,
    enabled: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    val source = remember { MutableInteractionSource() }
    Column(
        modifier = modifier
            .glassPress(source, enabled)
            .selectable(
                selected = selected,
                interactionSource = source,
                indication = LocalIndication.current,
                enabled = enabled,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .padding(horizontal = 2.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            Modifier.widthIn(max = 62.dp).fillMaxWidth().aspectRatio(1f).then(
                if (selected) Modifier.border(2.dp, colors.primary, RoundedCornerShape(18.dp)) else Modifier,
            ).padding(4.dp),
        ) {
            LauncherIconArtwork(icon, sizePx = 144, modifier = Modifier.fillMaxSize())
            if (selected) {
                Canvas(Modifier.align(Alignment.BottomEnd).size(17.dp).background(colors.primary, CircleShape)) {
                    val stroke = 1.6.dp.toPx()
                    val mid = Offset(size.width * 0.43f, size.height * 0.66f)
                    drawLine(colors.onPrimary, Offset(size.width * 0.26f, size.height * 0.49f), mid, stroke, StrokeCap.Round)
                    drawLine(colors.onPrimary, mid, Offset(size.width * 0.74f, size.height * 0.35f), stroke, StrokeCap.Round)
                }
            }
        }
        Text(
            icon.label,
            style = MiuixTheme.textStyles.footnote1,
            color = if (selected) colors.primary else colors.onSurface,
            textAlign = TextAlign.Center,
            minLines = 2,
            maxLines = 2,
        )
    }
}
