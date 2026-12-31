package com.novel.book.app.presentation

import android.os.Build
import kotlin.math.roundToInt
import androidx.annotation.ChecksSdkIntAtLeast
import androidx.compose.runtime.Composable
import com.novel.book.app.presentation.theme.LocalMiuixAppearance
import org.json.JSONObject
import top.yukonga.miuix.kmp.glass.GlassTuning
import top.yukonga.miuix.kmp.theme.ThemeColorSpec
import top.yukonga.miuix.kmp.theme.ThemePaletteStyle

enum class MiuixPagerGesture(val label: String) {
    DEFAULT("Mặc định"),
    CROSS_AXIS("Chéo trục (Cross-Axis)"),
}

enum class MiuixDarkStyle(val label: String) {
    ENHANCED("Đậm"),
    MEDIUM("Vừa"),
    GENTLE("Dịu"),
}

enum class MiuixBackdropBlur(val label: String) {
    OFF("Tắt"),
    GAUSSIAN("Gaussian"),
    PROGRESSIVE("Làm mờ tăng dần"),
}

internal const val DEFAULT_GLOBAL_BLUR_DP = 16
internal const val GLOBAL_BLUR_RESUME_KEY = "globalBlurResumeDp"

/** Old releases set the global blur level to zero when just the header was turned off. */
internal fun restoreLegacyGlobalBlurDp(
    appBlur: Int,
    savedHeaderBlur: MiuixBackdropBlur?,
    independentBlurSettings: Boolean,
): Int {
    val level = appBlur.coerceIn(0, 32)
    return if (!independentBlurSettings && appBlur == 0 && savedHeaderBlur == MiuixBackdropBlur.OFF) {
        DEFAULT_GLOBAL_BLUR_DP
    } else level
}

enum class ReaderInterfaceMode(val label: String) {
    MIUIX("Miuix thường"),
    MIUIX_GLASS("Miuix Glass"),
    FROSTED_GLASS("Frosted Glass"),
    KYANT_GLASS("Liquid Glass"),
}

