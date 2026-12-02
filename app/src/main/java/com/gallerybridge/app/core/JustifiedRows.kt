package com.gallerybridge.app.core

/**
 * A row-based justified photo layout. Dimensions are in density-independent
 * logical units, so the calculation can be tested without Android UI classes.
 *
 * Once an image loads, its real aspect ratio replaces the temporary estimate.
 * The final incomplete row retains its natural height instead of being
 * stretched across the screen.
 */
object JustifiedRows {
    data class Row(
        val photos: List<Media>,
        val widths: List<Float>,
        val height: Float
    )

    fun pack(
        photos: List<Media>,
        aspectRatios: Map<String, Float>,
        availableWidth: Float,
        targetHeight: Float = 152f,
        spacing: Float = 5f,
        minHeight: Float = 95f,
        maxHeight: Float = 235f
    ): List<Row> {
        if (photos.isEmpty() || !availableWidth.isFinite() || availableWidth <= 1f) return emptyList()
        val safeGap = spacing.takeIf { it.isFinite() }?.coerceAtLeast(0f) ?: 5f
        val desiredHeight = targetHeight.takeIf { it.isFinite() }?.coerceAtLeast(48f) ?: 152f
        val maximum = maxHeight.takeIf { it.isFinite() }?.coerceAtLeast(1f) ?: 235f
        val rows = mutableListOf<Row>()
        val pending = mutableListOf<Media>()
        var ratioSum = 0f

        fun ratio(item: Media): Float = MosaicGeometry.ratio(aspectRatios[item.url])

        fun finish(last: Boolean) {
            if (pending.isEmpty()) return
            val layout = MosaicGeometry.fit(pending.map(::ratio), availableWidth,
                safeGap, if (last) desiredHeight else maximum)
            rows += Row(pending.toList(), layout.widths, layout.height)
            pending.clear()
            ratioSum = 0f
        }

        for (photo in photos) {
            // Avoid a row that cannot fit even its gaps on a narrow viewport.
            if (pending.isNotEmpty() && safeGap * pending.size >= availableWidth) finish(last = false)
            val nextRatio = ratio(photo)
            pending += photo
            ratioSum += nextRatio
            val estimatedWidth = ratioSum * desiredHeight + safeGap * (pending.size - 1)
            if (estimatedWidth >= availableWidth) finish(last = false)
        }
        finish(last = true)
        return rows
    }
}
