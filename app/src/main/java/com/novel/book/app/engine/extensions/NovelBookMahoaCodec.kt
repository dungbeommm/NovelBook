package com.novel.book.app.engine.extensions

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.text.Normalizer

/**
 * Bộ giải mã / mã hoá theo chuẩn bảng `novelbook_mahoa` cho bucket `uri410/NovelBook_Extend_MaHoa`.
 * - Hỗ trợ chế độ `"bytes"` (streaming O(1) không tốn RAM, an toàn cho model TTS 400 MB) + kiểm chứng SHA-256.
 * - Hỗ trợ chế độ `"text"` (cây tiền tố Trie, UTF-8 NFC) + kiểm chứng SHA-256.
 */
object NovelBookMahoaCodec {

    const val LEGACY_EXT_CATALOG_URL =
        "https://huggingface.co/buckets/uri410/NovelBook_Extend_MaHoa/resolve/ext.json"
    const val TRUYEN_CHU_CATALOG_URL =
        "https://huggingface.co/buckets/uri410/NovelBook_Extend_MaHoa/resolve/Extensions/truyenchu.json"
    const val TRUYEN_TRANH_CATALOG_URL =
        "https://huggingface.co/buckets/uri410/NovelBook_Extend_MaHoa/resolve/Extensions/truyentranh.json"
    const val ENGINE_TTS_CATALOG_URL =
        "https://huggingface.co/buckets/uri410/NovelBook_Extend_MaHoa/resolve/Extensions/engineTTS.json"
    const val MODULE_EXT_CATALOG_URL =
        "https://huggingface.co/buckets/uri410/NovelBook_Extend_MaHoa/resolve/Extensions/moduleext.json"

    const val EXT_CATALOG_URL = TRUYEN_CHU_CATALOG_URL
    const val TTS_CATALOG_URL =
        "https://huggingface.co/buckets/uri410/NovelBook_Extend_MaHoa/resolve/tts.json"
    const val MANIFEST_URL =
        "https://huggingface.co/buckets/uri410/NovelBook_Extend_MaHoa/resolve/manifest.json"
    const val BUCKET_RESOLVE_PREFIX =
        "https://huggingface.co/buckets/uri410/NovelBook_Extend_MaHoa/resolve/"

    data class BuiltInCatalogRepo(
        val url: String,
        val label: String,
        val description: String,
    )

    val BUILTIN_CATALOG_REPOS: List<BuiltInCatalogRepo> = listOf(
        BuiltInCatalogRepo(
            url = TRUYEN_CHU_CATALOG_URL,
            label = "Truyện Chữ",
            description = "Kho tiện ích đọc truyện chữ NovelBook",
        ),
        BuiltInCatalogRepo(
            url = TRUYEN_TRANH_CATALOG_URL,
            label = "Truyện Tranh",
            description = "Kho tiện ích đọc truyện tranh NovelBook",
        ),
        BuiltInCatalogRepo(
            url = ENGINE_TTS_CATALOG_URL,
            label = "Giọng Đọc",
            description = "Kho tiện ích giọng đọc TTS NovelBook",
        ),
        BuiltInCatalogRepo(
            url = MODULE_EXT_CATALOG_URL,
            label = "Mở Rộng",
            description = "Kho module mở rộng NovelBook",
        ),
    )

    // Real built-in video catalog on the MaHoa bucket (Extensions/video.json).
    // The retired placeholder catalog/package identities are retained solely
    // for cache migration and tests.
    const val VIDEO_CATALOG =
        "https://huggingface.co/buckets/uri410/NovelBook_Extend_MaHoa/resolve/Extensions/video.json"
    const val LEGACY_VIDEO_CATALOG = "https://video.novelbook.invalid/plugin.json"
    const val VIDEO_PACKAGE = "https://video.novelbook.invalid/open-movies.zip"
    val ALL_CATALOG_REPOS = BUILTIN_CATALOG_REPOS +
        BuiltInCatalogRepo(VIDEO_CATALOG, "Video", "Kho tiện ích phim")

    fun builtInCatalogForUrl(url: String): BuiltInCatalogRepo? =
        ALL_CATALOG_REPOS.firstOrNull { it.url.equals(url.trim(), ignoreCase = true) }

    fun isBuiltInCatalogUrl(url: String): Boolean =
        builtInCatalogForUrl(url) != null || url.trim().equals(LEGACY_EXT_CATALOG_URL, ignoreCase = true)

