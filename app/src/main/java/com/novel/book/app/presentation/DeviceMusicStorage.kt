package com.novel.book.app.presentation

import android.content.Context
import android.os.Build
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.system.Os
import android.system.OsConstants
import androidx.core.net.toUri

internal data class DeviceMusicStorage(val bytes: Long, val granted: Boolean, val incomplete: Boolean)

internal data class MusicFile(val key: String, val size: Long)

internal fun totalMusicFiles(files: List<MusicFile>, granted: Boolean, unreadable: Boolean): DeviceMusicStorage {
    val sizes = mutableMapOf<String, Long>()
    for (file in files) sizes[file.key] = maxOf(sizes[file.key] ?: 0L, file.size)
    return DeviceMusicStorage(sizes.values.sum(), granted, unreadable || sizes.values.any { it == 0L })
}

internal fun musicPath(volume: String, path: String): String =
    (if (volume.equals("external_primary", true)) "primary" else volume.lowercase()) + ":" + path.trimStart('/')

// The merged external collection keeps the track IDs used by queues and history.
// Resolve SAF aliases only for accounting, never by matching display name or size alone.
internal fun measureMusicFiles(
    context: Context, indexed: List<Song>, documents: List<Song>, granted: Boolean, unreadable: Boolean,
): DeviceMusicStorage {
    val mediaIds = mutableMapOf<String, String>()
    val paths = mutableMapOf<String, String>()
    val files = ArrayList<MusicFile>(indexed.size + documents.size)
    for (song in indexed) {
        if (documents.isNotEmpty()) {
            mediaIds[song.id.substringAfterLast('/')] = song.id
            if (song.volume.isNotEmpty() && song.filename.isNotEmpty()) {
                paths[musicPath(song.volume, song.folder + "/" + song.filename)] = song.id
            }
        }
        files.add(MusicFile(song.id, song.measuredSize(context)))
    }
    val physicalFiles = mutableMapOf<Pair<Long, Long>, String>()
    for (song in documents) {
        val uri = song.id.toUri()
        val doc = runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull()
        val mediaUri = if (Build.VERSION.SDK_INT >= 29) runCatching { MediaStore.getMediaUri(context, uri) }.getOrNull() else null
        val id = when {
            mediaUri != null -> mediaUri.lastPathSegment
            uri.authority == "media" -> uri.lastPathSegment
            uri.authority == "com.android.providers.media.documents" && doc?.startsWith("audio:") == true ->
                doc.substringAfter(':')
            else -> null
        }
        val path = if (uri.authority == "com.android.externalstorage.documents" && doc != null) {
            musicPath(doc.substringBefore(':'), doc.substringAfter(':'))
        } else null
        val mapped = mediaIds[id] ?: paths[path]
        // Some document providers expose no MediaStore mapping. Compare regular files
        // by device/inode, opening only same-name candidates rather than the whole library.
        val physical = if (mapped == null) song.fileIdentity(context) else null
        val key = mapped ?: physical?.let { identity ->
            physicalFiles.getOrPut(identity) {
                indexed.firstOrNull { it.filename == song.filename && it.fileIdentity(context) == identity }?.id
                    ?: mediaUri?.toString() ?: path ?: song.id
            }
        } ?: mediaUri?.toString() ?: path ?: song.id
        files.add(MusicFile(key, song.measuredSize(context)))
    }
    return totalMusicFiles(files, granted, unreadable)
}

private fun Song.fileIdentity(context: Context): Pair<Long, Long>? = runCatching {
    context.contentResolver.openFileDescriptor(id.toUri(), "r")?.use {
        val stat = Os.fstat(it.fileDescriptor)
        if (OsConstants.S_ISREG(stat.st_mode) && stat.st_ino > 0L) stat.st_dev to stat.st_ino else null
    }
}.getOrNull()

private fun Song.measuredSize(context: Context): Long {
    if (sizeBytes > 0L) return sizeBytes
    return runCatching {
        context.contentResolver.openAssetFileDescriptor(id.toUri(), "r")?.use {
            it.length.takeIf { length -> length > 0 } ?: it.parcelFileDescriptor.statSize
        }
    }.getOrNull() ?: 0L
}
