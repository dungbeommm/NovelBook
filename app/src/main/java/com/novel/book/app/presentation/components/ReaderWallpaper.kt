package com.novel.book.app.presentation.components

import top.yukonga.miuix.kmp.utils.PressFeedbackType
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.util.AtomicFile
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.novel.book.app.presentation.ReaderInterfaceMode
import com.novel.book.app.presentation.theme.LocalMiuixAppearance
import com.novel.book.app.presentation.theme.LocalUiStyleConfig
import com.novel.book.app.presentation.useGlassCards
import top.yukonga.miuix.kmp.glass.glassPanel
import top.yukonga.miuix.kmp.glass.LocalModalGlassContent
import top.yukonga.miuix.kmp.glass.LocalModalSurfaceBackdrop
import top.yukonga.miuix.kmp.glass.frostedBackdropMaterial
import top.yukonga.miuix.kmp.glass.frostedRadiusDp
import top.yukonga.miuix.kmp.glass.GlassNavigationBarDefaults
import top.yukonga.miuix.kmp.material.GlassColorBlendMode
import top.yukonga.miuix.kmp.material.GlassColorLayer
import top.yukonga.miuix.kmp.material.GlassMaterials
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.basic.SurfaceDefaults
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onLayoutRectChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import com.novel.book.app.presentation.LocalReaderBlurEnabled
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import coil.imageLoader
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.request.SuccessResult
import coil.size.Scale
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardColors
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurBlendMode
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal const val MAX_WALLPAPER_CARD_OPACITY = 80

internal data class WallpaperOptions(
    val enabled: Boolean = true,
    val kind: WallpaperKind = WallpaperKind.IMAGE,
    val animated: Boolean = true,
    val blur: Int = 0,
    val dim: Int = 0,
    val lightOverlay: Boolean = false,
) {
    // A theme-colored veil belongs to the selected photo only, not shader
    // wallpaper or an empty/disabled image slot.
    fun lightOverlayAlpha(hasDecodedPhoto: Boolean, isDark: Boolean): Float =
        if (lightOverlay && enabled && kind == WallpaperKind.IMAGE && hasDecodedPhoto && !isDark) 0.35f
        else 0f
}

internal class ReaderWallpaperState(private val context: Context) {
    private val storageName = "main_wallpaper"
    private val preferences = context.getSharedPreferences(storageName, Context.MODE_PRIVATE)
    private val image = AtomicFile(File(context.filesDir, "$storageName.jpg"))
    private val imageLock = Mutex()
    var options by mutableStateOf(
        WallpaperOptions(
            enabled = preferences.getBoolean("enabled", true),
            kind = WallpaperKind.entries.firstOrNull { it.name == preferences.getString("kind", null) }
                ?: WallpaperKind.IMAGE,
            animated = preferences.getBoolean("animated", true),
            blur = preferences.getInt("blur", 0),
            dim = preferences.getInt("dim", 0),
            lightOverlay = preferences.getBoolean("light_overlay", false),
        ),
    )
        private set
    var hasImage by mutableStateOf(image.baseFile.isFile)
        private set
    var imageRevision by mutableIntStateOf(0)
        private set

    var palettes by mutableStateOf(
        WallpaperKind.entries.associateWith { kind ->
            kind.colorSlots.mapNotNull { slot ->
                preferences.getString(colorPreferenceKey(kind, slot), null)
                    ?.toIntOrNull()?.let { slot to it }
            }.toMap()
        },
    )
        private set

    fun setWallpaperColor(kind: WallpaperKind, slot: WallpaperColorSlot, argb: Int) {
        require(slot in kind.colorSlots)
        preferences.edit().putString(colorPreferenceKey(kind, slot), argb.toString()).apply()
        palettes = palettes + (kind to (palettes[kind].orEmpty() + (slot to argb)))
    }

