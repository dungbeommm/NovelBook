package com.novel.book.app.engine

import android.content.Context
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

// Match only the faulting thread and abort reason in formatNativeTombstone, including cached reports.
internal fun isVulkanRenderAbort(text: String): Boolean =
    text.lineSequence().any { it.startsWith("Tín hiệu: SIGABRT (6)") } &&
        text.lineSequence().any { it.startsWith("Luồng gặp sự cố: RenderThread (TID ") } &&
        text.lineSequence().any {
            (it.startsWith("Thông báo abort: ") || it.startsWith("Nguyên nhân: ")) &&
                "VK_ERROR_DEVICE_LOST" in it
        }

internal object RenderRecovery {
    var checking by mutableStateOf(Build.VERSION.SDK_INT >= 30)
        private set
    var active by mutableStateOf(false)
        private set
    val restricted get() = active || checking

    fun check(context: Context) {
        try {
            SystemExitReports.refresh(context) { report ->
                if (isVulkanRenderAbort(report.text)) {
                    val prefs = context.getSharedPreferences("render_recovery", Context.MODE_PRIVATE)
                    if (report.timestamp > prefs.getLong("handled", 0L)) {
                        active = true
                        prefs.edit().putLong("handled", report.timestamp).apply()
                    }
                }
            }
        } finally {
            checking = false
        }
    }

    fun restore() { active = false }
}
