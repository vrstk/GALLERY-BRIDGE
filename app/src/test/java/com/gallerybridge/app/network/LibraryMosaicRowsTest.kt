package com.gallerybridge.app.network

import org.junit.Assert.*
import org.junit.Test

class LibraryMosaicRowsTest {
    private fun photo(id: String) = LibraryListing.Entry(id, id, "image/jpeg", null)
    private fun folder(id: String) = LibraryListing.Entry(id, id, "vnd.android.document/directory", null)

    @Test fun rowsPreserveOrderAndKeepNonPhotosSeparate() {
        val entries = listOf(folder("dir"), photo("a"), photo("b"), photo("c"),
            LibraryListing.Entry("other", "Notes.txt", "text/plain", null), photo("d"))
        val rows = LibraryMosaicRows.plan(entries, 360f)
        assertEquals(entries, rows.flatMap { it.entries })
        assertEquals(2, rows.count { !it.photos })
        assertTrue(rows.filter { it.photos }.all { row -> row.entries.all { it.photo } })
        assertEquals(rows.size, rows.map { it.key }.distinct().size)
    }

    @Test fun mixedRatiosFillRowWithoutStretching() {
        val row = LibraryMosaicRows.Row(listOf(photo("a"), photo("b"), photo("c")))
        val fit = LibraryMosaicRows.fit(row, mapOf("a" to 0.5f, "b" to 2f, "c" to 1f), 360f)
        assertEquals(360f, fit.width, 0.01f)
        assertEquals(listOf(0.5f, 2f, 1f), fit.ratios)
        assertEquals(350f / 3.5f, fit.height, 0.01f)
    }

    @Test fun shortLastRowAndInvalidRatiosStayBounded() {
        val row = LibraryMosaicRows.Row(listOf(photo("a")), lastPhotoRow = true)
        val fit = LibraryMosaicRows.fit(row, mapOf("a" to Float.NaN), 360f)
        assertTrue(fit.width < 360f)
        assertTrue(fit.height <= 132f)
        assertTrue(fit.ratios.single().isFinite())
    }

    @Test fun ratioUpdatesDoNotChangeRowMembership() {
        val entries = (1..100).map { photo(it.toString()) }
        val rows = LibraryMosaicRows.plan(entries, 360f)
        val measured = entries.associate { it.id to 1.5f }
        rows.forEach { assertTrue(LibraryMosaicRows.fit(it, measured, 360f).width <= 360f) }
        assertEquals(entries, rows.flatMap { it.entries })
        assertEquals(rows, LibraryMosaicRows.plan(entries, 360f))
    }
}
