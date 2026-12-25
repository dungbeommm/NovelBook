package com.novel.book.app.presentation.components

import org.junit.Assert.assertEquals
import org.junit.Test

class WallpaperOverlayTest {
    @Test
    fun existingWallpaperKeepsItsOriginalAppearance() {
        val options = WallpaperOptions()
        assertEquals(0f, options.lightOverlayAlpha(hasDecodedPhoto = true, isDark = false), 0f)
    }

    @Test
    fun lightOverlayOnlyAppliesToEnabledPhotoInLightTheme() {
        val options = WallpaperOptions(lightOverlay = true, blur = 24, dim = 38)
        for (kind in WallpaperKind.entries) {
            for (enabled in listOf(false, true)) {
                for (hasPhoto in listOf(false, true)) {
                    for (dark in listOf(false, true)) {
                        val expected = if (kind == WallpaperKind.IMAGE && enabled && hasPhoto && !dark) 0.35f else 0f
                        val selected = options.copy(kind = kind, enabled = enabled)
                        assertEquals(expected, selected.lightOverlayAlpha(hasPhoto, dark), 0f)
                        assertEquals(24, selected.blur)
                        assertEquals(38, selected.dim)
                    }
                }
            }
        }
    }
}
