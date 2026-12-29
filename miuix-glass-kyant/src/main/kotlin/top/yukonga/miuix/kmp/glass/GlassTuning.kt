package top.yukonga.miuix.kmp.glass

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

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

/** Frosted card sliders are absolute rather than percentages of a native recipe. */
@Immutable
data class FrostedMaterialTuning(
    val blur: Int = 35,
    val opacity: Int = 80,
)

val LocalFrostedMaterialTuning = staticCompositionLocalOf { FrostedMaterialTuning() }

/** Preserve the existing card response while sharing it with larger modal panels. */
fun frostedRadiusDp(blur: Int): Dp =
    (if (blur <= 35) blur.coerceAtLeast(0).toFloat()
     else 35f + (blur.coerceAtMost(100) - 35) * 35f / 65f).dp

@Composable
internal fun tunedGlassCorner(radius: Dp): Dp = radius * (LocalGlassTuning.current.corner / 100f)
