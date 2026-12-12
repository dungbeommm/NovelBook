package com.novel.book.app.engine.update

import com.novel.book.app.presentation.screens.UpdateFrequency
import java.io.IOException
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateFeedTest {
    @Test
    fun automaticFrequencyChecksEveryLaunchOrWaitsForTheSelectedInterval() {
        val day = 24 * 60 * 60 * 1_000L
        assertTrue(UpdateFrequency.ON_OPEN.shouldCheck(0))
        assertTrue(UpdateFrequency.ON_OPEN.shouldCheck(1))
        assertFalse(UpdateFrequency.OFF.shouldCheck(7 * day))
        assertFalse(UpdateFrequency.DAILY.shouldCheck(day - 1))
        assertTrue(UpdateFrequency.DAILY.shouldCheck(day))
        assertFalse(UpdateFrequency.WEEKLY.shouldCheck(7 * day - 1))
        assertTrue(UpdateFrequency.WEEKLY.shouldCheck(7 * day))
    }

    @Test
    fun selectsTheNewerApkFromTheExpectedReleasePath() = withFeed { server, feed ->
        server.enqueue(MockResponse().setBody(releaseJson))
        server.enqueue(MockResponse().setBody(metadataJson))

        val result = feed.check(installedCode = 113) as UpdateCheck.Available
        assertEquals(114L, result.update.versionCode)
        assertEquals(42_000L, result.update.size)
        assertEquals("2026-01-15T10:00:00Z", result.update.publishedAt)
        assertEquals(server.url("/v0.19/NovelBook-v0.19.apk").toString(), result.update.url)
        assertEquals("/latest.json", server.takeRequest().path)
        assertEquals("/v0.19/update.json", server.takeRequest().path)
    }

    @Test
    fun ignoresTheSameAndOlderBuilds() = withFeed { server, feed ->
        for (installedCode in listOf(114L, 115L)) {
            server.enqueue(MockResponse().setBody(releaseJson))
            server.enqueue(MockResponse().setBody(metadataJson))
            assertEquals(UpdateCheck.UpToDate, feed.check(installedCode))
        }
    }

    @Test
    fun sendsIfNoneMatchAndReturnsNotModifiedOn304() = withFeed { server, feed ->
        server.enqueue(MockResponse().setHeader("ETag", "\"v0.19-etag\"").setBody(releaseJson))
        server.enqueue(MockResponse().setBody(metadataJson))
        assertEquals(UpdateCheck.UpToDate, feed.check(installedCode = 114))
        assertEquals("\"v0.19-etag\"", feed.lastEtag)
        server.takeRequest()
        server.takeRequest()

        server.enqueue(MockResponse().setResponseCode(304).setHeader("ETag", "\"v0.19-etag\""))
        assertEquals(UpdateCheck.NotModified, feed.check(installedCode = 114, cachedEtag = feed.lastEtag))
        val secondReq = server.takeRequest()
        assertEquals("\"v0.19-etag\"", secondReq.getHeader("If-None-Match"))
        assertEquals(3, server.requestCount)
    }

    @Test
    fun handlesExistingPublicReleaseWithoutMetadata() = withFeed { server, feed ->
        server.enqueue(MockResponse().setBody("""{"tag_name":"v0.18","assets":[{"name":"NovelBook-v0.18.apk"}]}"""))
        assertEquals(UpdateCheck.MissingMetadata, feed.check(installedCode = 113))
        assertEquals(1, server.requestCount)
    }

    @Test
    fun rejectsIncorrectApkNameOrDigest() = withFeed { server, feed ->
        for (malformed in listOf(
            metadataJson.replace("NovelBook-v0.19.apk", "../wrong.apk"),
            metadataJson.replace(checksum, "bad-hash"),
        )) {
            server.enqueue(MockResponse().setBody(releaseJson))
            server.enqueue(MockResponse().setBody(malformed))
            assertThrows(IOException::class.java) { feed.check(installedCode = 113) }
        }
    }

    @Test
    fun reportsAnHttpFailureInsteadOfShowingUpToDate() = withFeed { server, feed ->
        server.enqueue(MockResponse().setResponseCode(503))
        assertThrows(IOException::class.java) { feed.check(installedCode = 113) }
    }

    @Test
    fun stableChannelIgnoresPrereleases() = withFeed { server, feed ->
        server.enqueue(MockResponse().setBody(releaseJson.replaceFirst("{", """{"prerelease":true,""")))
        assertEquals(UpdateCheck.UpToDate, feed.check(installedCode = 113))
        assertEquals(1, server.requestCount)
    }

    @Test
    fun previewChannelRequiresTheConfiguredPrerelease() = withFeed(prereleaseTag = "v0.19") { server, feed ->
        val preview = releaseJson.replaceFirst("{", """{"prerelease":true,""")
        server.enqueue(MockResponse().setBody(preview.replace("v0.19", "v0.20")))
        server.enqueue(MockResponse().setBody(releaseJson))
        server.enqueue(MockResponse().setBody(preview))
        server.enqueue(MockResponse().setBody(metadataJson))

        assertEquals(UpdateCheck.UpToDate, feed.check(installedCode = 113))
        assertEquals(UpdateCheck.UpToDate, feed.check(installedCode = 113))
        assertEquals("v0.19", (feed.check(installedCode = 113) as UpdateCheck.Available).update.tag)
        assertEquals(4, server.requestCount)
    }

    @Test
    fun debugChannelSelectsNewestCompleteBuildFromTheFixedPrerelease() = withFeed(prereleaseTag = GITHUB_DEBUG_TAG) { server, feed ->
        server.enqueue(MockResponse().setBody(debugReleaseJson("""
            {"name":"NovelBook-debug-1000006.apk"},
            {"name":"update-1000006.json","state":"starter"},
            {"name":"update-1000003.json"},
            {"name":"NovelBook-debug-1000003.apk"},
            {"name":"update-1000005.json"},
            {"name":"NovelBook-debug-1000005.apk","size":42000,"created_at":"2026-12-12T06:38:24Z"}
        """.trimIndent())))
        server.enqueue(MockResponse().setBody(
            """{"versionCode":1000005,"apk":"NovelBook-debug-1000005.apk","sha256":"$checksum"}""",
        ))

        val available = feed.check(installedCode = 1_000_004) as UpdateCheck.Available
        assertEquals("Debug #5", available.update.tag)
        assertEquals(1_000_005L, available.update.versionCode)
        assertEquals("2026-12-12T06:38:24Z", available.update.publishedAt)
        assertEquals(server.url("/debug-latest/NovelBook-debug-1000005.apk").toString(), available.update.url)
        assertEquals("/releases/tags/debug-latest", server.takeRequest().path)
        assertEquals("/debug-latest/update-1000005.json", server.takeRequest().path)
    }

    @Test
    fun debugChannelRejectsMetadataForADifferentBuild() = withFeed(prereleaseTag = GITHUB_DEBUG_TAG) { server, feed ->
        server.enqueue(MockResponse().setBody(debugReleaseJson(
            """{"name":"update-1000005.json"},{"name":"NovelBook-debug-1000005.apk"}""",
        )))
        server.enqueue(MockResponse().setBody(
            """{"versionCode":1000006,"apk":"NovelBook-debug-1000005.apk","sha256":"$checksum"}""",
        ))
        assertThrows(IOException::class.java) { feed.check(installedCode = 1_000_004) }
    }

    @Test
    fun debugChannelDoesNotDownloadMetadataForAnInstalledBuild() = withFeed(prereleaseTag = GITHUB_DEBUG_TAG) { server, feed ->
        server.enqueue(MockResponse().setBody(debugReleaseJson(
            """{"name":"update-1000005.json"},{"name":"NovelBook-debug-1000005.apk"}""",
        )))
        assertEquals(UpdateCheck.UpToDate, feed.check(installedCode = 1_000_005))
        assertEquals(1, server.requestCount)
    }

    private fun debugReleaseJson(assets: String): String =
        """{"tag_name":"debug-latest","prerelease":true,"assets":[$assets]}"""

    private fun withFeed(
        prereleaseTag: String? = null,
        test: (MockWebServer, AppUpdateFeed) -> Unit,
    ) {
        MockWebServer().use { server ->
            server.start()
            val feed = AppUpdateFeed(
                server.url(if (prereleaseTag == GITHUB_DEBUG_TAG) "/releases/tags/debug-latest" else "/latest.json").toString(),
                server.url("/").toString().removeSuffix("/"),
                OkHttpClient(),
                prereleaseTag = prereleaseTag,
            )
            test(server, feed)
        }
    }

    private companion object {
        val checksum = "a".repeat(64)
        val releaseJson = """{"tag_name":"v0.19","published_at":"2026-01-15T10:00:00Z","assets":[{"name":"NovelBook-v0.19.apk","size":42000},{"name":"update.json"}]}"""
        val metadataJson = """{"versionCode":114,"apk":"NovelBook-v0.19.apk","sha256":"$checksum"}"""
    }
}
