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
import knotes.shared.generated.resources.nexo_paper_header_title
import knotes.shared.generated.resources.nexo_paper_header_open
import knotes.shared.generated.resources.nexo_paper_header_date
import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.role
import androidx.compose.foundation.layout.heightIn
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

/** The parts of a Nexo template id: its writing area, its header and its colour. */
@Immutable
data class NexoParts(val body: String, val header: String, val colour: NexoColour)

/**
 * Nexo's page templates: a margin all round, a header and a writing area that is blank, ruled, a grid or a fine grid.
 * The header is a title box and a date box ([TITLE]), only the date box in the corner ([DATE]) or nothing ([OPEN]).
 * The margin is white or one of eight colours. A page stores the id `nexo-<body>-<colour>` (title header) or
 * `nexo-<body>-<header>-<colour>`; versions that do not know it draw plain ruled paper, so nothing in the format changes.
 */
object NexoPaper {
    const val SHELF = "Nexo"
    private const val PREFIX = "nexo-"
    const val WHITE = "white"
    const val TITLE = "title"
    const val DATE = "date"
    const val OPEN = "open"

    val headers = listOf(TITLE, DATE, OPEN)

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

    /** The id of a Nexo page; the title header keeps the original id, so pages made before headers existed still match. */
    fun id(body: String, colour: String, header: String = TITLE) = if (header == TITLE) "$PREFIX$body-$colour" else "$PREFIX$body-$header-$colour"

    /** The body, header and colour of a Nexo template id, or null for any other template. */
    fun parts(template: String): NexoParts? {
        if (!template.startsWith(PREFIX)) return null
        val rest = template.removePrefix(PREFIX)
        val colour = colours.firstOrNull { rest.endsWith("-${it.id}") } ?: return null
        val front = rest.removeSuffix("-${colour.id}")
        val header = headers.firstOrNull { it != TITLE && front.endsWith("-$it") } ?: TITLE
        val body = (if (header == TITLE) front else front.removeSuffix("-$header")).takeIf { it in bodies } ?: return null
        return NexoParts(body, header, colour)
    }

    /** The body and colour of a Nexo template id, or null for any other template. */
    fun parse(template: String): Pair<String, NexoColour>? = parts(template)?.let { it.body to it.colour }

    /** Every Nexo template, for the catalogue (search, "All", names). */
    val catalog: List<NotebookTemplate> = colours.flatMap { colour -> headers.flatMap { header -> bodies.map { NotebookTemplate(id(it, colour.id, header), bodyNames.getValue(it), SHELF) } } }

    /** The shelf as shown: the four bodies in [colour] with [header]. */
    fun shelf(colour: String, header: String = TITLE): List<NotebookTemplate> = bodies.map { body -> catalog.first { it.id == id(body, colour, header) } }

    /** [template] in [colour] when it is a Nexo template, else null. */
    fun recoloured(template: String, colour: String): String? = parts(template)?.let { id(it.body, colour, it.header) }

    /** [template] with [header] when it is a Nexo template, else null. */
    fun withHeader(template: String, header: String): String? = parts(template)?.let { id(it.body, it.colour.id, header) }
}

/**
 * The header row above the Nexo shelf: title and date, date only, or open. Each choice shows a small page with that
 * header, so it reads without its label.
 */
@Composable
fun NexoHeaderChips(selected: String, accent: Color, onHeader: (String) -> Unit) {
    val c = com.maldolabs.nexo.design.NexoTheme.colors
    FlowRow(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        NexoPaper.headers.forEach { header ->
            val on = header == selected
            val name = stringResource(when (header) { NexoPaper.DATE -> Res.string.nexo_paper_header_date; NexoPaper.OPEN -> Res.string.nexo_paper_header_open; else -> Res.string.nexo_paper_header_title })
            val line = c.onSurfaceVariant
            androidx.compose.material3.Surface(
                onClick = { onHeader(header) }, shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                color = if (on) c.secondaryContainer else Color.Transparent, contentColor = if (on) c.onSecondaryContainer else c.onSurface,
                border = if (on) null else androidx.compose.foundation.BorderStroke(1.dp, c.outlineVariant),
                modifier = Modifier.heightIn(min = 48.dp).semantics { this.selected = on; role = Role.RadioButton }.testTag("nexo-header-$header"),
            ) {
                androidx.compose.foundation.layout.Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.size(22.dp, 30.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(3.dp)).background(Color.White)
                        .border(1.dp, if (on) accent else c.outlineVariant, androidx.compose.foundation.shape.RoundedCornerShape(3.dp)).drawBehind {
                            val u = size.width / 22f
                            val stroke = 1.2f * u
                            fun box(x: Float, w: Float) = drawRoundRect(line, Offset(x * u, 3 * u), androidx.compose.ui.geometry.Size(w * u, 5 * u),
                                androidx.compose.ui.geometry.CornerRadius(u, u), style = androidx.compose.ui.graphics.drawscope.Stroke(stroke))
                            if (header == NexoPaper.TITLE) box(3f, 10f)
                            if (header != NexoPaper.OPEN) box(14.5f, 5f)
                            val top = if (header == NexoPaper.OPEN) 5f else 11f
                            var y = top
                            while (y < 27f) { drawLine(line.copy(alpha = .45f), Offset(3 * u, y * u), Offset(19 * u, y * u), .8f * u); y += 3.5f }
                        })
                    androidx.compose.material3.Text(name, fontSize = 13.sp, maxLines = 1)
                }
            }
        }
    }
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
