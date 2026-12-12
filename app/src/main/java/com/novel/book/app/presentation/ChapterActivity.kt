package com.novel.book.app.presentation

import com.novel.book.app.model.Story
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull

internal data class ChapterActivity(
    val storyId: String,
    val timeMs: Long,
    val isComic: Boolean,
    val hasListeningProgress: Boolean,
)

internal fun chapterActivity(
    history: Map<String, List<JsonObject>>,
    comicIds: Set<String>,
): List<ChapterActivity> = history.flatMap { (storyId, chapters) ->
    chapters.mapNotNull { chapter ->
        val readAt = (chapter["lastReadAt"] as? JsonPrimitive)?.longOrNull?.takeIf { it > 0 }
        val listenedAt = (chapter["lastListenedAt"] as? JsonPrimitive)?.longOrNull?.takeIf { it > 0 }
        val isComic = storyId in comicIds || readAt != null ||
            (chapter["isComic"] as? JsonPrimitive)?.booleanOrNull == true
        val time = (if (isComic) readAt ?: listenedAt else listenedAt) ?: return@mapNotNull null
        val hasListeningProgress = !isComic && (
            ((chapter["lastSentenceIndex"] as? JsonPrimitive)?.intOrNull ?: 0) > 0 ||
                ((chapter["progress"] as? JsonPrimitive)?.doubleOrNull ?: 0.0) > 0.0 ||
                (chapter["status"] as? JsonPrimitive)?.contentOrNull == "COMPLETED"
            )
        ChapterActivity(storyId, time, isComic, hasListeningProgress)
    }
}

internal fun Story.hasReadOrListened(activityIds: Set<String>): Boolean =
    id in activityIds || sentenceIndex > 0 || progress > 0f
