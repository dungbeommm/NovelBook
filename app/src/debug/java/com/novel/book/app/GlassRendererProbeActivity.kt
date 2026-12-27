package com.novel.book.app

import com.novel.book.app.presentation.components.ReaderTip
import android.os.Bundle
import android.os.Build
import androidx.annotation.RequiresApi
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInWindow
import com.novel.book.app.presentation.components.ReaderSearchField
import com.novel.book.app.presentation.components.collapseHeaderOnScroll
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import com.novel.book.app.presentation.components.ReaderFilterTabs
import com.novel.book.app.presentation.components.ReaderMaterialSurface
import com.novel.book.app.presentation.ReaderDialog
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.snapshotFlow
import com.novel.book.app.presentation.LocalHeaderBackdrop
import com.novel.book.app.presentation.LocalReaderBlurEnabled
import com.novel.book.app.presentation.screens.SearchScrollToTopFab
import com.novel.book.app.presentation.screens.MaterialSlider
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import com.novel.book.app.presentation.components.ReaderGlassMaterialPreview
import com.novel.book.app.presentation.components.WallpaperCard
import com.novel.book.app.presentation.GlassReaderOverlayHost
import com.novel.book.app.presentation.ReaderGlassBottomNavigation
import com.novel.book.app.presentation.ReaderAnchoredPopup
import com.novel.book.app.presentation.ReaderBottomSheet
import com.novel.book.app.presentation.MiuixAppearance
import com.novel.book.app.presentation.ReaderInterfaceMode
import com.novel.book.app.presentation.theme.LocalMiuixAppearance
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassNavigationBarDefaults
import top.yukonga.miuix.kmp.glass.GlassRenderer
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import top.yukonga.miuix.kmp.glass.GlassRendererDiagnostics
import top.yukonga.miuix.kmp.glass.LocalGlassRenderer
import top.yukonga.miuix.kmp.glass.LocalModalSurfaceBackdrop
import top.yukonga.miuix.kmp.glass.LocalModalGlassContent
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.lightColorScheme
import top.yukonga.miuix.kmp.theme.darkColorScheme
import top.yukonga.miuix.kmp.theme.ThemeController
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.glass.LocalGlassTuning
import top.yukonga.miuix.kmp.glass.LocalFrostedMaterialTuning
import top.yukonga.miuix.kmp.glass.FrostedMaterialTuning
import top.yukonga.miuix.kmp.glass.GlassTuning
import java.util.concurrent.atomic.AtomicBoolean

