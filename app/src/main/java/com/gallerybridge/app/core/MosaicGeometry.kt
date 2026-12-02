package com.gallerybridge.app.core

/** Pure geometry shared by all photo sources. No provider or cache dependencies. */
internal object MosaicGeometry {
    const val ESTIMATE = 0.82f

    data class Layout(val ratios: List<Float>, val height: Float, val width: Float) {
        val widths: List<Float> get() = ratios.map { it * height }
    }

    fun ratio(value: Float?): Float =
        value?.takeIf { it.isFinite() && it > 0f }?.coerceIn(0.35f, 4f) ?: ESTIMATE

    fun fit(rawRatios: List<Float>, width: Float, spacing: Float, heightLimit: Float): Layout {
        require(rawRatios.isNotEmpty())
        require(width.isFinite() && width > 0f)
        require(spacing.isFinite() && spacing >= 0f)
        require(heightLimit.isFinite() && heightLimit > 0f)
        val ratios = rawRatios.map(::ratio)
        val gaps = spacing * (ratios.size - 1)
        require(gaps < width) { "Row spacing exceeds viewport" }
        val sum = ratios.sum()
        val height = minOf((width - gaps) / sum, heightLimit)
        return Layout(ratios, height, minOf(width, sum * height + gaps))
    }
}
