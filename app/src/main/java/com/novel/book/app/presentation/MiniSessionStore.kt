package com.novel.book.app.presentation

import android.app.Application
import android.content.Context
import com.novel.book.app.model.placeholderStory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal enum class MiniKind { AUDIO, TEXT, COMIC, FILM, MUSIC, NONE }

internal data class MiniSession(val kind: MiniKind, val id: String) {
    companion object {
        val Empty = MiniSession(MiniKind.NONE, "")

        fun reading(id: String, comic: Boolean, text: Boolean): MiniSession {
            val kind = when {
                comic -> MiniKind.COMIC
                text -> MiniKind.TEXT
                else -> MiniKind.AUDIO
            }
            return MiniSession(kind, id)
        }
    }
}

internal fun UiState.readerSession(): MiniSession {
    val story = activeStory?.takeUnless { it.id == placeholderStory.id } ?: return MiniSession.Empty
    return MiniSession.reading(story.id, story.isComic, isTextReader)
}

// Music has its own live controller. Keep an explicitly opened reader selected
// across track changes, but let audio and film replace it as before.
internal fun MiniSession?.ownerAfter(next: MiniSession): MiniSession =
    if (next.kind == MiniKind.MUSIC && this != null &&
        (kind == MiniKind.TEXT || kind == MiniKind.COMIC)) this else next

internal enum class MusicDock { HIDDEN, FULL, COVER }

internal fun MiniSession?.musicDock(reader: MiniSession?, hasMusic: Boolean): MusicDock = when {
    !hasMusic -> MusicDock.HIDDEN
    this?.kind == MiniKind.MUSIC -> MusicDock.FULL
    this == null || (kind != MiniKind.TEXT && kind != MiniKind.COMIC) -> MusicDock.HIDDEN
    reader == null || reader != this || id.isBlank() -> MusicDock.FULL
    else -> MusicDock.COVER
}

internal fun opensMiniPlayer(
    distance: Float, velocity: Float, threshold: Float, flickDistance: Float, flickSpeed: Float,
): Boolean = distance >= threshold || (distance >= flickDistance && velocity <= -flickSpeed)

internal fun MiniSession.canRestoreFilm(
    current: MiniSession?, unlocked: Boolean, expanded: Boolean, hasEpisode: Boolean,
): Boolean = kind == MiniKind.FILM && current == this && unlocked && !expanded && !hasEpisode

/** Only an explicit open/play changes the dock owner. Browsing and passive history loads do not. */
internal class MiniSessionStore(app: Application, scope: CoroutineScope) {
    private val current = MutableStateFlow<MiniSession?>(null)
    val session = current.asStateFlow()
    private val changes = Channel<MiniSession>(Channel.CONFLATED)

    init {
        scope.launch(Dispatchers.IO) {
            val prefs = runCatching { app.getSharedPreferences("mini_session_v1", Context.MODE_PRIVATE) }.getOrNull()
            val saved = runCatching {
                val kind = MiniKind.valueOf(prefs?.getString("kind", null).orEmpty())
                val id = prefs?.getString("id", null).orEmpty()
                if (id.isBlank()) MiniSession.Empty else MiniSession(kind, id)
            }.getOrDefault(MiniSession.Empty)
            // An intent can open content before the initial disk read completes.
            current.compareAndSet(null, saved)
            for (next in changes) {
                runCatching {
                    prefs?.edit()?.putString("kind", next.kind.name)?.putString("id", next.id)?.apply()
                }
            }
        }
    }

    fun select(next: MiniSession) {
        val owner = current.value
        if (owner == owner.ownerAfter(next)) return
        current.value = next
        changes.trySend(next)
    }
}