/** A data-independent real Miuix glass scene, launched only by debug tests. */
class GlassRendererProbeActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val testMode = intent.getStringExtra("mode")?.let { runCatching { ReaderInterfaceMode.valueOf(it) }.getOrNull() }
        val mode = testMode ?: if (intent.getBooleanExtra("kyant", false)) ReaderInterfaceMode.KYANT_GLASS else ReaderInterfaceMode.MIUIX_GLASS
        val dark = intent.getBooleanExtra("dark", false)
        val tuned = intent.getBooleanExtra("tuned", false)
        val monet = intent.getBooleanExtra("monet", false)
        val scenario = intent.getStringExtra("scenario") ?: ""
        val blurEnabled = !intent.getBooleanExtra("noBackdrop", false)
        val appearance = MiuixAppearance().withInterfaceMode(mode).withTuning(mode,
            if (tuned) GlassTuning(corner = 35, tint = 0xFF56A7D8.toInt(), edge = 180, light = 180, opacity = 170, refraction = 150)
            else GlassTuning())
        val engine = when (mode) {
            ReaderInterfaceMode.KYANT_GLASS -> GlassRenderer.Kyant
            ReaderInterfaceMode.FROSTED_GLASS -> GlassRenderer.Frosted
            else -> GlassRenderer.Miuix
        }
        Log.i("GlassRendererProbe", "mode=${mode.name}")
        val reported = AtomicBoolean(false)
        GlassRendererDiagnostics.onFrame = { drawn ->
            if (reported.compareAndSet(false, true)) Log.i("GlassRendererProbe", "drawn=${drawn.name}")
        }
        GlassRendererDiagnostics.onDockAccent = { accent -> Log.i("GlassRendererProbe", "dockAccent=${accent.toArgb()}") }
        val sharedReported = AtomicBoolean(false)
        GlassRendererDiagnostics.onSharedLiquidSheet = { blur, depth, refraction, opacity ->
            if (sharedReported.compareAndSet(false, true)) {
                Log.i("GlassRendererProbe", "sharedSheetOptics=$blur,$depth,$refraction,$opacity")
            }
        }
        setContent {
            CompositionLocalProvider(
                LocalGlassRenderer provides engine,
                LocalMiuixAppearance provides appearance,
                LocalGlassTuning provides appearance.tuning(mode),
                LocalFrostedMaterialTuning provides FrostedMaterialTuning(appearance.frostedCardBlur, appearance.frostedCardOpacity),
            ) {
                ProbeTheme(dark, monet) {
                    Box(
                        Modifier.fillMaxSize().background(MiuixTheme.colorScheme.surface),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (scenario == "sliderReset") {
                            SliderResetProbe()
                        } else if (scenario == "searchFab") {
                            SearchFabProbe()
                        } else if (scenario == "dock") {
                            DockProbe()
                        } else if (Build.VERSION.SDK_INT >= 33 && scenario.startsWith("layer")) {
                            LayeredModalProbe(scenario, blurEnabled)
                        } else if (Build.VERSION.SDK_INT >= 33 && (scenario == "popup" || scenario == "sheet")) {
                            ModalProbe(scenario, blurEnabled)
                        } else if (testMode == null) {
                            ReaderGlassMaterialPreview(Modifier.fillMaxWidth().padding(horizontal = 24.dp))
                        } else {
                            Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                ReaderGlassMaterialPreview(Modifier.fillMaxWidth(), cardMaterial = true)
                                // No LocalReaderWallpaper, no page or fixed backdrop.
                                WallpaperCard(Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                                    Box(Modifier.fillMaxWidth().height(96.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        GlassRendererDiagnostics.onFrame = null
        GlassRendererDiagnostics.onDockAccent = null
        GlassRendererDiagnostics.onSharedLiquidSheet = null
        super.onDestroy()
    }
}

@Composable
private fun ProbeTheme(dark: Boolean, monet: Boolean, content: @Composable () -> Unit) {
    if (monet) {
        val mode = if (dark) ColorSchemeMode.MonetDark else ColorSchemeMode.MonetLight
        val controller = remember(mode) { ThemeController(mode, keyColor = Color(0xFF42A44A)) }
        MiuixTheme(controller = controller, content = content)
    } else MiuixTheme(colors = if (dark) darkColorScheme() else lightColorScheme(), content = content)
}

@Composable
private fun Pattern(modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxSize()) {
        val tones = listOf(Color(0xFF356DC3), Color(0xFF238A70), Color(0xFFD98F38), Color(0xFF9D4D9A))
        val w = size.width / 8
        repeat(8) { i ->
            drawRect(tones[i % 4], topLeft = Offset(i * w, 0f), size = Size(w, size.height))
            drawLine(Color.White.copy(alpha = .8f), Offset(i * w + w / 3f, 0f),
                Offset(i * w + w / 3f, size.height), strokeWidth = 2.dp.toPx())
        }
    }
}

@Composable
private fun DockProbe() {
    val backdrop = rememberLayerBackdrop()
    var selected by remember { mutableIntStateOf(0) }
    var search by remember { mutableStateOf(false) }
    val primary = MiuixTheme.colorScheme.primary.toArgb()
    val monet = MiuixTheme.isDynamicColor
    LaunchedEffect(primary, monet) { Log.i("GlassRendererProbe", "themePrimary=$primary monet=$monet") }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Pattern(Modifier.layerBackdrop(backdrop))
        ReaderGlassBottomNavigation(
            selectedPage = selected,
            onSelectPage = { selected = it; search = false; Log.i("GlassRendererProbe", "selected=$it") },
            searchOpen = search,
            toggleSearch = { search = !search; Log.i("GlassRendererProbe", "search=$search") },
            backdrop = backdrop,
            material = GlassNavigationBarDefaults.material(),
            visible = true,
        )
    }
}

@Composable
@RequiresApi(33)
private fun ModalProbe(scenario: String, blurEnabled: Boolean) {
    var show by remember { mutableStateOf(false) }
    LaunchedEffect(scenario) { delay(500); show = true; Log.i("GlassRendererProbe", "modal=$scenario") }
    GlassReaderOverlayHost(blurEnabled = blurEnabled, overlayTheme = { it() }) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Pattern()
            if (scenario == "popup") {
                ReaderAnchoredPopup(
                    show = show, onDismissRequest = { show = false },
                    minWidth = 220.dp, maxHeight = 340.dp,
                    anchor = { Text("Menu", color = Color.White, fontSize = 20.sp) },
                    content = { ModalProbeContent() },
                )
            }
            if (scenario == "sheet") {
                ReaderBottomSheet(
                    show = show, title = "Âm thanh",
                    onDismissRequest = { show = false },
                ) { ModalProbeContent() }
            }
        }
    }
}

@Composable
private fun ModalProbeContent() {
    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Tốc độ phát", modifier = Modifier.padding(6.dp))
        Box(Modifier.fillMaxWidth().height(72.dp))
        WallpaperCard(Modifier.fillMaxWidth(), insideMargin = PaddingValues(12.dp)) {
            Text("1.0x")
            Box(Modifier.height(40.dp))
        }
        Text("Đóng", modifier = Modifier.padding(6.dp))
    }
}

/** Real search FAB and a deterministic grid, with the same capture and scroll state. */
@Composable
private fun SearchFabProbe() {
    val state = rememberLazyGridState()
    val backdrop = rememberLayerBackdrop()
    val scrollBehavior = MiuixScrollBehavior()
    var headerExpanded by remember { mutableStateOf(false) }
    LaunchedEffect(scrollBehavior) {
        scrollBehavior.state.heightOffsetLimit = -100f
        scrollBehavior.state.heightOffset = -100f
    }
    LaunchedEffect(state) {
        snapshotFlow { state.canScrollBackward }.collect {
            Log.i("GlassRendererProbe", "searchScrolled=$it")
        }
    }
    CompositionLocalProvider(LocalHeaderBackdrop provides backdrop, LocalReaderBlurEnabled provides true) {
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().layerBackdrop(backdrop).collapseHeaderOnScroll(
                scrollBehavior = scrollBehavior, controlExpanded = headerExpanded, smooth = true,
                onCollapse = { headerExpanded = false }, onExpand = { headerExpanded = true },
            )) {
                Pattern()
                LazyVerticalGrid(
                    columns = GridCells.Fixed(1), state = state,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(40) { i ->
                        Box(Modifier.fillMaxWidth().height(104.dp).background(Color.White.copy(alpha = .30f)),
                            contentAlignment = Alignment.CenterStart) {
                            Text("Truyện ${i + 1}", modifier = Modifier.padding(12.dp), color = Color.Black)
                        }
                    }
                }
            }
            SearchScrollToTopFab(state, Modifier.align(Alignment.BottomEnd).padding(18.dp), smooth = true,
                onReturnToTop = { Log.i("GlassRendererProbe", "searchReturnCallback=${state.firstVisibleItemIndex}:${state.firstVisibleItemScrollOffset} expanded=$headerExpanded") })
        }
    }
}

