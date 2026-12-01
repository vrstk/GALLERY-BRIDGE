package com.gallerybridge.app.network

import org.junit.Assert.*
import org.junit.Test

class LibraryViewTest {
    private val source = LibraryListing.snapshot(listOf(
        LibraryListing.Entry("dir", "Folder", "vnd.android.document/directory", null),
        LibraryListing.Entry("a", "Alpha 01.jpg", "image/jpeg", 20),
        LibraryListing.Entry("b", "Beta 02.jpg", "image/jpeg", 10),
        LibraryListing.Entry("c", "Alpha 03.jpg", "image/jpeg", null),
        LibraryListing.Entry("other", "Notes.txt", "text/plain", 5)
    ), true)

    @Test fun searchFiltersOnlySnapshotAndKeepsIncompleteFlag() {
        val view = LibraryListing.view(source, "ALPHA 03", LibraryListing.Filter.PHOTOS,
            LibraryListing.Sort.NAME_ASC)
        assertEquals(listOf("c"), view.entries.map { it.id })
        assertTrue(view.incomplete)
        assertEquals(5, source.entries.size)
    }

    @Test fun sizeSortKeepsFoldersFirstAndUnknownSizesLast() {
        val ascending = LibraryListing.view(source, "", LibraryListing.Filter.ALL,
            LibraryListing.Sort.SIZE_ASC)
        val descending = LibraryListing.view(source, "", LibraryListing.Filter.ALL,
            LibraryListing.Sort.SIZE_DESC)
        assertEquals(listOf("dir", "other", "b", "a", "c"), ascending.entries.map { it.id })
        assertEquals(listOf("dir", "a", "b", "other", "c"), descending.entries.map { it.id })
    }

    @Test fun folderFilterAndMissingQueryDoNotChangeSource() {
        assertEquals(listOf("dir"), LibraryListing.view(source, "", LibraryListing.Filter.FOLDERS,
            LibraryListing.Sort.NAME_DESC).entries.map { it.id })
        assertTrue(LibraryListing.view(source, "missing", LibraryListing.Filter.ALL,
            LibraryListing.Sort.NAME_ASC).entries.isEmpty())
        assertFalse(source.empty)
    }
}
