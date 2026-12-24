package com.novel.book.app.presentation

import org.junit.Assert.*
import org.junit.Test

class ReaderInterfaceModeTest {
    @Test fun keepsOldModeDefaults() {
        assertEquals(ReaderInterfaceMode.MIUIX_GLASS, MiuixAppearance().interfaceMode)
        assertEquals(ReaderInterfaceMode.MIUIX, MiuixAppearance(glass = false).interfaceMode)
    }
    @Test fun allFourModesAndCardTuningAreIndependent() {
        val base = MiuixAppearance(frostedCardBlur = 62, frostedCardOpacity = 41)
        assertEquals(4, ReaderInterfaceMode.entries.size)
        ReaderInterfaceMode.entries.forEach { mode ->
            val selected = base.withInterfaceMode(mode)
            assertEquals(mode, selected.interfaceMode)
            assertEquals(mode != ReaderInterfaceMode.MIUIX, selected.glass)
            assertEquals(mode == ReaderInterfaceMode.FROSTED_GLASS, selected.frostedGlass)
            assertEquals(mode == ReaderInterfaceMode.KYANT_GLASS, selected.kyantGlass)
            assertEquals(62, selected.frostedCardBlur)
            assertEquals(41, selected.frostedCardOpacity)
        }
    }

    @Test fun selectsKyantWithoutReplacingMiuixComponentPath() {
        val prior = MiuixAppearance(backFollowPercent = 120, scalePercent = 90)
        val kyant = prior.withInterfaceMode(ReaderInterfaceMode.KYANT_GLASS)
        assertTrue(kyant.glass)
        assertTrue(kyant.kyantGlass)
        assertEquals(ReaderInterfaceMode.KYANT_GLASS, kyant.interfaceMode)
        assertEquals(prior, kyant.withInterfaceMode(ReaderInterfaceMode.MIUIX_GLASS))
        assertEquals(prior.copy(glass = false), kyant.withInterfaceMode(ReaderInterfaceMode.MIUIX))
    }
}
