package com.novel.book.app.presentation

import android.os.SystemClock
import androidx.compose.runtime.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.novel.book.app.presentation.melox.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.collectLatest

internal fun LocalMusic.animationMode(smooth: Boolean) =
    if (smooth) LyricAnimationMode.entries.getOrNull(wordMode) ?: LyricAnimationMode.CURRENT_LINE
    else LyricAnimationMode.NEVER

internal fun musicDocument(raw: String, duration: Long): LyricsUiState {
    if (raw.isBlank() || raw.contains("<!DOCTYPE", true) || raw.contains("<!ENTITY", true)) return LyricsUiState.Unavailable
    val document = LyricsParser.parse(raw, LyricsSource.SIDECAR, durationMs = duration)
    return if (document != null) LyricsUiState.Available(document) else LyricsUiState.Unavailable
}

@Composable
internal fun MusicLyricSession(music: LocalMusic) {
    val song = music.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val requested = song != null && (music.expanded || music.miniLyrics && music.hasMusicSession)
    // A single document survives opening and collapsing the player.
    LaunchedEffect(song, music.lyricsFolder, music.lyricRevision, music.lyricOrder) {
        music.lyricState = LyricsUiState.Loading
        music.fallbackLyrics = emptyList()
        if (song == null) return@LaunchedEffect
        snapshotFlow { music.expanded || music.miniLyrics && music.hasMusicSession }.first { it }
        try {
            val raw = music.lyrics(song).orEmpty()
            val (state, fallback) = withContext(Dispatchers.Default) {
                val parsed = musicDocument(raw, song.duration)
                val lines = if (parsed is LyricsUiState.Unavailable && !raw.trimStart().startsWith("<"))
                    parseMusicLyrics(raw) else emptyList()
                parsed to lines
            }
            music.fallbackLyrics = fallback
            if (state !is LyricsUiState.Available) {
                music.lyricState = state
                return@LaunchedEffect
            }
            // Changing the reading display must not re-open the file or repeat source discovery.
            val original = state.copy(mediaId = song.id)
            snapshotFlow {
                if (music.showReadings && music.optionEnabled("autoReading", true))
                    JapaneseReadingStyle.entries.getOrNull(music.option("reading")) else null
            }.collectLatest { style ->
                music.lyricState = if (style == null) original else try {
                    withContext(Dispatchers.Default) {
                        original.copy(document = music.readings.annotate(original.document, japaneseStyle = style))
                    }
                } catch (error: Exception) {
                    if (error is CancellationException) throw error
                    original
                }
            }
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            music.lyricState = LyricsUiState.Unavailable
        }
    }
    val revision = music.discontinuity
    val delayMs = music.lyricDelay
    val active = requested && (music.lyricState as? LyricsUiState.Available)?.mediaId == song?.id
    LaunchedEffect(lifecycle, song?.id, active, music.playing, music.speed, revision, delayMs) {
        if (song == null || !active) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            do {
                music.lyricClock.value = PlaybackUiState(song.id, music.position - delayMs,
                    SystemClock.elapsedRealtime(), music.playing, music.speed, revision)
                if (!music.playing) break
                delay(500)
            } while (isActive)
        }
    }
}
