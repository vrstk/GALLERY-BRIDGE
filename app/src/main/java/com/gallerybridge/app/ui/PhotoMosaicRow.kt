package com.gallerybridge.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp

/** Shared row renderer. Providers supply image content, optional labels and selection. */
@Composable
internal fun <T> PhotoMosaicRow(
    entries: List<T>,
    id: (T) -> String,
    proportions: List<Float>,
    rowWidth: Dp,
    imageHeight: Dp,
    spacing: Dp,
    tile: @Composable (T, Modifier, Dp) -> Unit
) {
    require(entries.size == proportions.size)
    Row(Modifier.width(rowWidth), horizontalArrangement = Arrangement.spacedBy(spacing)) {
        entries.forEachIndexed { index, entry ->
            key(id(entry)) {
                tile(entry, Modifier.weight(proportions[index]), imageHeight)
            }
        }
    }
}
