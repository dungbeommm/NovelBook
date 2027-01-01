package com.novel.book.app.presentation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MusicExternalEditorTest {
    @Test fun includesOnlyInstalledCompatibleActions() {
        assertTrue(availableMusicExternalActions { false }.isEmpty())
        assertEquals(listOf(MusicExternalAction.LYRICO), availableMusicExternalActions {
            it == MusicExternalAction.LYRICO
        })
        assertEquals(listOf(MusicExternalAction.MUSIC_TAG, MusicExternalAction.LUNABEAT),
            availableMusicExternalActions { it in setOf(MusicExternalAction.MUSIC_TAG, MusicExternalAction.LUNABEAT) })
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
