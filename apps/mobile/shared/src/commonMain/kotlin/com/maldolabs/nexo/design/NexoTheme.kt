package com.maldolabs.nexo.design

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp

/** The colour roles of the current palette; provided by the app theme (com.allient.folio.FolioTheme). */
val LocalNexoColors = staticCompositionLocalOf { NexoColors.from(NexoPalettes.default.keys) }

/** Design tokens. Screens read colours, spaces and sizes from here instead of writing values. */
object NexoTheme {
    val colors: NexoColors
        @Composable @ReadOnlyComposable get() = LocalNexoColors.current
}

/** Spacing scale (dp). */
object NexoSpace {
    val xs = 4.dp
    val s = 8.dp
    val m = 12.dp
    val l = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
}

/** Sizes shared by several screens (dp). */
object NexoSize {
    /** Smallest touch target. */
    val touch = 48.dp
    val railWidth = 88.dp
    val toolbarHeight = 64.dp
}
