package com.maldolabs.nexo.ocr

import android.content.Context
import android.graphics.Bitmap
import com.huawei.hmf.tasks.Task
import com.huawei.hms.mlsdk.MLAnalyzerFactory
import com.huawei.hms.mlsdk.common.MLApplication
import com.huawei.hms.mlsdk.common.MLApplicationSetting
import com.huawei.hms.mlsdk.common.MLFrame
import com.huawei.hms.mlsdk.text.MLLocalTextSetting
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Huawei HMS ML Kit on-device text recognition with the bundled Latin model: no download, no Google services, and no
 * AppGallery Connect project (only the cloud analyzers need one). Huawei's usage statistics are turned off.
 */
class HmsOcrEngine(context: Context) : OcrEngine {
    private val context = context.applicationContext

    override suspend fun recognize(bitmap: Bitmap, language: String): Result<String> = withContext(Dispatchers.Default) {
        try {
            initialize(context)
            val setting = MLLocalTextSetting.Factory()
                .setOCRMode(MLLocalTextSetting.OCR_DETECT_MODE)
                .setLanguage(hmsLanguage(language) ?: DEFAULT_LANGUAGE)
                .create()
            val analyzer = MLAnalyzerFactory.getInstance().getLocalTextAnalyzer(setting)
            try {
                val text = analyzer.asyncAnalyseFrame(MLFrame.fromBitmap(bitmap)).await()
                // Lines in reading order: top to bottom, then left to right for lines that share a row.
                val lines = text.blocks.orEmpty().flatMap { it.contents.orEmpty() }
                    .filter { !it.stringValue.isNullOrBlank() }
                    .sortedWith(compareBy({ it.border?.centerY() ?: 0 }, { it.border?.left ?: 0 }))
                Result.success(lines.joinToString("\n") { it.stringValue.trim() })
            } finally {
                analyzer.stop()
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Result.failure(error)
        }
    }

    companion object {
        private const val DEFAULT_LANGUAGE = "es"
        /** The languages the bundled Latin model reads. */
        private val LATIN = setOf("es", "en", "pt", "it", "de", "fr")

        /** The HMS code for a BCP-47 [tag], or null when the bundled model cannot read that language. */
        fun hmsLanguage(tag: String): String? = Locale.forLanguageTag(tag).language.takeIf { it in LATIN }

        @Volatile private var initialized = false

        private fun initialize(context: Context) {
            if (initialized) return
            synchronized(this) {
                if (initialized) return
                MLApplication.initialize(context, MLApplicationSetting.Factory().setPackageName(context.packageName).setAcceptHa(false).create())
                initialized = true
            }
        }
    }
}

private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { continuation ->
    addOnSuccessListener { continuation.resume(it) }
    addOnFailureListener { continuation.resumeWithException(it) }
}
