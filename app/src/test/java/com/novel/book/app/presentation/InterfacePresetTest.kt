package com.novel.book.app.presentation

import org.junit.Assert.*
import org.junit.Test
import top.yukonga.miuix.kmp.glass.GlassTuning

class InterfacePresetTest {
    @Test fun allModesRoundTripIncludingTintAndFrostedSettings() {
        val tuning = GlassTuning(corner = 150, blur = 72, opacity = 17, angle = -32, dispersion = false,
            tint = 0xFF39B7F4.toInt(), edgeColor = 0xFFAABBCC.toInt())
        val appearance = MiuixAppearance(
            normalTuning = tuning,
            miuixTuning = tuning,
            frostedTuning = tuning,
            liquidTuning = tuning,
            frostedCardBlur = 67,
            frostedCardOpacity = 45,
        )
        ReaderInterfaceMode.entries.forEach { mode ->
            val preset = InterfacePreset.fromAppearance(appearance, mode)
            val raw = InterfacePresetCodec.encode(preset)
            assertEquals(preset, InterfacePresetCodec.decode(raw))
            assertFalse(raw.contains("paletteStyle"))
            assertFalse(raw.contains("scalePercent"))
        }
    }

    @Test fun importingChangesOnlyTheDetectedModeAndDoesNotSelectIt() {
        val base = MiuixAppearance(scalePercent = 91, frostedCardBlur = 29, frostedCardOpacity = 30,
            normalTuning = GlassTuning(corner = 89), liquidTuning = GlassTuning(opacity = 59))
        val frost = InterfacePreset(ReaderInterfaceMode.FROSTED_GLASS, GlassTuning(corner = 70), 11, 22)
        val applied = InterfacePresetCodec.decode(InterfacePresetCodec.encode(frost)).applyTo(base)
        assertEquals(base.copy(frostedTuning = frost.tuning, frostedCardBlur = 11, frostedCardOpacity = 22), applied)
        assertEquals(base.interfaceMode, applied.interfaceMode)
        val liquid = InterfacePreset(ReaderInterfaceMode.KYANT_GLASS, GlassTuning(angle = 35))
        assertEquals(applied.copy(liquidTuning = liquid.tuning), liquid.applyTo(applied))
    }

    @Test fun clampsNumericRangesAndRejectsMalformedOrUnknownFiles() {
        val invalid = InterfacePreset(ReaderInterfaceMode.FROSTED_GLASS,
            GlassTuning(corner = -1, blur = Int.MAX_VALUE, angle = 200, falloff = 1), 101, 199)
        val clamped = InterfacePresetCodec.decode(InterfacePresetCodec.encode(invalid))
        assertEquals(0, clamped.tuning.corner)
        assertEquals(200, clamped.tuning.blur)
        assertEquals(180, clamped.tuning.angle)
        assertEquals(25, clamped.tuning.falloff)
        assertEquals(100, clamped.frostedBlur)
        assertEquals(80, clamped.frostedOpacity)
        val raw = InterfacePresetCodec.encode(InterfacePreset(ReaderInterfaceMode.MIUIX, GlassTuning()))
        listOf("{}", "[]", "{", "[[[" + "[]".repeat(40), "x".repeat(InterfacePresetCodec.MAX_BYTES + 1),
            raw.replace("\"version\": 1", "\"version\": 99"),
            raw.replace("\"MIUIX\"", "\"UNKNOWN\""),
            raw.replace("\"corner\": 100", "\"corner\": \"100\""),
            raw.replace("\"corner\": 100", "\"corner\": null")
        ).forEach { invalidRaw ->
            assertTrue("Must reject malformed preset", runCatching { InterfacePresetCodec.decode(invalidRaw) }.isFailure)
        }
    }
}
