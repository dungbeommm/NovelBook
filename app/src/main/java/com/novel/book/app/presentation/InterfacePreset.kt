package com.novel.book.app.presentation

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import top.yukonga.miuix.kmp.glass.GlassTuning

/** A portable preset contains only the optical settings of one interface mode. */
internal data class InterfacePreset(
    val mode: ReaderInterfaceMode,
    val tuning: GlassTuning,
    val frostedBlur: Int = 35,
    val frostedOpacity: Int = 80,
) {
    fun applyTo(appearance: MiuixAppearance): MiuixAppearance {
        val updated = appearance.withTuning(mode, tuning)
        return if (mode == ReaderInterfaceMode.FROSTED_GLASS) {
            updated.copy(frostedCardBlur = frostedBlur, frostedCardOpacity = frostedOpacity)
        } else updated
    }

    companion object {
        fun fromAppearance(appearance: MiuixAppearance, mode: ReaderInterfaceMode) =
            InterfacePreset(
                mode, appearance.tuning(mode),
                if (mode == ReaderInterfaceMode.FROSTED_GLASS) appearance.frostedCardBlur else 35,
                if (mode == ReaderInterfaceMode.FROSTED_GLASS) appearance.frostedCardOpacity else 80,
            )
    }
}

internal object InterfacePresetCodec {
    const val MAX_BYTES = 32 * 1024
    private const val FORMAT = "novelbook-interface-preset"
    private const val VERSION = 1

    fun encode(preset: InterfacePreset): String {
        val t = preset.tuning
        val root = buildJsonObject {
            put("format", FORMAT)
            put("version", VERSION)
            put("mode", preset.mode.name)
            put("values", buildJsonObject {
                put("corner", t.corner)
                put("blur", t.blur)
                put("opacity", t.opacity)
                put("saturation", t.saturation)
                put("refraction", t.refraction)
                put("depth", t.depth)
                put("edge", t.edge)
                put("edgeBlur", t.edgeBlur)
                put("light", t.light)
                put("angle", t.angle)
                put("falloff", t.falloff)
                put("shadow", t.shadow)
                put("dispersion", t.dispersion)
                put("tint", t.tint?.let(::JsonPrimitive) ?: JsonNull)
                put("edgeColor", t.edgeColor?.let(::JsonPrimitive) ?: JsonNull)
                if (preset.mode == ReaderInterfaceMode.FROSTED_GLASS) {
                    put("frostedCardBlur", preset.frostedBlur)
                    put("frostedCardOpacity", preset.frostedOpacity)
                }
            })
        }
        return Json { prettyPrint = true }.encodeToString(JsonObject.serializer(), root)
    }

    fun decode(raw: String): InterfacePreset {
        require(raw.toByteArray(Charsets.UTF_8).size <= MAX_BYTES) { "Tệp cấu hình quá lớn" }
        // Only a shallow object is part of the versioned format. Reject pathological nesting
        // before parsing; braces in quoted values are not structural.
        var depth = 0
        var quoted = false
        var escaped = false
        raw.forEach { ch ->
            when {
                escaped -> escaped = false
                quoted && ch == '\\' -> escaped = true
                ch == '"' -> quoted = !quoted
                !quoted && (ch == '{' || ch == '[') -> require(++depth <= 8) { "Cấu trúc JSON không hợp lệ" }
                !quoted && (ch == '}' || ch == ']') -> require(--depth >= 0) { "Cấu trúc JSON không hợp lệ" }
            }
        }
        require(depth == 0 && !quoted && !escaped) { "Cấu trúc JSON không hợp lệ" }
        val root = runCatching { Json.parseToJsonElement(raw) as? JsonObject }.getOrNull()
            ?: error("Tệp JSON không hợp lệ")
        require(root.string("format") == FORMAT) { "Đây không phải tệp cấu hình giao diện NovelBook" }
        require(root.number("version") == VERSION) { "Phiên bản tệp cấu hình chưa được hỗ trợ" }
        val mode = ReaderInterfaceMode.entries.firstOrNull { it.name == root.string("mode") }
            ?: error("Kiểu giao diện không được hỗ trợ")
        val v = root["values"] as? JsonObject ?: error("Thiếu thông số cấu hình")
        fun value(key: String, range: IntRange = 0..200) = v.number(key).coerceIn(range)
        return InterfacePreset(
            mode = mode,
            tuning = GlassTuning(
                corner = value("corner"),
                blur = value("blur"),
                opacity = value("opacity"),
                saturation = value("saturation"),
                refraction = value("refraction"),
                depth = value("depth"),
                edge = value("edge"),
                edgeBlur = value("edgeBlur"),
                light = value("light"),
                angle = value("angle", -180..180),
                falloff = value("falloff", 25..200),
                shadow = value("shadow"),
                dispersion = v.flag("dispersion"),
                tint = v.color("tint"),
                edgeColor = v.color("edgeColor"),
            ),
            frostedBlur = if (mode == ReaderInterfaceMode.FROSTED_GLASS) value("frostedCardBlur", 0..100) else 35,
            frostedOpacity = if (mode == ReaderInterfaceMode.FROSTED_GLASS) value("frostedCardOpacity", 0..80) else 80,
        )
    }

    private fun JsonObject.string(key: String): String =
        (get(key) as? JsonPrimitive)?.takeIf { it.isString }?.content
            ?: error("Thông số ${key} không hợp lệ")

    private fun JsonObject.number(key: String): Int =
        (get(key) as? JsonPrimitive)?.takeUnless { it.isString }?.intOrNull
            ?: error("Thông số ${key} không hợp lệ")

    private fun JsonObject.flag(key: String): Boolean =
        (get(key) as? JsonPrimitive)?.takeUnless { it.isString }?.booleanOrNull
            ?: error("Thông số ${key} không hợp lệ")

    private fun JsonObject.color(key: String): Int? =
        if (get(key) == JsonNull) null else number(key)
}