    fun resetWallpaperColors(kind: WallpaperKind) {
        preferences.edit().apply {
            for (slot in kind.colorSlots) remove(colorPreferenceKey(kind, slot))
        }.apply()
        palettes = palettes - kind
    }

    private fun colorPreferenceKey(kind: WallpaperKind, slot: WallpaperColorSlot): String =
        "color_${kind.name}_${slot.name}"

    fun update(change: (WallpaperOptions) -> WallpaperOptions) {
        val next = change(options)
        preferences.edit()
            .putBoolean("enabled", next.enabled)
            .putString("kind", next.kind.name)
            .putBoolean("animated", next.animated)
            .putInt("blur", next.blur)
            .putInt("dim", next.dim)
            .putBoolean("light_overlay", next.lightOverlay)
            .apply()
        options = next
    }

    suspend fun import(uri: Uri) {
        withContext(Dispatchers.IO) {
            val request = ImageRequest.Builder(context)
                .data(uri)
                .size(1600)
                .scale(Scale.FIT)
                .allowHardware(false)
                .memoryCachePolicy(CachePolicy.DISABLED)
                .diskCachePolicy(CachePolicy.DISABLED)
                .build()
            val result = context.imageLoader.execute(request) as? SuccessResult
            val bitmap = (result?.drawable as? BitmapDrawable)?.bitmap
                ?: throw IOException("Không đọc được ảnh đã chọn.")
            imageLock.withLock {
                val stream = image.startWrite()
                try {
                    if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 92, stream)) {
                        throw IOException("Không lưu được hình nền.")
                    }
                    image.finishWrite(stream)
                } catch (error: Throwable) {
                    image.failWrite(stream)
                    throw error
                }
            }
        }
        hasImage = true
        imageRevision++
        update { it.copy(enabled = true, kind = WallpaperKind.IMAGE) }
    }

    suspend fun remove() {
        withContext(Dispatchers.IO) { imageLock.withLock { image.delete() } }
        hasImage = false
        imageRevision++
    }

    suspend fun decode(): Bitmap? = withContext(Dispatchers.IO) {
        imageLock.withLock {
            try {
                image.openRead().use { BitmapFactory.decodeStream(it) }
            } catch (_: IOException) {
                null
            }
        }
    }
}

internal class WallpaperScene(
    val state: ReaderWallpaperState,
    val background: Bitmap?,
    val cardBackground: Bitmap?,
    val viewport: WallpaperViewport,
    val useShader: Boolean,
    val lightOverlayColor: Color,
)

internal class WallpaperViewport {
    var bounds by mutableStateOf(Rect.Zero)
}

internal val LocalReaderWallpaper = staticCompositionLocalOf<WallpaperScene?> { null }
internal val LocalPageWallpaperBackdrop = staticCompositionLocalOf<Backdrop?> { null }
internal val LocalFixedWallpaperBackdrop = staticCompositionLocalOf<LayerBackdrop?> { null }
private val LocalWallpaperMotion = staticCompositionLocalOf<() -> Float> { { 0f } }

