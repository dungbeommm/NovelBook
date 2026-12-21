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
    val cardBlur: Int = 35,
    val cardOpacity: Int = MAX_WALLPAPER_CARD_OPACITY,
)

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
            cardBlur = preferences.getInt("cardBlur", 35),
            cardOpacity = preferences.getInt("cardOpacity", MAX_WALLPAPER_CARD_OPACITY)
                .coerceIn(0, MAX_WALLPAPER_CARD_OPACITY),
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
        val updated = change(options)
        val next = updated.copy(cardOpacity = updated.cardOpacity.coerceIn(0, MAX_WALLPAPER_CARD_OPACITY))
        preferences.edit()
            .putBoolean("enabled", next.enabled)
            .putString("kind", next.kind.name)
            .putBoolean("animated", next.animated)
            .putInt("blur", next.blur)
            .putInt("dim", next.dim)
            .putInt("cardBlur", next.cardBlur)
            .putInt("cardOpacity", next.cardOpacity)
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
)

internal class WallpaperViewport {
    var bounds by mutableStateOf(Rect.Zero)
}

internal val LocalReaderWallpaper = staticCompositionLocalOf<WallpaperScene?> { null }
internal val LocalPageWallpaperBackdrop = staticCompositionLocalOf<LayerBackdrop?> { null }
internal val LocalFixedWallpaperBackdrop = staticCompositionLocalOf<LayerBackdrop?> { null }
private val LocalWallpaperMotion = staticCompositionLocalOf<() -> Float> { { 0f } }

@Composable
internal fun ProvideReaderWallpaper(
    refreshSignal: () -> Float,
    animate: Boolean,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current.applicationContext
    val state = remember(context) { ReaderWallpaperState(context) }
    val options = state.options
    val effect = options.kind.takeIf { options.enabled && it != WallpaperKind.IMAGE }
    val showImage = state.hasImage && options.enabled && options.kind == WallpaperKind.IMAGE
    val original by produceState<Bitmap?>(null, state, state.imageRevision, showImage) {
        value = if (showImage) state.decode() else null
    }
    val surface = MiuixTheme.colorScheme.surface
    val accent = MiuixTheme.colorScheme.primary
    val fallback = remember(effect, surface, accent) { effect?.let { staticWallpaper(it, surface, accent) } }
    val source = if (showImage) original else fallback
    val supportsEffects = isRuntimeShaderSupported()
    val useShader = LocalReaderBlurEnabled.current && supportsEffects
    val background = if (useShader) source else rememberWallpaperBlur(source, options.blur)
    val cardBlur = state.options.cardBlur
    val extraBlur = (state.options.blur + cardBlur).coerceAtMost(100)
    val cardBackground = if (!useShader && cardBlur > 0 && extraBlur != state.options.blur) {
        rememberWallpaperBlur(source, extraBlur)
    } else null
    val viewport = remember(state) { WallpaperViewport() }
    val scene = remember(state, background, cardBackground, viewport, useShader) {
        WallpaperScene(state, background, cardBackground, viewport, useShader)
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
            onDrawBehind { drawRect(Color.Black.copy(alpha = scene.state.options.dim / 100f)) }
        })
    }
}

@Composable
internal fun BoxScope.ReaderWallpaperLayer(modifier: Modifier = Modifier) {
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
                    // Invalidate the sample as the pager or its enclosing region moves.
                    motion()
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
                                drawRect(Color.Black.copy(alpha = scene.state.options.dim / 100f))
                            }
                        }
                    }
                }
            },
    )
}

@Composable
internal fun wallpaperMaterial(color: Color): Modifier {
    val scene = LocalReaderWallpaper.current ?: return Modifier
    val source = LocalPageWallpaperBackdrop.current
    val opacity = scene.state.options.cardOpacity / 100f
    val blur = scene.state.options.cardBlur
    if (source != null && blur > 0) {
        return Modifier.cardTexture(source, color, blur, opacity)
    }
    val bitmap = scene.cardBackground
    if (bitmap == null) {
        return Modifier.drawWithCache {
            onDrawBehind { drawRect(color.copy(alpha = color.alpha * scene.state.options.cardOpacity / 100f)) }
        }
    }
    val position = remember { mutableStateOf<Offset?>(null) }
    return Modifier.onGloballyPositioned { position.value = it.positionInWindow() }.drawWithCache {
        val paint = Paint(Paint.FILTER_BITMAP_FLAG)
        val target = RectF()
        onDrawBehind {
            val origin = position.value
            val bounds = scene.viewport.bounds
            if (origin != null && bounds.width > 0f && bounds.height > 0f) {
                clipRect {
                    drawWallpaperCrop(bitmap, paint, target, bounds.width, bounds.height, bounds.left - origin.x, bounds.top - origin.y)
                    drawRect(Color.Black.copy(alpha = scene.state.options.dim / 100f))
                }
            }
            drawRect(color.copy(alpha = color.alpha * scene.state.options.cardOpacity / 100f))
        }
    }
}

@Composable
internal fun Modifier.cardTexture(backdrop: Backdrop, color: Color, blur: Int, opacity: Float): Modifier {
    val radius = 60f * blur / 35f
    return textureBlur(
        backdrop = backdrop,
        shape = RectangleShape,
        blurRadiusX = radius,
        blurRadiusY = radius,
        colors = BlurDefaults.blurColors(
            blendColors = listOf(BlendColorEntry(color.copy(alpha = color.alpha * opacity), BlurBlendMode.SrcOver)),
        ),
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
    val pressFeedback = if (onClick != null || onLongPress != null) PressFeedbackType.Sink else PressFeedbackType.None
    if (LocalReaderWallpaper.current?.background == null || colors.color.alpha == 0f) {
        Card(
            modifier, cornerRadius, insideMargin, colors,
            pressFeedbackType = pressFeedback,
            onClick = onClick, onLongPress = onLongPress, content = content,
        )
        return
    }
    Card(
        modifier = modifier,
        cornerRadius = cornerRadius,
        insideMargin = PaddingValues(),
        colors = colors.copy(color = Color.Transparent),
        pressFeedbackType = pressFeedback,
        onClick = onClick,
        onLongPress = onLongPress,
    ) {
        Column(Modifier.fillMaxWidth().then(wallpaperMaterial(colors.color)).padding(insideMargin), content = content)
    }
}

@Composable
internal fun WallpaperSurface(modifier: Modifier, shape: Shape, color: Color, content: @Composable () -> Unit) {
    val active = LocalReaderWallpaper.current?.background != null && color.alpha > 0f
    Surface(modifier = modifier, shape = shape, color = if (active) Color.Transparent else color) {
        if (active) Box(Modifier.fillMaxWidth().then(wallpaperMaterial(color))) { content() }
        else content()
    }
}
