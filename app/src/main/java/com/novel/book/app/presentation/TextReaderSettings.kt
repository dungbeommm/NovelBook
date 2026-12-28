package com.novel.book.app.presentation

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class TextReaderSettings(
    val paged: Boolean = false,
    val autoNext: Boolean = true,
    val speed: Int = 32,
    val font: Int = 1,
    val size: Int = 20,
    val bold: Boolean = false,
    val lineHeight: Int = 155,
    val spacing: Int = 12,
    val margin: Int = 20,
    val justify: Boolean = false,
    val theme: Int = 1,
    val photo: String = "",
    val brightness: Int = -1,
    val hideStatusBar: Boolean = false,
    val keepScreenOn: Boolean = true,
    val showProgress: Boolean = true,
    val orientation: Int = 0,
)

@Serializable
data class TextBookmark(
    val storyId: String,
    val url: String,
    val chapter: Int,
    val title: String,
    val offset: Int,
    val excerpt: String,
)

@Serializable
internal data class TextReaderData(
    val settings: TextReaderSettings = TextReaderSettings(),
    val marks: List<TextBookmark> = emptyList(),
)

internal class TextReaderStore {
    private val json = Json { ignoreUnknownKeys = true }
    private val saves = Channel<TextReaderData>(Channel.CONFLATED)

    fun start(context: Context, scope: CoroutineScope, restore: (TextReaderData) -> Unit, failed: () -> Unit) {
        scope.launch(Dispatchers.IO) {
            val prefs = runCatching { context.getSharedPreferences("text_reader", Context.MODE_PRIVATE) }
                .getOrElse { failed(); return@launch }
            val initial = runCatching {
                prefs.getString("data", null)?.let { json.decodeFromString<TextReaderData>(it) }
            }.onFailure { failed() }.getOrNull()
            if (initial != null) restore(initial)
            for (data in saves) {
                runCatching { prefs.edit().putString("data", json.encodeToString(data)).apply() }
                    .onFailure { failed() }
            }
        }
    }

    fun save(ui: UiState) {
        saves.trySend(TextReaderData(ui.textSettings, ui.readerBookmarks))
    }
}
