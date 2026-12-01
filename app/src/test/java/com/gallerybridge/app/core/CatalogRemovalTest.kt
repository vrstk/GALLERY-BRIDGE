package com.gallerybridge.app.core

import org.junit.Assert.*
import org.junit.Test

class CatalogRemovalTest {
    private val a = CatalogGallery("https://example.com/a", "Example", "A", "", 3)
    private val b = CatalogGallery("https://example.com/b", " example ", "B", "", 2)
    private val c = CatalogGallery("https://example.org/c", "Other", "C", "", 1)

    @Test fun gallerySelectionContainsOnlyVisibleRecords() {
        val all = listOf(a, b, c)
        val rows = CatalogRemoval.rows(all, listOf(a), false)
        val urls = CatalogRemoval.selectedUrls(rows, setOf(a.url))
        assertEquals(listOf(a.url), urls)
        assertEquals(listOf(b, c), CatalogRemoval.remaining(all, urls))
        assertEquals(all, CatalogRemoval.remaining(all, emptyList()))
    }

    @Test fun modelSelectionExplicitlyIncludesHiddenPublicationsWithoutOtherModels() {
        val all = listOf(a, b, c)
        val rows = CatalogRemoval.rows(all, listOf(a), true)
        assertEquals(1, rows.size)
        assertEquals(2, rows.single().urls.size)
        val urls = CatalogRemoval.selectedUrls(rows, setOf("example"))
        assertEquals(listOf(a.url, b.url), urls)
        assertEquals(listOf(c), CatalogRemoval.remaining(all, urls))
    }

    @Test fun confirmedUrlsDoNotExpandToNewPublications() {
        val newEntry = a.copy(url = "https://example.com/new")
        val urls = CatalogRemoval.selectedUrls(CatalogRemoval.rows(listOf(a, b), listOf(a), true),
            setOf("example"))
        assertEquals(listOf(newEntry, c), CatalogRemoval.remaining(listOf(a, b, newEntry, c), urls))
        assertEquals(listOf(c), CatalogRemoval.remaining(listOf(a, b, c),
            listOf(a.url + "/", b.url, "http://example.org/c")))
    }
}
