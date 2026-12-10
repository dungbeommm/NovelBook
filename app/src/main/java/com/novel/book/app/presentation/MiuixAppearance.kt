package com.novel.book.app.presentation

import android.os.Build
import androidx.annotation.ChecksSdkIntAtLeast
import androidx.compose.runtime.Composable
import com.novel.book.app.presentation.theme.LocalMiuixAppearance
import org.json.JSONObject
import top.yukonga.miuix.kmp.theme.ThemeColorSpec
import top.yukonga.miuix.kmp.theme.ThemePaletteStyle

enum class MiuixPagerGesture(val label: String) {
    DEFAULT("Mặc định"),
    CROSS_AXIS("Chéo trục (Cross-Axis)"),
}

data class MiuixAppearance(
    val paletteStyle: ThemePaletteStyle = ThemePaletteStyle.TonalSpot,
    val colorSpec: ThemeColorSpec = ThemeColorSpec.Spec2021,
    val squircle: Boolean = true,
    val scrollEndHaptic: Boolean = true,
    val swipePages: Boolean = true,
    val pagerGesture: MiuixPagerGesture = MiuixPagerGesture.DEFAULT,
    val scalePercent: Int = 100,
    val cornerClip: Boolean = true,
    val dim: Boolean = true,
    val blockInput: Boolean = true,
    val swipeBack: Boolean = true,
    val glass: Boolean = true,
) {
    internal fun toJson(): JSONObject = JSONObject()
        .put("paletteStyle", paletteStyle.name)
        .put("colorSpec", colorSpec.name)
        .put("squircle", squircle)
        .put("scrollEndHaptic", scrollEndHaptic)
        .put("swipePages", swipePages)
        .put("pagerGesture", pagerGesture.name)
        .put("scalePercent", scalePercent)
        .put("cornerClip", cornerClip)
        .put("dim", dim)
        .put("blockInput", blockInput)
        .put("swipeBack", swipeBack)
        .put("glass", glass)

    companion object {
        internal val scaleRange = 85..115

        internal fun fromJson(json: JSONObject): MiuixAppearance {
            val defaults = MiuixAppearance()
            return MiuixAppearance(
                paletteStyle = json.enumValue("paletteStyle", defaults.paletteStyle),
                colorSpec = json.enumValue("colorSpec", defaults.colorSpec),
                squircle = json.optBoolean("squircle", defaults.squircle),
                scrollEndHaptic = json.optBoolean("scrollEndHaptic", defaults.scrollEndHaptic),
                swipePages = json.optBoolean("swipePages", defaults.swipePages),
                pagerGesture = json.enumValue("pagerGesture", defaults.pagerGesture),
                scalePercent = json.optInt("scalePercent", defaults.scalePercent).coerceIn(scaleRange),
                cornerClip = json.optBoolean("cornerClip", defaults.cornerClip),
                dim = json.optBoolean("dim", defaults.dim),
                blockInput = json.optBoolean("blockInput", defaults.blockInput),
                swipeBack = json.optBoolean("swipeBack", defaults.swipeBack),
                glass = json.optBoolean("glass", defaults.glass),
            )
        }
    }
}

private inline fun <reified T : Enum<T>> JSONObject.enumValue(key: String, fallback: T): T =
    enumValues<T>().firstOrNull { it.name == optString(key) } ?: fallback

internal fun PlayerViewModel.updateMiuixAppearance(change: (MiuixAppearance) -> MiuixAppearance) {
    updateUiState { it.copy(miuixAppearance = change(it.miuixAppearance)) }
    persist()
}

@ChecksSdkIntAtLeast(api = Build.VERSION_CODES.TIRAMISU)
internal fun supportsMiuixGlass(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

@ChecksSdkIntAtLeast(api = Build.VERSION_CODES.TIRAMISU)
@Composable
internal fun useMiuixGlass(): Boolean = supportsMiuixGlass() && LocalMiuixAppearance.current.glass
