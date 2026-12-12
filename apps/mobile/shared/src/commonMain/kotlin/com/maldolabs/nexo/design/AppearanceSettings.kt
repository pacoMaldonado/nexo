package com.maldolabs.nexo.design

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import knotes.shared.generated.resources.Res
import knotes.shared.generated.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Preferences › Appearance › Colour palette: the ready palettes, the system's colours where the device has them, and a
 * custom palette whose ten key colours are picked one by one. A preview shows the result before leaving.
 *
 * [palette] is the stored id ("" = from the old accent); [custom] the ten stored colours (empty until edited).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PaletteSettings(palette: String, accent: String, custom: List<Long>, system: PaletteKeys?,
                    picker: (@Composable (initial: Int, title: String, onDismiss: () -> Unit, onApply: (Int) -> Unit) -> Unit)?,
                    onChange: (palette: String, custom: List<Long>) -> Unit) {
    val current = NexoPalettes.paletteId(palette, accent)
    val colors = NexoTheme.colors
    var editing by rememberSaveable { mutableStateOf<Int?>(null) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(stringResource(Res.string.nexo_design_palette), fontSize = 15.sp, color = colors.onSurface)
        Text(stringResource(Res.string.nexo_design_palette_detail), Modifier.padding(top = 2.dp, bottom = 12.dp), fontSize = 12.5.sp, color = colors.onSurfaceVariant, lineHeight = 17.sp)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            NexoPalettes.all.forEach { p -> PaletteCard(paletteName(p.id), p.keys, current == p.id, "palette-${p.id}") { onChange(p.id, custom) } }
            if (system != null) PaletteCard(stringResource(Res.string.nexo_design_palette_system), system, current == NexoPalettes.SYSTEM, "palette-system") { onChange(NexoPalettes.SYSTEM, custom) }
            val customKeys = PaletteKeys.of(custom.map { Color(it) }, NexoPalettes.resolve(palette, accent, emptyList(), system))
            PaletteCard(stringResource(Res.string.nexo_design_palette_custom), customKeys, current == NexoPalettes.CUSTOM, "palette-custom") {
                // A custom palette starts from the one in use, so the first edit changes one colour, not all of them.
                onChange(NexoPalettes.CUSTOM, custom.takeIf { it.size == PaletteKeys.KEYS.size } ?: NexoPalettes.customFrom(NexoPalettes.resolve(palette, accent, custom, system)))
            }
        }
        if (current == NexoPalettes.CUSTOM) {
            val keys = NexoPalettes.resolve(palette, accent, custom, system).list()
            Text(stringResource(Res.string.nexo_design_custom_title), Modifier.padding(top = 18.dp, bottom = 6.dp), fontSize = 13.sp, fontWeight = FontWeight.Medium, color = colors.onSurface)
            keys.forEachIndexed { index, color ->
                val name = stringResource(keyName(index))
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp))
                    .clickable(enabled = picker != null) { editing = index }.padding(horizontal = 6.dp).testTag("palette-key-${PaletteKeys.KEYS[index]}")
                    .semantics { contentDescription = name }, verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(28.dp).clip(CircleShape).background(color).border(1.dp, colors.outlineVariant, CircleShape))
                    Text(name, Modifier.weight(1f).padding(start = 12.dp), fontSize = 14.sp, color = colors.onSurface)
                    Text(ColorMath.hex(color), fontSize = 12.5.sp, color = colors.onSurfaceVariant)
                }
            }
            if (!colors.textReadable) Text(stringResource(Res.string.nexo_design_contrast_warning), Modifier.padding(top = 6.dp).clip(RoundedCornerShape(10.dp))
                .background(colors.errorContainer).padding(10.dp).testTag("palette-contrast-warning"), fontSize = 12.5.sp, color = colors.onErrorContainer, lineHeight = 17.sp)
            val index = editing
            if (index != null && picker != null) picker(ColorMath.argb(keys[index]).toInt(), stringResource(keyName(index)), { editing = null }) { argb ->
                val next = keys.map(ColorMath::argb).toMutableList().also { it[index] = argb.toLong() and 0xFFFFFFFFL }
                onChange(NexoPalettes.CUSTOM, next); editing = null
            }
        }
        PalettePreview(Modifier.padding(top = 16.dp))
    }
}

