package com.maldolabs.nexo.pens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.allient.folio.InkPoint
import com.allient.folio.InkStroke
import com.allient.folio.NotebookPage
import com.allient.folio.NotebookRenderer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HighlighterTest {
    private fun line(brush: String, color: Int, id: String, from: Pair<Float, Float>, to: Pair<Float, Float>, width: Float = 8f) =
        InkStroke(brush, color, width, (0..20).map { i ->
            val t = i / 20f
            InkPoint(from.first + (to.first - from.first) * t, from.second + (to.second - from.second) * t, .5f, i * 8L)
        }, id = id)

    @Test fun highlightersComeFirstAndKeepTheirOrder() {
        val pen = line("Pen", Color.BLACK, "pen", .1f to .5f, .9f to .5f)
        val mark1 = line("Highlighter", Color.YELLOW, "mark1", .5f to .1f, .5f to .9f)
        val pencil = line("Pencil", Color.BLACK, "pencil", .1f to .2f, .9f to .2f)
        val mark2 = line("Highlighter", Color.YELLOW, "mark2", .2f to .1f, .2f to .9f)
        assertEquals(listOf("mark1", "mark2", "pen", "pencil"), Highlighter.drawingOrder(listOf(pen, mark1, pencil, mark2)).map { it.id })
    }

    @Test fun anAlreadyOrderedListIsReturnedAsIs() {
        val strokes = listOf(line("Highlighter", Color.YELLOW, "m", .5f to .1f, .5f to .9f), line("Pen", Color.BLACK, "p", .1f to .5f, .9f to .5f))
        assertSame(strokes, Highlighter.drawingOrder(strokes))
    }

    @Test fun anOpaqueHighlighterDrawnLaterStillLeavesTheWritingVisible() {
        val writing = line("Pen", Color.BLACK, "pen", .1f to .5f, .9f to .5f, width = 10f)
        val highlight = line("Highlighter", Color.YELLOW, "mark", .5f to .1f, .5f to .9f, width = 40f)
        val bitmap = Bitmap.createBitmap(600, 960, Bitmap.Config.ARGB_8888)
        try {
            NotebookRenderer.drawPage(Canvas(bitmap), NotebookPage(strokes = listOf(writing, highlight)), bitmap.width, bitmap.height)
            val crossing = bitmap.getPixel(300, 480)
            assertTrue("the pen stroke must show over the highlight, got #${Integer.toHexString(crossing)}",
                Color.red(crossing) < 80 && Color.green(crossing) < 80 && Color.blue(crossing) < 80)
            val markOnly = bitmap.getPixel(300, 200)
            assertTrue("the highlight must still be drawn, got #${Integer.toHexString(markOnly)}", Color.blue(markOnly) < 120 && Color.red(markOnly) > 180)
        } finally { bitmap.recycle() }
    }
}
