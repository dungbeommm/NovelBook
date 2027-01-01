// Adapted from Melox ExternalTagEditorLauncher.kt and SaltAudioEditorLauncher.kt
// (Inefy-03/Melox d19d5a1, GPL-3.0). Use the original MediaStore/SAF URI,
// not a broad file provider, and grant access only to the chosen song.
package com.novel.book.app.presentation

import android.content.ClipData
import android.content.ComponentName
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.MediaStore
import androidx.annotation.DrawableRes
import androidx.core.net.toUri
import com.novel.book.app.R

internal enum class MusicExternalAction(
    val label: String,
    val packageName: String,
    @DrawableRes val icon: Int,
    val edits: Boolean = true,
) {
    MUSIC_TAG("Music Tag Editor", "com.xjcheng.musictageditor", R.drawable.ic_external_music_tag),
    LYRICO("Lyrico", "com.lonx.lyrico", R.drawable.ic_external_lyrico),
    // The official Lyrico external-edit integration documents its debug package.
    LYRICO_DEBUG("Lyrico (Debug)", "com.lonx.lyrico.debug", R.drawable.ic_external_lyrico),
    LUNABEAT("LunaBeat", "com.example.LyricBox", R.drawable.ic_external_lunabeat),
    SALT_EDIT("Salt Audio Editor", "com.xuncorp.saltaudioanalyzer", R.drawable.ic_external_salt_audio_analyzer),
    SALT_ANALYZE("Salt Audio Analyzer", "com.xuncorp.saltaudioanalyzer", R.drawable.ic_external_salt_audio_analyzer, edits = false);

    val optionKey: String
        get() = "editor_" + (if (this == LYRICO_DEBUG) LYRICO else this).name
}

internal fun Song.externalEditorUri(): Uri? {
    val uri = id.toUri().takeIf { it.scheme == "content" && !it.authority.isNullOrBlank() } ?: return null
    if (Build.VERSION.SDK_INT >= 29 && uri.authority == MediaStore.AUTHORITY && volume.isNotBlank()) {
        val mediaId = runCatching { ContentUris.parseId(uri) }.getOrNull()
        if (mediaId != null && mediaId >= 0) {
            return runCatching { ContentUris.withAppendedId(MediaStore.Audio.Media.getContentUri(volume), mediaId) }.getOrDefault(uri)
        }
    }
    return uri
}

internal fun Context.canWriteMusicEditorUri(uri: Uri): Boolean =
    checkUriPermission(uri, Process.myPid(), Process.myUid(), Intent.FLAG_GRANT_WRITE_URI_PERMISSION) == PackageManager.PERMISSION_GRANTED

private fun Context.musicEditorFilePath(uri: Uri): String? {
    if (uri.authority != MediaStore.AUTHORITY) return null
    return runCatching {
        contentResolver.query(uri, arrayOf(MediaStore.MediaColumns.DATA), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0)?.takeIf(String::isNotBlank) else null
        }
    }.getOrNull()
}

