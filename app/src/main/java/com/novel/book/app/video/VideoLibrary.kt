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

/** Never persist stream URIs, request headers, raw script output or subtitle content.\n * Only a revalidated stable public cover URL (no query) may be kept with a title. */
internal class VideoLibrary {
    companion object {
        private val writes = Dispatchers.IO.limitedParallelism(1)
    }

    suspend fun read(context: Context): ShelfData = withContext(writes) {
        val data = context.getSharedPreferences("video_library_v1", Context.MODE_PRIVATE).all
        fun rows(prefix: String) = data.filterKeys { it.startsWith(prefix) }.values.mapNotNull {
            runCatching {
                val obj = JSONObject(it as String)
                val source = obj.getString("source")
                // Legacy v1 rows have no cover field. Do not trust persisted URLs
                // without rechecking the current installed source policy.
                val cover = validatedVideoCover(source, obj.optString("cover"))
                Watch(source, Title(videoId(obj.getString("id")), obj.getString("title"),
                    coverUrl = cover, coverSource = source.takeIf { cover.isNotBlank() }.orEmpty()),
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
                // Persist only a stable cover from the same source. Leave legacy
                // rows and playback/history keys otherwise unchanged.
                if (watch.title.coverSource == watch.source) {
                    validatedVideoCover(watch.source, watch.title.coverUrl)
                        .takeIf { it.isNotBlank() }?.let { json.put("cover", it) }
                }
                prefs.edit().putString(key, json.toString()).apply()
            }
        }
    }
}