    // 32 mã 2 ký tự ánh xạ 5-bit (0..31) tương ứng theo đúng thứ tự:
    // ! " # $ % & ' ( ) * + , - . / : ; < = > ? @ [ \ ] ^ _ ` { | } ~
    private val BYTE_SYMBOL_CODES: Array<String> = arrayOf(
        "Qm", "aR", "tY", "nB", "uH", "wE", "pL", "zC", "kF", "sV", "xD", "gJ", "rM", "hZ", "oP", "bT", "cW", "dS", "eA", "fI", "iU", "jO", "lQ", "mK", "qX", "vG", "yZ", "Ab", "Cd", "Ef", "Gh", "Ij"
    )

    // Bảng tra O(1) cho cặp ASCII (c1 shl 7) or c2 -> 0..31 (-1 nếu không hợp lệ)
    private val PAIR_TO_5BIT: IntArray = IntArray(128 * 128) { -1 }.apply {
        for (idx in BYTE_SYMBOL_CODES.indices) {
            val code = BYTE_SYMBOL_CODES[idx]
            val key = (code[0].code shl 7) or code[1].code
            this[key] = idx
        }
    }

    private val CHAR_TO_CODE: Map<Char, String> = linkedMapOf(
        'A' to "kqzv", 'B' to "mrtx", 'C' to "jwpy", 'D' to "xhkl", 'E' to "qvns", 'F' to "ypgr",
        'G' to "thwx", 'H' to "cqmv", 'I' to "lztr", 'J' to "nvbd", 'K' to "sfya", 'L' to "wqcx",
        'M' to "bztp", 'N' to "hrvq", 'O' to "jmks", 'P' to "xdfw", 'Q' to "rkcy", 'R' to "vnzg",
        'S' to "ptwj", 'T' to "mqex", 'U' to "zcfk", 'V' to "ajpy", 'W' to "rsdn", 'X' to "vfql",
        'Y' to "dmwb", 'Z' to "huqx", 'a' to "QWRT", 'b' to "YUIO", 'c' to "PASK", 'd' to "FGHJ",
        'e' to "KLZX", 'f' to "DNNW", 'g' to "HJKL", 'h' to "TYUI", 'i' to "OPSD", 'j' to "FGHK",
        'k' to "LZXC", 'l' to "QWER", 'm' to "CFPO", 'n' to "OPAS", 'o' to "UOST", 'p' to "TPGP",
        'q' to "WERT", 'r' to "CVLV", 's' to "DFGH", 't' to "JKLZ", 'u' to "XCVB", 'v' to "NMAS",
        'w' to "QERT", 'x' to "RRFG", 'y' to "ASDF", 'z' to "GHJK", '0' to "aKpQmZ", '1' to "bRwTgN",
        '2' to "cHxUfL", '3' to "dJvYhM", '4' to "eKsZiP", '5' to "fLqAoR", '6' to "gMwBnS", '7' to "hNxCvT",
        '8' to "iOyDuV", '9' to "jPzEwX", '!' to "Qm", '"' to "aR", '#' to "tY", '$' to "nB",
        '%' to "uH", '&' to "wE", '\'' to "pL", '(' to "zC", ')' to "kF", '*' to "sV",
        '+' to "xD", ',' to "gJ", '-' to "rM", '.' to "hZ", '/' to "oP", ':' to "bT",
        ';' to "cW", '<' to "dS", '=' to "eA", '>' to "fI", '?' to "iU", '@' to "jO",
        '[' to "lQ", '\\' to "mK", ']' to "qX", '^' to "vG", '_' to "yZ", '`' to "Ab",
        '{' to "Cd", '|' to "Ef", '}' to "Gh", '~' to "Ij", '\u00E0' to "2ZYU", '\u00E1' to "2ZNB",
        '\u1EA3' to "2IOH", '\u00E3' to "2LWS", '\u1EA1' to "2PAS", '\u0103' to "2JKK", '\u1EB1' to "2PMD", '\u1EAF' to "2NTP",
        '\u1EB3' to "2MXG", '\u1EB5' to "2KYM", '\u1EB7' to "2NAF", '\u00E2' to "2DBS", '\u1EA7' to "2XCQ", '\u1EA5' to "2MMF",
        '\u1EA9' to "2XQL", '\u1EAB' to "2MYZ", '\u1EAD' to "2OOR", '\u0111' to "2HUN", '\u00E8' to "2MWL", '\u00E9' to "2HGA",
        '\u1EBB' to "2RPL", '\u1EBD' to "2NMX", '\u1EB9' to "2GMN", '\u00EA' to "2VVO", '\u1EC1' to "2XVI", '\u1EBF' to "2XCR",
        '\u1EC3' to "2UNL", '\u1EC5' to "2ZZV", '\u1EC7' to "2MBG", '\u00EC' to "2MCT", '\u00ED' to "2KLA", '\u1EC9' to "2APY",
        '\u0129' to "2CUG", '\u1ECB' to "2QTY", '\u00F2' to "2RQE", '\u00F3' to "2IPU", '\u1ECF' to "2YMS", '\u00F5' to "2DFP",
        '\u1ECD' to "2YWN", '\u00F4' to "2CRY", '\u1ED3' to "2UXH", '\u1ED1' to "2KVN", '\u1ED5' to "2FAC", '\u1ED7' to "2XBJ",
        '\u1ED9' to "2JUA", '\u01A1' to "2NIH", '\u1EDD' to "2IDY", '\u1EDB' to "2OUE", '\u1EDF' to "2NLI", '\u1EE1' to "2PRB",
        '\u1EE3' to "2KFX", '\u00F9' to "2BOV", '\u00FA' to "2LTE", '\u1EE7' to "2SWD", '\u0169' to "2NUN", '\u1EE5' to "2YEV",
        '\u01B0' to "2KLK", '\u1EEB' to "2CHI", '\u1EE9' to "2GMU", '\u1EED' to "2KMI", '\u1EEF' to "2MDU", '\u1EF1' to "2UVW",
        '\u1EF3' to "2GYW", '\u00FD' to "2QKU", '\u1EF7' to "2WRY", '\u1EF9' to "2JEO", '\u1EF5' to "2ONC", '\u00C0' to "3soo",
        '\u00C1' to "3fhg", '\u1EA2' to "3ocg", '\u00C3' to "3yer", '\u1EA0' to "3tse", '\u0102' to "3qnh", '\u1EB0' to "3vhi",
        '\u1EAE' to "3gbk", '\u1EB2' to "3xuk", '\u1EB4' to "3aca", '\u1EB6' to "3dro", '\u00C2' to "3yju", '\u1EA6' to "3prp",
        '\u1EA4' to "3yif", '\u1EA8' to "3mzw", '\u1EAA' to "3rwr", '\u1EAC' to "3yky", '\u0110' to "3jtl", '\u00C8' to "3ash",
        '\u00C9' to "3yud", '\u1EBA' to "3tix", '\u1EBC' to "3oio", '\u1EB8' to "3scq", '\u00CA' to "3ddj", '\u1EC0' to "3qra",
        '\u1EBE' to "3pjj", '\u1EC2' to "3gkf", '\u1EC4' to "3dor", '\u1EC6' to "3yrk", '\u00CC' to "3gda", '\u00CD' to "3hmg",
        '\u1EC8' to "3iyp", '\u0128' to "3voq", '\u1ECA' to "3yng", '\u00D2' to "3qti", '\u00D3' to "3raz", '\u1ECE' to "3mzr",
        '\u00D5' to "3wyx", '\u1ECC' to "3kzy", '\u00D4' to "3gvi", '\u1ED2' to "3fjq", '\u1ED0' to "3omu", '\u1ED4' to "3peq",
        '\u1ED6' to "3dxy", '\u1ED8' to "3vvs", '\u01A0' to "3uqc", '\u1EDC' to "3jtd", '\u1EDA' to "3tza", '\u1EDE' to "3fwp",
        '\u1EE0' to "3oyj", '\u1EE2' to "3znq", '\u00D9' to "3enc", '\u00DA' to "3tig", '\u1EE6' to "3bpu", '\u0168' to "3eho",
        '\u1EE4' to "3jze", '\u01AF' to "3tap", '\u1EEA' to "3mkv", '\u1EE8' to "3xzz", '\u1EEC' to "3ene", '\u1EEE' to "3oex",
        '\u1EF0' to "3nwq", '\u1EF2' to "3ajj", '\u00DD' to "3fep", '\u1EF6' to "3dzm", '\u1EF8' to "3wsj", '\u1EF4' to "3qqj",
        ' ' to "1", '\n' to "0", '\t' to "4",
    )

