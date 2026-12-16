package com.maldolabs.nexo.pen

import android.util.Log
import android.view.MotionEvent
import com.allient.folio.BuildConfig

/**
 * Debug builds only: logs what happens to pen contact on its way to the page (`adb logcat -s NexoPen`), to find where a
 * stroke that never appears is lost. Release builds log nothing.
 */
object PenTrace {
    private const val TAG = "NexoPen"

    private fun tool(type: Int) = when (type) {
        MotionEvent.TOOL_TYPE_STYLUS -> "pen"; MotionEvent.TOOL_TYPE_ERASER -> "eraser"; MotionEvent.TOOL_TYPE_FINGER -> "finger"
        MotionEvent.TOOL_TYPE_MOUSE -> "mouse"; else -> "tool$type"
    }

    private fun action(event: MotionEvent) = when (event.actionMasked) {
        MotionEvent.ACTION_DOWN -> "DOWN"; MotionEvent.ACTION_UP -> "UP"; MotionEvent.ACTION_MOVE -> "MOVE"; MotionEvent.ACTION_CANCEL -> "CANCEL"
        MotionEvent.ACTION_POINTER_DOWN -> "PDOWN#${event.actionIndex}"; MotionEvent.ACTION_POINTER_UP -> "PUP#${event.actionIndex}"
        else -> "A${event.actionMasked}"
    }

    private fun hasPen(event: MotionEvent) = (0 until event.pointerCount).any {
        event.getToolType(it) == MotionEvent.TOOL_TYPE_STYLUS || event.getToolType(it) == MotionEvent.TOOL_TYPE_ERASER
    }

    private fun describe(event: MotionEvent) = buildString {
        append(action(event)).append(" t=").append(event.eventTime % 100_000)
        if (event.flags and MotionEvent.FLAG_CANCELED != 0) append(" CANCELED")
        for (i in 0 until event.pointerCount) {
            append(" [").append(event.getPointerId(i)).append(':').append(tool(event.getToolType(i)))
            append(" p=").append("%.3f".format(event.getPressure(i)))
            append(" tilt=").append("%.2f".format(event.getAxisValue(MotionEvent.AXIS_TILT, i)))
            append(" sz=").append("%.2f".format(event.getSize(i))).append(']')
        }
    }

    /** A touch at [stage]: every DOWN/UP/CANCEL, and the MOVEs only while a pen is in contact (few enough to read). */
    fun event(stage: String, event: MotionEvent) {
        if (!BuildConfig.DEBUG) return
        if (event.actionMasked == MotionEvent.ACTION_MOVE && !hasPen(event)) return
        Log.d(TAG, "$stage ${describe(event)}")
    }

    /** A touch that [stage] stopped (did not pass on or did not draw), and why. */
    fun dropped(stage: String, why: String, event: MotionEvent) {
        if (!BuildConfig.DEBUG) return
        if (event.actionMasked == MotionEvent.ACTION_MOVE && !hasPen(event)) return
        Log.d(TAG, "DROP $stage: $why ${describe(event)}")
    }

    /** [text] is only built in debug builds, so release builds pay nothing on the drawing path. */
    inline fun note(text: () -> String) { if (BuildConfig.DEBUG) Log.d("NexoPen", text()) }
}
