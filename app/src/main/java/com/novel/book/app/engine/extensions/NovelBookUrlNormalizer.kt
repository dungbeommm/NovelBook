package com.novel.book.app.engine.extensions

import okhttp3.Dns
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import com.novel.book.app.engine.UrlPolicy
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.URI

/**
 * URL normalization and SSRF safety checks for NovelBook repos, extension archives, and runtime fetches.
 */
object NovelBookUrlNormalizer {

    internal fun externalDns(delegate: Dns): Dns = Dns { hostname ->
        val addresses = delegate.lookup(hostname)
        if (addresses.any(::isDisallowedAddress)) {
            throw SecurityException("Tên miền trỏ về địa chỉ nội bộ: $hostname")
        }
        addresses
    }

    private val GITHUB_BLOB_OR_RAW_RE = Regex(
        """^https?://github\.com/([^/]+)/([^/]+)/(?:blob|raw)/([^/]+)/(.+)$""",
        RegexOption.IGNORE_CASE,
    )
    private val GITHUB_TREE_RE = Regex(
        """^https?://github\.com/([^/]+)/([^/]+)/tree/([^/]+)(?:/(.*))?$""",
        RegexOption.IGNORE_CASE,
    )
    private val GITHUB_REPO_ROOT_RE = Regex(
        """^https?://github\.com/([^/]+)/([^/]+)/?$""",
        RegexOption.IGNORE_CASE,
    )
    private val GITLAB_BLOB_RE = Regex(
        """^https?://gitlab\.com/([^/]+)/([^/]+)/-/blob/([^/]+)/(.+)$""",
        RegexOption.IGNORE_CASE,
    )
    private val EXPLICIT_SCHEME = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*:")
    private val BLOCKED_HOSTNAMES = setOf("localhost", "ip6-localhost", "ip6-loopback")

    /**
     * Converts user-pasted GitHub/GitLab web links (such as `/blob/master/...`) into direct raw URLs
     * and enforces HTTPS via [UrlPolicy].
     */
    fun normalizeInputUrl(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return null

        val converted = when {
            GITHUB_BLOB_OR_RAW_RE.matches(trimmed) -> {
                val m = GITHUB_BLOB_OR_RAW_RE.find(trimmed)!!
                "https://raw.githubusercontent.com/${m.groupValues[1]}/${m.groupValues[2]}/${m.groupValues[3]}/${m.groupValues[4]}"
            }
            GITLAB_BLOB_RE.matches(trimmed) -> {
                val m = GITLAB_BLOB_RE.find(trimmed)!!
                "https://gitlab.com/${m.groupValues[1]}/${m.groupValues[2]}/-/raw/${m.groupValues[3]}/${m.groupValues[4]}"
            }
            GITHUB_TREE_RE.matches(trimmed) -> {
                val m = GITHUB_TREE_RE.find(trimmed)!!
                val sub = m.groupValues[4].trim('/')
                val tail = if (sub.isBlank()) "plugin.json" else "$sub/plugin.json"
                "https://raw.githubusercontent.com/${m.groupValues[1]}/${m.groupValues[2]}/${m.groupValues[3]}/$tail"
            }
            GITHUB_REPO_ROOT_RE.matches(trimmed) -> {
                val m = GITHUB_REPO_ROOT_RE.find(trimmed)!!
                val repoName = m.groupValues[2].removeSuffix(".git")
                "https://raw.githubusercontent.com/${m.groupValues[1]}/$repoName/master/plugin.json"
            }
            else -> trimmed
        }
        return normalizeHttpsPermissive(converted)
    }

    /**
     * Enforces HTTPS and rejects credentials in the authority while allowing unencoded
     * spaces or UTF-8 characters inside path/query parameters (common in NovelBook search/genre URLs).
     */
    private fun normalizeHttpsPermissive(raw: String, allowHttp: Boolean = false): String? {
        UrlPolicy.normalizeHttps(raw)?.let { return it }
        val value = raw.trim()
        val isHttps = value.startsWith("https://", ignoreCase = true)
        val isHttp = value.startsWith("http://", ignoreCase = true)
        if (!isHttps && !(allowHttp && isHttp)) return null
        val authority = value.substringAfter("://")
            .substringBefore('/')
            .substringBefore('?')
            .substringBefore('#')
        if (authority.isBlank() || '@' in authority) return null
        val httpUrl = value.toHttpUrlOrNull() ?: return null
        if ((!httpUrl.isHttps && !allowHttp) || httpUrl.host.isBlank()) return null
        if (httpUrl.username.isNotEmpty() || httpUrl.password.isNotEmpty()) return null
        return httpUrl.toString()
    }

    /**
     * Resolves a possibly relative link returned by an extension script against [baseUrl].
     * Only HTTPS URLs passing [UrlPolicy] are returned; returns blank if invalid.
     */
    fun resolveExtensionUrl(rawUrl: String, baseUrl: String): String {
        val raw = rawUrl.trim()
        if (raw.isBlank()) return ""
        val base = normalizeHttpsPermissive(baseUrl, allowHttp = true).orEmpty()
        val candidate = when {
            raw.startsWith("https://", ignoreCase = true) -> raw
            raw.startsWith("//") -> "https:$raw"
            raw.startsWith("http://", ignoreCase = true) -> raw
            EXPLICIT_SCHEME.containsMatchIn(raw) -> return ""
            base.isNotBlank() -> {
                // Match NovelBook's qpg.v: host.trimEnd('/') + "/" + url.trimStart('/')
                // Avoids Java URI("https://host").resolve("truyen/a") -> "https://hosttruyen/a".
                if (raw.startsWith("?")) {
                    base.substringBefore('#').substringBefore('?') + raw
                } else if (raw.startsWith("#")) {
                    base.substringBefore('#') + raw
                } else if (raw.startsWith("./") || raw.startsWith("../")) {
                    val baseWithSlash = if (base.endsWith("/")) base else "$base/"
                    runCatching { URI(baseWithSlash).resolve(raw).toASCIIString() }
                        .getOrElse { baseWithSlash.toHttpUrlOrNull()?.resolve(raw)?.toString().orEmpty() }
                } else {
                    "${base.trimEnd('/')}/${raw.trimStart('/')}"
                }
            }
            else -> ""
        }
        return normalizeHttpsPermissive(candidate, allowHttp = true).orEmpty()
    }