@Composable
private fun SliderResetProbe() {
    var value by remember { mutableIntStateOf(100) }
    Column(Modifier.fillMaxWidth().padding(24.dp)) {
        MaterialSlider(ReaderTip.Corner, value, 25..200, onSave = {
            Log.i("GlassRendererProbe", "sliderSaved=$value")
        }, onChange = { value = it })
        Text("Đổi giá trị", Modifier.clickable { value = 130 }.padding(16.dp))
    }
}

/** Production sheet/dialog/popup with a backdrop containing detailed bright and dark objects. */
@Composable
@RequiresApi(33)
private fun LayeredModalProbe(scenario: String, blurEnabled: Boolean) {
    var show by remember { mutableStateOf(false) }
    LaunchedEffect(scenario) { delay(500); show = true; Log.i("GlassRendererProbe", "layerModal=$scenario") }
    GlassReaderOverlayHost(blurEnabled = blurEnabled, overlayTheme = { it() }) {
        val rawBackdrop = com.novel.book.app.presentation.LocalOverlayBackdrop.current
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Pattern()
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceEvenly) {
                repeat(8) {
                    Text("RAW PAGE  •  PLAY  ⏵", modifier = Modifier.fillMaxWidth().padding(4.dp),
                        color = if (it % 2 == 0) Color.Black else Color.White, fontSize = 28.sp)
                }
            }
            when (scenario) {
                "layerSheet" -> ReaderBottomSheet(show = show, title = "Điều khiển", onDismissRequest = { show = false }) { LayeredModalContent(rawBackdrop = rawBackdrop) }
                "layerDialog" -> ReaderDialog(show = show, title = "Điều khiển", onDismissRequest = { show = false }) { LayeredModalContent(rawBackdrop = rawBackdrop) }
                "layerPopup" -> ReaderAnchoredPopup(show = show, onDismissRequest = { show = false },
                    minWidth = 260.dp, maxHeight = 420.dp,
                    anchor = { Text("Menu", color = Color.White, fontSize = 20.sp) },
                    content = { LayeredModalContent(rawBackdrop = rawBackdrop, compact = true) })
            }
        }
    }
}

