package com.novel.book.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import java.io.File
import java.nio.file.Files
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

    @Test
    fun cleansExactHttpCacheOnlyAndInstalledApksWithoutTouchingFutureUpdateOrProfile() {
        val cache = folder.newFolder("cache-upgrade")
        val stale = cache.resolve(".previous-version-cache")
        val webData = folder.newFolder("app_webview")
        fun file(root: File, path: String) = root.resolve(path).apply {
            parentFile!!.mkdirs()
            writeText(path)
        }

        val http = file(cache, "WebView/Default/HTTP Cache/Cache_Data/entry")
        val legacyHttp = file(cache, "WebView/Cache/entry")
        val profileHttp = file(webData, "Default/Cache/entry")
        val cookies = file(webData, "Default/Cookies")
        val history = file(webData, "Default/History")
        val storage = file(webData, "Default/Local Storage/entry")
        val indexedDb = file(webData, "Default/IndexedDB/entry")
        val sw = file(webData, "Default/Service Worker/CacheStorage/entry")
        val unrelatedWeb = file(cache, "WebView/Default/other/entry")
        val oldApk = file(cache, "app-updates/109-${"a".repeat(64)}.apk")
        val installedApk = file(cache, "app-updates/110-${"b".repeat(64)}.apk")
        val partial = file(cache, "app-updates/novelbook-1.part.apk")
        val pending = file(cache, "app-updates/111-${"c".repeat(64)}.apk")
        val unknown = file(cache, "app-updates/other.apk")
        val covers = file(cache, "coil_covers/entry")
        val userData = file(folder.newFolder("files"), "epubs/book.epub")
        val modelData = file(folder.newFolder("models"), "tts/model.bin")
        val code = file(folder.newFolder("code_cache"), "runtime/asset.dex")
        val resumableDownload = file(folder.newFolder("external_files"), "app-update-111-1.part")

        UpdateCacheCleanup.stageEntries(cache, stale.toPath(), installedVersion = 110L, webViewData = webData)
        listOf(http, legacyHttp, profileHttp, oldApk, installedApk, partial, covers).forEach {
            assertFalse("old cache remained: ${it.path}", it.exists())
        }
        val preserved = listOf(cookies, history, storage, indexedDb, sw, unrelatedWeb, pending,
            unknown, userData, modelData, code, resumableDownload)
        preserved.forEach { assertTrue("unexpected deletion: ${it.path}", it.isFile) }

        UpdateCacheCleanup.deleteStagedEntries(stale.toPath())
        assertFalse(stale.exists())
        preserved.forEach { assertTrue("unexpected deletion: ${it.path}", it.isFile) }
    }

    @Test
    fun oldStagingCanBeRetriedWithoutTouchingNewCacheAndNeverFollowsLinks() {
        val cache = folder.newFolder("cache-retry")
        val stale = cache.resolve(".previous-version-cache")
        val batch = stale.resolve("old").apply { mkdirs() }
        val leftover = batch.resolve("old-cache").apply { writeText("old") }
        val newFile = cache.resolve("new-cache").apply { writeText("new") }
        val target = folder.newFolder("outside").resolve("protected").apply { writeText("keep") }
        Files.createSymbolicLink(batch.resolve("link").toPath(), target.toPath())
        UpdateCacheCleanup.deleteStagedEntries(stale.toPath())
        assertFalse(leftover.exists())
        assertFalse(stale.exists())
        assertEquals("new", newFile.readText())
        assertEquals("keep", target.readText())
    }

    @Test
    fun neverFollowsWebViewProfileSymlinks() {
        val cache = folder.newFolder("cache-symlink")
        val stale = cache.resolve(".previous-version-cache")
        val webView = cache.resolve("WebView").apply { mkdirs() }
        val externalProfile = folder.newFolder("external-profile")
        val http = externalProfile.resolve("HTTP Cache/entry").apply {
            parentFile!!.mkdirs()
            writeText("keep")
        }
        Files.createSymbolicLink(webView.resolve("Default").toPath(), externalProfile.toPath())
        UpdateCacheCleanup.stageEntries(cache, stale.toPath(), installedVersion = 110L)
        assertEquals("keep", http.readText())
        assertFalse(stale.exists())
    }
}
