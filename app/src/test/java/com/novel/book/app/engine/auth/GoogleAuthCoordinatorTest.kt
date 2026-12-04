package com.novel.book.app.engine.auth

import android.app.Activity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GoogleAuthCoordinatorTest {
    @Test
    fun validatesDeviceEmailAddresses() {
        assertTrue(GoogleAccountHelpers.isValidEmailAddress("reader@gmail.com"))
        assertTrue(GoogleAccountHelpers.isValidEmailAddress("  nguyen.van.an+books@gmail.com "))
        assertFalse(GoogleAccountHelpers.isValidEmailAddress(""))
        assertFalse(GoogleAccountHelpers.isValidEmailAddress("reader"))
        assertFalse(GoogleAccountHelpers.isValidEmailAddress("reader@localhost"))
        assertFalse(GoogleAccountHelpers.isValidEmailAddress("bad email@gmail.com"))
    }

    @Test
    fun derivesReadableDisplayNameFromEmail() {
        assertEquals("Nguyen Van An", GoogleAccountHelpers.deriveDisplayNameFromEmail("nguyen.van.an@gmail.com"))
        assertEquals("Doc Gia 99", GoogleAccountHelpers.deriveDisplayNameFromEmail("doc_gia-99@gmail.com"))
        assertEquals("Novelbook", GoogleAccountHelpers.deriveDisplayNameFromEmail("novelbook@gmail.com"))
    }

    @Test
    fun parsesPickedAccountOutcomeCleanly() {
        val cancelled = GoogleAccountHelpers.parsePickedAccountValues(
            resultCode = Activity.RESULT_CANCELED,
            accountName = "ignored@gmail.com",
        )
        assertTrue(cancelled is GoogleAccountPickOutcome.Cancelled)

        val picked = GoogleAccountHelpers.parsePickedAccountValues(
            resultCode = Activity.RESULT_OK,
            accountName = "trung.dev@gmail.com",
        )
        assertTrue(picked is GoogleAccountPickOutcome.Picked)
        val ok = picked as GoogleAccountPickOutcome.Picked
        assertEquals("Trung Dev", ok.name)
        assertEquals("trung.dev@gmail.com", ok.email)

        val missing = GoogleAccountHelpers.parsePickedAccountValues(
            resultCode = Activity.RESULT_OK,
            accountName = null,
        )
        assertTrue(missing is GoogleAccountPickOutcome.Unavailable)
    }

    @Test
    fun buildsAppDataFolderQueryUrlSafely() {
        val url = GoogleDriveAppDataClient.buildListAppDataUrl("novelbook_backup.json")
        assertTrue(url.startsWith("https://www.googleapis.com/drive/v3/files?"))
        assertTrue(url.contains("spaces=appDataFolder"))
        assertTrue(url.contains("novelbook_backup.json"))
    }

    @Test
    fun generatesValidPkceVerifierAndChallengeOnJvm() {
        val verifier = GoogleAccountHelpers.generateCodeVerifier()
        val challenge = GoogleAccountHelpers.generateCodeChallengeS256(verifier)
        assertTrue(verifier.length in 43..128)
        assertTrue(challenge.isNotBlank())
        assertFalse(verifier.contains("="))
        assertFalse(challenge.contains("="))
    }
}
