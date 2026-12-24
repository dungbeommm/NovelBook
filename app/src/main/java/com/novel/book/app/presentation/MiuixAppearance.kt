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
    val darkStyle: MiuixDarkStyle = MiuixDarkStyle.ENHANCED,
    val backdropBlur: MiuixBackdropBlur = MiuixBackdropBlur.PROGRESSIVE,
    val storageReminderMiB: Int = 512,
) {
    internal val interfaceMode: ReaderInterfaceMode get() = when {
        kyantGlass -> ReaderInterfaceMode.KYANT_GLASS
        frostedGlass -> ReaderInterfaceMode.FROSTED_GLASS
        glass -> ReaderInterfaceMode.MIUIX_GLASS
        else -> ReaderInterfaceMode.MIUIX
    }

    internal fun withInterfaceMode(mode: ReaderInterfaceMode) = copy(
        glass = mode != ReaderInterfaceMode.MIUIX,
        kyantGlass = mode == ReaderInterfaceMode.KYANT_GLASS,
        frostedGlass = mode == ReaderInterfaceMode.FROSTED_GLASS,
    )

    internal fun toJson(): JSONObject = JSONObject()
        .put("paletteStyle", paletteStyle.name)
        .put("colorSpec", colorSpec.name)
        .put("squircle", squircle)
        .put("scrollEndHaptic", scrollEndHaptic)
        .put("swipePages", swipePages)
        .put("pagerGesture", pagerGesture.name)
        .put("scalePercent", scalePercent)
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
        .put("darkStyle", darkStyle.name)
        .put("backdropBlur", backdropBlur.name)
        .put("storageReminderMiB", storageReminderMiB)

    companion object {
        internal val scaleRange = 80..110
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
                darkStyle = json.enumValue("darkStyle", defaults.darkStyle),
                backdropBlur = json.enumValue("backdropBlur", defaults.backdropBlur),
                storageReminderMiB = json.optInt("storageReminderMiB", defaults.storageReminderMiB)
                    .coerceIn(storageReminderRange),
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
    updateUiState {
        val selected = it.miuixAppearance.withInterfaceMode(mode)
        if (mode != ReaderInterfaceMode.MIUIX && it.appBlur <= 0) {
            it.copy(appBlur = 16, miuixAppearance = selected.copy(backdropBlur = MiuixBackdropBlur.PROGRESSIVE))
        } else it.copy(miuixAppearance = selected)
    }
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
    updateUiState {
        it.copy(
            appBlur = if (mode == MiuixBackdropBlur.OFF) 0 else it.appBlur.takeIf { value -> value > 0 } ?: 16,
            miuixAppearance = it.miuixAppearance.copy(backdropBlur = mode),
        )
    }
    persist()
}

@ChecksSdkIntAtLeast(api = Build.VERSION_CODES.TIRAMISU)
internal fun supportsMiuixGlass(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

@ChecksSdkIntAtLeast(api = Build.VERSION_CODES.TIRAMISU)
@Composable
internal fun useMiuixGlass(): Boolean =
    supportsMiuixGlass() && LocalMiuixAppearance.current.interfaceMode != ReaderInterfaceMode.MIUIX

/** Content materials follow the interface choice, never the presence of wallpaper. */
@Composable
internal fun useGlassCards(): Boolean =
    LocalMiuixAppearance.current.interfaceMode != ReaderInterfaceMode.MIUIX
