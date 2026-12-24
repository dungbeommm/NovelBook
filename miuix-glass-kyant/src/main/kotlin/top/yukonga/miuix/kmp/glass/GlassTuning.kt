package top.yukonga.miuix.kmp.glass

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** Relative factors retain the native material recipe and geometry at 100%. */
@Immutable
data class GlassTuning(
    val corner: Int = 100,
    val blur: Int = 100,
    val opacity: Int = 100,
    val saturation: Int = 100,
    val refraction: Int = 100,
    val depth: Int = 100,
    val edge: Int = 100,
    val edgeBlur: Int = 100,
    val light: Int = 100,
    val angle: Int = 0,
    val falloff: Int = 100,
    val shadow: Int = 100,
    val dispersion: Boolean = true,
    val tint: Int? = null,
    val edgeColor: Int? = null,
) {
    internal val tintColor: Color? get() = tint?.let(::Color)
    internal val rimColor: Color? get() = edgeColor?.let(::Color)
}
val LocalGlassTuning = staticCompositionLocalOf { GlassTuning() }