    private class TrieNode {
        val children = HashMap<Char, TrieNode>(4)
        var value: Char? = null
    }

    private val TEXT_TRIE_ROOT: TrieNode by lazy {
        val root = TrieNode()
        for ((ch, code) in CHAR_TO_CODE) {
            var cur = root
            for (c in code) {
                cur = cur.children.getOrPut(c) { TrieNode() }
            }
            cur.value = ch
        }
        root
    }

    /**
     * Giải mã streaming chế độ `"bytes"` từ [input] ghi trực tiếp ra [output].
     * Trả về SHA-256 (hex thường) của dữ liệu gốc đã giải mã.
     * Ném [IllegalStateException] nếu dữ liệu lỗi, vượt [maxDecodedBytes], hoặc không khớp [expectedSha256].
     */
    fun decodeBytesStream(
        input: InputStream,
        output: OutputStream,
        padBits: Int,
        expectedSha256: String? = null,
        maxDecodedBytes: Long = Long.MAX_VALUE,
        onEncodedBytesRead: ((Long) -> Unit)? = null,
    ): String {
        require(padBits in 0..4) { "pad_bits không hợp lệ: $padBits (chỉ cho phép 0..4)" }

        val digest = MessageDigest.getInstance("SHA-256")
        val readBuf = ByteArray(64 * 1024)
        val outBuf = ByteArray(32 * 1024)
        var outPos = 0

        var pendingFirstChar = -1
        var bitBuf = 0L
        var bitCount = 0
        var encodedTotal = 0L
        var decodedTotal = 0L

        fun flushOut() {
            if (outPos > 0) {
                output.write(outBuf, 0, outPos)
                digest.update(outBuf, 0, outPos)
                outPos = 0
            }
        }

        while (true) {
            val n = input.read(readBuf)
            if (n < 0) break
            encodedTotal += n
            for (i in 0 until n) {
                val b = readBuf[i].toInt() and 0xFF
                if (b == ' '.code || b == '\n'.code || b == '\r'.code || b == '\t'.code) continue
                if (b >= 128) {
                    throw IllegalStateException("Ký tự không hợp lệ trong dữ liệu mã hoá (byte=$b)")
                }
                if (pendingFirstChar < 0) {
                    pendingFirstChar = b
                } else {
                    val sym = PAIR_TO_5BIT[(pendingFirstChar shl 7) or b]
                    if (sym < 0) {
                        throw IllegalStateException(
                            "Mã 2 ký tự không hợp lệ: '${pendingFirstChar.toChar()}${b.toChar()}'"
                        )
                    }
                    pendingFirstChar = -1
                    bitBuf = (bitBuf shl 5) or sym.toLong()
                    bitCount += 5
                    while (bitCount >= 16) {
                        // Giữ lại ít nhất 8 bit cho tới EOF để trừ padBits chính xác.
                        bitCount -= 8
                        val outByte = ((bitBuf ushr bitCount) and 0xFFL).toByte()
                        decodedTotal++
                        if (decodedTotal > maxDecodedBytes) {
                            throw IllegalStateException("Dữ liệu sau giải mã vượt giới hạn cho phép.")
                        }
                        outBuf[outPos++] = outByte
                        if (outPos == outBuf.size) flushOut()
                    }
                }
            }
            onEncodedBytesRead?.invoke(encodedTotal)
        }

        if (pendingFirstChar >= 0) {
            throw IllegalStateException("Dữ liệu mã hoá bị cắt cụt (lẻ 1 ký tự ở cuối).")
        }
        if (bitCount < padBits) {
            throw IllegalStateException("Số bit đệm pad_bits=$padBits lớn hơn số bit còn lại ($bitCount).")
        }

        // Bỏ padBits bit đệm ở cuối cùng
        val remainingBits = bitCount - padBits
        if (remainingBits % 8 != 0) {
            throw IllegalStateException("Độ dài bit sau khi bỏ pad_bits không chia hết cho 8 (còn $remainingBits bit).")
        }
        var rem = remainingBits
        val shifted = bitBuf ushr padBits
        while (rem >= 8) {
            rem -= 8
            val outByte = ((shifted ushr rem) and 0xFFL).toByte()
            decodedTotal++
            if (decodedTotal > maxDecodedBytes) {
                throw IllegalStateException("Dữ liệu sau giải mã vượt giới hạn cho phép.")
            }
            outBuf[outPos++] = outByte
            if (outPos == outBuf.size) flushOut()
        }
        flushOut()

        val actualSha256 = digest.digest().joinToString("") { "%02x".format(it) }
        val cleanExpected = expectedSha256?.trim().orEmpty()
        if (cleanExpected.isNotEmpty() && !actualSha256.equals(cleanExpected, ignoreCase = true)) {
            throw IllegalStateException(
                "Kiểm chứng SHA-256 thất bại sau khi giải mã (mong đợi ${cleanExpected.take(12)}…, thực tế ${actualSha256.take(12)}…)"
            )
        }
        return actualSha256
    }

