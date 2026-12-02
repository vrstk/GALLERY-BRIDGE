package com.gallerybridge.app.network

import kotlin.math.roundToInt
import com.gallerybridge.app.core.MosaicGeometry

/** Keep row membership stable as thumbnails arrive, to avoid restarting provider reads. */
internal object LibraryMosaicRows {
    const val GAP = 5f
    private const val TARGET = 132f
    private const val MAX_HEIGHT = 240f

    data class Row(val entries: List<LibraryListing.Entry>, val lastPhotoRow: Boolean = false) {
        val photos: Boolean get() = entries.first().photo
        val key: String get() = (if (photos) "photos:" else "entry:") + entries.first().id
    }
    data class Layout(val ratios: List<Float>, val height: Float, val width: Float)

    fun plan(entries: List<LibraryListing.Entry>, width: Float): List<Row> {
        if (!width.isFinite() || width <= 0f) return emptyList()
        val capacity = ((width + GAP) / (TARGET * MosaicGeometry.ESTIMATE + GAP))
            .roundToInt().coerceIn(1, 6)
        val rows = mutableListOf<Row>()
        val pending = mutableListOf<LibraryListing.Entry>()
        fun flush() {
            if (pending.isEmpty()) return
            val chunks = pending.chunked(capacity)
            chunks.forEachIndexed { index, chunk ->
                rows += Row(chunk, index == chunks.lastIndex && chunk.size < capacity)
            }
            pending.clear()
        }
        for (entry in entries) {
            if (entry.photo) pending += entry else {
                flush()
                rows += Row(listOf(entry))
            }
        }
        flush()
        return rows
    }

    fun fit(row: Row, measured: Map<String, Float>, width: Float): Layout {
        require(row.photos && width.isFinite() && width > 0f)
        val fitted = MosaicGeometry.fit(row.entries.map { MosaicGeometry.ratio(measured[it.id]) },
            width, GAP, if (row.lastPhotoRow) TARGET else MAX_HEIGHT)
        return Layout(fitted.ratios, fitted.height, fitted.width)
    }
}
