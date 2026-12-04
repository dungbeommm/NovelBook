package com.novel.book.app.model

import java.net.URI
import java.security.MessageDigest

object StoryIds {
    fun normalizeUrl(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        if (raw.startsWith("epub://")) return raw.trimEnd('/')
        return try {
            val u = URI(raw.trim()); val host = (u.host ?: "").lowercase().removePrefix("www.")
            val path = (u.path ?: "/").trimEnd('/').ifBlank { "/" }; val scheme = (u.scheme ?: "https").lowercase()
            "$scheme://$host$path"
        } catch (_: Exception) { raw.trim().substringBefore('#').substringBefore('?').trimEnd('/') }
    }
    /**
     * Canonicalizes a chapter or TOC page URL while preserving query parameters (matching NovelBook's
     * `Lqsa.y` link normalization) so `?chap=1` and `?chap=2` remain distinct chapter links.
     */
    fun chapterKey(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        val trimmed = raw.trim().substringBefore('#')
        if (trimmed.startsWith("epub://")) return trimmed.trimEnd('/')
        return try {
            val u = URI(trimmed)
            val scheme = (u.scheme ?: "https").lowercase()
            val host = (u.host ?: "").lowercase().removePrefix("www.")
            val path = (u.path ?: "/").trimEnd('/').ifBlank { "/" }
            val query = u.rawQuery?.takeIf { it.isNotBlank() }
            if (query != null) "$scheme://$host$path?$query" else "$scheme://$host$path"
        } catch (_: Exception) {
            trimmed.trimEnd('/')
        }
    }

    fun hostOf(url: String?): String = try { (URI(url).host ?: "").lowercase().removePrefix("www.") } catch (_: Exception) { "" }
    fun titleIdentity(title: String?, storyUrl: String?, chapterUrl: String?, source: String?): String? {
        val host = hostOf(storyUrl).ifBlank { hostOf(chapterUrl) }.ifBlank {
            val raw = source.orEmpty().trim().lowercase()
            hostOf(if (raw.contains("://")) raw else "https://$raw")
                .takeIf { it.contains('.') } ?: ""
        }
        val name = java.text.Normalizer.normalize(title.orEmpty(), java.text.Normalizer.Form.NFC)
            .lowercase(java.util.Locale.ROOT).replace(Regex("[^a-z0-9\\p{L}]+"), " ").trim()
        return if (host.isNotBlank() && name.isNotBlank()) "title:$host:$name" else null
    }
    fun sourceLabel(url: String?): String {
        val ext = runCatching {
            com.novel.book.app.engine.extensions.NovelBookExtensionStore.findForUrl(url.orEmpty())
        }.getOrNull()
        val h = hostOf(url)
        if (ext != null && !ext.isMultiSiteBridge() && ext.metadata.name.isNotBlank()) {
            return ext.metadata.name
        }
        if (h.isNotBlank()) return h
        return ext?.metadata?.name?.ifBlank { "Nguồn" } ?: "Nguồn"
    }
    fun storyId(explicitId:String?=null, storyUrl:String?=null, chapterUrl:String?=null, folder:String?=null, title:String?=null, source:String?=null):String {
        val id=explicitId?.trim().orEmpty(); if(id.isNotBlank()&&!id.startsWith("http")&&id!="__empty__") return id
        val su=normalizeUrl(storyUrl); if(su.isNotBlank()) return "story:"+sha1(su).take(16)
        val cu=normalizeUrl(chapterUrl); if(cu.isNotBlank()) return "story:"+sha1(guessStoryUrlFromChapter(cu).ifBlank{cu}).take(16)
        if(!folder.isNullOrBlank()) return "folder:$folder"
        if(!title.isNullOrBlank()) return "title:"+sha1("${source.orEmpty()}|$title").take(16)
        return "unknown"
    }
    fun chapterId(chapterUrl:String?,index:Int=0):String { val u=normalizeUrl(chapterUrl); return if(u.isNotBlank()) "ch:"+sha1(u).take(16) else "ch:idx:$index" }
    fun epubId(bytes:ByteArray):String="epub-"+MessageDigest.getInstance("SHA-256").digest(bytes).joinToString(""){"%02x".format(it)}.take(24)
    fun aliases(id:String,storyUrl:String?,chapterUrl:String?,localBookId:String?,title:String,source:String?):List<String> = buildSet {
        if(id.isNotBlank()) add(id); normalizeUrl(storyUrl).takeIf{it.isNotBlank()}?.let{add(it)}; normalizeUrl(chapterUrl).takeIf{it.isNotBlank()}?.let{add(it)}; localBookId?.takeIf{it.isNotBlank()}?.let{add(it)}
        titleIdentity(title, storyUrl, chapterUrl, source)?.let { add(it) }
    }.toList()
    fun guessStoryUrlFromChapter(chapterUrl:String):String { val u=normalizeUrl(chapterUrl); if(u.isBlank()||u.startsWith("epub://")) return u; return try { val uri=URI(u); val parts=uri.path.trim('/').split('/').filter{it.isNotBlank()}; if(parts.size<=1)return u; val last=parts.last().lowercase(); val looks=last.contains("chuong")||last.contains("chapter")||last.matches(Regex("""^(?:c|ch|chap|tap|hoi|ep|episode)[-_]?\d+.*"""))||last.matches(Regex(".*[-_]\\d+.*"))||last.matches(Regex("\\d+(?:\\.html?)?")); if(!looks)return u; "${uri.scheme}://${uri.host}/${parts.dropLast(1).joinToString("/")}" }catch(_:Exception){u} }