    /** Giải mã mảng byte chế độ `"bytes"` (phù hợp cho gói extension `.zip.mahoa.txt`). */
    fun decodeBytes(
        encodedBytes: ByteArray,
        padBits: Int,
        expectedSha256: String? = null,
        maxDecodedBytes: Long = 64L * 1024 * 1024,
    ): ByteArray {
        val out = ByteArrayOutputStream((encodedBytes.size / 3).coerceAtLeast(256))
        decodeBytesStream(
            input = ByteArrayInputStream(encodedBytes),
            output = out,
            padBits = padBits,
            expectedSha256 = expectedSha256,
            maxDecodedBytes = maxDecodedBytes,
        )
        return out.toByteArray()
    }

    /** Mã hoá mảng byte theo chế độ `"bytes"`, trả về cặp (chuỗi mã ASCII, padBits). */
    fun encodeBytes(raw: ByteArray): Pair<String, Int> {
        val sb = StringBuilder((raw.size * 8 + 4) / 5 * 2)
        var bitBuf = 0
        var bitCount = 0
        for (b in raw) {
            bitBuf = (bitBuf shl 8) or (b.toInt() and 0xFF)
            bitCount += 8
            while (bitCount >= 5) {
                bitCount -= 5
                val idx = (bitBuf ushr bitCount) and 0x1F
                sb.append(BYTE_SYMBOL_CODES[idx])
            }
        }
        val padBits = if (bitCount > 0) 5 - bitCount else 0
        if (bitCount > 0) {
            val idx = (bitBuf shl padBits) and 0x1F
            sb.append(BYTE_SYMBOL_CODES[idx])
        }
        return sb.toString() to padBits
    }

