// Adapted from KeiHome (284f215). Copyright 2026 KeiHome contributors.
// Licensed under Apache-2.0. See assets/licenses/KeiHome-Apache-2.0.txt.
package com.novel.book.app.engine

import android.content.Context
import android.os.Build
import android.os.Process
import java.io.File
import java.time.Instant
import androidx.core.content.pm.PackageInfoCompat
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors

/** Archive of logcat output filtered to this NovelBook process. */
object AppLogStore {
  enum class Level(val priority: Int) { VERBOSE(2), DEBUG(3), INFO(4), WARN(5), ERROR(6), OFF(7) }

  private const val RETENTION_MS = 7L * 24 * 60 * 60 * 1000
  private val exports = AppLogExportCache(retentionMillis = RETENTION_MS)
  private val writer = AppLogWriter()
  private val logLine = Regex("^\\s*(\\d+\\.\\d+)\\s+\\d+\\s+\\d+\\s+([VDIWEF])\\s+.*")

  private fun preferences(context: Context) = context.getSharedPreferences("app_logs", Context.MODE_PRIVATE)

  private fun loadLevel(context: Context): Level = runCatching {
    Level.valueOf(preferences(context).getString("level", Level.INFO.name) ?: Level.INFO.name)
  }.getOrDefault(Level.INFO)

  fun level(context: Context): Level = writer.level { loadLevel(context) }

  fun setLevel(context: Context, level: Level) {
    writer.setLevel(level) {
      check(preferences(context).edit().putString("level", level.name).commit())
    }
    android.util.Log.i("NovelBookLogs", "Log level set to ${level.name}")
  }

  fun start(context: Context) {
    val app = context.applicationContext
    writer.start({ loadLevel(app) }) { registerStop ->
      runCatching {
        val process = ProcessBuilder("logcat", "-v", "epoch", "-T", "1", "--pid=${Process.myPid()}")
          .redirectErrorStream(true).start()
        registerStop { process.destroy() }
        try { process.inputStream.bufferedReader().useLines { lines ->
          lines.forEach { line ->
            val currentLevel = level(app)
            if (currentLevel == Level.OFF) return@forEach
            val match = logLine.matchEntire(line) ?: return@forEach
            val priority = when (match.groupValues[2]) {
              "V" -> 2; "D" -> 3; "I" -> 4; "W" -> 5; else -> 6
            }
            if (priority < currentLevel.priority) return@forEach
            val timestamp = (match.groupValues[1].toDoubleOrNull()?.times(1000))?.toLong() ?: return@forEach
            if (timestamp < System.currentTimeMillis() - RETENTION_MS) return@forEach
            writer.enqueueLine({ archiveDirectory(app) }, timestamp, line.replace('\r', ' ')) {
              android.util.Log.w("NovelBookLogs", "Could not append logcat line", it)
            }
          }
        } } finally { process.destroy() }
      }.onFailure { android.util.Log.w("NovelBookLogs", "App log collection unavailable", it) }
    }
  }

  private fun archiveDirectory(context: Context) = File(context.filesDir, "app-logs")

  /** Releases an App-owned test archive; production keeps one writer for its process lifetime. */
  internal fun closeArchive(context: Context) = writer.close { archiveDirectory(context) }

  fun stats(context: Context, since: Long, until: Long = System.currentTimeMillis()): Pair<Long, Int> =
    writer.access({ archiveDirectory(context) }) { it.stats(since, until) }

  fun clear(context: Context, since: Long, until: Long = System.currentTimeMillis()): Int =
    writer.access({ archiveDirectory(context) }) { it.clear(since, until) }

  /** Runs on IO. Each returned ZIP keeps its own name and contents for subsequent sharing. */
  fun export(context: Context, since: Long, until: Long = System.currentTimeMillis()): File {
    val packageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
    val versionName = packageInfo.versionName.orEmpty()
    val versionCode = PackageInfoCompat.getLongVersionCode(packageInfo)
    val environment = exportEnvironment(context, versionName, versionCode)
    val crashes = AppLogger.readCrashReports(context).filter { it.timestamp in since..until }
      .associate { it.kind.name.lowercase(java.util.Locale.ROOT) to it.text }
    return exports.export(File(context.cacheDir, "app-log-exports"), versionName, versionCode.coerceIn(0, Int.MAX_VALUE.toLong()).toInt()) { target ->
      writer.access({ archiveDirectory(context) }) { archive -> archive.export(since, until, target, environment, crashes) }
    }
  }

