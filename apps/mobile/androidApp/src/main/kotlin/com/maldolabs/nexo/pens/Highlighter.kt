package com.maldolabs.nexo.pens

import com.allient.folio.InkStroke

/**
 * Highlighter rules for notebook pages.
 *
 * A highlighter marks what is already written, as on paper: within a layer, highlighter strokes are drawn first and
 * every other stroke on top, so the words under a highlight stay readable however many passes or however opaque
 * the colour. Only the drawing order changes; the page keeps its strokes in the order they were written.
 */
internal object Highlighter {
    const val BRUSH = "Highlighter"

    fun isHighlighter(stroke: InkStroke) = stroke.brush == BRUSH

    /** [strokes] in drawing order: highlighters first, then the rest, each group in its written order. */
    fun drawingOrder(strokes: List<InkStroke>): List<InkStroke> {
        var firstInk = -1
        var needsSort = false
        for ((index, stroke) in strokes.withIndex()) {
            if (!isHighlighter(stroke)) { if (firstInk < 0) firstInk = index }
            else if (firstInk >= 0) { needsSort = true; break }
        }
        if (!needsSort) return strokes
        val (marks, ink) = strokes.partition(::isHighlighter)
        return marks + ink
    }
}