data class MiuixAppearance(
    val paletteStyle: ThemePaletteStyle = ThemePaletteStyle.TonalSpot,
    val colorSpec: ThemeColorSpec = ThemeColorSpec.Spec2021,
    val squircle: Boolean = true,
    val scrollEndHaptic: Boolean = true,
    val swipePages: Boolean = true,
    val pagerGesture: MiuixPagerGesture = MiuixPagerGesture.DEFAULT,
    val scalePercent: Int = 100,
    val autoScale: Boolean = true,
    val backFollowPercent: Int = 100,
    val cornerClip: Boolean = true,
    val dim: Boolean = true,
    val blockInput: Boolean = true,
    val swipeBack: Boolean = true,
    val glass: Boolean = true,
    val kyantGlass: Boolean = false,
    val frostedGlass: Boolean = false,
    val frostedCardBlur: Int = 35,
    val frostedCardOpacity: Int = 80,
    val normalTuning: GlassTuning = GlassTuning(),
    val miuixTuning: GlassTuning = GlassTuning(),
    val frostedTuning: GlassTuning = GlassTuning(),
    val liquidTuning: GlassTuning = GlassTuning(),
    val darkStyle: MiuixDarkStyle = MiuixDarkStyle.ENHANCED,
    val backdropBlur: MiuixBackdropBlur = MiuixBackdropBlur.PROGRESSIVE,
    val storageReminderMiB: Int = 512,
    val globalBlurResumeDp: Int = DEFAULT_GLOBAL_BLUR_DP,
) {
    internal val interfaceMode: ReaderInterfaceMode get() = when {
        kyantGlass -> ReaderInterfaceMode.KYANT_GLASS
        frostedGlass -> ReaderInterfaceMode.FROSTED_GLASS
        glass -> ReaderInterfaceMode.MIUIX_GLASS
        else -> ReaderInterfaceMode.MIUIX
    }

    internal val effectiveInterfaceMode: ReaderInterfaceMode
        get() = if (supportsMiuixGlass()) interfaceMode else ReaderInterfaceMode.MIUIX

    internal fun tuning(mode: ReaderInterfaceMode = effectiveInterfaceMode): GlassTuning = when (mode) {
        ReaderInterfaceMode.MIUIX -> normalTuning
        ReaderInterfaceMode.MIUIX_GLASS -> miuixTuning
        ReaderInterfaceMode.FROSTED_GLASS -> frostedTuning
        ReaderInterfaceMode.KYANT_GLASS -> liquidTuning
    }

    internal fun withTuning(mode: ReaderInterfaceMode, value: GlassTuning) = when (mode) {
        ReaderInterfaceMode.MIUIX -> copy(normalTuning = value)
        ReaderInterfaceMode.MIUIX_GLASS -> copy(miuixTuning = value)
        ReaderInterfaceMode.FROSTED_GLASS -> copy(frostedTuning = value)
        ReaderInterfaceMode.KYANT_GLASS -> copy(liquidTuning = value)
    }

    internal fun resetTuning(mode: ReaderInterfaceMode) =
        withTuning(mode, GlassTuning()).let {
            if (mode == ReaderInterfaceMode.FROSTED_GLASS) it.copy(frostedCardBlur = 35, frostedCardOpacity = 80)
            else it
        }

    internal fun withInterfaceMode(mode: ReaderInterfaceMode) = copy(
        glass = mode != ReaderInterfaceMode.MIUIX,
        kyantGlass = mode == ReaderInterfaceMode.KYANT_GLASS,
        frostedGlass = mode == ReaderInterfaceMode.FROSTED_GLASS,
    )

    /** The global effect switch remembers the previous quality; the header choice stays independent. */
    internal fun withGlobalBlurEnabled(currentDp: Int, enabled: Boolean): Pair<Int, MiuixAppearance> {
        val resumeDp = (currentDp.takeIf { it > 0 } ?: globalBlurResumeDp).coerceIn(1, 32)
        return (if (enabled) resumeDp else 0) to copy(globalBlurResumeDp = resumeDp)
    }

    internal fun toJson(): JSONObject = JSONObject()
        .put("paletteStyle", paletteStyle.name)
        .put("colorSpec", colorSpec.name)
        .put("squircle", squircle)
        .put("scrollEndHaptic", scrollEndHaptic)
        .put("swipePages", swipePages)
        .put("pagerGesture", pagerGesture.name)
        .put("scalePercent", scalePercent)
        .put("autoScale", autoScale)
        .put("backFollowPercent", backFollowPercent)
        .put("cornerClip", cornerClip)
        .put("dim", dim)
        .put("blockInput", blockInput)
        .put("swipeBack", swipeBack)
        .put("glass", glass)
        .put("kyantGlass", kyantGlass)
        .put("frostedGlass", frostedGlass)
        .put("frostedCardBlur", frostedCardBlur)
        .put("frostedCardOpacity", frostedCardOpacity)
        .put("normalTuning", normalTuning.toJson())
        .put("miuixTuning", miuixTuning.toJson())
        .put("frostedTuning", frostedTuning.toJson())
        .put("liquidTuning", liquidTuning.toJson())
        .put("darkStyle", darkStyle.name)
        .put("backdropBlur", backdropBlur.name)
        .put("storageReminderMiB", storageReminderMiB)
        .put(GLOBAL_BLUR_RESUME_KEY, globalBlurResumeDp.coerceIn(1, 32))

    companion object {
        internal val scaleRange = 80..110

        internal fun automaticScale(widthPx: Int, heightPx: Int, density: Float): Int {
            val shortSideDp = minOf(widthPx, heightPx) / density
            if (shortSideDp <= 0f || shortSideDp >= 600f) return 100
            return (shortSideDp / 400f * 100f).roundToInt().coerceIn(scaleRange)
        }

        internal val backFollowRange = 70..130
        internal val storageReminderRange = 128..8192

        internal fun fromJson(json: JSONObject, legacyCardBlur: Int = 35, legacyCardOpacity: Int = 80): MiuixAppearance {
            val defaults = MiuixAppearance()
            return MiuixAppearance(
                paletteStyle = json.enumValue("paletteStyle", defaults.paletteStyle),
                colorSpec = json.enumValue("colorSpec", defaults.colorSpec),
                squircle = json.optBoolean("squircle", defaults.squircle),
                scrollEndHaptic = json.optBoolean("scrollEndHaptic", defaults.scrollEndHaptic),
                swipePages = json.optBoolean("swipePages", defaults.swipePages),
                pagerGesture = json.enumValue("pagerGesture", defaults.pagerGesture),
                // Older backups stored only a manual percentage, including an explicit 100%.
                autoScale = json.optBoolean("autoScale", !json.has("scalePercent")),
                scalePercent = json.optInt("scalePercent", defaults.scalePercent).coerceIn(scaleRange),
                backFollowPercent = json.optInt("backFollowPercent", defaults.backFollowPercent)
                    .coerceIn(backFollowRange),
                cornerClip = json.optBoolean("cornerClip", defaults.cornerClip),
                dim = json.optBoolean("dim", defaults.dim),
                blockInput = json.optBoolean("blockInput", defaults.blockInput),
                swipeBack = json.optBoolean("swipeBack", defaults.swipeBack),
                // Migrate #101/#102 test selections to the new renderer.
                glass = json.optBoolean("glass", defaults.glass) ||
                    json.optBoolean("kyantGlass", json.optBoolean("prismal", false)) || json.optBoolean("frostedGlass", false),
                kyantGlass = json.optBoolean("kyantGlass", json.optBoolean("prismal", false)),
                frostedGlass = json.optBoolean("frostedGlass", false),
                frostedCardBlur = json.optInt("frostedCardBlur", legacyCardBlur).coerceIn(0, 100),
                frostedCardOpacity = json.optInt("frostedCardOpacity", legacyCardOpacity).coerceIn(0, 80),
                normalTuning = tuningFromJson(json.optJSONObject("normalTuning")),
                miuixTuning = tuningFromJson(json.optJSONObject("miuixTuning")),
                frostedTuning = tuningFromJson(json.optJSONObject("frostedTuning")),
                liquidTuning = tuningFromJson(json.optJSONObject("liquidTuning")),
                darkStyle = json.enumValue("darkStyle", defaults.darkStyle),
                backdropBlur = json.enumValue("backdropBlur", defaults.backdropBlur),
                storageReminderMiB = json.optInt("storageReminderMiB", defaults.storageReminderMiB)
                    .coerceIn(storageReminderRange),
                globalBlurResumeDp = json.optInt(GLOBAL_BLUR_RESUME_KEY, defaults.globalBlurResumeDp).coerceIn(1, 32),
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

internal fun PlayerViewModel.setReaderInterfaceMode(mode: ReaderInterfaceMode) {
    if (mode != ReaderInterfaceMode.MIUIX && !supportsMiuixGlass()) return
    updateUiState { it.copy(miuixAppearance = it.miuixAppearance.withInterfaceMode(mode)) }
    persist()
}

internal fun PlayerViewModel.setMiuixDarkStyle(style: MiuixDarkStyle?) {
    updateUiState {
        it.copy(
            amoledDark = style == null,
            miuixAppearance = if (style == null) it.miuixAppearance else it.miuixAppearance.copy(darkStyle = style),
        )
    }
    persist()
}

internal fun PlayerViewModel.setMiuixBackdropBlur(mode: MiuixBackdropBlur) {
    updateMiuixAppearance { it.copy(backdropBlur = mode) }
}

internal fun PlayerViewModel.setMiuixGlobalBlurEnabled(enabled: Boolean) {
    updateUiState {
        val (level, appearance) = it.miuixAppearance.withGlobalBlurEnabled(it.appBlur, enabled)
        it.copy(appBlur = level, miuixAppearance = appearance)
    }
    persist()
}

@ChecksSdkIntAtLeast(api = Build.VERSION_CODES.TIRAMISU)
internal fun supportsMiuixGlass(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

@ChecksSdkIntAtLeast(api = Build.VERSION_CODES.TIRAMISU)
@Composable
internal fun useMiuixGlass(): Boolean =
    supportsMiuixGlass() && LocalMiuixAppearance.current.effectiveInterfaceMode != ReaderInterfaceMode.MIUIX

/** Content materials follow the interface choice, never the presence of wallpaper. */
@Composable
internal fun useGlassCards(): Boolean =
    LocalMiuixAppearance.current.effectiveInterfaceMode != ReaderInterfaceMode.MIUIX

private fun GlassTuning.toJson() = JSONObject()
    .put("corner", corner)
    .put("blur", blur)
    .put("opacity", opacity)
    .put("saturation", saturation)
    .put("refraction", refraction)
    .put("depth", depth)
    .put("edge", edge)
    .put("edgeBlur", edgeBlur)
    .put("light", light)
    .put("angle", angle)
    .put("falloff", falloff)
    .put("shadow", shadow)
    .put("dispersion", dispersion)
    .put("tint", tint ?: JSONObject.NULL)
    .put("edgeColor", edgeColor ?: JSONObject.NULL)

private fun tuningFromJson(json: JSONObject?): GlassTuning {
    if (json == null) return GlassTuning()
    return GlassTuning(
        corner = json.optInt("corner", 100).coerceIn(0, 200),
        blur = json.optInt("blur", 100).coerceIn(0, 200),
        opacity = json.optInt("opacity", 100).coerceIn(0, 200),
        saturation = json.optInt("saturation", 100).coerceIn(0, 200),
        refraction = json.optInt("refraction", 100).coerceIn(0, 200),
        depth = json.optInt("depth", 100).coerceIn(0, 200),
        edge = json.optInt("edge", 100).coerceIn(0, 200),
        edgeBlur = json.optInt("edgeBlur", 100).coerceIn(0, 200),
        light = json.optInt("light", 100).coerceIn(0, 200),
        angle = json.optInt("angle", 0).coerceIn(-180, 180),
        falloff = json.optInt("falloff", 100).coerceIn(25, 200),
        shadow = json.optInt("shadow", 100).coerceIn(0, 200),
        dispersion = json.optBoolean("dispersion", true),
        tint = if (json.has("tint") && !json.isNull("tint")) json.optInt("tint") else null,
        edgeColor = if (json.has("edgeColor") && !json.isNull("edgeColor")) json.optInt("edgeColor") else null,
    )
}
