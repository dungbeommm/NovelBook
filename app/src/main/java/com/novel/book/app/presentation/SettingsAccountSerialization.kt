package com.novel.book.app.presentation

import org.json.JSONArray
import org.json.JSONObject
import com.novel.book.app.model.BrowserAccountSession
import com.novel.book.app.model.DriveBackupEntry
import com.novel.book.app.model.GoogleProfile

internal fun encodeGoogleProfile(p: GoogleProfile): String = JSONObject()
    .put("signedIn", p.signedIn)
    .put("name", p.name)
    .put("email", p.email)
    .put("photoUrl", p.photoUrl)
    .put("avatarColor", p.avatarColor)
    .put("lastSignedInAt", p.lastSignedInAt)
    .toString()

internal fun decodeGoogleProfile(raw: String): GoogleProfile {
    if (raw.isBlank()) return GoogleProfile()
    return runCatching {
        val o = JSONObject(raw)
        GoogleProfile(
            signedIn = o.optBoolean("signedIn", false),
            name = o.optString("name", ""),
            email = o.optString("email", ""),
            photoUrl = o.optString("photoUrl", ""),
            avatarColor = o.optString("avatarColor", "#1A73E8").ifBlank { "#1A73E8" },
            lastSignedInAt = o.optLong("lastSignedInAt", 0L),
        )
    }.getOrDefault(GoogleProfile())
}

internal fun encodeBrowserAccounts(items: List<BrowserAccountSession>): String {
    val arr = JSONArray()
    items.forEach { a ->
        arr.put(
            JSONObject()
                .put("id", a.id)
                .put("siteName", a.siteName)
                .put("domain", a.domain)
                .put("username", a.username)
                .put("signedIn", a.signedIn)
                .put("updatedAt", a.updatedAt),
        )
    }
    return arr.toString()
}

internal fun decodeBrowserAccounts(raw: String): List<BrowserAccountSession> {
    if (raw.isBlank()) return emptyList()
    return runCatching {
        val arr = JSONArray(raw)
        (0 until arr.length()).mapNotNull { idx ->
            val o = arr.optJSONObject(idx) ?: return@mapNotNull null
            val domain = o.optString("domain", "").trim()
            if (domain.isBlank()) return@mapNotNull null
            BrowserAccountSession(
                id = o.optString("id", domain),
                siteName = o.optString("siteName", domain),
                domain = domain,
                username = o.optString("username", ""),
                signedIn = o.optBoolean("signedIn", true),
                updatedAt = o.optLong("updatedAt", 0L),
            )
        }
    }.getOrDefault(emptyList())
}

internal fun encodeDriveBackups(items: List<DriveBackupEntry>): String {
    val arr = JSONArray()
    items.forEach { b ->
        arr.put(
            JSONObject()
                .put("id", b.id)
                .put("name", b.name)
                .put("kind", b.kind)
                .put("sizeBytes", b.sizeBytes)
                .put("updatedAt", b.updatedAt)
                .put("jsonPayload", b.jsonPayload),
        )
    }
    return arr.toString()
}

internal fun decodeDriveBackups(raw: String): List<DriveBackupEntry> {
    if (raw.isBlank()) return emptyList()
    return runCatching {
        val arr = JSONArray(raw)
        (0 until arr.length()).mapNotNull { idx ->
            val o = arr.optJSONObject(idx) ?: return@mapNotNull null
            val id = o.optString("id", "").ifBlank { return@mapNotNull null }
            DriveBackupEntry(
                id = id,
                name = o.optString("name", "NovelBook Backup"),
                kind = o.optString("kind", "backup"),
                sizeBytes = o.optLong("sizeBytes", 0L),
                updatedAt = o.optLong("updatedAt", 0L),
                jsonPayload = o.optString("jsonPayload", ""),
            )
        }
    }.getOrDefault(emptyList())
}