@Composable
internal fun ProvideReaderWallpaper(
    refreshSignal: () -> Float,
    animate: Boolean,
    content: @Composable () -> Unit,
) {
    val safe = com.novel.book.app.engine.RenderRecovery.restricted
    val context = LocalContext.current.applicationContext
    val state = remember(context) { ReaderWallpaperState(context) }
    val options = if (safe) state.options.copy(enabled = false) else state.options
    val effect = options.kind.takeIf { options.enabled && it != WallpaperKind.IMAGE }
    val showImage = state.hasImage && options.enabled && options.kind == WallpaperKind.IMAGE
    val original by produceState<Bitmap?>(null, state, state.imageRevision, showImage) {
        value = if (showImage) state.decode() else null
    }
    val surface = MiuixTheme.colorScheme.surface
    val accent = MiuixTheme.colorScheme.primary
    val fallback = remember(effect, surface, accent) { effect?.let { staticWallpaper(it, surface, accent) } }
    val source = if (safe) null else if (showImage) original else fallback
    val supportsEffects = !safe && isRuntimeShaderSupported()
    val style = LocalMiuixAppearance.current
    val useShader = (LocalReaderBlurEnabled.current || useGlassCards()) && supportsEffects
    val background = if (useShader) source else rememberWallpaperBlur(source, options.blur)
    val cardBlur = style.frostedCardBlur
    val extraBlur = (state.options.blur + cardBlur).coerceAtMost(100)
    val cardBackground = if (style.effectiveInterfaceMode == ReaderInterfaceMode.FROSTED_GLASS && !useShader && cardBlur > 0 && extraBlur != state.options.blur) {
        rememberWallpaperBlur(source, extraBlur)
    } else null
    val viewport = remember(state) { WallpaperViewport() }
    // Resolve at the actual wallpaper root. Even a player with an independent
    // flow theme must sample the same wallpaper pixels as the rest of the app.
    val lightOverlayColor = surface.copy(alpha = options.lightOverlayAlpha(
        hasDecodedPhoto = showImage && original != null,
        isDark = LocalUiStyleConfig.current.isDark,
    ))
    val scene = remember(state, background, cardBackground, viewport, useShader, lightOverlayColor) {
        WallpaperScene(state, background, cardBackground, viewport, useShader, lightOverlayColor)
    }
    val backdrop = if (background != null && (useShader || (effect != null && supportsEffects))) rememberLayerBackdrop(backgroundColor = surface) else null
    val motion by rememberUpdatedState(refreshSignal)
    val readMotion = remember { { motion() } }
    CompositionLocalProvider(
        LocalReaderWallpaper provides scene,
        LocalFixedWallpaperBackdrop provides backdrop,
        LocalWallpaperMotion provides readMotion,
    ) {
        Box(Modifier.fillMaxSize()) {
            if (background != null) {
                FixedReaderWallpaper(
                    modifier = if (backdrop == null) Modifier else Modifier.layerBackdrop(backdrop),
                    effect = effect,
                    animate = animate && options.animated,
                )
            }
            content()
        }
    }
}

@Composable
private fun rememberWallpaperBlur(source: Bitmap?, strength: Int): Bitmap? {
    if (source == null || strength == 0) return source
    val blurred by produceState<Bitmap?>(null, source, strength) {
        value = withContext(Dispatchers.Default) {
            val scale = (336f / maxOf(source.width, source.height)).coerceAtMost(1f)
            val sampled = Bitmap.createScaledBitmap(
                source, (source.width * scale).toInt().coerceAtLeast(1), (source.height * scale).toInt().coerceAtLeast(1), true,
            )
            try {
                blurBitmapWithBoxPasses(sampled, (strength / 4f).toInt().coerceIn(1, 25))
            } finally {
                if (sampled !== source) sampled.recycle()
            }
        }
    }
    return blurred ?: source
}

@Composable
internal fun wallpaperSurfaceColor(color: Color): Color =
    if (LocalReaderWallpaper.current?.background != null) Color.Transparent else color

