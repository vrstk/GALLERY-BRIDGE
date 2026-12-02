package com.gallerybridge.app.core

import com.gallerybridge.app.network.LibraryListing
import com.gallerybridge.app.network.LibraryMosaicRows
import org.junit.Assert.*
import org.junit.Test

class MosaicGeometryTest {
    @Test fun bothAdaptersUseIdenticalGeometryForSameRowAndLimits() {
        val photos = (1..3).map { Media("https://example.com/$it.jpg", "$it.jpg", Kind.PHOTO, "Test") }
        val entries = photos.map { LibraryListing.Entry(it.url, it.name, "image/jpeg", null) }
        val ratios = mapOf(photos[0].url to 0.5f, photos[1].url to 2f, photos[2].url to 1f)
        val gallery = JustifiedRows.pack(photos, ratios, 360f, targetHeight = 132f,
            spacing = LibraryMosaicRows.GAP, maxHeight = 240f).single()
        val library = LibraryMosaicRows.fit(LibraryMosaicRows.Row(entries), ratios, 360f)
        assertEquals(gallery.height, library.height, 0.001f)
        gallery.widths.zip(library.ratios).forEach { (width, ratio) ->
            assertEquals(width, ratio * library.height, 0.001f)
        }
    }

    @Test fun geometryIsBoundedForMixedRatiosAndIncompleteRows() {
        for (width in listOf(48f, 180f, 360f, 640f, 1000f)) {
            for (cap in listOf(132f, 240f)) {
                val fit = MosaicGeometry.fit(listOf(Float.NaN, 0.01f, 20f, 1.4f), width, 5f, cap)
                assertTrue(fit.height > 0f && fit.height <= cap)
                assertTrue(fit.widths.all { it.isFinite() && it > 0f })
                assertTrue(fit.widths.sum() + 15f <= width + 0.01f)
            }
        }
    }

    @Test fun tinyViewportDoesNotOverflowWithLargeSpacing() {
        val photos = (1..3).map { Media("https://example.com/$it.jpg", "$it.jpg", Kind.PHOTO, "Test") }
        val rows = JustifiedRows.pack(photos, emptyMap(), 2f, spacing = 50f)
        assertEquals(photos, rows.flatMap { it.photos })
        assertTrue(rows.all { it.widths.sum() <= 2.01f })
    }
}