    /**
     * Resolves the story detail URL for [rawUrl] using any matching enabled NovelBook extension's
     * story `regexp` across path prefixes before falling back to [guessStoryUrlFromChapter].
     */
    fun resolveStoryUrl(rawUrl: String): String {
        val norm = normalizeUrl(rawUrl)
        if (norm.isBlank() || norm.startsWith("epub://")) return norm
        val guessed = guessStoryUrlFromChapter(norm)
        val ext = runCatching {
            com.novel.book.app.engine.extensions.NovelBookExtensionStore.findForUrl(rawUrl)
        }.getOrNull()
        if (ext != null && ext.metadata.regexp.isNotBlank()) {
            // 1. Story URL already matching the extension's regexp (including broad/unanchored
            //    patterns like lohi2 `.../truyen/` or truyencv `truyencv.io/.*`) must stay intact.
            if (guessed == norm && (ext.matchesStoryRegexp(norm) || ext.matchesStoryRegexp("$norm/"))) {
                return norm
            }
            // 2. Chapter URL whose guessed parent story URL matches the extension's regexp.
            if (guessed != norm && (ext.matchesStoryRegexp(guessed) || ext.matchesStoryRegexp("$guessed/"))) {
                return guessed
            }
            // 2b. Numeric-ID story URL (e.g. STV `/truyen/fanqie/1/7704577522674961470`,
            //     SiTruyenCV `/story/12345`): `guessed` stripped the book ID so it does NOT match
            //     the story regexp, while `norm` itself DOES match -> keep `norm` intact!
            if (ext.matchesStoryRegexp(norm) || ext.matchesStoryRegexp("$norm/")) {
                return norm
            }
            // 3. Fallback for chapter URLs with non-standard chapter segments: walk longest-to-shortest
            //    only when `norm` itself does not match an anchored story regexp.
            if (!ext.matchesStoryRegexp(norm) && !ext.matchesStoryRegexp("$norm/")) {
                val uri = runCatching { URI(norm) }.getOrNull()
                val host = uri?.host.orEmpty()
                val scheme = (uri?.scheme ?: "https").lowercase()
                val parts = uri?.path?.trim('/')?.split('/')?.filter { it.isNotBlank() }.orEmpty()
                if (host.isNotBlank() && parts.size > 1) {
                    for (prefixLen in (parts.size - 1) downTo 1) {
                        val candidate = "$scheme://$host/${parts.take(prefixLen).joinToString("/")}"
                        if (ext.matchesStoryRegexp(candidate) || ext.matchesStoryRegexp("$candidate/")) {
                            return candidate
                        }
                    }
                }
            }
        }
        return guessed
    }
    private fun sha1(s:String)=MessageDigest.getInstance("SHA-1").digest(s.toByteArray()).joinToString(""){"%02x".format(it)}
}
