package com.novel.book.app.presentation

import com.novel.book.app.model.Story
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChapterActivityTest {
    @Test fun keepsComicReadDatesSeparateFromListeningAndSupportsOlderComicHistory() {
        val history = mapOf(
            "comic" to listOf(buildJsonObject {
                put("lastReadAt", 20L)
                put("lastListenedAt", 10L)
            }),
            "older-comic" to listOf(buildJsonObject { put("lastListenedAt", 30L) }),
            "text" to listOf(buildJsonObject {
                put("lastListenedAt", 40L)
                put("lastSentenceIndex", 2)
            }),
            "undated" to listOf(buildJsonObject { put("lastReadAt", 0L) }),
        )
        assertEquals(
            listOf(
                ChapterActivity("comic", 20L, isComic = true, hasListeningProgress = false),
                ChapterActivity("older-comic", 30L, isComic = true, hasListeningProgress = false),
                ChapterActivity("text", 40L, isComic = false, hasListeningProgress = true),
            ),
            chapterActivity(history, setOf("older-comic")),
        )
    }

    @Test fun savedTitleAndLoadedChapterAloneDoNotCountAsListening() {
        val story = Story(
            id = "epub-example",
            title = "Sách thử",
            author = "",
            coverUrl = "",
            totalChapters = 2,
            tags = emptyList(),
            color = "",
            chapterTitle = "Chương đầu",
            sentenceCount = 12,
            lastListenedAt = 10L,
        )
        val opened = chapterActivity(
            mapOf(story.id to listOf(buildJsonObject {
                put("lastListenedAt", 10L)
                put("sentenceCount", 12)
                put("lastSentenceIndex", 0)
                put("progress", 0.0)
            })),
            comicIds = emptySet(),
        ).single()

        assertFalse(opened.hasListeningProgress)
        assertFalse(story.hasReadOrListened(emptySet()))
        assertTrue(story.hasReadOrListened(setOf(story.id)))
        assertTrue(story.copy(progress = 0.2f).hasReadOrListened(emptySet()))
    }
}
