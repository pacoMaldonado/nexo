package com.maldolabs.nexo.design

import androidx.compose.ui.graphics.Color
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PaletteTest {
    private fun close(a: Color, b: Color, tolerance: Float = 0.01f) =
        abs(a.red - b.red) < tolerance && abs(a.green - b.green) < tolerance && abs(a.blue - b.blue) < tolerance

    @Test fun oklchRoundTripKeepsTheColour() {
        listOf(Color(0xFF2F7A68), Color(0xFFB8402A), Color(0xFF1E2B28), Color.White, Color(0xFF4F5BB0), Color(0xFFF3D23F)).forEach {
            assertTrue(close(it, ColorMath.fromLch(ColorMath.toLch(it))), ColorMath.hex(it))
        }
    }

    @Test fun tonesKeepTheHueAndReachTheLightness() {
        val sage = Color(0xFF2F7A68)
        val light = ColorMath.tone(sage, 0.94f, 0.38f)
        assertEquals(0.94f, ColorMath.toLch(light).l, 0.01f)
        assertEquals(ColorMath.toLch(sage).h, ColorMath.toLch(light).h, 0.08f)
    }

    @Test fun salviaKeepsFoliosColours() {
        val c = NexoColors.from(NexoPalettes.default.keys)
        assertEquals(Color(0xFF2F7A68), c.primary)
        assertEquals(Color(0xFFE3EFEA), c.primaryContainer)
        assertEquals(Color(0xFFFBF8F2), c.background)
        assertEquals(Color(0xFF1E2B28), c.onSurface)
        assertEquals(Color.White, c.onPrimary)
    }

    @Test fun everyPaletteReads() {
        (NexoPalettes.all.map { it.keys }).forEach { keys ->
            val c = NexoColors.from(keys)
            assertTrue(ColorMath.contrast(c.onPrimary, c.primary) >= 4.5f, "onPrimary ${ColorMath.hex(keys.primary)}")
            assertTrue(ColorMath.contrast(c.onSurface, c.surface) >= 4.5f)
            assertTrue(ColorMath.contrast(c.onSurfaceVariant, c.surface) >= 4.5f)
            assertTrue(ColorMath.contrast(c.onPrimaryContainer, c.primaryContainer) >= 4.5f)
            assertTrue(ColorMath.contrast(c.onErrorContainer, c.errorContainer) >= 4.5f)
            assertTrue(ColorMath.contrast(c.onSoonContainer, c.soonContainer) >= 4.5f)
            assertTrue(c.textReadable)
        }
    }

    @Test fun oldAccentsMapToTheirPalette() {
        assertEquals("salvia", NexoPalettes.paletteId("", "sage"))
        assertEquals("ocean", NexoPalettes.paletteId("", "sea"))
        assertEquals("terracotta", NexoPalettes.paletteId("", "desert"))
        assertEquals("indigo", NexoPalettes.paletteId("indigo", "sage"))
        assertEquals("salvia", NexoPalettes.paletteId("", "unknown"))
    }

    @Test fun customPalettesFallBackAndStayReadable() {
        assertEquals(NexoPalettes.default.keys, NexoPalettes.resolve(NexoPalettes.CUSTOM, "sage", listOf(1L, 2L), null))
        assertEquals(NexoPalettes.default.keys, NexoPalettes.resolve(NexoPalettes.SYSTEM, "sage", emptyList(), null))
        // Light grey text on white: flagged, and the text actually used is readable.
        val custom = NexoPalettes.customFrom(NexoPalettes.default.keys).toMutableList().also { it[8] = 0xFFDDDDDDL }
        val keys = NexoPalettes.resolve(NexoPalettes.CUSTOM, "sage", custom, null)
        val c = NexoColors.from(keys)
        assertFalse(c.textReadable)
        assertTrue(ColorMath.contrast(c.onSurface, c.surface) >= 4.5f)
        // A very light primary still gets readable text on it.
        val pale = NexoColors.from(keys.copy(primary = Color(0xFFF5E9A0)))
        assertTrue(ColorMath.contrast(pale.onPrimary, pale.primary) >= 4.5f)
    }

    @Test fun customColoursRoundTripAsArgb() {
        val stored = NexoPalettes.customFrom(NexoPalettes.all[2].keys)
        assertEquals(NexoPalettes.all[2].keys.list(), NexoPalettes.resolve(NexoPalettes.CUSTOM, "sage", stored, null).list())
    }
}