  private fun exportEnvironment(context: Context, versionName: String, versionCode: Long): String = buildString {
    appendLine("Exported: ${Instant.now()}")
    appendLine("Package: ${context.packageName}")
    appendLine("Version: $versionName ($versionCode)")
    appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE})")
    appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
    appendLine("Build: ${Build.DISPLAY}")
    appendLine("ABIs: ${Build.SUPPORTED_ABIS.joinToString()}")
  }
}

/** Serializes archive I/O and keeps the collector lifecycle independent of disk writes. */
internal class AppLogWriter {
  private val executor = Executors.newSingleThreadExecutor { work ->
    Thread(work, "NovelBookAppLogWriter").apply { isDaemon = true }
  }
  private val archives = mutableMapOf<File, HourlyAppLogArchive>()
  private val levelLock = Any()
  @Volatile private var activeLevel: AppLogStore.Level? = null
  private var collect: ((registerStop: (() -> Unit) -> Unit) -> Unit)? = null
  private var stopCollector: (() -> Unit)? = null
  private var collecting = false

  fun level(load: () -> AppLogStore.Level): AppLogStore.Level = activeLevel ?: synchronized(levelLock) {
    activeLevel ?: load().also { activeLevel = it }
  }

  fun start(
    load: () -> AppLogStore.Level,
    collect: (registerStop: (() -> Unit) -> Unit) -> Unit,
  ): Unit = synchronized(levelLock) {
    if (this.collect != null) return
    this.collect = collect
    level(load)
    startCollectorIfEnabled()
  }

  fun setLevel(level: AppLogStore.Level, persist: () -> Unit) {
    val stop: (() -> Unit)?
    synchronized(levelLock) {
      persist()
      activeLevel = level
      if (level == AppLogStore.Level.OFF) {
        stop = stopCollector
        stopCollector = null
      } else {
        stop = null
        startCollectorIfEnabled()
      }
    }
    stop?.let { val _ = runCatching { it() } }
  }

  private fun startCollectorIfEnabled() {
    val collect = collect ?: return
    if (collecting || activeLevel == AppLogStore.Level.OFF) return
    collecting = true
    Thread({
      try {
        collect { stopper ->
          val stopNow = synchronized(levelLock) {
            if (activeLevel == AppLogStore.Level.OFF) true
            else { stopCollector = stopper; false }
          }
          if (stopNow) { val _ = runCatching { stopper() } }
        }
      } finally {
        synchronized(levelLock) {
          collecting = false
          stopCollector = null
        }
      }
    }, "NovelBookAppLogs").apply { isDaemon = true; start() }
  }

  fun enqueueLine(directory: () -> File, timestamp: Long, line: String, onFailure: (Throwable) -> Unit) {
    executor.execute {
      runCatching { archive(directory()).append(timestamp, line) }.onFailure(onFailure)
    }
  }

  fun <T> access(directory: () -> File, action: (HourlyAppLogArchive) -> T): T =
    afterPendingWrites { action(archive(directory())) }

  fun close(directory: () -> File) = afterPendingWrites {
    archives.remove(directory().canonicalFile)?.close()
  }

  private fun archive(directory: File): HourlyAppLogArchive {
    val canonical = directory.canonicalFile
    return archives.getOrPut(canonical) { HourlyAppLogArchive(canonical) }
  }

  private fun <T> afterPendingWrites(action: () -> T): T = try {
    executor.submit<T> { action() }.get()
  } catch (interrupted: InterruptedException) {
    Thread.currentThread().interrupt()
    throw interrupted
  } catch (failure: ExecutionException) {
    throw failure.cause ?: failure
  }
}
