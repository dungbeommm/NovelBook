package com.novel.book.app.engine.extensions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetAddress

class NovelBookUrlNormalizerTest {

    @Test
    fun convertsGitHubBlobAndTreeLinksToRaw() {
        val blobUrl = "https://github.com/novelbook-team/novelbook-extensions/blob/master/banlong/plugin.zip"
        assertEquals(
            "https://raw.githubusercontent.com/novelbook-team/novelbook-extensions/master/banlong/plugin.zip",
            NovelBookUrlNormalizer.normalizeInputUrl(blobUrl),
        )
        assertEquals(
            "https://raw.githubusercontent.com/novelbook-team/novelbook-extensions/master/plugin.json",
            NovelBookUrlNormalizer.normalizeInputUrl("https://github.com/novelbook-team/novelbook-extensions"),
        )
        assertEquals(
            "https://gitlab.com/user/repo/-/raw/main/ext/plugin.zip",
            NovelBookUrlNormalizer.normalizeInputUrl("https://gitlab.com/user/repo/-/blob/main/ext/plugin.zip"),
        )
    }

    @Test
    fun rejectsUnsafeSchemesAndPrivateOrLoopbackHosts() {
        assertNull(NovelBookUrlNormalizer.normalizeInputUrl("http://example.com/plugin.zip"))
        assertNull(NovelBookUrlNormalizer.normalizeInputUrl("file:///etc/passwd"))
        assertNull(NovelBookUrlNormalizer.normalizeInputUrl("https://user:pass@example.com/plugin.zip"))
        assertNull(NovelBookUrlNormalizer.normalizeInputUrl("https://user@example.com?q=1"))
        assertEquals(
            "https://api.example.com/?author=@writer",
            NovelBookUrlNormalizer.assertSafeExternalUrl("https://api.example.com?author=@writer"),
        )

        val blocked = listOf(
            "https://localhost/api",
            "https://127.0.0.1/api",
            "https://10.0.2.2/api",
            "https://169.254.169.254/latest/meta-data",
            "https://192.168.1.10/api",
            "https://[::1]/api",
            "https://printer.local/api",
        )
        for (url in blocked) {
            val res = runCatching { NovelBookUrlNormalizer.assertSafeExternalUrl(url) }
            assertTrue("Expected blocked URL: $url", res.isFailure)
        }

        val dnsBlocked = runCatching {
            NovelBookUrlNormalizer.assertSafeExternalUrl(
                "https://rebind.example.com/test",
                resolveHostAddresses = {
                    arrayOf(InetAddress.getByAddress(byteArrayOf(127, 0, 0, 1)))
                },
            )
        }
        assertTrue(dnsBlocked.isFailure)
    }

    @Test
    fun resolvesRelativeExtensionLinksSafely() {
        assertEquals(
            "https://blhvip.vn/truyen/ban-long/chuong-1",
            NovelBookUrlNormalizer.resolveExtensionUrl("/truyen/ban-long/chuong-1", "https://blhvip.vn"),
        )
        assertEquals(
            "https://cdn.example.com/cover.jpg",
            NovelBookUrlNormalizer.resolveExtensionUrl("//cdn.example.com/cover.jpg", "https://blhvip.vn"),
        )
        assertEquals(
            "",
            NovelBookUrlNormalizer.resolveExtensionUrl("javascript:alert(1)", "https://blhvip.vn"),
        )
        assertEquals(
            "https://api.lohi2.com/novel/novels?genre=Ti%C3%AAn%20Hi%E1%BB%87p",
            NovelBookUrlNormalizer.assertSafeExternalUrl("https://api.lohi2.com/novel/novels?genre=Tiên Hiệp"),
        )
        assertEquals(
            "https://api.lohi2.com/novels?genre=Ti%C3%AAn%20Hi%E1%BB%87p",
            NovelBookUrlNormalizer.resolveExtensionUrl("/novels?genre=Tiên Hiệp", "https://api.lohi2.com"),
        )
        assertEquals(
            "https://metruyencv.com/truyen/demo/chuong-1",
            NovelBookUrlNormalizer.resolveExtensionUrl("truyen/demo/chuong-1", "https://metruyencv.com"),
        )
        assertEquals(
            "https://cdn.example.com/api",
            NovelBookUrlNormalizer.assertSafeExternalUrl("//cdn.example.com/api", allowHttp = true),
        )
    }
}
