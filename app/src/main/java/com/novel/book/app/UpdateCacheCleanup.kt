package com.novel.book.app

import android.content.Context
import androidx.core.content.pm.PackageInfoCompat
import com.novel.book.app.engine.AppLogger
import com.novel.book.app.engine.update.isObsoleteUpdateApk
import kotlinx.coroutines.CompletableDeferred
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

    // Storage measurements (and the updater) must not race the deletion of staged cache.
    @Volatile
    private var cleanupFinished = CompletableDeferred(Unit)

    suspend fun awaitCompletion() = cleanupFinished.await()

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
                val webViewData = context.filesDir.parentFile?.resolve("app_webview")
                stageEntries(cacheDir, staleDir, version, webViewData)
            }
            // Do not advance the cleaned version if staging failed; a later startup can retry.
            if (!prefs.edit().putLong(VERSION, version).commit()) {
                throw IOException("Cannot persist cache cleanup version")
            }
        }.onFailure { AppLogger.w("UpdateCache", "Không thể chuẩn bị dọn cache sau cập nhật", it) }

        // Retry leftover batches on every startup, even if the version has not changed.
        if (Files.isDirectory(staleDir, NOFOLLOW_LINKS)) {
            val finished = CompletableDeferred<Unit>()
            cleanupFinished = finished
            runCatching {
                thread(isDaemon = true, name = "update-cache-cleanup") {
                    try {
                        deleteStagedEntries(staleDir)
                    } catch (error: Exception) {
                        AppLogger.w("UpdateCache", "Không thể dọn hết cache phiên bản cũ; sẽ thử lại ở lần mở sau", error)
                    } finally {
                        finished.complete(Unit)
                    }
                }
            }.onFailure {
                finished.complete(Unit)
                AppLogger.w("UpdateCache", "Không thể chạy dọn cache phiên bản cũ", it)
            }
        }
    }

    internal fun shouldClean(previous: Long, installed: Long, replacedInstall: Boolean): Boolean =
        if (previous == 0L) replacedInstall else installed > previous

    internal fun stageEntries(
        cacheDir: File,
        staleDir: Path,
        installedVersion: Long? = null,
        webViewData: File? = null,
    ) {
        // Move old files before cache clients start, then delete them off the startup thread.
        // Only exact WebView HTTP disk-cache paths are eligible. Never move the profile itself
        // (Cookies, History, Local Storage, IndexedDB, Service Worker data, etc.).
        val ordinary = (cacheDir.listFiles() ?: throw IOException("Cannot list app cache"))
            .filterNot { it.name in excluded }.map { it.toPath() }
        val httpCache = listOfNotNull(cacheDir.resolve("WebView"), webViewData)
            .flatMap(::webViewHttpCacheDirectories)
        val updates = cacheDir.resolve("app-updates").toPath()
        val oldApks = if (installedVersion != null && Files.isDirectory(updates, NOFOLLOW_LINKS)) {
            Files.newDirectoryStream(updates).use { paths ->
                paths.filter { path ->
                    Files.isRegularFile(path, NOFOLLOW_LINKS) &&
                        isObsoleteUpdateApk(path.fileName.toString(), installedVersion)
                }
            }
        } else emptyList()
        if (ordinary.isEmpty() && httpCache.isEmpty() && oldApks.isEmpty()) return
        check(!Files.isSymbolicLink(staleDir))
        val batch = Files.createTempDirectory(Files.createDirectories(staleDir), "update-")

        var failure: IOException? = null
        fun move(source: Path, target: Path) {
            try {
                Files.move(source, target)
            } catch (error: IOException) {
                if (failure == null) failure = error else failure?.addSuppressed(error)
            }
        }
        ordinary.forEach { path -> move(path, batch.resolve(path.fileName)) }
        // Unique buckets avoid name collisions for identically named HTTP caches in
        // app_webview and cache/WebView or files from the ordinary cache root.
        (httpCache + oldApks).forEach { path ->
            try {
                val bucket = Files.createTempDirectory(batch, "selected-")
                move(path, bucket.resolve(path.fileName))
            } catch (error: IOException) {
                if (failure == null) failure = error else failure?.addSuppressed(error)
            }
        }
        failure?.let { throw it }
    }

    private fun webViewHttpCacheDirectories(root: File): List<Path> {
        val rootPath = root.toPath()
        if (!Files.isDirectory(rootPath, NOFOLLOW_LINKS)) return emptyList()
        // Chromium WebView uses Default in modern versions, with older versions placing
        // network cache directly under WebView. Unknown directories are left alone.
        val profiles = listOf(rootPath, rootPath.resolve("Default"))
            .filter { Files.isDirectory(it, NOFOLLOW_LINKS) }
        return profiles.flatMap { profile ->
            listOf("HTTP Cache", "Cache")
                .map(profile::resolve)
                .filter { Files.isDirectory(it, NOFOLLOW_LINKS) }
        }
    }

    internal fun deleteStagedEntries(staleDir: Path) {
        if (!Files.isDirectory(staleDir, NOFOLLOW_LINKS)) return
        var failure: IOException? = null
        fun record(error: IOException) {
            if (failure == null) failure = error else failure?.addSuppressed(error)
        }
        fun delete(path: Path) {
            try {
                Files.deleteIfExists(path)
            } catch (error: IOException) {
                record(error)
            }
        }
        // Files.walkFileTree does NOT follow symlinks. Continue with the rest of the
        // batch even when a path cannot be removed and retain failures for a later retry.
        Files.walkFileTree(staleDir, object : SimpleFileVisitor<Path>() {
            override fun visitFile(file: Path, attrs: BasicFileAttributes): FileVisitResult {
                delete(file)
                return FileVisitResult.CONTINUE
            }

            override fun visitFileFailed(file: Path, exc: IOException): FileVisitResult {
                record(exc)
                return FileVisitResult.CONTINUE
            }

            override fun postVisitDirectory(dir: Path, exc: IOException?): FileVisitResult {
                if (exc != null) record(exc)
                delete(dir)
                return FileVisitResult.CONTINUE
            }
        })
        failure?.let { throw it }
    }
}