internal fun musicExternalEditorIntents(context: Context, song: Song, action: MusicExternalAction): List<Intent> {
    val uri = song.externalEditorUri() ?: return emptyList()
    val mediaStoreUri = uri.takeIf { it.authority == MediaStore.AUTHORITY }
    val mediaId = mediaStoreUri?.let { runCatching { ContentUris.parseId(it) }.getOrNull() }
    val mime = song.mime.takeIf { it.startsWith("audio/", ignoreCase = true) ||
        ((action == MusicExternalAction.SALT_EDIT || action == MusicExternalAction.SALT_ANALYZE) &&
            it in setOf("application/ogg", "application/x-ogg")) } ?: "audio/*"
    // Music Tag and LunaBeat also accept legacy path extras. Read only the selected track.
    val path = if (action == MusicExternalAction.MUSIC_TAG || action == MusicExternalAction.LUNABEAT)
        context.musicEditorFilePath(uri) else null

    fun Intent.trackExtras() {
        putExtra(Intent.EXTRA_TITLE, "${song.title} - ${song.artist}")
        putExtra("title", song.title)
        putExtra("artist", song.artist)
        putExtra("album", song.album)
        putExtra("display_name", song.filename)
        path?.let {
            putExtra("filepath", it)
            putExtra("path", it)
            putExtra("filePath", it)
        }
        mediaId?.let {
            putExtra("id", it)
            putExtra("songId", it)
            putExtra("mediaId", it)
        }
        putExtra("uri", uri.toString())
        putExtra("contentUrl", uri.toString())
        putExtra("contentUri", uri.toString())
        putExtra("contenturl", uri.toString())
        putExtra("content_uri", uri.toString())
        mediaStoreUri?.let { putExtra("mediaStoreUri", it.toString()) }
    }
    fun baseIntent(intentAction: String): Intent = Intent(intentAction).apply {
        setPackage(action.packageName)
        addCategory(Intent.CATEGORY_DEFAULT)
        setDataAndType(uri, mime)
        clipData = ClipData.newRawUri("audio", uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        if (action.edits && context.canWriteMusicEditorUri(uri)) {
            addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        }
    }

    return when (action) {
        MusicExternalAction.MUSIC_TAG -> {
            val component = ComponentName(action.packageName, "com.xjcheng.musictageditor.SongDetailActivity")
            listOf(
                baseIntent(Intent.ACTION_EDIT).apply { setComponent(component); trackExtras() },
                baseIntent(Intent.ACTION_VIEW).apply { setComponent(component); trackExtras() },
                baseIntent(Intent.ACTION_VIEW).apply { trackExtras() },
                baseIntent(Intent.ACTION_SEND).apply {
                    setDataAndType(null, mime)
                    putExtra(Intent.EXTRA_STREAM, uri)
                    trackExtras()
                },
            )
        }
        MusicExternalAction.LYRICO, MusicExternalAction.LYRICO_DEBUG -> listOf(
            baseIntent("com.lonx.lyrico.action.EDIT_TAG").apply {
                putExtra(Intent.EXTRA_STREAM, uri)
                trackExtras()
            },
        )
        MusicExternalAction.LUNABEAT -> listOf(
            baseIntent(Intent.ACTION_EDIT).apply {
                component = ComponentName(action.packageName, "com.example.LyricBox.SongMetadataEditActivity")
                putExtra(Intent.EXTRA_STREAM, uri)
                path?.let { putExtra("audio_path", it) }
                mediaId?.let { putExtra("media_store_id", it) }
            },
        )
        MusicExternalAction.SALT_EDIT -> listOf(baseIntent(Intent.ACTION_EDIT))
        MusicExternalAction.SALT_ANALYZE -> listOf(baseIntent(Intent.ACTION_VIEW))
    }
}

@Suppress("DEPRECATION")
internal fun Context.canOpenMusicExternalEditor(intent: Intent): Boolean {
    val component = intent.component
    if (component != null) {
        return runCatching {
            packageManager.getActivityInfo(component, 0).let { it.enabled && it.exported && it.applicationInfo.enabled }
        }.getOrDefault(false)
    }
    return packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
        .any { it.activityInfo?.exported == true && it.activityInfo?.enabled == true }
}

internal fun availableMusicExternalActions(isAvailable: (MusicExternalAction) -> Boolean): List<MusicExternalAction> =
    MusicExternalAction.entries.filter(isAvailable)

@Suppress("DEPRECATION")
internal fun installedMusicExternalEditors(context: Context, song: Song): List<MusicExternalAction> =
    availableMusicExternalActions { action ->
        // Melox hasExternalEditor checks installation separately from launch
        // compatibility. Do not silently hide installed older app versions.
        runCatching {
            context.packageManager.getApplicationInfo(action.packageName, 0).enabled
        }.getOrDefault(false) || runCatching {
            musicExternalEditorIntents(context, song, action).any(context::canOpenMusicExternalEditor)
        }.getOrDefault(false)
    }
