package com.novel.book.app.engine.extensions

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import java.io.File

/**
 * Finds the editable settings of a NovelBook extension no matter how the extension declares them.
 *
 * NovelBook keeps per-extension settings (email, password, domain, ...) and exposes the saved values to
 * scripts through `localConfig.getItem(key)`. Extensions can declare those fields in several ways
 * (`plugin.json` config, a `setting.json` file, or a `script.config` script), and some declare nothing
 * at all and just read the key. To make sure the user always gets an input box for every key a script
 * actually reads, this also scans the extension's own `.js` files for `localConfig.getItem("key")`.
 */
internal object NovelBookConfigDiscovery {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private val LOCAL_CONFIG_KEY = Regex("""localConfig\s*\.\s*(?:getItem|get)\s*\(\s*["']([A-Za-z0-9_.\-]{1,64})["']""")
    private val CREDENTIAL_LOCAL_STORAGE_KEY =
        Regex("""localStorage\s*\.\s*getItem\s*\(\s*["']([A-Za-z0-9_.\-]{1,64})["']""")
    private val CREDENTIAL_HINT = Regex("(?i)(e-?mail|user(name)?|account|login|pass(word)?|pwd|secret|api[_-]?key)")
    private val WRAPPER_KEYS = listOf("items", "configs", "settings", "setting", "config", "fields", "data")
    private const val MAX_SCAN_BYTES = 512 * 1024L

    /** Fields declared in `setting.json` (extension root or `src/`). */
    fun fromSettingFiles(ext: NovelBookExtension): List<NovelBookConfigField> {
        val root = File(ext.installDirPath)
        val out = LinkedHashMap<String, NovelBookConfigField>()
        for (path in listOf("setting.json", "src/setting.json", "settings.json", "src/settings.json")) {
            val file = File(root, path)
            if (!file.isFile || file.length() > MAX_SCAN_BYTES) continue
            val el = runCatching { json.parseToJsonElement(file.readText(Charsets.UTF_8).removePrefix("\uFEFF")) }
                .getOrNull() ?: continue
            for (f in normalize(el)) if (f.key.isNotBlank()) out.putIfAbsent(f.key, f)
        }
        return out.values.toList()
    }

    /** Keys read by the extension's own scripts that no declared field covers. */
    fun fromScriptScan(ext: NovelBookExtension, alreadyKnown: Set<String>): List<NovelBookConfigField> {
        val root = File(ext.installDirPath)
        val files = listOf(File(root, "src"), root)
            .filter { it.isDirectory }
            .flatMap { dir -> dir.listFiles { f -> f.isFile && f.name.endsWith(".js") }?.toList().orEmpty() }
            .distinctBy { it.absolutePath }
        val keys = LinkedHashSet<String>()
        for (file in files) {
            if (file.length() > MAX_SCAN_BYTES) continue
            val text = runCatching { file.readText(Charsets.UTF_8) }.getOrNull() ?: continue
            LOCAL_CONFIG_KEY.findAll(text).forEach { keys += it.groupValues[1] }
            CREDENTIAL_LOCAL_STORAGE_KEY.findAll(text).forEach {
                val k = it.groupValues[1]
                if (CREDENTIAL_HINT.containsMatchIn(k)) keys += k
            }
        }
        return keys.filter { it !in alreadyKnown }.map { key ->
            val secret = Regex("(?i)(pass|pwd|secret)").containsMatchIn(key)
            NovelBookConfigField(
                key = key,
                title = key,
                mode = if (secret) "password" else "input",
                format = if (secret) "password" else "text",
            )
        }
    }

    internal fun normalize(el: JsonElement?): List<NovelBookConfigField> = when (el) {
        is JsonArray -> flattenItems(el)
        is JsonObject -> {
            val wrapped = WRAPPER_KEYS.firstNotNullOfOrNull { k ->
                (el[k] as? JsonArray)?.let { flattenItems(it) }
                    ?: (el[k] as? JsonObject)?.let { normalize(it) }?.takeIf { it.isNotEmpty() }
            }
            wrapped ?: NovelBookExtensionInstaller.parseConfigFields(el)
        }
        else -> emptyList()
    }

    private fun flattenItems(arr: JsonArray): List<NovelBookConfigField> {
        val direct = mutableListOf<JsonElement>()
        val nested = mutableListOf<NovelBookConfigField>()
        for (item in arr) {
            val obj = item as? JsonObject ?: continue
            val children = (obj["items"] as? JsonArray) ?: (obj["configs"] as? JsonArray)
            if (children != null && obj["key"] == null) nested += flattenItems(children) else direct += obj
        }
        return NovelBookJsEngine.parseDynamicConfigFields(JsonArray(direct)) + nested
    }
}