@Composable
private fun BoxScope.FixedReaderWallpaper(modifier: Modifier, effect: WallpaperKind?, animate: Boolean) {
    val scene = LocalReaderWallpaper.current ?: return
    val bitmap = scene.background ?: return
    val strength = scene.state.options.blur / 100f
    val radius = 100f * strength * (1f + 7f * strength * strength) / 8f
    val surface = MiuixTheme.colorScheme.surface
    val blurSource = if (scene.useShader && radius > 0f) rememberLayerBackdrop(backgroundColor = surface) else null
    Box(
        Modifier.matchParentSize()
            .then(modifier)
            .onGloballyPositioned { scene.viewport.bounds = it.boundsInWindow() },
    ) {
        Box(
            Modifier.matchParentSize()
                .then(if (blurSource == null) Modifier else Modifier.layerBackdrop(blurSource))
                .drawWithCache {
                    val paint = Paint(Paint.FILTER_BITMAP_FLAG)
                    val target = RectF()
                    onDrawBehind {
                        drawRect(surface)
                        drawWallpaperCrop(bitmap, paint, target, size.width, size.height, 0f, 0f)
                    }
                },
        ) {
            if (effect != null && isRuntimeShaderSupported()) {
                key(effect) {
                    ReaderWallpaperEffect(effect, animate, scene.state.palettes[effect].orEmpty())
                }
            }
        }
        if (blurSource != null) {
            Box(
                Modifier.matchParentSize().textureBlur(
                    backdrop = blurSource,
                    shape = RectangleShape,
                    blurRadiusX = radius,
                    blurRadiusY = radius,
                    noiseCoefficient = 0f,
                ),
            )
        }
        Box(Modifier.matchParentSize().drawWithCache {
            onDrawBehind { drawWallpaperOverlays(scene) }
        })
    }
}

// Only draw on raw wallpaper pixels (after their blur). Captured backdrops
// already include these overlays, so sampling the fixed layer must not add them again.
private fun DrawScope.drawWallpaperOverlays(scene: WallpaperScene) {
    drawRect(Color.Black.copy(alpha = scene.state.options.dim / 100f))
    if (scene.lightOverlayColor.alpha > 0f) drawRect(scene.lightOverlayColor)
}

@Composable
internal fun BoxScope.ReaderWallpaperLayer(modifier: Modifier = Modifier, trackPagerMotion: Boolean = true) {
    val scene = LocalReaderWallpaper.current ?: return
    val bitmap = scene.background ?: return
    val backdrop = LocalFixedWallpaperBackdrop.current
    val motion = LocalWallpaperMotion.current
    var coordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var positionInRoot by remember { mutableStateOf(IntOffset.Zero) }
    Box(
        Modifier.matchParentSize()
            .then(modifier)
            .onGloballyPositioned { coordinates = it }
            .onLayoutRectChanged(throttleMillis = 0, debounceMillis = 0) { positionInRoot = it.positionInRoot }
            .drawWithCache {
                val paint = Paint(Paint.FILTER_BITMAP_FLAG)
                val target = RectF()
                onDrawBehind {
                    // Moving page regions still invalidate their wallpaper sample. A fixed
                    // sibling outside the pager has no changing coordinates to resample.
                    if (trackPagerMotion) motion()
                    @Suppress("UNUSED_VARIABLE")
                    val regionPosition = positionInRoot
                    val region = coordinates?.takeIf { it.isAttached } ?: return@onDrawBehind
                    clipRect {
                        if (backdrop != null) {
                            with(backdrop) {
                                drawBackdrop(density = this@onDrawBehind, coordinates = region)
                            }
                        } else {
                            val bounds = scene.viewport.bounds
                            if (bounds.width > 0f && bounds.height > 0f) {
                                val origin = region.positionInWindow()
                                drawWallpaperCrop(bitmap, paint, target, bounds.width, bounds.height, bounds.left - origin.x, bounds.top - origin.y)
                                drawWallpaperOverlays(scene)
                            }
                        }
                    }
                }
            },
    )
}

/**
 * One shared material for cards and control surfaces. It samples only the
 * independent wallpaper/background layer, never content recorded by itself.
 * A solid source works when there is no image or shader (the optical material
 * still has its real rim/tint; flat pixels naturally have no visible distortion).
 */
internal val LocalInsideReaderMaterial = staticCompositionLocalOf { false }

@Composable
internal fun rememberSolidMaterialBackdrop(color: Color): Backdrop = remember(color) {
    object : Backdrop {
        override val isCoordinatesDependent: Boolean = false
        override fun DrawScope.drawBackdrop(
            density: Density,
            coordinates: LayoutCoordinates?,
            layerBlock: (GraphicsLayerScope.() -> Unit)?,
            downscaleFactor: Float,
        ) {
            val padding = when (density) {
                is top.yukonga.miuix.kmp.blur.BackdropEffectScope -> density.padding
                is com.kyant.backdrop.BackdropEffectScope -> density.padding
                else -> 0f
            } / downscaleFactor
            drawRect(color, topLeft = Offset(-padding, -padding),
                size = Size(size.width + 2f * padding, size.height + 2f * padding))
        }
    }
}

