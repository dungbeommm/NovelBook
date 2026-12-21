package com.novel.book.app

import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.pm.PackageInfoCompat
import com.novel.book.app.engine.AppLogger
import java.io.File
import java.io.IOException
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.attribute.BasicFileAttributes
import kotlin.concurrent.thread

internal object UpdateCacheCleanup {
    private const val PREFS = "update_cache_cleanup"
    private const val VERSION = "version"
    private const val STALE_DIR = ".previous-version-cache"
    private val excluded = setOf(STALE_DIR, "app-updates", "WebView")

    @Suppress("DEPRECATION")
    fun onStartup(context: Context) {
        val cacheDir = context.cacheDir
        val staleDir = File(cacheDir, STALE_DIR).toPath()
        runCatching {
            val packageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            val version = PackageInfoCompat.getLongVersionCode(packageInfo)
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val previousVersion = prefs.getLong(VERSION, 0L)
            if (previousVersion == version) return@runCatching

            val replacedExistingInstall = packageInfo.firstInstallTime > 0L &&
                packageInfo.lastUpdateTime > packageInfo.firstInstallTime
            if (shouldClean(previousVersion, version, replacedExistingInstall)) {
                stageEntries(cacheDir, staleDir)
            }
            prefs.edit().putLong(VERSION, version).apply()
        }.onFailure { AppLogger.w("UpdateCache", "Không thể chuẩn bị dọn cache sau cập nhật", it) }

        if (Files.isDirectory(staleDir, NOFOLLOW_LINKS)) {
            thread(isDaemon = true, name = "update-cache-cleanup") {
                runCatching {
                    Files.walkFileTree(staleDir, object : SimpleFileVisitor<Path>() {
                        override fun visitFile(file: Path, attrs: BasicFileAttributes): FileVisitResult {
                            Files.deleteIfExists(file)
                            return FileVisitResult.CONTINUE
                        }

                        override fun postVisitDirectory(dir: Path, error: IOException?): FileVisitResult {
                            if (error != null) throw error
                            Files.deleteIfExists(dir)
                            return FileVisitResult.CONTINUE
                        }
                    })
                }.onFailure { AppLogger.w("UpdateCache", "Không thể dọn cache phiên bản cũ", it) }
            }
        }
    }

    internal fun shouldClean(previous: Long, installed: Long, replacedInstall: Boolean): Boolean =
        if (previous == 0L) replacedInstall else installed > previous

    internal fun stageEntries(cacheDir: File, staleDir: Path) {
        // Move old files before cache clients start, then delete them off the startup thread.
        val entries = (cacheDir.listFiles() ?: throw IOException("Cannot list app cache"))
            .filterNot { it.name in excluded }
        if (entries.isEmpty()) return
        check(!Files.isSymbolicLink(staleDir))
        val batch = Files.createTempDirectory(Files.createDirectories(staleDir), "update-")
        entries.forEach { entry -> Files.move(entry.toPath(), batch.resolve(entry.name)) }
    }
}