@Composable
private fun Modifier.logProbeBounds(label: String): Modifier {
    var coordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    LaunchedEffect(coordinates) {
        val c = coordinates ?: return@LaunchedEffect
        // Re-evaluate after the translated overlay settles; use actual window coords.
        repeat(3) {
            delay(800)
            if (c.isAttached) {
                val b = c.boundsInWindow()
                if (!b.isEmpty) Log.i("GlassRendererProbe", "layerBounds=$label:${b.left.toInt()},${b.top.toInt()},${b.right.toInt()},${b.bottom.toInt()}")
            }
        }
    }
    return onGloballyPositioned { coordinates = it }
}

@Composable
private fun LayeredModalContent(rawBackdrop: Backdrop?, compact: Boolean = false) {
    val innerScope = LocalModalGlassContent.current
    val processed = LocalModalSurfaceBackdrop.current
    val raw = rawBackdrop
    LaunchedEffect(innerScope, processed, raw) {
        Log.i("GlassRendererProbe", "layerScope=$innerScope processed=${processed != null} independent=${processed !== raw}")
    }
    Column(Modifier.fillMaxWidth().padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Same source region, first an unadorned sheet band, then a real card;
        // no foreground text in these bands so visual contrast can be measured.
        Box(Modifier.fillMaxWidth().height(42.dp).logProbeBounds("outer"))
        WallpaperCard(Modifier.fillMaxWidth().logProbeBounds("inner"), insideMargin = PaddingValues(0.dp)) {
            Box(Modifier.fillMaxWidth().height(64.dp))
        }
        ReaderSearchField(query = "", onQueryChange = {}, label = "Tên chương")
        ReaderFilterTabs(tabs = listOf("Tất cả", "Đã nghe"), selectedTabIndex = 0, onTabSelected = {})
        if (!compact) {
            ReaderMaterialSurface(shape = RoundedCornerShape(20.dp), color = MiuixTheme.colorScheme.surfaceContainer) {
                Text("Âm lượng 100%", modifier = Modifier.padding(12.dp))
            }
        }
    }
}