private fun asGlassShape(shape: Shape): GlassShape = when (shape) {
    is GlassShape -> shape
    is CornerBasedShape -> GlassShape(shape.topStart, shape.topEnd, shape.bottomEnd, shape.bottomStart)
    else -> GlassShape(16.dp)
}

@Composable
internal fun wallpaperMaterial(
    color: Color,
    shape: Shape = RoundedCornerShape(16.dp),
    explicitBackdrop: Backdrop? = null,
    cardTuning: Boolean = true,
): Modifier {
    val appearance = LocalMiuixAppearance.current
    val mode = appearance.effectiveInterfaceMode
    val tuning = appearance.tuning(mode)
    val tintColor = tuning.tint?.let { Color(it).copy(alpha = color.alpha) } ?: color
    val colors = MiuixTheme.colorScheme
    if (mode == ReaderInterfaceMode.MIUIX || color.alpha <= 0f) return Modifier.background(color, shape)
    val frosted = mode == ReaderInterfaceMode.FROSTED_GLASS
    val blur = if (cardTuning) appearance.frostedCardBlur else 35
    val opacity = (if (cardTuning) appearance.frostedCardOpacity else 80).coerceIn(0, 80) / 100f
    val strokeColor = colors.onSurface.copy(alpha = if (colors.surface.luminance() < 0.5f) 0.13f else 0.09f)
    // Actual modal children sample the rendered panel body only, never the raw
    // page again. The supplied source is recorded outside the child subtree.
    // When it is unavailable, the safe solid theme source keeps rendering stable.
    val inModal = LocalModalGlassContent.current
    val scene = if (inModal) null else LocalReaderWallpaper.current
    val live = if (inModal) LocalModalSurfaceBackdrop.current
        else explicitBackdrop ?: LocalPageWallpaperBackdrop.current ?: LocalFixedWallpaperBackdrop.current
    val solid = rememberSolidMaterialBackdrop(colors.surface)
    if (frosted) {
        val material = if (isRuntimeShaderSupported()) {
            Modifier.cardTexture(live ?: solid, tintColor, blur, opacity, shape)
        } else if (scene?.cardBackground != null && blur > 0) {
            val bitmap = scene.cardBackground
            val position = remember { mutableStateOf<Offset?>(null) }
            Modifier.clip(shape).onGloballyPositioned { position.value = it.positionInWindow() }.drawWithCache {
                val paint = Paint(Paint.FILTER_BITMAP_FLAG)
                val target = RectF()
                onDrawBehind {
                    val origin = position.value
                    val bounds = scene.viewport.bounds
                    if (origin != null && bounds.width > 0f && bounds.height > 0f) {
                        clipRect {
                            drawWallpaperCrop(bitmap, paint, target, bounds.width, bounds.height, bounds.left - origin.x, bounds.top - origin.y)
                            drawWallpaperOverlays(scene)
                        }
                    }
                    drawRect(tintColor.copy(alpha = color.alpha * opacity))
                }
            }
        } else {
            // The blur of a uniform solid is that same color. Only the tint
            // and rim need drawing in this case.
            Modifier.background(tintColor.copy(alpha = color.alpha * opacity), shape)
        }
        return material.border(0.5.dp, strokeColor, shape)
    }
    if (!isRuntimeShaderSupported()) {
        return Modifier.background(color.copy(alpha = color.alpha * 0.58f), shape)
            .border(0.75.dp, strokeColor, shape)
    }
    val dark = colors.surface.luminance() < 0.5f
    val material = remember(dark, color) {
        GlassMaterials.puredThinGlass(dark).copy(
            third = GlassColorLayer(color.copy(alpha = color.alpha * 0.43f), GlassColorBlendMode.SrcOver),
        )
    }
    return Modifier.glassPanel(
        backdrop = live ?: solid,
        shape = asGlassShape(shape),
        material = material,
        stroke = GlassNavigationBarDefaults.stroke(),
        shadow = null,
        // The same native component material goes through the selected
        // renderer; the Kyant mode uses its stronger wide lens recipe.
        shading = true,
    )
}

