package com.novel.book.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class UpdateCacheCleanupTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun cleansOnlyAfterAnUpgradeOrAnExistingInstallReplacedBeforeTracking() {
        assertFalse(UpdateCacheCleanup.shouldClean(0L, 91L, replacedInstall = false))
        assertTrue(UpdateCacheCleanup.shouldClean(0L, 92L, replacedInstall = true))
        assertTrue(UpdateCacheCleanup.shouldClean(91L, 92L, replacedInstall = true))
        assertFalse(UpdateCacheCleanup.shouldClean(92L, 92L, replacedInstall = true))
        assertFalse(UpdateCacheCleanup.shouldClean(93L, 92L, replacedInstall = true))
    }

    @Test
    fun movesTemporaryFilesWithoutTouchingBrowserOrPendingUpdateData() {
        val cache = folder.newFolder("cache")
        val stale = cache.resolve(".previous-version-cache")
        val web = cache.resolve("WebView").apply { mkdir() }.resolve("page").apply { writeText("browser") }
        val update = cache.resolve("app-updates").apply { mkdir() }.resolve("new.apk").apply { writeText("apk") }
        val covers = cache.resolve("coil_covers").apply { mkdir() }.resolve("cover").apply { writeText("cover") }

        UpdateCacheCleanup.stageEntries(cache, stale.toPath())

        assertFalse(covers.exists())
        assertEquals("cover", stale.listFiles()!!.single().resolve("coil_covers/cover").readText())
        assertEquals("browser", web.readText())
        assertEquals("apk", update.readText())
        UpdateCacheCleanup.stageEntries(cache, stale.toPath())
        assertEquals(1, stale.listFiles()!!.size)
    }
}
