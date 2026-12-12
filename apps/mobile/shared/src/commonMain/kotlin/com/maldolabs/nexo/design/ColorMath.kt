package com.maldolabs.nexo.design

import androidx.compose.ui.graphics.Color
import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Colour arithmetic for the palette generator: OKLCH (perceptual lightness, chroma, hue) so a tone keeps the hue of
 * its key colour, and WCAG contrast so text on any generated colour stays readable.
 */
object ColorMath {
    data class Lch(val l: Float, val c: Float, val h: Float)

    private fun toLinear(v: Float) = if (v <= 0.04045f) v / 12.92f else ((v + 0.055f) / 1.055f).toDouble().pow(2.4).toFloat()
    private fun toGamma(v: Float) = if (v <= 0.0031308f) 12.92f * v else (1.055 * v.toDouble().pow(1 / 2.4) - 0.055).toFloat()

    fun toLch(color: Color): Lch {
        val r = toLinear(color.red); val g = toLinear(color.green); val b = toLinear(color.blue)
        val l = cbrt(0.4122214708f * r + 0.5363325363f * g + 0.0514459929f * b)
        val m = cbrt(0.2119034982f * r + 0.6806995451f * g + 0.1073969566f * b)
        val s = cbrt(0.0883024619f * r + 0.2817188376f * g + 0.6299787005f * b)
        val ll = 0.2104542553f * l + 0.7936177850f * m - 0.0040720468f * s
        val a = 1.9779984951f * l - 2.4285922050f * m + 0.4505937099f * s
        val bb = 0.0259040371f * l + 0.7827717662f * m - 0.8086757660f * s
        return Lch(ll, sqrt(a * a + bb * bb), atan2(bb, a))
    }

    /** Back to sRGB; chroma is lowered until the colour fits the gamut, so the hue never shifts. */
    fun fromLch(lch: Lch, alpha: Float = 1f): Color {
        var c = lch.c
        repeat(24) {
            val rgb = rgb(lch.l, c, lch.h)
            if (rgb.all { it in -0.0005f..1.0005f }) return Color(rgb[0].coerceIn(0f, 1f), rgb[1].coerceIn(0f, 1f), rgb[2].coerceIn(0f, 1f), alpha)
            c *= 0.85f
        }
        val rgb = rgb(lch.l, 0f, lch.h)
        return Color(rgb[0].coerceIn(0f, 1f), rgb[1].coerceIn(0f, 1f), rgb[2].coerceIn(0f, 1f), alpha)
    }

    private fun rgb(l: Float, c: Float, h: Float): FloatArray {
        val a = c * cos(h); val b = c * sin(h)
        val l1 = (l + 0.3963377774f * a + 0.2158037573f * b).let { it * it * it }
        val m1 = (l - 0.1055613458f * a - 0.0638541728f * b).let { it * it * it }
        val s1 = (l - 0.0894841775f * a - 1.2914855480f * b).let { it * it * it }
        return floatArrayOf(
            toGamma(4.0767416621f * l1 - 3.3077115913f * m1 + 0.2309699292f * s1),
            toGamma(-1.2684380046f * l1 + 2.6097574011f * m1 - 0.3413193965f * s1),
            toGamma(-0.0041960863f * l1 - 0.7034186147f * m1 + 1.7076147010f * s1),
        )
    }

    /** [color]'s hue at perceptual lightness [lightness] (0 black … 1 white), with its chroma scaled by [chroma]. */
    fun tone(color: Color, lightness: Float, chroma: Float = 1f): Color {
        val lch = toLch(color)
        return fromLch(Lch(lightness.coerceIn(0f, 1f), lch.c * chroma, lch.h))
    }

    fun mix(a: Color, b: Color, t: Float): Color = Color(
        a.red + (b.red - a.red) * t, a.green + (b.green - a.green) * t, a.blue + (b.blue - a.blue) * t, a.alpha + (b.alpha - a.alpha) * t)

    fun luminance(color: Color): Float = 0.2126f * toLinear(color.red) + 0.7152f * toLinear(color.green) + 0.0722f * toLinear(color.blue)

    /** WCAG contrast ratio, 1 to 21. */
    fun contrast(a: Color, b: Color): Float {
        val la = luminance(a) + 0.05f; val lb = luminance(b) + 0.05f
        return if (la > lb) la / lb else lb / la
    }

    /** Text for [background]: white or a near-black of its own hue, whichever reads better. */
    fun onColor(background: Color): Color {
        val dark = tone(background, 0.18f, 0.35f)
        return if (contrast(Color.White, background) >= contrast(dark, background)) Color.White else dark
    }

    /** [text] if it reads on [background] (at least [min]:1), else the readable one of white and near-black. */
    fun readable(text: Color, background: Color, min: Float = 4.5f): Color = if (contrast(text, background) >= min) text else onColor(background)

    fun hex(color: Color): String {
        fun h(v: Float) = (v * 255f + .5f).toInt().coerceIn(0, 255).toString(16).padStart(2, '0').uppercase()
        return "#" + h(color.red) + h(color.green) + h(color.blue)
    }

    fun argb(color: Color): Long = ((color.alpha * 255 + .5f).toLong() shl 24) or ((color.red * 255 + .5f).toLong() shl 16) or
        ((color.green * 255 + .5f).toLong() shl 8) or (color.blue * 255 + .5f).toLong()
}
