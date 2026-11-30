package com.gallerybridge.app.core

import org.junit.Assert.*
import org.junit.Test

class CatalogSourceIndexTest {
    private fun entry(url: String, source: String = "") =
        CatalogGallery(url, "Example", "Photo", "", 1, source = source)

    @Test fun exactHostsAreDerivedFromStoredUrlsNotSourceLabels() {
        val a = entry("https://EXAMPLE.com/a", "other")
        val b = entry("https://example.com/b")
        val c = entry("https://www.example.com/a")
        val d = entry("https://example.com.evil.test/a", "example.com")
        val entries = listOf(a, b, c, d)
        assertEquals(listOf(
            CatalogSourceIndex.Source("example.com", 2),
            CatalogSourceIndex.Source("example.com.evil.test", 1),
            CatalogSourceIndex.Source("www.example.com", 1)
        ), CatalogSourceIndex.sources(entries))
        assertEquals(listOf(a, b), entries.filter { CatalogSourceIndex.matches(it, "example.com") })
        assertEquals(entries, entries.filter { CatalogSourceIndex.matches(it, "") })
        assertEquals("other", a.source)
    }

    @Test fun invalidAddressesAndCredentialsAreNotSources() {
        val invalid = listOf("http://example.com/a", "content://provider/a",
            "https://user:pass@example.com/a", "not a url").map { entry(it) }
        assertTrue(CatalogSourceIndex.sources(invalid).isEmpty())
        assertTrue(invalid.none { CatalogSourceIndex.matches(it, "example.com") })
        assertTrue(invalid.all { CatalogSourceIndex.matches(it, "") })
    }
}
