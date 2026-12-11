package com.maldolabs.nexo.pens

import android.content.SharedPreferences
import androidx.core.content.edit
import com.allient.folio.BrushPresetsState
import com.allient.folio.brushes

/**
 * The pen bar's starting set. Folio put every pen type on the bar (pencil, fountain pen, gel pen, chalk, spray…), which
 * filled it with tools most people never use. Nexo starts with the four most people write with: black pen, blue pen,
 * red pen and the yellow highlighter. Every other pen is kept, only hidden, and comes back from the bar's edit button.
 * Runs once per install; after that the bar is whatever the user made it.
 */
internal object PenBar {
    private const val SEEDED = "nexo-pens-seeded"
    private val BLUE = android.graphics.Color.rgb(31, 86, 196)
    private val RED = android.graphics.Color.rgb(200, 44, 44)

    @Synchronized
    fun seed(state: BrushPresetsState, prefs: SharedPreferences) {
        if (prefs.getBoolean(SEEDED, false)) return
        val pen = state.options.firstOrNull { it.name == "Pen" }
            ?: brushes.first { it.name == "Pen" }.let { state.add(it) }
        fun penIn(colour: Int) = state.options.firstOrNull { it.name == "Pen" && it.color == colour }
            ?: state.add(pen).copy(color = colour).also(state::update)
        val blue = penIn(BLUE)
        val red = penIn(RED)
        val highlighter = state.options.firstOrNull { it.name == "Highlighter" }
            ?: brushes.first { it.name == "Highlighter" }.let { state.add(it) }
        val shown = listOf(pen, blue, red, highlighter).map { it.presetId }
        state.arrange(shown)
        state.options.filter { it.presetId !in shown }.forEach { state.setShown(it.presetId, false) }
        state.selected = state.options.first { it.presetId == pen.presetId }
        // Saved at once, with the flag: another screen opening its pens before this one saves would otherwise read
        // the old bar and write it back over this one.
        state.save()
        prefs.edit { putBoolean(SEEDED, true) }
    }
}
