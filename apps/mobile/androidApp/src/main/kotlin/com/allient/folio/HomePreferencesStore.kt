// Modified by Maldolabs for Nexo, a fork of Folio by Allient (Apache License 2.0).
package com.allient.folio

import android.content.Context
import com.allient.folio.home.AccentPresets
import com.allient.folio.home.CornerStyles
import com.allient.folio.home.HomePreferences
import com.allient.folio.home.HomeSort

/** App-private preferences `home-preferences`. Unknown stored values fall back to the defaults. */
internal class HomePreferencesStore(private val context: Context) {
    private val preferences = context.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    fun read(): HomePreferences {
        val defaults = HomePreferences()
        return HomePreferences(
            accent = preferences.getString(ACCENT, null)?.takeIf { id -> AccentPresets.any { it.id == id } } ?: defaults.accent,
            corners = preferences.getString(CORNERS, null)?.takeIf { id -> CornerStyles.any { it.first == id } } ?: defaults.corners,
            viewMode = preferences.getString(VIEW, null)?.takeIf { it in setOf("grid", "list") } ?: defaults.viewMode,
            sort = preferences.getString(SORT, null)?.takeIf { id -> HomeSort.all.any { it.first == id } } ?: defaults.sort,
            startFullscreen = preferences.getBoolean(FULLSCREEN, defaults.startFullscreen),
            searchHandwriting = preferences.getBoolean(INK_SEARCH, defaults.searchHandwriting),
            showCovers = preferences.getBoolean(SHOW_COVERS, defaults.showCovers),
            penInFields = com.maldolabs.nexo.penfields.PenFieldInput.enabled(context),
            trashRetentionDays = preferences.getInt(RETENTION, defaults.trashRetentionDays).takeIf { it in setOf(0, 7, 30) } ?: defaults.trashRetentionDays,
            // The language lives with the platform (AppLocales), so Android 13's per-app setting and this one stay the same.
            language = AppLocales.choice(context),
            palette = preferences.getString(PALETTE, null).orEmpty(),
            customColors = preferences.getString(PALETTE_CUSTOM, null).orEmpty().split(',').mapNotNull { it.trim().toLongOrNull(16) }
                .takeIf { it.size == com.maldolabs.nexo.design.PaletteKeys.KEYS.size }.orEmpty(),
        )
    }

    fun write(value: HomePreferences) {
        preferences.edit().putString(ACCENT, value.accent).putString(CORNERS, value.corners).putString(VIEW, value.viewMode)
            .putString(SORT, value.sort).putBoolean(FULLSCREEN, value.startFullscreen).putBoolean(INK_SEARCH, value.searchHandwriting).putInt(RETENTION, value.trashRetentionDays)
            .putBoolean(SHOW_COVERS, value.showCovers).putString(PALETTE, value.palette)
            .putString(PALETTE_CUSTOM, value.customColors.joinToString(",") { it.toString(16) }).apply()
        com.maldolabs.nexo.penfields.PenFieldInput.setEnabled(context, value.penInFields)
    }

    companion object {
        const val NAME = "home-preferences"
        const val ACCENT = "accent"
        const val CORNERS = "corners"
        const val VIEW = "view_mode"
        const val SORT = "sort"
        const val FULLSCREEN = "start_fullscreen"
        private const val INK_SEARCH = "search-handwriting"
        private const val SHOW_COVERS = "nexo-show-covers"
        private const val PALETTE = "nexo-palette"
        private const val PALETTE_CUSTOM = "nexo-palette-custom"
        const val RETENTION = "trash_retention_days"
    }
}
