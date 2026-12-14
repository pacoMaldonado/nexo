package com.maldolabs.nexo.templates

import com.allient.folio.NotebookTemplate
import knotes.shared.generated.resources.Res
import knotes.shared.generated.resources.nexo_section_band
import knotes.shared.generated.resources.nexo_section_card
import knotes.shared.generated.resources.nexo_section_meeting
import knotes.shared.generated.resources.nexo_section_number
import knotes.shared.generated.resources.nexo_section_shapes
import knotes.shared.generated.resources.nexo_section_tab
import androidx.compose.runtime.Composable
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Section dividers: pages that mark where another meeting or topic starts inside a notebook. They are templates like any
 * other (written on with the pen, no printed words), in the [NexoPaper] colours. A page stores `nexo-section-<design>-<colour>`;
 * versions that do not know it draw plain ruled paper, so nothing in the format changes.
 */
object NexoSections {
    const val SHELF = "Sections"
    private const val PREFIX = "nexo-section-"

    /** Band (a coloured band with title, date and time), Meeting (title, date and a list of attendees), Tab (a coloured
     *  tab on the edge), Number (a large circle for the session), Card (a centred card, like a cover) and Shapes. */
    val designs = listOf("band", "meeting", "tab", "number", "card", "shapes")
    private val englishNames = mapOf("band" to "Band", "meeting" to "Meeting", "tab" to "Tab", "number" to "Number", "card" to "Card", "shapes" to "Shapes")

    /** The colour a divider starts in: blue, the first after white. */
    const val DEFAULT_COLOUR = "blue"

    fun id(design: String, colour: String) = "$PREFIX$design-$colour"

    /** The design and colour of a divider id, or null for any other template. */
    fun parse(template: String): Pair<String, NexoColour>? {
        if (!template.startsWith(PREFIX)) return null
        val rest = template.removePrefix(PREFIX)
        val colour = NexoPaper.colours.firstOrNull { rest.endsWith("-${it.id}") } ?: return null
        val design = rest.removeSuffix("-${colour.id}").takeIf { it in designs } ?: return null
        return design to colour
    }

    fun isSection(template: String): Boolean = parse(template) != null

    /** Every divider, for the catalogue (search, "All", names). */
    val catalog: List<NotebookTemplate> = NexoPaper.colours.flatMap { colour -> designs.map { NotebookTemplate(id(it, colour.id), englishNames.getValue(it), SHELF) } }

    /** The shelf as shown: the six designs in [colour]. */
    fun shelf(colour: String): List<NotebookTemplate> = designs.map { design -> catalog.first { it.id == id(design, colour) } }

    /** [template] in [colour] when it is a divider, else null. */
    fun recoloured(template: String, colour: String): String? = parse(template)?.let { (design, _) -> id(design, colour) }

    fun nameRes(template: String): StringResource? = parse(template)?.let { (design, _) -> nameOf(design) }

    fun nameOf(design: String): StringResource = when (design) {
        "meeting" -> Res.string.nexo_section_meeting; "tab" -> Res.string.nexo_section_tab; "number" -> Res.string.nexo_section_number
        "card" -> Res.string.nexo_section_card; "shapes" -> Res.string.nexo_section_shapes
        else -> Res.string.nexo_section_band
    }

    /** The translated name of [design]. */
    @Composable
    fun designName(design: String): String = stringResource(nameOf(design))
}
