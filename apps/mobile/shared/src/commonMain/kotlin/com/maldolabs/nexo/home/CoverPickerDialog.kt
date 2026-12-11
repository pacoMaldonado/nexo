package com.maldolabs.nexo.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.allient.folio.FolioDialogSurface
import knotes.shared.generated.resources.Res
import knotes.shared.generated.resources.nexo_cover
import knotes.shared.generated.resources.nexo_cover_blush
import knotes.shared.generated.resources.nexo_cover_camera
import knotes.shared.generated.resources.nexo_cover_gallery
import knotes.shared.generated.resources.nexo_cover_photo
import knotes.shared.generated.resources.nexo_cover_colour
import knotes.shared.generated.resources.nexo_cover_done
import knotes.shared.generated.resources.nexo_cover_kraft
import knotes.shared.generated.resources.nexo_cover_leather
import knotes.shared.generated.resources.nexo_cover_linen
import knotes.shared.generated.resources.nexo_cover_material
import knotes.shared.generated.resources.nexo_cover_mustard
import knotes.shared.generated.resources.nexo_cover_navy
import knotes.shared.generated.resources.nexo_cover_sage
import knotes.shared.generated.resources.nexo_cover_show
import knotes.shared.generated.resources.nexo_cover_show_detail
import knotes.shared.generated.resources.nexo_cover_wine
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private val Desk = Color(0xFFE8E5DF)
private val Muted = Color(0xFF66716D)

/**
 * The Cover dialog of a notebook or canvas: a large preview of the object, then the colours and the materials. A tap
 * applies at once ([onChoose]); [onShowCovers] is the library-wide switch back to first-page thumbnails.
 */
@Composable
fun CoverPickerDialog(
    title: String, canvas: Boolean, favorite: Boolean, current: CoverStyle, accent: Color,
    showCovers: Boolean, onShowCovers: (Boolean) -> Unit, onChoose: (CoverStyle) -> Unit, onDismiss: () -> Unit,
    /** The notebook's own photo, when it shows one, and how to take a new one ("gallery" or "camera"); no Photo row when null. */
    photo: (@Composable (Modifier) -> Unit)? = null, onPhoto: ((String) -> Unit)? = null,
) {
    Dialog(onDismiss) {
        FolioDialogSurface(Modifier.widthIn(max = 520.dp).fillMaxWidth().testTag("cover-picker")) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(24.dp)) {
                Text(stringResource(Res.string.nexo_cover), fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                Text(title, Modifier.padding(top = 2.dp), fontSize = 13.sp, color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Box(Modifier.padding(top = 18.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Desk).padding(vertical = 22.dp),
                    contentAlignment = Alignment.Center) {
                    NotebookObject(current, canvas, favorite, Modifier.width(150.dp), photo)
                }
                SwatchRow(stringResource(Res.string.nexo_cover_colour), NotebookCovers.colours, if (photo != null) null else current, accent, onChoose)
                SwatchRow(stringResource(Res.string.nexo_cover_material), NotebookCovers.materials, if (photo != null) null else current, accent, onChoose)
                if (onPhoto != null) {
                    Text(stringResource(Res.string.nexo_cover_photo), Modifier.padding(top = 20.dp, bottom = 10.dp), fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton({ onPhoto("gallery") }, Modifier.weight(1f).heightIn(min = 48.dp).testTag("cover-gallery"), shape = RoundedCornerShape(14.dp)) {
                            Text(stringResource(Res.string.nexo_cover_gallery), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton({ onPhoto("camera") }, Modifier.weight(1f).heightIn(min = 48.dp).testTag("cover-camera"), shape = RoundedCornerShape(14.dp)) {
                            Text(stringResource(Res.string.nexo_cover_camera), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                Row(Modifier.padding(top = 20.dp).fillMaxWidth().heightIn(min = 56.dp)
                    .toggleable(showCovers, role = Role.Switch, onValueChange = onShowCovers).testTag("cover-show"),
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(stringResource(Res.string.nexo_cover_show), fontSize = 15.sp)
                        Text(stringResource(Res.string.nexo_cover_show_detail), fontSize = 12.sp, color = Muted)
                    }
                    Switch(showCovers, onCheckedChange = null)
                }
                TextButton(onDismiss, Modifier.align(Alignment.End).padding(top = 8.dp)) {
                    Text(stringResource(Res.string.nexo_cover_done), color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

@Composable
private fun SwatchRow(label: String, styles: List<CoverStyle>, current: CoverStyle?, accent: Color, onChoose: (CoverStyle) -> Unit) {
    Text(label, Modifier.padding(top = 20.dp, bottom = 10.dp), fontSize = 14.sp, fontWeight = FontWeight.Medium)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        styles.forEach { style ->
            val chosen = style.id == current?.id
            val name = stringResource(style.label)
            // 48 dp touch targets; the swatch itself is a small cover so the material shows.
            Box(Modifier.size(48.dp, 60.dp).clip(RoundedCornerShape(10.dp))
                .then(if (chosen) Modifier.border(2.5.dp, accent, RoundedCornerShape(10.dp)) else Modifier)
                .selectable(chosen, role = Role.RadioButton) { onChoose(style) }
                .semantics { contentDescription = name }.testTag("cover-${style.id}"),
                contentAlignment = Alignment.Center) {
                NotebookObject(style, canvas = false, favorite = false, Modifier.width(36.dp))
            }
        }
    }
}

internal val CoverStyle.label: StringResource get() = when (id) {
    "navy" -> Res.string.nexo_cover_navy
    "wine" -> Res.string.nexo_cover_wine
    "mustard" -> Res.string.nexo_cover_mustard
    "blush" -> Res.string.nexo_cover_blush
    "kraft" -> Res.string.nexo_cover_kraft
    "linen" -> Res.string.nexo_cover_linen
    "leather" -> Res.string.nexo_cover_leather
    else -> Res.string.nexo_cover_sage
}