@Composable
internal fun Modifier.cardTexture(
    backdrop: Backdrop,
    color: Color,
    blur: Int,
    opacity: Float,
    shape: Shape = RectangleShape,
): Modifier {
    // Shared frosted-only knob. Use the same verified source bridge as the
    // liquid mode but only the upstream blur effect; the tint is an explicit
    // draw pass, not a blend shader that could disappear on some GPUs.
    val radius = frostedRadiusDp(blur)
    return frostedBackdropMaterial(
        backdrop = backdrop,
        shape = shape,
        radius = radius,
        tint = color.copy(alpha = color.alpha * opacity.coerceIn(0f, 0.8f)),
    )
}

private fun DrawScope.drawWallpaperCrop(
    bitmap: Bitmap,
    paint: Paint,
    target: RectF,
    width: Float,
    height: Float,
    startX: Float,
    startY: Float,
) {
    val scale = maxOf(width / bitmap.width, height / bitmap.height)
    val imageWidth = bitmap.width * scale
    val imageHeight = bitmap.height * scale
    val left = startX + (width - imageWidth) / 2
    val top = startY + (height - imageHeight) / 2
    target.set(left, top, left + imageWidth, top + imageHeight)
    drawContext.canvas.nativeCanvas.drawBitmap(bitmap, null, target, paint)
}

@Composable
internal fun WallpaperCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = CardDefaults.CornerRadius,
    insideMargin: PaddingValues = CardDefaults.InsideMargin,
    colors: CardColors = CardDefaults.defaultColors(),
    onClick: (() -> Unit)? = null,
    onLongPress: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val tunedCorner = cornerRadius * (LocalMiuixAppearance.current.tuning().corner / 100f)
    val pressFeedback = if (onClick != null || onLongPress != null) PressFeedbackType.Sink else PressFeedbackType.None
    if (!useGlassCards() || colors.color.alpha == 0f) {
        Card(
            modifier, tunedCorner, insideMargin, colors,
            pressFeedbackType = pressFeedback,
            onClick = onClick, onLongPress = onLongPress, content = content,
        )
        return
    }
    Card(
        modifier = modifier,
        cornerRadius = tunedCorner,
        insideMargin = PaddingValues(),
        colors = colors.copy(color = Color.Transparent),
        pressFeedbackType = pressFeedback,
        onClick = onClick,
        onLongPress = onLongPress,
    ) {
        Column(
            Modifier.fillMaxWidth()
                .then(wallpaperMaterial(colors.color, RoundedCornerShape(tunedCorner)))
                .padding(insideMargin),
        ) {
            val column = this
            CompositionLocalProvider(LocalInsideReaderMaterial provides true) { column.content() }
        }
    }
}

/**
 * Form cards with denser nested controls use the same independently sampled
 * inner material as modal panels. Record only the empty rendered card body;
 * never capture the fields or other children into their own backdrop.
 */
