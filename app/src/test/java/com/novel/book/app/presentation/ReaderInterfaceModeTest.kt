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
    @org.junit.Test fun independentTuningAndReset() {
        val liquid = top.yukonga.miuix.kmp.glass.GlassTuning(edge = 175, corner = 120, tint = 0xFFBBDDFF.toInt())
        val frosted = top.yukonga.miuix.kmp.glass.GlassTuning(saturation = 40, corner = 60)
        val appearance = MiuixAppearance(frostedCardBlur = 65, frostedCardOpacity = 42)
            .withTuning(ReaderInterfaceMode.KYANT_GLASS, liquid)
            .withTuning(ReaderInterfaceMode.FROSTED_GLASS, frosted)
        val restored = appearance.resetTuning(ReaderInterfaceMode.FROSTED_GLASS)
        org.junit.Assert.assertEquals(liquid, restored.tuning(ReaderInterfaceMode.KYANT_GLASS))
        org.junit.Assert.assertEquals(top.yukonga.miuix.kmp.glass.GlassTuning(), restored.tuning(ReaderInterfaceMode.FROSTED_GLASS))
        org.junit.Assert.assertEquals(35, restored.frostedCardBlur)
        org.junit.Assert.assertEquals(80, restored.frostedCardOpacity)
    }
}
