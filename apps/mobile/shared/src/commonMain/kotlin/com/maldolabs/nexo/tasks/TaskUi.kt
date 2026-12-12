package com.maldolabs.nexo.tasks

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.allient.folio.home.LocalHomeStyle
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.Lucide

/** Task colours, from the palette in use: urgency and dates use the palette's urgent and soon colours. */
internal object TaskColors {
    private val c: com.maldolabs.nexo.design.NexoColors @Composable @ReadOnlyComposable get() = com.maldolabs.nexo.design.LocalNexoColors.current
    val Ink: Color @Composable @ReadOnlyComposable get() = c.onSurface
    val Muted: Color @Composable @ReadOnlyComposable get() = c.onSurfaceVariant
    val Line: Color @Composable @ReadOnlyComposable get() = c.outlineVariant
    val Card: Color @Composable @ReadOnlyComposable get() = c.surface
    val Background: Color @Composable @ReadOnlyComposable get() = c.background
    val Chip: Color @Composable @ReadOnlyComposable get() = c.surfaceContainerHigh
    val Important: Color @Composable @ReadOnlyComposable get() = c.soon
    val ImportantSoft: Color @Composable @ReadOnlyComposable get() = c.soonContainer
    val ImportantText: Color @Composable @ReadOnlyComposable get() = c.onSoonContainer
    val Urgent: Color @Composable @ReadOnlyComposable get() = c.error
    val UrgentSoft: Color @Composable @ReadOnlyComposable get() = c.errorContainer

    @Composable @ReadOnlyComposable
    fun of(urgency: TaskUrgency): Color = when (urgency) { TaskUrgency.Normal -> c.outline; TaskUrgency.Important -> Important; TaskUrgency.Urgent -> Urgent }
}

/** The round check of a task: urgency coloured while open, filled with the accent once done. 48 dp touch target. */
@Composable
internal fun TaskCheck(done: Boolean, urgency: TaskUrgency, description: String, onToggle: () -> Unit, size: Int = 22) {
    val accent = LocalHomeStyle.current.accent
    Box(Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onToggle).semantics { contentDescription = description; role = Role.Checkbox; selected = done }
        .testTag("task-check"), contentAlignment = Alignment.Center) {
        Box(Modifier.size(size.dp).clip(CircleShape)
            .then(if (done) Modifier.background(accent) else Modifier.border(2.dp, TaskColors.of(urgency), CircleShape)),
            contentAlignment = Alignment.Center) {
            if (done) Icon(Lucide.Check, null, Modifier.size((size * .62f).dp), tint = Color.White)
        }
    }
}

/** A small rounded label. */
@Composable
internal fun TaskPill(text: String, background: Color = TaskColors.Chip, color: Color = TaskColors.Ink, dashed: Color? = null, modifier: Modifier = Modifier) {
    Text(text, modifier.clip(RoundedCornerShape(10.dp)).background(background)
        .then(if (dashed != null) Modifier.border(1.dp, dashed, RoundedCornerShape(10.dp)) else Modifier)
        .padding(horizontal = 8.dp, vertical = 3.dp), fontSize = 11.5.sp, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

/** A choice chip: dark when chosen, [chosenColor] for urgencies, outlined in the accent for a suggestion. */
@Composable
internal fun TaskChoice(label: String, chosen: Boolean, onClick: () -> Unit, chosenColor: Color = TaskColors.Ink, suggested: Boolean = false, tag: String = "", icon: ImageVector? = null) {
    val accent = LocalHomeStyle.current.accent
    val soft = LocalHomeStyle.current.soft
    Surface(onClick = onClick, modifier = Modifier.heightIn(min = 40.dp).semantics { selected = chosen }.then(if (tag.isNotEmpty()) Modifier.testTag(tag) else Modifier),
        shape = RoundedCornerShape(20.dp), color = when { chosen -> chosenColor; suggested -> soft; else -> TaskColors.Card },
        border = when { chosen -> null; suggested -> BorderStroke(1.5.dp, accent); else -> BorderStroke(1.dp, TaskColors.Line) }) {
        Row(Modifier.padding(horizontal = 13.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (icon != null) Icon(icon, null, Modifier.size(15.dp), tint = if (chosen) Color.White else if (suggested) accent else TaskColors.Ink)
            Text(label, fontSize = 13.sp, color = when { chosen -> Color.White; suggested -> accent; else -> TaskColors.Ink }, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
