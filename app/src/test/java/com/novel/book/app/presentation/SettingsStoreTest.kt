package com.novel.book.app.presentation

import com.novel.book.app.model.ColorMode
import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsStoreTest {
    @Test
    fun missingColorPreferenceDefaultsToMiuix() {
        assertEquals(
            ColorMode.MIUIX_DEFAULT,
            resolveColorMode(storedName = null, legacyMonet = false),
        )
    }

    @Test
    fun legacyDefaultMigratesToSystemWallpaper() {
        assertEquals(
            ColorMode.SYSTEM_WALLPAPER,
            resolveColorMode(storedName = "DEFAULT", legacyMonet = false),
        )
    }

    @Test
    fun legacyMonetPreferenceKeepsCustomSeed() {
        assertEquals(
            ColorMode.CUSTOM_SEED,
            resolveColorMode(storedName = null, legacyMonet = true),
        )
    }

    @Test
    fun currentColorModesRoundTrip() {
        ColorMode.entries.forEach { mode ->
            assertEquals(mode, resolveColorMode(mode.name, legacyMonet = false))
        }
    }
}
