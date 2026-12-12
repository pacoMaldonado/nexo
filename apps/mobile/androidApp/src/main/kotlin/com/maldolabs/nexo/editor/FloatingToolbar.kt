package com.maldolabs.nexo.editor

import android.content.SharedPreferences
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.allient.folio.LucideGlyph
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Plus
import com.maldolabs.nexo.design.NexoTheme

/**
 * The notebook editor's floating layout: pens and drawing tools in a pill at the foot of the page, an Insert button at the
 * bottom left, and the side rail's other tools in a menu on the top bar. The classic layout (pens on the top bar and the
 * side rail) stays one switch away in Customize toolbar.
 */
object FloatingToolbar {
    /** In the `editor` preferences; on by default. */
    const val KEY = "nexo-floating-toolbar"

    fun enabled(preferences: SharedPreferences): Boolean = preferences.getBoolean(KEY, true)

    fun save(preferences: SharedPreferences, on: Boolean) = preferences.edit().putBoolean(KEY, on).apply()

    /** Rail tools the pill or the Insert button already offer, so the tools menu leaves them out. */
    val inPill = setOf("Lasso", "Shapes", "Insert")

    /** Rail tools with a menu of their own (opened by a second tap): picking them keeps the tools menu open. */
    val ownMenu = setOf("Laser", "Beautify")
}

/** The pill of pens and tools. Its content is the same buttons the top bar uses, so they behave the same. */
@Composable
fun FloatingPenBar(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Surface(modifier.testTag("floating-pen-bar"), shape = RoundedCornerShape(28.dp), color = NexoTheme.colors.surfaceContainer, shadowElevation = 6.dp) {
        Row(Modifier.height(56.dp).padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically, content = content)
    }
}

/** The bottom-left + that opens the Insert panel. */
@Composable
fun InsertButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    FloatingActionButton(onClick, modifier.testTag("editor-insert").semantics { contentDescription = label }, shape = RoundedCornerShape(18.dp),
        containerColor = NexoTheme.colors.primaryContainer, contentColor = NexoTheme.colors.onPrimaryContainer) {
        LucideGlyph(Lucide.Plus, Modifier.size(24.dp), NexoTheme.colors.onPrimaryContainer)
    }
}

/**
 * The side rail's tools as a grid in a menu. [tools] are (id, button) pairs, the same buttons the rail shows; a tap closes
 * the menu once the button has acted, except for tools in [FloatingToolbar.ownMenu].
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ToolsMenu(open: Boolean, onDismiss: () -> Unit, tools: List<Pair<String, @Composable () -> Unit>>) {
    DropdownMenu(open, onDismiss, Modifier.testTag("editor-tools-menu")) {
        FlowRow(Modifier.widthIn(max = 300.dp).padding(horizontal = 8.dp), maxItemsInEachRow = 5) {
            tools.forEach { (id, button) ->
                Box(Modifier.padding(4.dp).then(if (id in FloatingToolbar.ownMenu) Modifier else Modifier.closeAfterTap(onDismiss))) { button() }
            }
        }
    }
}

/** Calls [onDone] when a tap on this element ends, after the element's own click has run (the Final pass). */
private fun Modifier.closeAfterTap(onDone: () -> Unit) = pointerInput(onDone) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Final)
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Final)
            if (event.changes.all { !it.pressed }) { onDone(); break }
        }
    }
}
