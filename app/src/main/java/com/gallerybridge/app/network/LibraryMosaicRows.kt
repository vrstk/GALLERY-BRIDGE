package com.gallerybridge.app.network

import kotlin.math.roundToInt

/** Keep row membership stable as thumbnails arrive, to avoid restarting provider reads. */
internal object LibraryMosaicRows {
    const val GAP = 5f
    private const val TARGET = 132f
    private const val MAX_HEIGHT = 240f
    private const val ESTIMATE = 0.82f

    data class Row(val entries: List<LibraryListing.Entry>, val lastPhotoRow: Boolean = false) {
        val photos: Boolean get() = entries.first().photo
        val key: String get() = (if (photos) "photos:" else "entry:") + entries.first().id
    }
    data class Layout(val ratios: List<Float>, val height: Float, val width: Float)

    fun plan(entries: List<LibraryListing.Entry>, width: Float): List<Row> {
        val capacity = ((width + GAP) / (TARGET * ESTIMATE + GAP))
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
        val ratios = row.entries.map { entry ->
            measured[entry.id]?.takeIf { it.isFinite() && it > 0f }
                ?.coerceIn(0.35f, 4f) ?: ESTIMATE
        }
        val gapWidth = GAP * (ratios.size - 1)
        val usable = (width - gapWidth).coerceAtLeast(1f)
        val sum = ratios.sum()
        val ideal = usable / sum
        val height = minOf(ideal, if (row.lastPhotoRow) TARGET else MAX_HEIGHT)
        return Layout(ratios, height, minOf(width, sum * height + gapWidth))
    }
}
