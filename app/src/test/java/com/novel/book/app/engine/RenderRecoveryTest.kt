package com.novel.book.app.engine

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RenderRecoveryTest {
    private val report = """
        Tín hiệu: SIGABRT (6), mã -1
        Thông báo abort: Pipeline create failed VK_ERROR_DEVICE_LOST
        Luồng gặp sự cố: RenderThread (TID 42)
    """.trimIndent()

    @Test fun matchesAbortOrCause() {
        assertTrue(isVulkanRenderAbort(report))
        assertTrue(isVulkanRenderAbort(report.replace("Thông báo abort", "Nguyên nhân")))
    }

    @Test fun rejectsOtherThreadsSignalsAndIncidentalMentions() {
        assertFalse(isVulkanRenderAbort(report.replace("RenderThread", "main")))
        assertFalse(isVulkanRenderAbort(report.replace("SIGABRT (6)", "SIGSEGV (11)")))
        assertFalse(isVulkanRenderAbort(report.replace("VK_ERROR_DEVICE_LOST", "VK_ERROR_UNKNOWN")))
        assertFalse(isVulkanRenderAbort(report.replace("Thông báo abort", "Android")))
        assertFalse(isVulkanRenderAbort(""))
    }
}