    /** Validates that [rawUrl] is an allowed external HTTP(S) URL and not targeting private/loopback IPs. */
    fun assertSafeExternalUrl(
        rawUrl: String,
        resolveHostAddresses: ((String) -> Array<InetAddress>)? = null,
        allowHttp: Boolean = false,
    ): String {
        val trimmed = rawUrl.trim()
        val effectiveRaw = if (trimmed.startsWith("//")) "https:$trimmed" else trimmed
        val normalized = normalizeInputUrl(effectiveRaw)
            ?: if (allowHttp) {
                normalizeHttpsPermissive(effectiveRaw, allowHttp = true)
                    ?: throw SecurityException("Chỉ hỗ trợ URL HTTP/HTTPS hợp lệ (không hỗ trợ scheme nội bộ).")
            } else {
                throw SecurityException("Chỉ hỗ trợ URL HTTP/HTTPS hợp lệ (không hỗ trợ scheme nội bộ).")
            }
        val httpUrl = normalized.toHttpUrlOrNull()
            ?: throw SecurityException("Chỉ hỗ trợ URL HTTP/HTTPS hợp lệ (không hỗ trợ scheme nội bộ).")
        val rawAuthorityHost = runCatching { URI(normalized).host }.getOrNull().orEmpty()
            .lowercase().trim('.')
        val host = httpUrl.host.lowercase().trim('.')
        if (host.isBlank() ||
            host in BLOCKED_HOSTNAMES ||
            host.endsWith(".local") ||
            host.endsWith(".internal") ||
            host.endsWith(".localhost")
        ) {
            throw SecurityException("Bị chặn truy cập địa chỉ nội bộ: $host")
        }
        if (isDisallowedIpLiteral(host) || (rawAuthorityHost.isNotBlank() && isDisallowedIpLiteral(rawAuthorityHost))) {
            throw SecurityException("Bị chặn truy cập IP nội bộ/đặc biệt: $host")
        }
        if (resolveHostAddresses != null) {
            val resolved = runCatching { resolveHostAddresses(host) }.getOrNull().orEmpty()
            if (resolved.any { isDisallowedAddress(it) }) {
                throw SecurityException("Tên miền trỏ về địa chỉ nội bộ: $host")
            }
        }
        return normalized
    }

    private val NON_STANDARD_IPV4_PART_RE = Regex("""^(?:0[xX][0-9a-fA-F]+|0[0-7]+|\d+)$""")
    private val CANONICAL_IPV4_RE = Regex("""^(?:0|[1-9]\d{0,2})(?:\.(?:0|[1-9]\d{0,2})){3}$""")

    internal fun isDisallowedIpLiteral(host: String): Boolean {
        val unbracketed = host.removePrefix("[").removeSuffix("]").trim()
        if (unbracketed.isBlank()) return true
        val canonicalHost = "http://$unbracketed/".toHttpUrlOrNull()?.host
            ?.removePrefix("[")?.removeSuffix("]")?.lowercase().orEmpty()
        val parts = unbracketed.split('.')
        val looksLikeShorthandOrAltIpv4 = parts.size in 1..4 && parts.all { NON_STANDARD_IPV4_PART_RE.matches(it) }
        if (looksLikeShorthandOrAltIpv4 && !CANONICAL_IPV4_RE.matches(unbracketed)) {
            // Reject shorthand (127.1), decimal (2130706433), octal (0177.0.0.1), and hex (0x7f000001) IPv4 literals.
            return true
        }
        val looksLikeLiteral = unbracketed.contains(':') ||
            canonicalHost.contains(':') ||
            looksLikeShorthandOrAltIpv4 ||
            canonicalHost.matches(Regex("""^\d{1,3}(?:\.\d{1,3}){3}$"""))
        if (!looksLikeLiteral) return false
        val candidate = canonicalHost.ifBlank { unbracketed }
        val addr = runCatching { InetAddress.getByName(candidate) }.getOrNull() ?: return true
        return isDisallowedAddress(addr)
    }

    internal fun isDisallowedAddress(address: InetAddress): Boolean {
        if (address.isAnyLocalAddress ||
            address.isLoopbackAddress ||
            address.isLinkLocalAddress ||
            address.isSiteLocalAddress ||
            address.isMulticastAddress
        ) {
            return true
        }
        val bytes = address.address
        if (address is Inet4Address && bytes.size == 4) {
            val b0 = bytes[0].toInt() and 0xFF
            val b1 = bytes[1].toInt() and 0xFF
            // CGNAT 100.64.0.0/10 and benchmark/reserved blocks
            if (b0 == 100 && b1 in 64..127) return true
            if (b0 == 0 || b0 >= 224) return true
        }
        if (address is Inet6Address && bytes.size == 16) {
            val b0 = bytes[0].toInt() and 0xFF
            // Unique Local IPv6 fc00::/7
            if ((b0 and 0xFE) == 0xFC) return true
        }
        return false
    }
}
