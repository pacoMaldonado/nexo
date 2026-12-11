package com.maldolabs.nexo.templates

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.allient.folio.NotebookTemplate
import knotes.shared.generated.resources.Res
import knotes.shared.generated.resources.nexo_paper_blue
import knotes.shared.generated.resources.nexo_paper_green
import knotes.shared.generated.resources.nexo_paper_grey
import knotes.shared.generated.resources.nexo_paper_pink
import knotes.shared.generated.resources.nexo_paper_purple
import knotes.shared.generated.resources.nexo_paper_red
import knotes.shared.generated.resources.nexo_paper_teal
import knotes.shared.generated.resources.nexo_paper_white
import knotes.shared.generated.resources.nexo_paper_yellow
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** A Nexo page colour: the margin's fill and the strong tone its outlines, accent and ruling come from. */
@Immutable
data class NexoColour(val id: String, val margin: Int, val strong: Int)

/**
 * Nexo's page templates: a margin all round, a title box and a date box at the top and a writing area that is blank,
 * ruled, a grid or a fine grid. The margin is white or one of eight colours. A page stores the id
 * `nexo-<body>-<colour>`; versions that do not know it draw plain ruled paper, so nothing in the format changes.
 */
object NexoPaper {
    const val SHELF = "Nexo"
    private const val PREFIX = "nexo-"
    const val WHITE = "white"

    val bodies = listOf("blank", "lined", "grid", "grid-small")
    val colours = listOf(
        NexoColour(WHITE, 0xFFFFFFFF.toInt(), 0xFF8E9692.toInt()),
        NexoColour("blue", 0xFFD3E2F4.toInt(), 0xFF3F6FAF.toInt()),
        NexoColour("purple", 0xFFDED0EE.toInt(), 0xFF7651AA.toInt()),
        NexoColour("green", 0xFFD0EBDA.toInt(), 0xFF2E8456.toInt()),
        NexoColour("yellow", 0xFFF6E7B3.toInt(), 0xFFA98314.toInt()),
        NexoColour("red", 0xFFF4CDC9.toInt(), 0xFFB4473F.toInt()),
        NexoColour("pink", 0xFFF5D2E3.toInt(), 0xFFB9497F.toInt()),
        NexoColour("teal", 0xFFC9EAE5.toInt(), 0xFF2A877C.toInt()),
        NexoColour("grey", 0xFFE4E4E1.toInt(), 0xFF676C69.toInt()),
    )
    private val bodyNames = mapOf("blank" to "Blank", "lined" to "Ruled", "grid" to "Grid", "grid-small" to "Fine grid")

    fun id(body: String, colour: String) = "$PREFIX$body-$colour"

    /** The body and colour of a Nexo template id, or null for any other template. */
    fun parse(template: String): Pair<String, NexoColour>? {
        if (!template.startsWith(PREFIX)) return null
        val rest = template.removePrefix(PREFIX)
        val colour = colours.firstOrNull { rest.endsWith("-${it.id}") } ?: return null
        val body = rest.removeSuffix("-${colour.id}").takeIf { it in bodies } ?: return null
        return body to colour
    }

    /** Every Nexo template, for the catalogue (search, "All", names). */
    val catalog: List<NotebookTemplate> = colours.flatMap { colour -> bodies.map { NotebookTemplate(id(it, colour.id), bodyNames.getValue(it), SHELF) } }

    /** The shelf as shown: the four bodies in [colour]. */
    fun shelf(colour: String): List<NotebookTemplate> = bodies.map { body -> catalog.first { it.id == id(body, colour) } }

    /** [template] in [colour] when it is a Nexo template, else null. */
    fun recoloured(template: String, colour: String): String? = parse(template)?.let { (body, _) -> id(body, colour) }
}

/** The colour row above the Nexo shelf: white and eight colours, each a disc split into its margin and strong tones. */
@Composable
fun NexoColourChips(selected: String, accent: Color, onColour: (String) -> Unit) {
    FlowRow(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        NexoPaper.colours.forEach { colour ->
            val name = stringResource(colour.label)
            val on = colour.id == selected
            // 48 dp to touch, a 34 dp disc to see.
            Box(Modifier.size(48.dp).clip(CircleShape).then(if (on) Modifier.border(2.5.dp, accent, CircleShape) else Modifier)
                .selectable(on, role = Role.RadioButton) { onColour(colour.id) }
                .semantics { contentDescription = name }.testTag("nexo-colour-${colour.id}"),
                contentAlignment = Alignment.Center) {
                Box(Modifier.size(34.dp).clip(CircleShape).background(Color(colour.margin)).border(1.dp, Color(0x1F000000), CircleShape).drawBehind {
                    if (colour.id != NexoPaper.WHITE) drawPath(Path().apply { moveTo(size.width, 0f); lineTo(size.width, size.height); lineTo(0f, size.height); close() }, Color(colour.strong))
                    else drawCircle(Color(colour.strong), size.minDimension * .12f, Offset(size.width / 2, size.height / 2))
                })
            }
        }
    }
}

private val NexoColour.label: StringResource get() = when (id) {
    "blue" -> Res.string.nexo_paper_blue; "purple" -> Res.string.nexo_paper_purple; "green" -> Res.string.nexo_paper_green
    "yellow" -> Res.string.nexo_paper_yellow; "red" -> Res.string.nexo_paper_red; "pink" -> Res.string.nexo_paper_pink
    "teal" -> Res.string.nexo_paper_teal; "grey" -> Res.string.nexo_paper_grey
    else -> Res.string.nexo_paper_white
}