    /** Giải mã chuỗi văn bản chế độ `"text"` theo cây tiền tố Trie + kiểm chứng SHA-256 (nếu có). */
    fun decodeText(encoded: String, expectedSha256: String? = null): String {
        val sb = StringBuilder(encoded.length / 3 + 16)
        var cur = TEXT_TRIE_ROOT
        for (i in encoded.indices) {
            val c = encoded[i]
            val next = cur.children[c]
                ?: throw IllegalStateException("Chuỗi mã text không hợp lệ tại vị trí $i (ký tự '$c').")
            val ch = next.value
            if (ch != null) {
                sb.append(ch)
                cur = TEXT_TRIE_ROOT
            } else {
                cur = next
            }
        }
        if (cur !== TEXT_TRIE_ROOT) {
            throw IllegalStateException("Chuỗi mã text bị cắt cụt ở cuối.")
        }
        val decoded = sb.toString()
        val cleanExpected = expectedSha256?.trim().orEmpty()
        if (cleanExpected.isNotEmpty()) {
            val actualSha = MessageDigest.getInstance("SHA-256")
                .digest(decoded.toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
            if (!actualSha.equals(cleanExpected, ignoreCase = true)) {
                throw IllegalStateException("Kiểm chứng SHA-256 thất bại sau khi giải mã text.")
            }
        }
        return decoded
    }

    /** Mã hoá chuỗi văn bản UTF-8 (tự chuẩn hoá NFC) theo chế độ `"text"`. */
    fun encodeText(plainText: String): String {
        val normalized = Normalizer.normalize(plainText, Normalizer.Form.NFC)
        val sb = StringBuilder(normalized.length * 4)
        for (ch in normalized) {
            val code = CHAR_TO_CODE[ch]
                ?: throw IllegalArgumentException("Ký tự ngoài bảng mã hoá NovelBook: '$ch' (U+${ch.code.toString(16)})")
            sb.append(code)
        }
        return sb.toString()
    }
}
