package com.maldolabs.nexo.design

import android.content.Context
import android.os.Build
import androidx.compose.material3.dynamicLightColorScheme

/** The device's own colours (Material You, Android 12+), as a palette; null where the system has none. */
object SystemPalette {
    fun keys(context: Context): PaletteKeys? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
        val scheme = runCatching { dynamicLightColorScheme(context) }.getOrNull() ?: return null
        val base = NexoPalettes.default.keys
        return PaletteKeys(primary = scheme.primary, secondary = scheme.secondary, tertiary = scheme.tertiary, urgent = base.urgent, soon = base.soon, done = base.done,
            background = scheme.background, surface = scheme.surface, text = scheme.onSurface, outline = scheme.outline, primarySoft = scheme.primaryContainer)
    }
}
