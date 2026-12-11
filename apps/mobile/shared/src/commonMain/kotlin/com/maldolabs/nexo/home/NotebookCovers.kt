package com.maldolabs.nexo.home

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/** What a cover is made of: drawn in code, so covers cost no images and no memory beyond the library itself. */
enum class CoverMaterial { Plain, Kraft, Linen, Leather }

/** A notebook or canvas cover. [id] is what the notebook stores ("cover"); it never changes once released. */
@Immutable
data class CoverStyle(val id: String, val color: Color, val material: CoverMaterial = CoverMaterial.Plain)

object NotebookCovers {
    /** The notebook shows its own photo (kept by the host); the drawn cover picked from its id stays the fallback. */
    const val PHOTO = "photo"

    val all = listOf(
        CoverStyle("sage", Color(0xFF2F7A68)),
        CoverStyle("navy", Color(0xFF26364F)),
        CoverStyle("wine", Color(0xFF6E2C33)),
        CoverStyle("mustard", Color(0xFFC69A3A)),
        CoverStyle("blush", Color(0xFFD9B7AA)),
        CoverStyle("kraft", Color(0xFFB69468), CoverMaterial.Kraft),
        CoverStyle("linen", Color(0xFF8D918B), CoverMaterial.Linen),
        CoverStyle("leather", Color(0xFF262827), CoverMaterial.Leather),
    )

    /** Plain colours, then materials: the two rows of the cover picker. */
    val colours get() = all.filter { it.material == CoverMaterial.Plain }
    val materials get() = all.filter { it.material != CoverMaterial.Plain }

    /**
     * The cover a notebook shows: the one it stores, else one picked from its id so a new library already looks varied
     * and every notebook keeps the same cover until one is chosen.
     */
    fun of(stored: String, notebookId: String): CoverStyle =
        all.firstOrNull { it.id == stored } ?: all[(notebookId.hashCode() and Int.MAX_VALUE) % all.size]

    /** [id] if it is a cover this version knows, else "" (nothing stored). */
    fun stored(id: String): String = id.takeIf { value -> value == PHOTO || all.any { it.id == value } }.orEmpty()
}
