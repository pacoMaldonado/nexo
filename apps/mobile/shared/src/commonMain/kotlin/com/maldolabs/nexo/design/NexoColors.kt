package com.maldolabs.nexo.design

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.maldolabs.nexo.design.ColorMath.mix
import com.maldolabs.nexo.design.ColorMath.onColor
import com.maldolabs.nexo.design.ColorMath.readable
import com.maldolabs.nexo.design.ColorMath.tone

/**
 * The ten colours a palette is made of; everything else is worked out from them ([NexoColors.from]).
 * [primarySoft] pins the primary container when a palette wants an exact one (the original Folio accents).
 */
@Immutable
data class PaletteKeys(
    val primary: Color,
    val secondary: Color,
    val tertiary: Color,
    /** Overdue tasks, delete, errors. */
    val urgent: Color,
    /** Due soon. */
    val soon: Color,
    /** Completed. */
    val done: Color,
    val background: Color,
    val surface: Color,
    val text: Color,
    val outline: Color,
    val primarySoft: Color? = null,
) {
    /** In the order the custom palette editor lists them; see [KEYS]. */
    fun list() = listOf(primary, secondary, tertiary, urgent, soon, done, background, surface, text, outline)

    companion object {
        /** Ids of the ten keys, in [list] order: also their order in stored custom palettes. */
        val KEYS = listOf("primary", "secondary", "tertiary", "urgent", "soon", "done", "background", "surface", "text", "outline")

        fun of(colors: List<Color>, fallback: PaletteKeys): PaletteKeys {
            if (colors.size != KEYS.size) return fallback
            return PaletteKeys(colors[0], colors[1], colors[2], colors[3], colors[4], colors[5], colors[6], colors[7], colors[8], colors[9])
        }
    }
}

/**
 * Every colour role of the app: Material 3's, plus Nexo's own (task states, editor chrome, the desk around a page).
 * Screens read roles, never hex values, so a palette recolours the whole app.
 */
