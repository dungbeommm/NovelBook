package top.yukonga.miuix.kmp.glass

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported

/** Only the rendered material of the nearest outer modal, never its contents. */
val LocalModalSurfaceBackdrop = staticCompositionLocalOf<Backdrop?> { null }
val LocalModalGlassContent = staticCompositionLocalOf { false }

/**
 * Native Miuix capture on an empty background sibling. The backdrop is
 * always independent of header and body controls. The original renderer
 * handles coordinates, inverse transforms, resource resets and cycle guards.
 */
internal class ModalGlassCapture(val backdrop: LayerBackdrop) {
    fun captureBackground(): Modifier = Modifier.layerBackdrop(backdrop)
}

@Composable
internal fun rememberModalGlassCapture(liveBackdrop: Backdrop?): ModalGlassCapture? {
    if (liveBackdrop == null || !isRuntimeShaderSupported()) return null
    val layer = rememberLayerBackdrop()
    return remember(layer) { ModalGlassCapture(layer) }
}

@Composable
internal fun ModalGlassContent(capture: ModalGlassCapture?, content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalModalSurfaceBackdrop provides capture?.backdrop,
        LocalModalGlassContent provides true,
        content = content,
    )
}

/** Dense inner optics relative to selected knobs, with all dispersion removed. */
internal fun GlassTuning.modalInnerTuning() = copy(
    opacity = (opacity + 50).coerceAtMost(200),
    refraction = (refraction * 0.38f).toInt(),
    depth = (depth * 0.45f).toInt(),
    edge = (edge * 0.70f).toInt(),
    dispersion = false,
)
