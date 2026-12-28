package com.novel.book.app.video

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

internal data class Watch(
    val source: String, val title: Title, val episode: String, val name: String,
    val position: Long, val duration: Long, val updated: Long,
) {
    val key get() = playbackKey(source, title.id, episode)
}

internal data class ShelfData(val saved: List<Watch> = emptyList(), val history: List<Watch> = emptyList())

/** Never persist a stream URI, request headers, script output or subtitle content. */
internal class VideoLibrary {
    companion object {
        private val writes = Dispatchers.IO.limitedParallelism(1)
    }

    suspend fun read(context: Context): ShelfData = withContext(writes) {
        val data = context.getSharedPreferences("video_library_v1", Context.MODE_PRIVATE).all
        fun rows(prefix: String) = data.filterKeys { it.startsWith(prefix) }.values.mapNotNull {
            runCatching {
                val obj = JSONObject(it as String)
                Watch(obj.getString("source"), Title(videoId(obj.getString("id")), obj.getString("title")),
                    videoId(obj.getString("episode")), obj.getString("name"),
                    obj.getLong("position"), obj.getLong("duration"), obj.getLong("updated"))
            }.getOrNull()
        }.sortedByDescending { it.updated }
        ShelfData(rows("saved/"), rows("watch/"))
    }

    fun write(context: Context, watch: Watch, favorite: Boolean? = null) {
        // A final checkpoint must survive ViewModel clearance on Back.
        CoroutineScope(writes).launch {
            val prefs = context.getSharedPreferences("video_library_v1", Context.MODE_PRIVATE)
            val key = if (favorite == null) "watch/" + watch.key
                else "saved/" + playbackKey(watch.source, watch.title.id, "film")
            if (favorite == false) {
                prefs.edit().remove(key).apply()
            } else {
                val json = JSONObject().put("source", watch.source).put("id", watch.title.id)
                    .put("title", watch.title.name).put("episode", watch.episode).put("name", watch.name)
                    .put("position", watch.position).put("duration", watch.duration).put("updated", watch.updated)
                prefs.edit().putString(key, json.toString()).apply()
            }
        }
    }
}
