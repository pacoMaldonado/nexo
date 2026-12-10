package com.maldolabs.nexo.pen

import android.util.Log
import android.view.KeyEvent
import com.allient.folio.BuildConfig

/**
 * Huawei M-Pencil double tap. HarmonyOS sends it as key 718 from an input device named "HUAWEI M-Pencil 3 Mouse", only
 * while the pen is lifted, and sends each double tap as two press/release pairs about 5 ms apart: without [isRepeat] the
 * second pair would undo what the first did.
 */
object HuaweiPenKeys {
    const val DOUBLE_TAP = 718
    private const val DEBOUNCE_MS = 250L
    private const val TAG = "NexoPenKeys"

    private var lastFired = Long.MIN_VALUE / 2

    fun isDoubleTap(event: KeyEvent): Boolean = event.keyCode == DOUBLE_TAP

    /** For a double tap about to act: true when another one acted less than [DEBOUNCE_MS] before it. */
    fun isRepeat(event: KeyEvent): Boolean {
        if (!isDoubleTap(event)) return false
        val repeat = event.eventTime - lastFired < DEBOUNCE_MS
        if (!repeat) lastFired = event.eventTime
        if (BuildConfig.DEBUG) Log.d(TAG, if (repeat) "double tap ignored (repeat)" else "double tap")
        return repeat
    }

    /** Debug builds log keys the pen handling does not know, to find what a new pen sends. */
    fun logUnknown(event: KeyEvent) {
        if (!BuildConfig.DEBUG || event.repeatCount > 0) return
        Log.d(TAG, "key ${event.keyCode} ${if (event.action == KeyEvent.ACTION_DOWN) "down" else "up"} from ${event.device?.name} source=0x${Integer.toHexString(event.source)}")
    }
}
