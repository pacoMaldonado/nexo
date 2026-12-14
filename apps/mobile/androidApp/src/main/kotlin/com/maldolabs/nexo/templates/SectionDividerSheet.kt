package com.maldolabs.nexo.templates

import android.content.SharedPreferences
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.allient.folio.NotebookPage
import com.allient.folio.NotebookPageThumbnail
import com.allient.folio.R
import com.allient.folio.ToolDialog
import com.allient.folio.pageHeightRatio
import com.maldolabs.nexo.design.NexoTheme

/** Where a new divider goes, relative to the page open in the editor. */
enum class DividerPlace { After, Before, End }

/** The last divider design and colour picked, so the next one (and "Insert divider after") repeats them. */
object DividerChoice {
    private const val DESIGN = "nexo-divider-design"
    private const val COLOUR = "nexo-divider-colour"
    fun design(preferences: SharedPreferences): String = preferences.getString(DESIGN, null)?.takeIf { it in NexoSections.designs } ?: NexoSections.designs.first()
    fun colour(preferences: SharedPreferences): String = preferences.getString(COLOUR, null)?.takeIf { id -> NexoPaper.colours.any { it.id == id } } ?: NexoSections.DEFAULT_COLOUR
    fun save(preferences: SharedPreferences, design: String, colour: String) = preferences.edit().putString(DESIGN, design).putString(COLOUR, colour).apply()
}

/**
 * Insert › Section divider: the six designs in the chosen colour, and where the divider goes. [pageAspect] is the
 * notebook's own page shape (null for the device's portrait page), so the previews look like the real page.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SectionDividerSheet(preferences: SharedPreferences, pageAspect: Float?, onInsert: (design: String, colour: String, place: DividerPlace) -> Unit, onDismiss: () -> Unit) {
    var design by rememberSaveable { mutableStateOf(DividerChoice.design(preferences)) }
    var colour by rememberSaveable { mutableStateOf(DividerChoice.colour(preferences)) }
    var place by rememberSaveable { mutableStateOf(DividerPlace.After) }
    val c = NexoTheme.colors
    ToolDialog(stringResource(R.string.nexo_divider_new), onDismiss, expanded = true, tag = "New divider", footer = {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.editor_cancel)) }
            Button(onClick = { DividerChoice.save(preferences, design, colour); onInsert(design, colour, place) }, Modifier.padding(start = 8.dp).heightIn(min = 48.dp).testTag("divider-insert"),
                colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary)) { Text(stringResource(R.string.nexo_divider_insert)) }
        }
    }) {
        Text(stringResource(R.string.nexo_divider_detail), Modifier.padding(horizontal = 18.dp), fontSize = 13.sp, color = c.onSurfaceVariant, lineHeight = 18.sp)
        val places = listOf(DividerPlace.After to R.string.nexo_divider_after, DividerPlace.Before to R.string.nexo_divider_before, DividerPlace.End to R.string.nexo_divider_end)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
            places.forEachIndexed { i, (value, label) ->
                SegmentedButton(selected = place == value, onClick = { place = value }, shape = SegmentedButtonDefaults.itemShape(i, places.size),
                    colors = SegmentedButtonDefaults.colors(activeContainerColor = c.secondaryContainer, activeContentColor = c.onSecondaryContainer),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("divider-place-${value.name.lowercase()}")) { Text(stringResource(label), fontSize = 13.sp, maxLines = 1) }
            }
        }
        Text(stringResource(R.string.nexo_divider_colour), Modifier.padding(horizontal = 18.dp), fontSize = 13.sp, fontWeight = FontWeight.Medium, color = c.primary)
        Column(Modifier.padding(horizontal = 12.dp)) { NexoColourChips(colour, c.primary) { colour = it } }
        Text(stringResource(R.string.nexo_divider_design), Modifier.padding(start = 18.dp, end = 18.dp, top = 4.dp), fontSize = 13.sp, fontWeight = FontWeight.Medium, color = c.primary)
        LazyVerticalGrid(GridCells.Adaptive(118.dp), Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 10.dp)) {
            items(NexoSections.designs, key = { it }) { item ->
                val on = item == design
                val name = NexoSections.designName(item)
                Column(Modifier.clip(RoundedCornerShape(12.dp)).selectable(on, role = Role.RadioButton) { design = item }.padding(4.dp).testTag("divider-design-$item"),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    NotebookPageThumbnail(NotebookPage(template = NexoSections.id(item, colour)),
                        Modifier.fillMaxWidth().aspectRatio(1f / pageHeightRatio(pageAspect ?: 0f)).clip(RoundedCornerShape(8.dp))
                            .border(if (on) 2.5.dp else 1.dp, if (on) c.primary else c.outlineVariant, RoundedCornerShape(8.dp)),
                        bordered = false, pageAspect = pageAspect)
                    Text(name, Modifier.padding(top = 6.dp), fontSize = 12.5.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

/** The "Section" ribbon on a divider's card in the page manager. */
@Composable
internal fun SectionRibbon(modifier: Modifier = Modifier) {
    val c = NexoTheme.colors
    androidx.compose.material3.Surface(modifier.testTag("section-ribbon"), shape = RoundedCornerShape(topEnd = 10.dp, bottomEnd = 10.dp), color = c.primary, contentColor = c.onPrimary) {
        Text(stringResource(R.string.nexo_section_badge), Modifier.padding(start = 7.dp, end = 9.dp, top = 2.dp, bottom = 2.dp), fontSize = 10.5.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}
