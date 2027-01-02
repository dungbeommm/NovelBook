package com.novel.book.app.presentation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MusicExternalEditorTest {
    @Test fun separateEditorOptionsExceptForLyricoBuildVariants() {
        assertEquals(5, MusicExternalAction.entries.distinctBy { it.optionKey }.size)
        assertEquals(MusicExternalAction.LYRICO.optionKey, MusicExternalAction.LYRICO_DEBUG.optionKey)
        assertFalse(MusicExternalAction.SALT_EDIT.optionKey == MusicExternalAction.SALT_ANALYZE.optionKey)
    }

    @Test fun includesOnlyInstalledActions() {
        assertTrue(availableMusicExternalActions { false }.isEmpty())
        assertEquals(listOf(MusicExternalAction.LYRICO), availableMusicExternalActions {
            it == MusicExternalAction.LYRICO
        })
        assertEquals(listOf(MusicExternalAction.MUSIC_TAG, MusicExternalAction.LUNABEAT),
            availableMusicExternalActions { it in setOf(MusicExternalAction.MUSIC_TAG, MusicExternalAction.LUNABEAT) })
    }

    @Test fun officialLyricoDebugPackageCanAppearWithoutRelease() {
        assertEquals("com.lonx.lyrico.debug", MusicExternalAction.LYRICO_DEBUG.packageName)
        assertEquals(listOf(MusicExternalAction.LYRICO_DEBUG), availableMusicExternalActions {
            it == MusicExternalAction.LYRICO_DEBUG
        })
    }

    @Test fun saltEditorAndAnalyzerAreIndependentActions() {
        assertEquals(MusicExternalAction.SALT_EDIT.packageName, MusicExternalAction.SALT_ANALYZE.packageName)
        assertTrue(MusicExternalAction.SALT_EDIT.edits)
        assertFalse(MusicExternalAction.SALT_ANALYZE.edits)
        assertEquals(listOf(MusicExternalAction.SALT_ANALYZE), availableMusicExternalActions {
            it == MusicExternalAction.SALT_ANALYZE
        })
    }
}