@Immutable
data class NexoColors(
    val primary: Color, val onPrimary: Color, val primaryContainer: Color, val onPrimaryContainer: Color, val inversePrimary: Color,
    val secondary: Color, val onSecondary: Color, val secondaryContainer: Color, val onSecondaryContainer: Color,
    val tertiary: Color, val onTertiary: Color, val tertiaryContainer: Color, val onTertiaryContainer: Color,
    val error: Color, val onError: Color, val errorContainer: Color, val onErrorContainer: Color,
    val background: Color, val onBackground: Color,
    val surface: Color, val onSurface: Color, val onSurfaceVariant: Color,
    val surfaceContainerLowest: Color, val surfaceContainerLow: Color, val surfaceContainer: Color, val surfaceContainerHigh: Color, val surfaceContainerHighest: Color,
    val outline: Color, val outlineVariant: Color,
    val inverseSurface: Color, val inverseOnSurface: Color, val scrim: Color,
    // Nexo roles
    val soon: Color, val soonContainer: Color, val onSoonContainer: Color,
    val done: Color, val doneContainer: Color, val onDoneContainer: Color,
    /** Toolbars and rails of the notebook editor and the reader. */
    val chrome: Color, val onChrome: Color, val chromeMuted: Color, val chromeLine: Color,
    /** Behind a page that is smaller than the view. */
    val desk: Color,
    /** Selection frames and handles on the page. */
    val selection: Color,
    /** Whether the user's text colour reads on the background (custom palettes warn when it does not). */
    val textReadable: Boolean,
) {
    fun toColorScheme(): ColorScheme = lightColorScheme(
        primary = primary, onPrimary = onPrimary, primaryContainer = primaryContainer, onPrimaryContainer = onPrimaryContainer, inversePrimary = inversePrimary,
        secondary = secondary, onSecondary = onSecondary, secondaryContainer = secondaryContainer, onSecondaryContainer = onSecondaryContainer,
        tertiary = tertiary, onTertiary = onTertiary, tertiaryContainer = tertiaryContainer, onTertiaryContainer = onTertiaryContainer,
        error = error, onError = onError, errorContainer = errorContainer, onErrorContainer = onErrorContainer,
        background = background, onBackground = onBackground, surface = surface, onSurface = onSurface,
        surfaceVariant = surfaceContainerHighest, onSurfaceVariant = onSurfaceVariant, surfaceTint = Color.Transparent,
        surfaceContainerLowest = surfaceContainerLowest, surfaceContainerLow = surfaceContainerLow, surfaceContainer = surfaceContainer,
        surfaceContainerHigh = surfaceContainerHigh, surfaceContainerHighest = surfaceContainerHighest,
        outline = outline, outlineVariant = outlineVariant, inverseSurface = inverseSurface, inverseOnSurface = inverseOnSurface, scrim = scrim,
    )

    companion object {
        /** Tones from the ten keys; "on" colours are checked for contrast so text always reads. */
        fun from(keys: PaletteKeys): NexoColors {
            val bg = keys.background
            val surface = keys.surface
            val text = readable(keys.text, surface)
            fun container(c: Color) = tone(c, 0.94f, 0.38f)
            fun onContainer(c: Color) = tone(c, 0.27f, 0.9f)
            val primaryContainer = keys.primarySoft ?: container(keys.primary)
            val muted = readable(mix(text, surface, 0.32f), surface, 4.5f)
            return NexoColors(
                primary = keys.primary, onPrimary = onColor(keys.primary), primaryContainer = primaryContainer,
                onPrimaryContainer = readable(onContainer(keys.primary), primaryContainer), inversePrimary = tone(keys.primary, 0.82f, 0.8f),
                secondary = keys.secondary, onSecondary = onColor(keys.secondary), secondaryContainer = container(keys.secondary),
                onSecondaryContainer = readable(onContainer(keys.secondary), container(keys.secondary)),
                tertiary = keys.tertiary, onTertiary = onColor(keys.tertiary), tertiaryContainer = tone(keys.tertiary, 0.92f, 0.5f),
                onTertiaryContainer = readable(onContainer(keys.tertiary), tone(keys.tertiary, 0.92f, 0.5f)),
                error = keys.urgent, onError = onColor(keys.urgent), errorContainer = tone(keys.urgent, 0.93f, 0.4f),
                onErrorContainer = readable(onContainer(keys.urgent), tone(keys.urgent, 0.93f, 0.4f)),
                background = bg, onBackground = readable(keys.text, bg),
                surface = surface, onSurface = text, onSurfaceVariant = muted,
                surfaceContainerLowest = surface, surfaceContainerLow = mix(bg, text, 0.03f),
                // Menus, dialogs and sheets: the surface warmed with the primary container, as Folio's theme did.
                surfaceContainer = mix(surface, primaryContainer, 0.35f), surfaceContainerHigh = mix(surface, primaryContainer, 0.6f),
                surfaceContainerHighest = primaryContainer,
                outline = keys.outline, outlineVariant = mix(keys.outline, surface, 0.55f),
                inverseSurface = text, inverseOnSurface = surface, scrim = Color.Black,
                soon = keys.soon, soonContainer = tone(keys.soon, 0.94f, 0.45f), onSoonContainer = readable(tone(keys.soon, 0.36f, 0.9f), tone(keys.soon, 0.94f, 0.45f)),
                done = keys.done, doneContainer = tone(keys.done, 0.94f, 0.4f), onDoneContainer = readable(onContainer(keys.done), tone(keys.done, 0.94f, 0.4f)),
                chrome = surface, onChrome = text, chromeMuted = readable(mix(text, surface, 0.45f), surface, 3f), chromeLine = mix(keys.outline, surface, 0.6f),
                desk = mix(bg, text, 0.08f), selection = keys.primary,
                textReadable = ColorMath.contrast(keys.text, surface) >= 4.5f && ColorMath.contrast(keys.text, bg) >= 4.5f,
            )
        }
    }
}
