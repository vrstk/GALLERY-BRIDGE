package com.gallerybridge.app.network

import org.junit.Assert.*
import org.junit.Test

class LibraryListingTest {
    private fun entry(id: String, mime: String = "image/jpeg") =
        LibraryListing.Entry(id, id, mime, null)

    @Test fun emptyIsDistinctFromIncomplete() {
        assertTrue(LibraryListing.snapshot(emptyList(), false).empty)
        val loading = LibraryListing.snapshot(emptyList(), true)
        assertFalse(loading.empty)
        assertTrue(loading.incomplete)
    }

    @Test fun foldersFirstAndPagesDoNotOverlap() {
        val rows = (1..205).map { entry("photo-$it") } +
            entry("folder", "vnd.android.document/directory")
        val result = LibraryListing.snapshot(rows, false)
        assertEquals(3, result.pages)
        assertTrue(result.page(0).first().folder)
        assertEquals(206, (0 until result.pages).flatMap(result::page).map { it.id }.distinct().size)
        assertEquals(6, result.page(2).size)
    }

    @Test fun limitIsReportedRatherThanClaimingCompleteListing() {
        val rows = (0..LibraryListing.LIMIT).map { entry("id-$it") }
        val result = LibraryListing.snapshot(rows, false)
        assertTrue(result.incomplete)
        assertEquals(LibraryListing.LIMIT, result.entries.size)
    }

    @Test(expected = IllegalArgumentException::class)
    fun duplicateIdsAreRejected() {
        LibraryListing.snapshot(listOf(entry("same"), entry("same")), false)
    }
}
