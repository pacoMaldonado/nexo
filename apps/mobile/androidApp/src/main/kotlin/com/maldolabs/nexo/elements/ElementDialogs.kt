package com.maldolabs.nexo.elements

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.allient.folio.R
import com.allient.folio.ToolDialog
import com.maldolabs.nexo.design.NexoTheme

/** The translated name of a built-in element; an own element shows the name it was saved with. */
@Composable
internal fun elementName(element: NexoElement): String = if (element.own) element.name else stringResource(when (element.id) {
    "attendees" -> R.string.nexo_element_attendees; "date-time" -> R.string.nexo_element_date_time; "box" -> R.string.nexo_element_box
    "title-line" -> R.string.nexo_element_title_line; "number" -> R.string.nexo_element_number
    else -> R.string.nexo_element_tasks
})

/** Insert › Elements: Nexo's elements and the user's own; a tap places one, a long press on an own element deletes it. */
@Composable
internal fun ElementsDialog(library: ElementLibrary, colour: Color, onPick: (NexoElement) -> Unit, onDismiss: () -> Unit) {
    var mine by rememberSaveable { mutableStateOf(false) }
    var version by remember { mutableStateOf(0) }
    val own = remember(version) { library.all() }
    var deleting by remember { mutableStateOf<NexoElement?>(null) }
    val c = NexoTheme.colors
    ToolDialog(stringResource(R.string.nexo_elements), onDismiss, expanded = true, tag = "Elements") {
        Text(stringResource(R.string.nexo_elements_detail), Modifier.padding(horizontal = 18.dp), fontSize = 13.sp, color = c.onSurfaceVariant, lineHeight = 18.sp)
        Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(false to stringResource(R.string.nexo_elements_nexo), true to stringResource(R.string.nexo_elements_mine, own.size)).forEach { (value, label) ->
                FilterChip(mine == value, { mine = value }, { Text(label) }, Modifier.heightIn(min = 48.dp).testTag(if (value) "elements-mine" else "elements-nexo"),
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = c.secondaryContainer, selectedLabelColor = c.onSecondaryContainer))
            }
        }
        val shown = if (mine) own else NexoElements.builtIn
        if (shown.isEmpty()) Text(stringResource(R.string.nexo_elements_none), Modifier.padding(horizontal = 18.dp, vertical = 24.dp), fontSize = 14.sp, color = c.onSurfaceVariant, lineHeight = 20.sp)
        LazyVerticalGrid(GridCells.Adaptive(132.dp), Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp), contentPadding = PaddingValues(vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(shown, key = { it.id }) { element ->
                val name = elementName(element)
                Column(Modifier.clip(RoundedCornerShape(16.dp)).background(c.surfaceContainerLow)
                    .combinedClickable(role = Role.Button, onClick = { onPick(element) }, onLongClick = { if (element.own) deleting = element })
                    .semantics { contentDescription = name }.padding(10.dp).testTag("element-${element.id}")) {
                    Box(Modifier.fillMaxWidth().height(92.dp).clip(RoundedCornerShape(10.dp)).background(Color.White).border(1.dp, c.outlineVariant, RoundedCornerShape(10.dp))
                        .padding(10.dp)) { ElementPreview(element, colour, Modifier.fillMaxSize()) }
                    Text(name, Modifier.padding(top = 6.dp), fontSize = 12.5.sp, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
    deleting?.let { element -> AlertDialog(onDismissRequest = { deleting = null }, title = { Text(stringResource(R.string.nexo_element_delete_question, element.name)) },
        text = { Text(stringResource(R.string.nexo_element_delete_detail)) },
        confirmButton = { TextButton(onClick = { library.delete(element.id); deleting = null; version++ }) { Text(stringResource(R.string.nexo_element_delete), color = c.error) } },
        dismissButton = { TextButton(onClick = { deleting = null }) { Text(stringResource(R.string.editor_cancel)) } }) }
}

/** An element drawn to fit [modifier]'s box, keeping its shape. */
@Composable
internal fun ElementPreview(element: NexoElement, colour: Color, modifier: Modifier) {
    Canvas(modifier) {
        val fit = minOf(size.width, size.height / element.aspect)
        val w = fit; val h = fit * element.aspect
        val ox = (size.width - w) / 2; val oy = (size.height - h) / 2
        val dash = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))
        element.lines.forEach { line ->
            val ink = line.color?.let { Color(it) } ?: colour
            val stroke = (if (element.own) line.width * w / 600f else line.width * 1.3f).coerceIn(1f, 6f)
            line.points.zipWithNext().forEach { (a, b) ->
                drawLine(ink, Offset(ox + a.first * w, oy + a.second * h), Offset(ox + b.first * w, oy + b.second * h), stroke, StrokeCap.Round, if (line.dashed || line.lineStyle == "dashed") dash else null)
            }
        }
    }
}

/** Lasso › More › Save as element: a name and whether to keep only the shapes (the lines and boxes, not what was written). */
@Composable
internal fun SaveElementDialog(hasInk: Boolean, onSave: (name: String, shapesOnly: Boolean) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var shapesOnly by rememberSaveable { mutableStateOf(true) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(stringResource(R.string.nexo_element_save)) }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.nexo_element_save_detail), fontSize = 13.sp, lineHeight = 18.sp)
            OutlinedTextField(name, { name = it.take(40) }, Modifier.fillMaxWidth().testTag("element-name"), singleLine = true, label = { Text(stringResource(R.string.nexo_element_name)) })
            if (hasInk) Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text(stringResource(R.string.nexo_element_shapes_only), Modifier.weight(1f), fontSize = 14.sp, lineHeight = 19.sp)
                Switch(shapesOnly, { shapesOnly = it }, Modifier.testTag("element-shapes-only"))
            }
        }
    }, confirmButton = { TextButton(onClick = { onSave(name.trim(), hasInk && shapesOnly) }, enabled = name.isNotBlank(), modifier = Modifier.testTag("element-save")) { Text(stringResource(R.string.nexo_element_save_action)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.editor_cancel)) } })
}
