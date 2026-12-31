package com.novel.book.app.presentation

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.media3.common.Player
import com.kyant.taglib.TagLib
import org.w3c.dom.Element
import org.w3c.dom.Node
import java.io.ByteArrayInputStream
import javax.xml.parsers.DocumentBuilderFactory

internal fun nextMusicMode(shuffle: Boolean, repeat: Int): Pair<Boolean, Int> = when {
    shuffle -> false to Player.REPEAT_MODE_ONE
    repeat == Player.REPEAT_MODE_ONE -> false to Player.REPEAT_MODE_ALL
    repeat == Player.REPEAT_MODE_ALL -> false to Player.REPEAT_MODE_OFF
    else -> true to Player.REPEAT_MODE_OFF
}

internal fun readLyricText(context: Context, uri: Uri): String? =
    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { reader ->
        val buffer = CharArray(4096)
        buildString {
            while (true) {
                val count = reader.read(buffer)
                if (count < 0) break
                require(length + count <= 256_000)
                append(buffer, 0, count)
            }
        }
    }?.trimStart('\uFEFF')?.takeIf(String::isNotBlank)

internal fun embeddedLyrics(context: Context, song: Song, ttmlFirst: Boolean = false): String? = runCatching {
    val tags = context.contentResolver.openFileDescriptor(Uri.parse(song.id), "r")?.use {
        TagLib.getMetadata(it.dup().detachFd(), false)?.propertyMap
    } ?: return null
    chooseLyrics(tags, ttmlFirst)
}.getOrNull()

internal fun chooseLyrics(tags: Map<String, Array<String>>, ttmlFirst: Boolean = false): String? =
    tags.entries.asSequence().filter { (key, _) ->
        val name = key.uppercase().substringAfter("TXXX:").replace("_", "").replace(" ", "")
        name in setOf("LYRICS", "LYRIC", "SYNCEDLYRICS", "UNSYNCEDLYRICS", "USLT", "SYLT", "TTML", "TTMLLYRICS")
    }.flatMap { it.value.asSequence() }.filter { it.isNotBlank() && it.length <= 256_000 }
        .maxByOrNull {
            when {
                it.contains("<tt") -> if (ttmlFirst) 2 else 1
                Regex("""\[\d+:\d+""").containsMatchIn(it) -> if (ttmlFirst) 1 else 2
                else -> 0
            }
        }

internal fun companionLyrics(context: Context, song: Song, folder: String?, ttmlFirst: Boolean = false): String? = runCatching {
    val tree = Uri.parse(folder ?: return null)
    val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
    val columns = arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME)
    val stem = song.filename.substringBeforeLast('.')
    val files = mutableMapOf<String, Uri>()
    context.contentResolver.query(children, columns, null, null, null)?.use { cursor ->
        while (cursor.moveToNext()) {
            val name = cursor.getString(1) ?: continue
            if (name.substringBeforeLast('.').equals(stem, true)) {
                files[name.substringAfterLast('.').lowercase()] =
                    DocumentsContract.buildDocumentUriUsingTree(tree, cursor.getString(0))
            }
        }
    }
    val order = if (ttmlFirst) listOf("ttml", "lrc", "spl") else listOf("lrc", "spl", "ttml")
    (order + listOf("srt", "vtt", "txt")).firstNotNullOfOrNull { ext ->
        files[ext]?.let { runCatching { readLyricText(context, it) }.getOrNull() }
    }
}.getOrNull()

private fun ttmlMillis(value: String): Long? {
    if (value.endsWith("ms")) return value.dropLast(2).toLongOrNull()?.takeIf { it in 0..59999999 }
    val parts = value.removeSuffix("s").split(':')
    val seconds = parts.last().toDoubleOrNull() ?: return null
    val minutes = parts.getOrNull(parts.size - 2)?.toLongOrNull() ?: 0
    val hours = parts.getOrNull(parts.size - 3)?.toLongOrNull() ?: 0
    return (hours * 3600000 + minutes * 60000 + kotlin.math.round(seconds * 1000).toLong())
        .takeIf { it in 0..59999999 }
}

internal class MusicLyricAnnotations {
    val alternate = mutableSetOf<Pair<Long, String>>()
    val readings = mutableMapOf<Pair<Long, String>, String>()
}

internal fun parseTtml(raw: String, annotations: MusicLyricAnnotations? = null): List<Pair<Long, String>> {
    if (raw.length > 256_000 || raw.contains("<!DOCTYPE", true) || raw.contains("<!ENTITY", true)) return emptyList()
    return runCatching {
        val parser = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            isExpandEntityReferences = false
        }.newDocumentBuilder()
        val lines = parser.parse(ByteArrayInputStream(raw.toByteArray())).getElementsByTagNameNS("*", "p")
        var firstVoice: String? = null
        (0 until lines.length).mapNotNull { index ->
            val line = lines.item(index) as Element
            val reading = StringBuilder()
            var start = ttmlMillis(line.getAttribute("begin"))
            val text = buildString {
                fun stamp(ms: Long) {
                    append("<" + ms / 60000 + ":" + (ms / 1000 % 60).toString().padStart(2, '0') +
                        "." + (ms % 1000).toString().padStart(3, '0') + ">")
                }
                var lastEnd: Long? = null
                for (i in 0 until line.childNodes.length) {
                    val node = line.childNodes.item(i)
                    if (node is Element) {
                        when (node.getAttribute("ttm:role")) {
                            "x-translation" -> continue
                            "x-roman", "x-romanization" -> {
                                reading.append(node.textContent)
                                continue
                            }
                        }
                        ttmlMillis(node.getAttribute("begin"))?.let { ms ->
                            if (start == null) start = ms
                            lastEnd?.takeIf { it < ms }?.let { stamp(it) }
                            stamp(ms)
                        }
                        append(node.textContent)
                        lastEnd = ttmlMillis(node.getAttribute("end"))
                    } else if (node.nodeType == Node.TEXT_NODE) append(node.nodeValue)
                }
                (lastEnd ?: ttmlMillis(line.getAttribute("end")))?.takeIf { '<' in this }?.let { stamp(it) }
            }.trim()
            val voice = line.getAttribute("ttm:agent").ifBlank { line.getAttribute("agent") }
            start?.takeIf { text.isNotBlank() }?.let { it to text }?.also { entry ->
                if (reading.isNotBlank()) annotations?.readings?.put(entry, reading.toString().trim())
                if (voice.isNotBlank()) {
                    if (firstVoice == null) firstVoice = voice
                    if (voice != firstVoice) annotations?.alternate?.add(entry)
                }
            }
        }.sortedBy { it.first }
    }.getOrDefault(emptyList())
}