@Composable
private fun PaletteCard(name: String, keys: PaletteKeys, chosen: Boolean, tag: String, onSelect: () -> Unit) {
    val colors = NexoTheme.colors
    Column(Modifier.width(104.dp).clip(RoundedCornerShape(16.dp)).background(keys.background)
        .border(if (chosen) 2.dp else 1.dp, if (chosen) keys.primary else colors.outlineVariant, RoundedCornerShape(16.dp))
        .selectable(chosen, role = Role.RadioButton, onClick = onSelect).padding(10.dp).testTag(tag)) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(Modifier.size(22.dp).clip(CircleShape).background(keys.primary))
            Box(Modifier.size(22.dp).clip(CircleShape).background(keys.secondary))
            Box(Modifier.size(22.dp).clip(CircleShape).background(keys.tertiary))
        }
        Box(Modifier.padding(top = 8.dp).fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(keys.primarySoft ?: ColorMath.tone(keys.primary, .94f, .38f)))
        Text((if (chosen) "✓ " else "") + name, Modifier.padding(top = 8.dp), fontSize = 12.5.sp, fontWeight = if (chosen) FontWeight.SemiBold else FontWeight.Normal,
            color = ColorMath.readable(keys.text, keys.background), maxLines = 2, lineHeight = 15.sp)
    }
}

/** A small sample of the app in the palette in use: a button, a chip, a card and the task states. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PalettePreview(modifier: Modifier) {
    val c = NexoTheme.colors
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(c.background).border(1.dp, c.outlineVariant, RoundedCornerShape(20.dp)).padding(14.dp).testTag("palette-preview")) {
        Text(stringResource(Res.string.nexo_design_preview), fontSize = 12.sp, color = c.onSurfaceVariant)
        Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(Res.string.nexo_design_preview_button), Modifier.clip(RoundedCornerShape(20.dp)).background(c.primary).padding(horizontal = 16.dp, vertical = 9.dp), color = c.onPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text(stringResource(Res.string.nexo_design_preview_chip), Modifier.clip(RoundedCornerShape(8.dp)).background(c.secondaryContainer).padding(horizontal = 12.dp, vertical = 7.dp), color = c.onSecondaryContainer, fontSize = 13.sp)
            Text("+", Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(c.primaryContainer).padding(top = 6.dp), color = c.onPrimaryContainer, fontSize = 20.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
        Column(Modifier.padding(top = 10.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface).padding(12.dp)) {
            Text(stringResource(Res.string.nexo_design_preview_title), fontSize = 14.sp, fontWeight = FontWeight.Medium, color = c.onSurface)
            Text(stringResource(Res.string.nexo_design_preview_detail), fontSize = 12.sp, color = c.onSurfaceVariant)
            FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Pill(stringResource(Res.string.nexo_design_preview_late), c.errorContainer, c.onErrorContainer)
                Pill(stringResource(Res.string.nexo_design_preview_soon), c.soonContainer, c.onSoonContainer)
                Pill(stringResource(Res.string.nexo_design_preview_done), c.doneContainer, c.onDoneContainer)
                Pill(stringResource(Res.string.nexo_design_preview_extra), c.tertiaryContainer, c.onTertiaryContainer)
            }
        }
    }
}

@Composable
private fun Pill(text: String, background: Color, color: Color) =
    Text(text, Modifier.clip(RoundedCornerShape(8.dp)).background(background).padding(horizontal = 8.dp, vertical = 4.dp), fontSize = 11.5.sp, color = color)

private fun keyName(index: Int): StringResource = when (index) {
    0 -> Res.string.nexo_design_key_primary; 1 -> Res.string.nexo_design_key_secondary; 2 -> Res.string.nexo_design_key_tertiary
    3 -> Res.string.nexo_design_key_urgent; 4 -> Res.string.nexo_design_key_soon; 5 -> Res.string.nexo_design_key_done
    6 -> Res.string.nexo_design_key_background; 7 -> Res.string.nexo_design_key_surface; 8 -> Res.string.nexo_design_key_text
    else -> Res.string.nexo_design_key_outline
}

@Composable
private fun paletteName(id: String): String = stringResource(when (id) {
    "ocean" -> Res.string.nexo_design_palette_ocean; "indigo" -> Res.string.nexo_design_palette_indigo; "lavender" -> Res.string.nexo_design_palette_lavender
    "rose" -> Res.string.nexo_design_palette_rose; "terracotta" -> Res.string.nexo_design_palette_terracotta; "amber" -> Res.string.nexo_design_palette_amber
    "forest" -> Res.string.nexo_design_palette_forest; "graphite" -> Res.string.nexo_design_palette_graphite
    else -> Res.string.nexo_design_palette_salvia
})
