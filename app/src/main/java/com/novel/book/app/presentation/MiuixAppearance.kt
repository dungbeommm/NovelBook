package com.novel.book.app.presentation

import org.json.JSONObject
import top.yukonga.miuix.kmp.theme.ThemeColorSpec
import top.yukonga.miuix.kmp.theme.ThemePaletteStyle

enum class MiuixTransition(val label: String) {
    MIUIX("Miuix"),
    EXPANSION("Mở rộng"),
    NONE("Tắt"),
}

data class MiuixAppearance(
    val paletteStyle: ThemePaletteStyle = ThemePaletteStyle.TonalSpot,
    val colorSpec: ThemeColorSpec = ThemeColorSpec.Spec2021,
    val squircle: Boolean = true,
    val scrollEndHaptic: Boolean = true,
    val swipePages: Boolean = true,
    val scalePercent: Int = 100,
    val transition: MiuixTransition = MiuixTransition.MIUIX,
    val cornerClip: Boolean = true,
    val dim: Boolean = true,
    val blockInput: Boolean = true,
    val swipeBack: Boolean = true,
) {
    internal fun toJson(): JSONObject = JSONObject()
        .put("paletteStyle", paletteStyle.name)
        .put("colorSpec", colorSpec.name)
        .put("squircle", squircle)
        .put("scrollEndHaptic", scrollEndHaptic)
        .put("swipePages", swipePages)
        .put("scalePercent", scalePercent)
        .put("transition", transition.name)
        .put("cornerClip", cornerClip)
        .put("dim", dim)
        .put("blockInput", blockInput)
        .put("swipeBack", swipeBack)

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
                scalePercent = json.optInt("scalePercent", defaults.scalePercent).coerceIn(scaleRange),
                transition = json.enumValue("transition", defaults.transition),
                cornerClip = json.optBoolean("cornerClip", defaults.cornerClip),
                dim = json.optBoolean("dim", defaults.dim),
                blockInput = json.optBoolean("blockInput", defaults.blockInput),
                swipeBack = json.optBoolean("swipeBack", defaults.swipeBack),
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
