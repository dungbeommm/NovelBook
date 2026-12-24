package com.novel.book.app.presentation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderInterfaceModeTest {
    @Test fun preservesExistingMiuixModes() {
        assertEquals(ReaderInterfaceMode.MIUIX_GLASS, MiuixAppearance().interfaceMode)
        assertEquals(ReaderInterfaceMode.MIUIX, MiuixAppearance(glass = false).interfaceMode)
    }

    @Test fun ignoresSelectionEchoAndHiddenDockInput() {
        assertFalse(shouldPrismalNavigate(true, 1, 1, 4))
        assertFalse(shouldPrismalNavigate(false, 1, 2, 4))
        assertFalse(shouldPrismalNavigate(true, 1, 4, 4))
        assertTrue(shouldPrismalNavigate(true, 1, 3, 4))
    }

    @Test fun canSwitchAllThreeModesWithoutLosingOtherPreferences() {
        val original = MiuixAppearance(scalePercent = 90, backFollowPercent = 120, squircle = false)
        val prismal = original.withInterfaceMode(ReaderInterfaceMode.PRISMAL)
        assertFalse(prismal.glass)
        assertTrue(prismal.prismal)
        assertEquals(ReaderInterfaceMode.PRISMAL, prismal.interfaceMode)
        assertEquals(original.copy(glass = false, prismal = true), prismal)
        assertEquals(original, prismal.withInterfaceMode(ReaderInterfaceMode.MIUIX_GLASS))
        assertEquals(original.copy(glass = false), prismal.withInterfaceMode(ReaderInterfaceMode.MIUIX))
    }
}
