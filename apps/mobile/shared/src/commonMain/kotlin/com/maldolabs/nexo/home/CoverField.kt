package com.maldolabs.nexo.home

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.allient.folio.home.Choice
import com.allient.folio.home.FlatSelect
import knotes.shared.generated.resources.Res
import knotes.shared.generated.resources.nexo_cover
import org.jetbrains.compose.resources.stringResource

/** The Cover menu of the New notebook and New canvas sheets: every cover, each shown as a small notebook or pad. */
@Composable
fun CoverField(tag: String, cover: String, canvas: Boolean, onCover: (String) -> Unit) {
    val icon: (CoverStyle) -> @Composable () -> Unit = { style -> { NotebookObject(style, canvas, favorite = false, Modifier.width(22.dp)) } }
    val current = NotebookCovers.all.firstOrNull { it.id == cover } ?: NotebookCovers.all.first()
    FlatSelect(tag, stringResource(Res.string.nexo_cover), NotebookCovers.all.map { Choice(it.id, stringResource(it.label), icon(it)) },
        current.id, onCover, icon(current))
}
