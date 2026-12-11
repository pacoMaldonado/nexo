package com.maldolabs.nexo.pen

import kotlin.math.max

/**
 * When pen contact counts as writing. Pens report less pressure the more they lean (the M-Pencil included), and the
 * pressure of a moving pen dips for a moment now and then. With one threshold for starting and for ending, a leaning
 * pen started late and every dip under it cut the stroke in two: lines broke halfway or did not appear.
 * Now the threshold to start drops as the pen leans, and a stroke under way only ends when the pen is really lifted.
 */
object PenContact {
    /** How much of the threshold a fully leaning pen still needs (at 90° from upright). */
    private const val LEANING = .45f
    /** A stroke under way ends below this share of the threshold: next to nothing, the pen has left the glass. */
    private const val RELEASE = .2f
    private const val FLOOR = .004f

    /** Pressure needed to start: [threshold] for an upright pen, less as it leans. [tilt] is AXIS_TILT in radians. */
    fun start(threshold: Float, tilt: Float): Float {
        val lean = if (tilt.isFinite()) (tilt / (Math.PI.toFloat() / 2f)).coerceIn(0f, 1f) else 0f
        return max(FLOOR, threshold * (1f - (1f - LEANING) * lean))
    }

    /** Pressure under which a stroke under way ends. */
    fun release(threshold: Float): Float = max(FLOOR, threshold * RELEASE)
}
