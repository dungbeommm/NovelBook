package com.novel.book.app.engine

import android.content.Context
import android.os.Build
import android.util.AtomicFile
import android.util.Log
import java.io.File
import java.io.FileWriter
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.ArrayDeque
import java.util.Date
import java.util.Locale

/**
 * Lightweight persistent rotating logger for NovelBook (NovelBook extensions, HTTP, Cloudflare,
 * TTS runtime, and uncaught crashes) with one-tap export from Settings.
 */
object AppLogger {

    private const val MAX_MEMORY_LINES = 1500
    private const val MAX_FILE_BYTES = 1024L * 1024L // 1 MB per log file (2 MB max with .1 backup)

    private val lock = Any()
    private val logEntryStart = Regex("""(?m)^\d{4}-\d{2}-\d{2} [0-9:.]+ [DIWE]/""")
    private val crashEntryStart = Regex("""(?m)^\d{4}-\d{2}-\d{2} [0-9:.]+ E/CRASH: """)
    private val memoryLines = ArrayDeque<String>(MAX_MEMORY_LINES)
    private val timeFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)

    @Volatile private var logFile: File? = null
    @Volatile private var backupFile: File? = null
    @Volatile private var crashFile: AtomicFile? = null
    @Volatile private var crashHandlerInstalled = false

    fun init(context: Context) {
        val dir = File(context.filesDir, "logs").apply { mkdirs() }
        val primary = File(dir, "novelbook.log")
        val backup = File(dir, "novelbook.log.1")
        synchronized(lock) {
            logFile = primary
            backupFile = backup
            crashFile = AtomicFile(File(dir, "last-crash.txt"))
            if (memoryLines.isEmpty() && primary.isFile) {
                runCatching {
                    primary.readLines(Charsets.UTF_8).takeLast(MAX_MEMORY_LINES).forEach {
                        memoryLines.addLast(it)
                    }
                }
            }
        }
        installCrashHandler()
        i("App", "Khởi động NovelBook (Android ${Build.VERSION.RELEASE} / API ${Build.VERSION.SDK_INT}, ${Build.MANUFACTURER} ${Build.MODEL})")
    }

    private fun installCrashHandler() {
        if (crashHandlerInstalled) return
        crashHandlerInstalled = true
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                runCatching { saveCrash(thread, throwable) }
                runCatching { e("CRASH", "Uncaught exception on thread ${thread.name}", throwable) }
            } finally {
                previous?.uncaughtException(thread, throwable)
            }
        }
    }

    private fun saveCrash(thread: Thread, throwable: Throwable) {
        val file = crashFile ?: return
        val timestamp = synchronized(timeFormat) { timeFormat.format(Date()) }
        val report = buildString {
            appendLine("NovelBook crash • $timestamp")
            appendLine("${Build.MANUFACTURER} ${Build.MODEL} • Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("Thread: ${thread.name}")
            appendLine(throwable.stackTraceToString())
        }
        synchronized(lock) {
            val output = file.startWrite()
            try {
                output.write(report.toByteArray(Charsets.UTF_8))
                file.finishWrite(output)
            } catch (failure: Throwable) {
                file.failWrite(output)
                throw failure
            }
        }
    }

    fun readLastCrash(): String? = synchronized(lock) {
        val stored = runCatching { crashFile?.readFully()?.toString(Charsets.UTF_8) }.getOrNull()
        if (!stored.isNullOrBlank()) return@synchronized stored

        // Recover the last crash logged by a build before the dedicated report was added.
        for (file in listOfNotNull(logFile, backupFile)) {
            val log = runCatching { file.readText(Charsets.UTF_8) }.getOrNull() ?: continue
            val start = crashEntryStart.findAll(log).lastOrNull() ?: continue
            val end = logEntryStart.find(log, start.range.last + 1)?.range?.first ?: log.length
            return@synchronized log.substring(start.range.first, end).trimEnd()
        }
        null
    }

    internal fun readCrashReports(context: Context): List<CrashReport> {
        val systemReports = SystemExitReports.refresh(context)
        val javaReport = readLastCrash()?.let { report ->
            val firstLine = report.lineSequence().firstOrNull().orEmpty()
            val timestamp = runCatching {
                synchronized(timeFormat) {
                    timeFormat.parse(firstLine.substringAfter(" • ").take(23))?.time ?: 0L
                }
            }.getOrDefault(0L)
            CrashReport(CrashReportKind.JAVA, timestamp, report)
        }
        return (systemReports + listOfNotNull(javaReport)).sortedByDescending { it.timestamp }
    }

    fun d(tag: String, message: String) = append("D", tag, message, null)
    fun i(tag: String, message: String) = append("I", tag, message, null)
    fun w(tag: String, message: String, throwable: Throwable? = null) = append("W", tag, message, throwable)
    fun e(tag: String, message: String, throwable: Throwable? = null) = append("E", tag, message, throwable)

    private fun append(level: String, tag: String, message: String, throwable: Throwable?) {
        val ts = synchronized(timeFormat) { timeFormat.format(Date()) }
        val cleanMsg = message.replace('\r', ' ').trimEnd()
        val entry = buildString {
            append(ts).append(' ').append(level).append('/').append(tag).append(": ").append(cleanMsg)
            if (throwable != null) {
                val sw = StringWriter()
                throwable.printStackTrace(PrintWriter(sw))
                append('\n').append(sw.toString().trimEnd())
            }
        }
        runCatching {
            when (level) {
                "E" -> Log.e(tag, cleanMsg, throwable)
                "W" -> Log.w(tag, cleanMsg, throwable)
                "I" -> Log.i(tag, cleanMsg)
                else -> Log.d(tag, cleanMsg)
            }
        }
        synchronized(lock) {
            for (line in entry.split('\n')) {
                if (memoryLines.size >= MAX_MEMORY_LINES) memoryLines.removeFirst()
                memoryLines.addLast(line)
            }
            val file = logFile ?: return
            runCatching {
                if (file.isFile && file.length() >= MAX_FILE_BYTES) {
                    val bak = backupFile
                    if (bak != null) {
                        if (bak.exists()) bak.delete()
                        file.renameTo(bak)
                    }
                }
                file.parentFile?.mkdirs()
                FileWriter(file, true).use { fw ->
                    fw.write(entry)
                    fw.write("\n")
                }
            }
        }
    }

    fun readRecent(maxLines: Int = 400): String = synchronized(lock) {
        if (memoryLines.isEmpty()) return@synchronized ""
        val skip = (memoryLines.size - maxLines).coerceAtLeast(0)
        memoryLines.drop(skip).joinToString("\n")
    }

    fun exportText(): String = synchronized(lock) {
        val header = buildString {
            appendLine("=== NovelBook Diagnostic Log ===")
            appendLine("Exported: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.US).format(Date())}")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE}, API ${Build.VERSION.SDK_INT})")
            appendLine("ABIs: ${Build.SUPPORTED_ABIS.joinToString(", ")}")
            appendLine("================================")
        }
        val body = buildString {
            val bak = backupFile
            val cur = logFile
            if (bak != null && bak.isFile) {
                runCatching { append(bak.readText(Charsets.UTF_8)) }
            }
            if (cur != null && cur.isFile) {
                runCatching { append(cur.readText(Charsets.UTF_8)) }
            } else if (memoryLines.isNotEmpty()) {
                append(memoryLines.joinToString("\n"))
            }
        }
        if (body.isBlank()) "$header\n(Chưa có log nào được ghi)\n" else "$header\n$body"
    }

    fun logSizeBytes(): Long = synchronized(lock) {
        (logFile?.takeIf { it.isFile }?.length() ?: 0L) +
            (backupFile?.takeIf { it.isFile }?.length() ?: 0L)
    }

    fun lineCount(): Int = synchronized(lock) { memoryLines.size }

    fun clear() {
        val directory = synchronized(lock) {
            memoryLines.clear()
            runCatching { logFile?.delete() }
            runCatching { backupFile?.delete() }
            runCatching { crashFile?.delete() }
            crashFile?.baseFile?.parentFile
        }
        directory?.let(SystemExitReports::clear)
    }
}
