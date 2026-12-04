package com.novel.book.app.engine.extensions

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NovelBookMahoaCodecTest {

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    @Test
    fun roundTripsVietnameseTextAndJson() {
        val sample = "{\"name\": \"Truyện Full — Đọc Sách 2026!\", \"ok\": true}\n\tĐộc giả Ước Mơ"
        val encoded = NovelBookMahoaCodec.encodeText(sample)
        val decoded = NovelBookMahoaCodec.decodeText(encoded, expectedSha256 = sha256(sample.toByteArray(Charsets.UTF_8)))
        assertEquals(sample, decoded)
    }

    @Test
    fun roundTripsBinaryBytesAcrossAllPadBitCases() {
        for (length in listOf(0, 1, 2, 3, 4, 5, 17, 1024, 9103)) {
            val raw = ByteArray(length) { idx -> ((idx * 73 + 19) and 0xFF).toByte() }
            val (encoded, padBits) = NovelBookMahoaCodec.encodeBytes(raw)
            assertTrue(padBits in 0..4)
            val expectedHash = sha256(raw)
            val decoded = NovelBookMahoaCodec.decodeBytes(
                encodedBytes = encoded.toByteArray(Charsets.US_ASCII),
                padBits = padBits,
                expectedSha256 = expectedHash,
            )
            assertArrayEquals("Mismatch for length=$length", raw, decoded)
        }
    }

    @Test
    fun streamingDecodeRejectsCorruptedSha256() {
        val raw = byteArrayOf(0x50, 0x4B, 0x03, 0x04, 0x14, 0x00, 0x00, 0x08)
        val (encoded, padBits) = NovelBookMahoaCodec.encodeBytes(raw)
        val res = runCatching {
            NovelBookMahoaCodec.decodeBytesStream(
                input = ByteArrayInputStream(encoded.toByteArray(Charsets.US_ASCII)),
                output = ByteArrayOutputStream(),
                padBits = padBits,
                expectedSha256 = "0".repeat(64),
            )
        }
        assertTrue(res.isFailure)
    }
}
