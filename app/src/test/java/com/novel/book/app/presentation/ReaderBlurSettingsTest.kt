package com.novel.book.app.presentation

import org.junit.Assert.assertEquals
import org.junit.Test

class ReaderBlurSettingsTest {
    @Test
    fun onlyLegacyHeaderOffPairRestoresGlobalDefault() {
        assertEquals(DEFAULT_GLOBAL_BLUR_DP, restoreLegacyGlobalBlurDp(0, MiuixBackdropBlur.OFF, false))
        assertEquals(0, restoreLegacyGlobalBlurDp(0, MiuixBackdropBlur.OFF, true))
        assertEquals(0, restoreLegacyGlobalBlurDp(0, MiuixBackdropBlur.GAUSSIAN, false))
        assertEquals(0, restoreLegacyGlobalBlurDp(0, MiuixBackdropBlur.PROGRESSIVE, false))
        assertEquals(0, restoreLegacyGlobalBlurDp(0, null, false))
        assertEquals(23, restoreLegacyGlobalBlurDp(23, MiuixBackdropBlur.OFF, false))
        assertEquals(0, restoreLegacyGlobalBlurDp(-5, MiuixBackdropBlur.OFF, false))
        assertEquals(32, restoreLegacyGlobalBlurDp(99, MiuixBackdropBlur.OFF, false))
    }

    @Test
    fun globalSwitchPreservesHeaderAndPreviousQuality() {
        val initial = MiuixAppearance(backdropBlur = MiuixBackdropBlur.OFF)
        val (disabled, saved) = initial.withGlobalBlurEnabled(23, enabled = false)
        assertEquals(0, disabled)
        assertEquals(MiuixBackdropBlur.OFF, saved.backdropBlur)
        assertEquals(23, saved.globalBlurResumeDp)
        // The header selection can be changed while the global switch is off.
        val gaussian = saved.copy(backdropBlur = MiuixBackdropBlur.GAUSSIAN)
        val (enabled, restored) = gaussian.withGlobalBlurEnabled(disabled, enabled = true)
        assertEquals(23, enabled)
        assertEquals(MiuixBackdropBlur.GAUSSIAN, restored.backdropBlur)
        assertEquals(23, restored.globalBlurResumeDp)
    }

    @Test
    fun repeatingGlobalSwitchDoesNotResetQualityOrHeader() {
        val saved = MiuixAppearance(backdropBlur = MiuixBackdropBlur.PROGRESSIVE, globalBlurResumeDp = 27)
        assertEquals(0 to saved, saved.withGlobalBlurEnabled(0, enabled = false))
        assertEquals(27 to saved, saved.withGlobalBlurEnabled(27, enabled = true))
        assertEquals(27, saved.withGlobalBlurEnabled(0, enabled = true).first)
    }

    @Test
    fun changingInterfaceModePreservesSelectedHeaderAndSavedGlobalQuality() {
        val saved = MiuixAppearance(backdropBlur = MiuixBackdropBlur.GAUSSIAN, globalBlurResumeDp = 12)
        for (mode in ReaderInterfaceMode.entries) {
            val changed = saved.withInterfaceMode(mode)
            assertEquals(mode, changed.interfaceMode)
            assertEquals(saved.backdropBlur, changed.backdropBlur)
            assertEquals(saved.globalBlurResumeDp, changed.globalBlurResumeDp)
        }
    }
}
