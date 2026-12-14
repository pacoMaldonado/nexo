package com.maldolabs.nexo.editor

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.DropdownMenu
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/**
 * The notebook editor's floating layout: the full-screen toolbox (pens, eraser, lasso, shapes, undo, the zoom lock,
 * Insert) stays on screen outside full screen too, and the side rail's other tools are in a menu on the top bar. The
 * classic layout (pens on the top bar and the side rail) stays one switch away in Customize toolbar.
 */
object FloatingToolbar {
    /** In the `editor` preferences; on by default. */
    const val KEY = "nexo-floating-toolbar"

    fun enabled(preferences: SharedPreferences): Boolean = preferences.getBoolean(KEY, true)

    fun save(preferences: SharedPreferences, on: Boolean) = preferences.edit().putBoolean(KEY, on).apply()

    /** Rail tools the toolbox already has, so the top bar's tools menu leaves them out. */
    val inToolbox = setOf("Lasso", "Shapes", "Insert")

    /** Rail tools with a menu of their own (opened by a second tap): picking them keeps the tools menu open. */
    val ownMenu = setOf("Laser", "Beautify")

    private const val TOOLS_ADDED = "nexo-toolbox-tools-added"
    private val added = listOf("Lasso", "Shapes", "Insert")

    /**
     * Once per install: the toolboxes saved before the toolbox became the everyday bar get the lasso, shapes and Insert
     * (after their own tools), so a saved bar is not left without them. Choices made after that are kept.
     */
    fun addEverydayTools(context: Context) {
        val prefs = context.getSharedPreferences("note-toolbox", Context.MODE_PRIVATE)
        if (prefs.getBoolean(TOOLS_ADDED, false)) return
        val edit = prefs.edit()
        prefs.all.keys.filter { it.startsWith("tools-") }.forEach { key ->
            val tools = prefs.getString(key, null)?.split('|')?.filter { it.isNotEmpty() } ?: return@forEach
            edit.putString(key, (tools + added.filterNot { it in tools }).joinToString("|"))
        }
        edit.putBoolean(TOOLS_ADDED, true).apply()
    }
}

/**
 * The zoom lock: while on, a notebook page stays at its full-width zoom and two fingers (or a resting hand) can no
 * longer pinch it. Kept per notebook in the `editor` preferences, so each notebook opens the way it was left.
 */
object ZoomLock {
    private const val KEY = "nexo-zoom-locked"

    fun locked(preferences: SharedPreferences, notebookId: String): Boolean = notebookId in preferences.getStringSet(KEY, emptySet()).orEmpty()

    fun save(preferences: SharedPreferences, notebookId: String, on: Boolean) {
        val ids = preferences.getStringSet(KEY, emptySet()).orEmpty()
        preferences.edit().putStringSet(KEY, if (on) ids + notebookId else ids - notebookId).apply()
    }
}

/** The short notice shown when the zoom is locked, with a way to unlock it again; it leaves by itself after 4 s. */
@Composable
fun ZoomLockNotice(text: String, action: String, onUnlock: () -> Unit, onGone: () -> Unit, modifier: Modifier = Modifier) {
    LaunchedEffect(Unit) { delay(4_000); onGone() }
    Surface(modifier.testTag("zoom-lock-notice"), shape = RoundedCornerShape(10.dp), color = Color(0xFF2B3138), shadowElevation = 6.dp) {
        Row(Modifier.padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(text, color = Color(0xFFEEF2F6), fontSize = 13.sp)
            TextButton(onClick = { onUnlock(); onGone() }) { Text(action, color = Color(0xFFA9CCEA)) }
        }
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
