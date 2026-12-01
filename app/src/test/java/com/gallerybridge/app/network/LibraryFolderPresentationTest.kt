package com.gallerybridge.app.network

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class LibraryFolderPresentationTest {
    @Test fun knownNamesArePresentedWithoutChangingProviderIdentity() {
        val model = LibraryFolderPresentation.describe("♀️ Example")
        assertEquals("Example", model.title)
        assertEquals(LibraryFolderPresentation.Kind.MODEL, model.kind)
        val photos = LibraryFolderPresentation.describe("📷 Photo")
        assertEquals(LibraryFolderPresentation.Kind.PHOTOS, photos.kind)
        val gallery = LibraryFolderPresentation.describe("🍓 2026-01-31 — Sample")
        assertEquals("Sample", gallery.title)
        assertEquals(LocalDate.of(2026, 1, 31), gallery.date)
    }

    @Test fun invalidAndLegacyDatesRemainInTitle() {
        for (raw in listOf("19-07-05 — Sample", "2026-02-31 — Sample", "Без даты — Sample")) {
            val card = LibraryFolderPresentation.describe("🍓 " + raw)
            assertEquals(raw, card.title)
            assertNull(card.date)
        }
    }

    @Test fun arbitraryAndAmbiguousNamesStayOrdinaryFolders() {
        for (raw in listOf("Photos", "2026-01-31 — Sample", "📷 Backup", "♀", "🍓")) {
            val card = LibraryFolderPresentation.describe(raw)
            assertEquals(raw, card.title)
            assertEquals(LibraryFolderPresentation.Kind.FOLDER, card.kind)
        }
    }
}
