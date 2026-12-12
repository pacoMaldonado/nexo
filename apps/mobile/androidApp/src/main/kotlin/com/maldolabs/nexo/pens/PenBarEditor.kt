package com.maldolabs.nexo.pens

import com.maldolabs.nexo.design.NexoTheme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.allient.folio.BrushPreset
import com.allient.folio.BrushPresetsState
import com.allient.folio.BrushStyle
import com.allient.folio.FolioDialogSurface
import com.allient.folio.R
import com.allient.folio.brushLabel
import com.allient.folio.brushTypeLabel
import com.allient.folio.brushes
import com.allient.folio.penPressureFilter

private val Muted: androidx.compose.ui.graphics.Color @androidx.compose.runtime.Composable @androidx.compose.runtime.ReadOnlyComposable get() = NexoTheme.colors.onSurfaceVariant
private val Line: androidx.compose.ui.graphics.Color @androidx.compose.runtime.Composable @androidx.compose.runtime.ReadOnlyComposable get() = NexoTheme.colors.outlineVariant

/**
 * Edit the pen bar: every saved pen with a switch to show it on the bar or keep it out of the way (hidden pens are
 * kept with their settings), then every pen type to add a new pen of. [onAdd] adds one and opens its settings;
 * [onCustomizeRail] opens the side rail's own Customize Toolbar.
 */
@Composable
internal fun PenBarEditor(state: BrushPresetsState, onAdd: (BrushStyle) -> Unit, onCustomizeRail: (() -> Unit)?, onDismiss: () -> Unit) {
    Dialog(onDismiss) {
        FolioDialogSurface(Modifier.widthIn(max = 520.dp).fillMaxWidth().penPressureFilter().testTag("pen-bar-editor")) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 22.dp, vertical = 20.dp)) {
                Text(stringResource(R.string.nexo_pens_title), fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                Text(stringResource(R.string.nexo_pens_detail), Modifier.padding(top = 4.dp, bottom = 12.dp), fontSize = 13.sp, color = Muted)
                // In bar order, so the list reads like the bar; long press and drag on the bar itself reorders.
                state.presets.forEachIndexed { index, pen ->
                    val shown = pen.presetId !in state.hidden
                    val onlyOne = shown && state.visible.size == 1
                    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp)
                        .toggleable(shown, enabled = !onlyOne, role = Role.Switch) { state.setShown(pen.presetId, it) }
                        .testTag("pen-bar-row-$index"), verticalAlignment = Alignment.CenterVertically) {
                        BrushPreset(pen.name, pen.width, pen.color, selected = false, id = "editor-${pen.presetId}", onClick = {}, reorderable = false)
                        Column(Modifier.weight(1f).padding(start = 14.dp)) {
                            Text(brushLabel(pen), fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = if (shown) MaterialTheme.colorScheme.onSurface else Muted)
                            Text(stringResource(if (shown) R.string.nexo_pens_on_bar else R.string.nexo_pens_hidden), fontSize = 12.sp, color = Muted)
                        }
                        // The last pen on the bar stays: a bar with no pen could not write.
                        Switch(shown, onCheckedChange = null, enabled = !onlyOne)
                    }
                    if (index < state.presets.lastIndex) HorizontalDivider(color = Line)
                }
                Text(stringResource(R.string.nexo_pens_add), Modifier.padding(top = 22.dp, bottom = 4.dp), fontSize = 15.sp, fontWeight = FontWeight.Medium)
                Text(stringResource(R.string.nexo_pens_add_detail), Modifier.padding(bottom = 12.dp), fontSize = 12.sp, color = Muted)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    brushes.filterNot { it.eraser }.forEach { type ->
                        val name = brushTypeLabel(type.name)
                        Row(Modifier.clip(RoundedCornerShape(14.dp)).background(Color.White).border(1.dp, Line, RoundedCornerShape(14.dp)).clickable(role = Role.Button, onClickLabel = name) { onAdd(type) }
                            .padding(start = 6.dp, end = 12.dp).heightIn(min = 48.dp).testTag("pen-bar-add-${type.name}"), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.width(36.dp), contentAlignment = Alignment.Center) {
                                BrushPreset(type.name, type.width, type.color, selected = false, id = "type-${type.name}", onClick = { onAdd(type) }, reorderable = false)
                            }
                            Text(name, fontSize = 14.sp, maxLines = 1)
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (onCustomizeRail != null) TextButton(onCustomizeRail, Modifier.testTag("pen-bar-rail")) { Text(stringResource(R.string.nexo_pens_rail)) }
                    Box(Modifier.weight(1f))
                    TextButton(onDismiss, Modifier.testTag("pen-bar-done")) { Text(stringResource(R.string.nexo_pens_done)) }
                }
            }
        }
    }
}

