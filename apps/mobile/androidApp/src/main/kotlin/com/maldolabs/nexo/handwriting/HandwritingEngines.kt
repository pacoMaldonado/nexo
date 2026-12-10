package com.maldolabs.nexo.handwriting

import android.content.Context
import androidx.core.content.edit
import com.allient.folio.InkStroke
import com.allient.folio.R
import com.allient.folio.UserInputException
import com.maldolabs.nexo.ocr.HmsOcrEngine
import com.maldolabs.nexo.ocr.OcrEngine
import com.maldolabs.nexo.ocr.StrokeRasterizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Which reader turns handwriting into text. */
internal enum class HandwritingEngine {
    /** Google ML Kit Digital Ink: reads the strokes themselves (order and timing). Needs its language model downloaded. */
    Google,
    /** Huawei HMS ML Kit: reads a picture of the strokes with the bundled Latin model. Works without Google services. */
    Huawei,
}

/**
 * The handwriting reader the user picked (Convert to text → Engine), shared by Convert to text and Beautify while
 * writing. Google stays the default; [read] returns null for it so the original Digital Ink path runs unchanged.
 */
internal object HandwritingEngines {
    private const val PREFS = "nexo-handwriting"
    private const val ENGINE = "engine"
    // Page coordinates are fractions of a page 600 units wide, as in HandwritingRecognizer.
    private const val DOC_WIDTH = 600f

    @Volatile private var appContext: Context? = null
    @Volatile private var engine = HandwritingEngine.Google
    private var ocr: OcrEngine? = null

    /** Reads the saved choice; called once when the app starts. */
    fun init(context: Context) {
        appContext = context.applicationContext
        engine = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(ENGINE, null)
            ?.let { saved -> HandwritingEngine.entries.firstOrNull { it.name == saved } } ?: HandwritingEngine.Google
    }

    val selected: HandwritingEngine get() = engine

    fun select(context: Context, choice: HandwritingEngine) {
        appContext = context.applicationContext
        engine = choice
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putString(ENGINE, choice.name) }
    }

    /** Whether reading [tag] needs no download first: always for Huawei, whose model ships in the app. */
    fun readyWithoutDownload(): Boolean = engine == HandwritingEngine.Huawei

    /** The text in [strokes] read with Huawei's engine, or null when Google's is picked. [docHeight] is the page's height in units. */
    suspend fun read(strokes: List<InkStroke>, tag: String, docHeight: Float): List<String>? {
        if (engine != HandwritingEngine.Huawei) return null
        val context = appContext ?: return null
        if (HmsOcrEngine.hmsLanguage(tag) == null) throw UserInputException(R.string.error_handwriting_language, "Handwriting in this language isn't supported.")
        val bitmap = withContext(Dispatchers.Default) {
            StrokeRasterizer.render(strokes.filter { it.points.isNotEmpty() }.map { stroke ->
                FloatArray(stroke.points.size * 2).also { out ->
                    stroke.points.forEachIndexed { i, p -> out[2 * i] = p.x * DOC_WIDTH; out[2 * i + 1] = p.y * docHeight }
                }
            })
        } ?: return emptyList()
        try {
            val engine = synchronized(this) { ocr ?: HmsOcrEngine(context).also { ocr = it } }
            val text = engine.recognize(bitmap, tag).getOrThrow()
            return listOfNotNull(text.trim().takeIf { it.isNotEmpty() })
        } finally {
            bitmap.recycle()
        }
    }
}
