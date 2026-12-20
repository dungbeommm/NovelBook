package com.novel.book.app.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SystemExitReportsTest {
    @Test
    fun nativeTombstoneShowsTheCrashingThreadAndLibraryOffset() {
        // AOSP tombstone wire fixture, including an unrelated thread and skipped fields.
        val hex =
            "302a521a080b1207534947534547561801220b534547565f4d4150455252720c73616d706c652061626f" +
            "72747a0e0a0c73616d706c652063617573658201110829120d08291209756e72656c6174656482014408" +
            "2a1240082a120d7265616465722d6e6174697665222808a2032209726561645f70616765281032112f6c" +
            "69622f6c69627265616465722e736f42033564662a030b0c0d8a01020000"
        val bytes = hex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        val rendered = formatNativeTombstone(bytes)

        assertTrue(rendered.contains("SIGSEGV (11)"))
        assertTrue(rendered.contains("sample abort"))
        assertTrue(rendered.contains("sample cause"))
        assertTrue(rendered.contains("reader-native (TID 42)"))
        assertTrue(rendered.contains("#00 pc 000001a2 /lib/libreader.so (read_page+16) (BuildId: 5df)"))
        assertFalse(rendered.contains("unrelated"))
    }

    @Test
    fun anrReportKeepsOnlyTheRecordedProcess() {
        val trace = """
            ----- pid 41 at 2026-12-20 13:00:00 -----
            unrelated process
            ----- end 41 -----
            ----- pid 42 at 2026-12-20 13:00:00 -----
            "main" prio=5
              at com.novel.book.app.ReaderActivity.onCreate(ReaderActivity.kt:42)
            ----- end 42 -----
        """.trimIndent()

        val rendered = formatAndroidAnrTrace(trace, pid = 42, truncated = false)

        assertTrue(rendered.startsWith("----- pid 42 "))
        assertTrue(rendered.contains("ReaderActivity.onCreate"))
        assertFalse(rendered.contains("unrelated"))
        assertEquals("", formatAndroidAnrTrace(trace, pid = 100, truncated = false))
    }
}
