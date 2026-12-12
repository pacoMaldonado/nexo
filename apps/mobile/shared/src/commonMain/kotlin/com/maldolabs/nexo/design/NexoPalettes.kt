package com.maldolabs.nexo.design

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/** A ready palette. [id] is stored; [name] is the English fallback, the UI shows a translated name. */
@Immutable
data class NexoPalette(val id: String, val name: String, val keys: PaletteKeys)

object NexoPalettes {
    const val SYSTEM = "system"
    const val CUSTOM = "custom"

    private val urgent = Color(0xFFB8402A)
    private val soon = Color(0xFFB97A12)
    private val done = Color(0xFF2E7D57)

    private fun keys(primary: Long, secondary: Long, tertiary: Long, soft: Long? = null, background: Long = 0xFFFBF9F6, text: Long = 0xFF1B2220, outline: Long = 0xFFC9C6BE) = PaletteKeys(
        primary = Color(primary), secondary = Color(secondary), tertiary = Color(tertiary), urgent = urgent, soon = soon, done = done,
        background = Color(background), surface = Color.White, text = Color(text), outline = Color(outline), primarySoft = soft?.let { Color(it) },
    )

    /** Salvia keeps Folio's exact colours, so the default look does not change. */
    val all = listOf(
        NexoPalette("salvia", "Sage", keys(0xFF2F7A68, 0xFF4E6560, 0xFF8A4E2E, soft = 0xFFE3EFEA, background = 0xFFFBF8F2, text = 0xFF1E2B28, outline = 0xFFCBC5B8)),
        NexoPalette("ocean", "Ocean", keys(0xFF2E6E9C, 0xFF526171, 0xFF7B5180, soft = 0xFFE2EDF6, background = 0xFFF8FAFC)),
        NexoPalette("indigo", "Indigo", keys(0xFF4F5BB0, 0xFF5C5D72, 0xFF7A5368, background = 0xFFF9F9FC)),
        NexoPalette("lavender", "Lavender", keys(0xFF7E5CAD, 0xFF655A70, 0xFF7E525D, soft = 0xFFF0EAF7, background = 0xFFFBF9FC)),
        NexoPalette("rose", "Rose", keys(0xFFB04A6E, 0xFF74565F, 0xFF7C5635, background = 0xFFFCF8F9)),
        NexoPalette("terracotta", "Terracotta", keys(0xFFAE6140, 0xFF77574A, 0xFF6A5E2F, soft = 0xFFF6E7DF, background = 0xFFFCF8F5)),
        NexoPalette("amber", "Amber", keys(0xFF8F5A0B, 0xFF6E5B40, 0xFF4D6544, soft = 0xFFFBEEDD, background = 0xFFFCF9F3)),
        NexoPalette("forest", "Forest", keys(0xFF3E6A36, 0xFF55624F, 0xFF386667, soft = 0xFFE5EEE1, background = 0xFFF9FAF6)),
        NexoPalette("graphite", "Graphite", keys(0xFF3E4347, 0xFF5B5F63, 0xFF6B5778, soft = 0xFFE8E9EA, background = 0xFFF8F8F8)),
    )
    val default get() = all.first()

    /** Folio's accent ids → the palette that keeps the same colour (preferences saved before palettes existed). */
    private val fromAccent = mapOf("sage" to "salvia", "sea" to "ocean", "evening" to "indigo", "lavender" to "lavender",
        "desert" to "terracotta", "morning" to "amber", "forest" to "forest", "graphite" to "graphite")

    fun paletteId(palette: String, accent: String): String = palette.ifEmpty { fromAccent[accent] ?: default.id }

    /**
     * The keys in use: a ready palette, the system's colours ([system], when the device has them) or the custom one.
     * Anything unknown or incomplete falls back to Salvia.
     */
    fun resolve(palette: String, accent: String, custom: List<Long>, system: PaletteKeys?): PaletteKeys = when (val id = paletteId(palette, accent)) {
        SYSTEM -> system ?: default.keys
        CUSTOM -> PaletteKeys.of(custom.map { Color(it) }, default.keys)
        else -> (all.firstOrNull { it.id == id } ?: default).keys
    }

    /** A custom palette starts from the one in use. */
    fun customFrom(keys: PaletteKeys): List<Long> = keys.list().map(ColorMath::argb)
}
