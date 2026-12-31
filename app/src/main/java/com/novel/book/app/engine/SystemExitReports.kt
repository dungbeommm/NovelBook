package com.novel.book.app.engine

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import android.util.AtomicFile
import android.util.Log
import androidx.annotation.RequiresApi
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
internal enum class CrashReportKind(val label: String) {
    JAVA("Java/Kotlin"),
    NATIVE("Native"),
    ANR("ANR"),
}

@Serializable
internal data class CrashReport(
    val kind: CrashReportKind,
    val timestamp: Long,
    val text: String,
    val hasTrace: Boolean = false,
)

internal object SystemExitReports {
    private const val TAG = "SystemExitReports"
    private const val MAX_EXIT_RECORDS = 32
    private const val MAX_ANR_BYTES = 96 * 1024
    private const val MAX_TOMBSTONE_BYTES = 4 * 1024 * 1024
    private val lock = Any()
    private val json = Json { ignoreUnknownKeys = true }

    @Serializable
    private data class Cache(
        val clearedAt: Long = 0L,
        val reports: List<CrashReport> = emptyList(),
    )

    fun refresh(context: Context, onLastNative: ((CrashReport) -> Unit)? = null): List<CrashReport> = synchronized(lock) {
        val file = cacheFile(File(context.filesDir, "logs"))
        val current = read(file)
        if (Build.VERSION.SDK_INT < 30) return@synchronized current.reports
        val updated = runCatching { collect(context, current, onLastNative) }
            .onFailure { Log.w(TAG, "Could not read Android exit history", it) }
            .getOrDefault(current)
        if (updated != current) write(file, updated)
        updated.reports
    }

    fun clear(directory: File) = synchronized(lock) {
        write(cacheFile(directory), Cache(clearedAt = System.currentTimeMillis()))
    }

    private fun cacheFile(directory: File) = AtomicFile(File(directory, "system-exit-reports.json"))

    private fun read(file: AtomicFile): Cache = runCatching {
        json.decodeFromString<Cache>(file.readFully().toString(Charsets.UTF_8))
    }.getOrDefault(Cache())

    private fun write(file: AtomicFile, cache: Cache) {
        runCatching {
            val bytes = json.encodeToString(cache).toByteArray(Charsets.UTF_8)
            val stream = file.startWrite()
            try {
                stream.write(bytes)
                file.finishWrite(stream)
            } catch (error: Throwable) {
                file.failWrite(stream)
                throw error
            }
        }.onFailure { Log.w(TAG, "Could not save Android exit reports", it) }
    }

    @RequiresApi(30)
    private fun collect(context: Context, current: Cache, onLastNative: ((CrashReport) -> Unit)?): Cache {
        val manager = context.getSystemService(ActivityManager::class.java) ?: return current
        val entries = manager.getHistoricalProcessExitReasons(context.packageName, 0, MAX_EXIT_RECORDS)
        val latest = current.reports.associateBy { it.kind }.toMutableMap()
        val seen = mutableSetOf<CrashReportKind>()
        for (entry in entries) {
            if (entry.timestamp <= current.clearedAt) continue
            val kind = when (entry.reason) {
                ApplicationExitInfo.REASON_CRASH_NATIVE -> CrashReportKind.NATIVE
                ApplicationExitInfo.REASON_ANR -> CrashReportKind.ANR
                else -> continue
            }
            if (!seen.add(kind)) continue
            val previous = latest[kind]
            if (previous != null &&
                (previous.timestamp > entry.timestamp || (previous.timestamp == entry.timestamp && previous.hasTrace))
            ) continue
            val report = render(entry, kind)
            if (previous?.timestamp != entry.timestamp || report.hasTrace) latest[kind] = report
        }
        val last = entries.firstOrNull { it.processName == context.packageName }
        if (last?.reason == ApplicationExitInfo.REASON_CRASH_NATIVE) {
            latest[CrashReportKind.NATIVE]?.takeIf { it.timestamp == last.timestamp }?.let { onLastNative?.invoke(it) }
        }
        return current.copy(reports = latest.values.sortedByDescending { it.timestamp })
    }

    @RequiresApi(30)
    private fun render(entry: ApplicationExitInfo, kind: CrashReportKind): CrashReport {
        val native = kind == CrashReportKind.NATIVE
        val trace = runCatching {
            entry.traceInputStream?.use { stream ->
                val limit = if (native) MAX_TOMBSTONE_BYTES else MAX_ANR_BYTES
                val bytes = stream.readLimited(limit + 1)
                if (native) {
                    check(bytes.size <= limit) { "Tombstone vượt giới hạn 4 MiB" }
                    formatNativeTombstone(bytes)
                } else {
                    val text = bytes.decodeToString(endIndex = minOf(bytes.size, limit))
                    formatAndroidAnrTrace(text, entry.pid, bytes.size > limit)
                }
            }?.takeIf { it.isNotBlank() }
        }.onFailure { Log.w(TAG, "Could not read ${kind.label} trace", it) }
        val details = trace.getOrNull()
        val occurred = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS Z", Locale.US).format(Date(entry.timestamp))
        val report = buildString {
            appendLine(if (native) "NovelBook • Crash native" else "NovelBook • ANR")
            appendLine("Thời điểm: $occurred")
            appendLine("Tiến trình: ${entry.processName} (PID ${entry.pid})")
            if (native) appendLine("Trạng thái thoát: ${entry.status}")
            entry.description?.takeIf { it.isNotBlank() }?.let { appendLine("Android: ${it.take(1024)}") }
            appendLine()
            when {
                details != null -> appendLine(details)
                native && Build.VERSION.SDK_INT < 31 -> appendLine("Android 11 ghi thông tin thoát tiến trình. Tombstone native có từ Android 12.")
                trace.isFailure -> appendLine("Không đọc được dấu vết chi tiết do Android cung cấp.")
                else -> appendLine("Android không còn cung cấp dấu vết chi tiết cho sự cố này.")
            }
        }.trimEnd()
        return CrashReport(kind, entry.timestamp, report, hasTrace = details != null)
    }

    private fun InputStream.readLimited(limit: Int): ByteArray {
        val result = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (result.size() < limit) {
            val count = read(buffer, 0, minOf(buffer.size, limit - result.size()))
            if (count <= 0) break
            result.write(buffer, 0, count)
        }
        return result.toByteArray()
    }
}

private val anrProcessHeader = Regex("""(?m)^----- pid (\d+) at [^\r\n]+""")
private val anrProcessEnd = Regex("""(?m)^----- end \d+ -----""")

internal fun formatAndroidAnrTrace(text: String, pid: Int, truncated: Boolean): String {
    val headers = anrProcessHeader.findAll(text).toList()
    val ownIndex = headers.indexOfFirst { it.groupValues[1].toIntOrNull() == pid }
    if (headers.isNotEmpty() && ownIndex < 0) return ""
    val ownTrace = if (ownIndex >= 0) {
        val start = headers[ownIndex].range.first
        val next = headers.getOrNull(ownIndex + 1)?.range?.first ?: text.length
        val end = anrProcessEnd.find(text, start)?.range?.last?.plus(1) ?: text.length
        text.substring(start, minOf(next, end)).trim()
    } else {
        text.trim()
    }
    return if (truncated && ownTrace.isNotBlank()) {
        "$ownTrace\n\n… Android cung cấp nhiều dữ liệu hơn giới hạn hiển thị của ứng dụng."
    } else ownTrace
}
