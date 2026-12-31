package com.novel.book.app.presentation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InterfaceScaleTest {
    @Test fun automaticScaleUsesTheUnscaledShortSide() {
        val widths = mapOf(280 to 80, 320 to 80, 360 to 90, 393 to 98, 400 to 100,
            432 to 108, 480 to 110, 600 to 100, 840 to 100)
        for ((dp, expected) in widths) for (density in 1..4) {
            val short = dp * density
            val long = 1200 * density
            assertEquals(expected, MiuixAppearance.automaticScale(short, long, density.toFloat()))
            assertEquals(expected, MiuixAppearance.automaticScale(long, short, density.toFloat()))
        }
        assertEquals(100, MiuixAppearance.automaticScale(0, 0, 2f))
    }

    @Test fun switchingMaterialsKeepsManualAndAutomaticChoices() {
        assertTrue(MiuixAppearance().autoScale)
        for (mode in ReaderInterfaceMode.entries) for (auto in listOf(true, false)) {
            for (percent in listOf(80, 100, 110)) {
                val saved = MiuixAppearance(scalePercent = percent, autoScale = auto)
                val changed = saved.withInterfaceMode(mode)
                assertEquals(auto, changed.autoScale)
                assertEquals(percent, changed.scalePercent)
            }
        }
    }
}
