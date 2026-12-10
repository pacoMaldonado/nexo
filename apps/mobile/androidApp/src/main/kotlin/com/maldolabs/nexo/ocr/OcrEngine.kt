package com.maldolabs.nexo.ocr

import android.graphics.Bitmap

/** Reads the text in a picture, on the device. */
interface OcrEngine {
    /**
     * The text in [bitmap], one line per row from top to bottom; empty when there is none. [language] is a BCP-47 tag.
     * Fails with the engine's error; a cancelled call throws instead of failing.
     */
    suspend fun recognize(bitmap: Bitmap, language: String): Result<String>
}
