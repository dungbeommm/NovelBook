package com.novel.book.app.presentation

import org.junit.Assert.*
import org.junit.Test

class ReaderInterfaceModeTest {
    @Test fun keepsOldModeDefaults() {
        assertEquals(ReaderInterfaceMode.MIUIX_GLASS, MiuixAppearance().interfaceMode)
        assertEquals(ReaderInterfaceMode.MIUIX, MiuixAppearance(glass = false).interfaceMode)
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