@Composable
internal fun ReaderDenseInnerCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = CardDefaults.CornerRadius,
    insideMargin: PaddingValues = CardDefaults.InsideMargin,
    colors: CardColors = CardDefaults.defaultColors(),
    content: @Composable ColumnScope.() -> Unit,
) {
    if (!useGlassCards() || !isRuntimeShaderSupported() || colors.color.alpha == 0f) {
        WallpaperCard(
            modifier = modifier, cornerRadius = cornerRadius, insideMargin = insideMargin,
            colors = colors, content = content,
        )
        return
    }
    val tunedCorner = cornerRadius * (LocalMiuixAppearance.current.tuning().corner / 100f)
    val renderedBody = wallpaperMaterial(colors.color, RoundedCornerShape(tunedCorner))
    val bodyBackdrop = rememberLayerBackdrop()
    Card(
        modifier = modifier,
        cornerRadius = tunedCorner,
        insideMargin = PaddingValues(),
        colors = colors.copy(color = Color.Transparent),
        pressFeedbackType = PressFeedbackType.None,
    ) {
        Box(Modifier.fillMaxWidth()) {
            Box(
                Modifier.matchParentSize().layerBackdrop(bodyBackdrop).then(renderedBody),
            )
            Column(Modifier.fillMaxWidth().padding(insideMargin)) {
                val column = this
                // These locals select the existing dense child optical recipe;
                // there is no modal window or modal navigation in this card.
                CompositionLocalProvider(
                    LocalInsideReaderMaterial provides true,
                    LocalModalSurfaceBackdrop provides bodyBackdrop,
                    LocalModalGlassContent provides true,
                ) { column.content() }
            }
        }
    }
}

/** A shape scales its original rounded corners, retaining square joins and circular badges. */
private data class TunedCornerSize(val origin: CornerSize, val factor: Float) : CornerSize {
    override fun toPx(shapeSize: Size, density: Density): Float =
        origin.toPx(shapeSize, density) * factor
}

@Composable
internal fun tunedMaterialShape(shape: Shape): Shape {
    val factor = LocalMiuixAppearance.current.tuning().corner / 100f
    return remember(shape, factor) {
        if (factor == 1f || shape === CircleShape || shape !is CornerBasedShape) shape
        else shape.copy(
            topStart = TunedCornerSize(shape.topStart, factor),
            topEnd = TunedCornerSize(shape.topEnd, factor),
            bottomEnd = TunedCornerSize(shape.bottomEnd, factor),
            bottomStart = TunedCornerSize(shape.bottomStart, factor),
        )
    }
}

/** Use one material path for card-like Compose rows that retain custom layout/gestures. */
@Composable
internal fun Modifier.readerCardMaterial(color: Color, corner: Dp): Modifier =
    readerCardMaterial(color, RoundedCornerShape(corner))

@Composable
internal fun Modifier.readerCardMaterial(color: Color, shape: Shape): Modifier {
    val resolved = tunedMaterialShape(shape)
    return clip(resolved).then(wallpaperMaterial(color, resolved))
}

/** Theme-aware noninteractive Miuix surfaces, with existing content color and elevation. */
@Composable
internal fun ReaderMaterialSurface(
    modifier: Modifier = Modifier,
    shape: Shape = SurfaceDefaults.Shape,
    color: Color = MiuixTheme.colorScheme.surface,
    contentColor: Color = MiuixTheme.colorScheme.onSurface,
    border: BorderStroke? = null,
    shadowElevation: Dp = SurfaceDefaults.ShadowElevation,
    content: @Composable () -> Unit,
) {
    val active = useGlassCards() && color.alpha > 0f
    val resolvedShape = tunedMaterialShape(shape)
    Surface(
        modifier = modifier, shape = resolvedShape, color = if (active) Color.Transparent else color,
        contentColor = contentColor, border = border, shadowElevation = shadowElevation,
    ) {
        if (active) {
            Box(Modifier.fillMaxWidth().then(wallpaperMaterial(color, resolvedShape)), propagateMinConstraints = true) {
                CompositionLocalProvider(LocalInsideReaderMaterial provides true, content = content)
            }
        } else content()
    }
}

@Composable
internal fun WallpaperSurface(modifier: Modifier, shape: Shape, color: Color, content: @Composable () -> Unit) =
    ReaderMaterialSurface(modifier = modifier, shape = shape, color = color, content = content)
