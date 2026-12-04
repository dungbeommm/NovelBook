package com.novel.book.app.engine

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.net.URI

/** One URL policy shared by UI and networking. Cleartext HTTP is disabled app-wide. */
object UrlPolicy {
    fun normalizeHttps(raw: String): String? {
        val value = raw.trim()
        val uri = runCatching { URI(value) }.getOrNull() ?: return null
        if (!uri.scheme.equals("https", ignoreCase = true)) return null
        if (uri.host.isNullOrBlank() || uri.userInfo != null) return null
        val httpUrl = value.toHttpUrlOrNull() ?: return null
        if (!httpUrl.isHttps || httpUrl.host.isBlank()) return null
        if (httpUrl.username.isNotEmpty() || httpUrl.password.isNotEmpty()) return null
        return httpUrl.toString()
    }

    fun normalizeHttpOrHttps(raw: String): String? {
        val value = raw.trim()
        val uri = runCatching { URI(value) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase().orEmpty()
        if (scheme != "https" && scheme != "http") return null
        if (uri.host.isNullOrBlank() || uri.userInfo != null) return null
        val httpUrl = value.toHttpUrlOrNull() ?: return null
        if (httpUrl.host.isBlank()) return null
        if (httpUrl.username.isNotEmpty() || httpUrl.password.isNotEmpty()) return null
        return httpUrl.toString()
    }

    fun isAllowed(raw: String): Boolean = normalizeHttps(raw) != null

    fun isHttpOrHttpsAllowed(raw: String): Boolean = normalizeHttpOrHttps(raw) != null
}