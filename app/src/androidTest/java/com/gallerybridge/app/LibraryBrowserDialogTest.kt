package com.gallerybridge.app

import android.graphics.Bitmap
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.click
import androidx.compose.ui.geometry.Offset
import com.gallerybridge.app.network.LibraryListing
import com.gallerybridge.app.ui.LibraryBrowserDialog
import org.junit.Rule
import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryBrowserDialogTest {
    @get:Rule val compose = createComposeRule()

    @Test fun navigatesFromRootAndDistinguishesErrorFromEmpty() {
        compose.setContent {
            MaterialTheme {
                LibraryBrowserDialog("Models", onClose = {}, load = { id ->
                    when (id) {
                        null -> LibraryListing.snapshot(listOf(
                            LibraryListing.Entry("empty", "Пустая", "vnd.android.document/directory", null),
                            LibraryListing.Entry("error", "Недоступная", "vnd.android.document/directory", null)
                        ), false)
                        "empty" -> LibraryListing.snapshot(emptyList(), false)
                        else -> error("Unavailable")
                    }
                }, photoModel = { "" })
            }
        }
        compose.onNodeWithTag("library-entry:empty").performClick()
        compose.onNodeWithTag("library-empty").assertIsDisplayed()
        compose.onNodeWithTag("library-back").performClick()
        compose.onNodeWithTag("library-entry:error").performClick()
        compose.onNodeWithTag("library-error").assertIsDisplayed()
        compose.onNodeWithTag("library-empty").assertDoesNotExist()
    }

    @Test fun thumbnailsAreOptInAndOriginalCanBeOpenedAfterThumbnailFailure() {
        var thumbnailCalls = 0
        var opened = ""
        compose.setContent {
            MaterialTheme {
                LibraryBrowserDialog("Models", onClose = {}, load = {
                    LibraryListing.snapshot(listOf(
                        LibraryListing.Entry("photo", "Photo.jpg", "image/jpeg", null)
                    ), false)
                }, photoModel = { entry -> opened = entry.id; "" },
                    thumbnailModel = { thumbnailCalls++; error("Unavailable") })
            }
        }
        compose.onNodeWithTag("library-entry:photo").assertIsDisplayed()
        compose.runOnIdle { assertEquals(0, thumbnailCalls) }
        compose.onNodeWithTag("library-grid-toggle").performClick()
        compose.onNodeWithTag("library-thumbnail:photo").assertIsDisplayed()
        compose.runOnIdle { assertEquals(1, thumbnailCalls) }
        compose.onNodeWithTag("library-thumbnail:photo").performClick()
        compose.runOnIdle { assertEquals("photo", opened) }
    }

    @Test fun fullscreenMovesBetweenPhotosAndReturnsToFolder() {
        var opened = ""
        compose.setContent {
            MaterialTheme {
                LibraryBrowserDialog("Models", onClose = {}, load = {
                    LibraryListing.snapshot(listOf(
                        LibraryListing.Entry("folder", "Folder", "vnd.android.document/directory", null),
                        LibraryListing.Entry("a", "A.jpg", "image/jpeg", null),
                        LibraryListing.Entry("b", "B.jpg", "image/jpeg", null)
                    ), false)
                }, photoModel = { entry -> opened = entry.id; "" })
            }
        }
        compose.onNodeWithTag("library-entry:a").performClick()
        compose.onNodeWithText("1 / 2").assertIsDisplayed()
        compose.runOnIdle { assertEquals("a", opened) }
        compose.onNodeWithTag("library-photo-pager").performTouchInput { swipeLeft() }
        compose.onNodeWithText("2 / 2").assertIsDisplayed()
        compose.runOnIdle { assertEquals("b", opened) }
        compose.onNodeWithTag("library-photo-previous").performClick()
        compose.onNodeWithText("1 / 2").assertIsDisplayed()
        compose.onNodeWithTag("library-photo-close").performClick()
        compose.onNodeWithTag("library-entry:a").assertIsDisplayed()
    }

    @Test fun localSearchDoesNotReloadProviderAndKeepsEmptyDistinct() {
        var requests = 0
        compose.setContent {
            MaterialTheme {
                LibraryBrowserDialog("Models", onClose = {}, load = {
                    requests++
                    LibraryListing.snapshot(listOf(
                        LibraryListing.Entry("folder", "Folder", "vnd.android.document/directory", null),
                        LibraryListing.Entry("a", "Alpha.jpg", "image/jpeg", 12L),
                        LibraryListing.Entry("b", "Beta.jpg", "image/jpeg", 34L)
                    ), false)
                }, photoModel = { "" })
            }
        }
        compose.onNodeWithTag("library-full-path").assertDoesNotExist()
        compose.onNodeWithTag("library-sort-filter").performClick()
        compose.onNodeWithTag("library-details").performClick()
        compose.onNodeWithTag("library-full-path").assertIsDisplayed()
        compose.onNodeWithTag("library-sort-filter").performClick()
        compose.onNodeWithTag("library-details").performClick()
        compose.onNodeWithTag("library-search-toggle").performClick()
        compose.onNodeWithTag("library-search").performTextReplacement("alpha")
        compose.onNodeWithTag("library-entry:a").assertIsDisplayed()
        compose.onNodeWithTag("library-entry:b").assertDoesNotExist()
        compose.onNodeWithTag("library-search").performTextReplacement("missing")
        compose.onNodeWithTag("library-no-matches").assertIsDisplayed()
        compose.onNodeWithTag("library-empty").assertDoesNotExist()
        compose.runOnIdle { assertEquals(1, requests) }
    }

    @Test fun folderCardsUseNamesWithoutExtraProviderRequests() {
        var requests = 0
        compose.setContent {
            MaterialTheme {
                LibraryBrowserDialog("Models", onClose = {}, load = { id ->
                    requests++
                    LibraryListing.snapshot(if (id == null) listOf(
                        LibraryListing.Entry("model", "♀️ Example", "vnd.android.document/directory", null),
                        LibraryListing.Entry("gallery", "🍓 2026-01-31 — Sample", "vnd.android.document/directory", null)
                    ) else emptyList(), false)
                }, photoModel = { "" })
            }
        }
        compose.onNodeWithTag("library-entry:model").assertIsDisplayed()
        compose.onNodeWithText("Example").assertIsDisplayed()
        compose.onNodeWithText("Sample").assertIsDisplayed()
        compose.onNodeWithText("Фотогалерея · 2026-01-31").assertIsDisplayed()
        compose.runOnIdle { assertEquals(1, requests) }
        compose.onNodeWithTag("library-entry:gallery").performClick()
        compose.onNodeWithTag("library-empty").assertIsDisplayed()
        compose.runOnIdle { assertEquals(2, requests) }
        compose.onNodeWithTag("library-back").performClick()
        compose.onNodeWithTag("library-entry:gallery").assertIsDisplayed()
    }

    @Test fun mosaicKeepsFoldersAndOpensPhotosWithoutNewDirectoryRead() {
        var requests = 0
        var opened = ""
        compose.setContent {
            MaterialTheme {
                LibraryBrowserDialog("Models", onClose = {}, load = {
                    requests++
                    LibraryListing.snapshot(listOf(
                        LibraryListing.Entry("folder", "Folder", "vnd.android.document/directory", null),
                        LibraryListing.Entry("a", "A.jpg", "image/jpeg", null),
                        LibraryListing.Entry("b", "B.jpg", "image/jpeg", null)
                    ), false)
                }, photoModel = { entry -> opened = entry.id; "" },
                    thumbnailModel = { error("Unavailable") })
            }
        }
        compose.onNodeWithTag("library-grid-toggle").performClick()
        compose.onNodeWithTag("library-grid").assertIsDisplayed()
        compose.onNodeWithTag("library-entry:folder").assertIsDisplayed()
        compose.onNodeWithTag("library-thumbnail:a").assertIsDisplayed()
        compose.onNodeWithTag("library-thumbnail:b").assertIsDisplayed()
        compose.onNodeWithTag("library-thumbnail:b").performClick()
        compose.runOnIdle {
            assertEquals("b", opened)
            assertEquals(1, requests)
        }
        compose.onNodeWithTag("library-photo-close").performClick()
        compose.onNodeWithTag("library-grid").assertIsDisplayed()
    }
    @Test fun loadedThumbnailSurvivesViewerAndListUntilExplicitRefresh() {
        var requests = 0
        var thumbnails = 0
        compose.setContent {
            MaterialTheme {
                LibraryBrowserDialog("Models", onClose = {}, load = {
                    requests++
                    LibraryListing.snapshot(listOf(
                        LibraryListing.Entry("photo", "Photo.jpg", "image/jpeg", null)
                    ), false)
                }, photoModel = { "" }, title = "Mail WebDAV",
                    gridNotice = "Пояснение о трафике",
                    thumbnailModel = {
                        thumbnails++
                        Bitmap.createBitmap(32, 48, Bitmap.Config.ARGB_8888)
                    })
            }
        }
        compose.onNodeWithTag("library-grid-toggle").performClick()
        compose.waitUntil(5000) {
            compose.onAllNodesWithTag("library-thumbnail-ready:photo", useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("library-full-path").assertDoesNotExist()
        compose.onNodeWithText("Пояснение о трафике").assertDoesNotExist()
        compose.onNodeWithTag("library-thumbnail:photo").performClick()
        compose.onNodeWithTag("library-photo-close").performClick()
        compose.onNodeWithTag("library-thumbnail-ready:photo", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithTag("library-grid-toggle").performClick()
        compose.onNodeWithTag("library-entry:photo").assertIsDisplayed()
        compose.onNodeWithTag("library-grid-toggle").performClick()
        compose.onNodeWithTag("library-thumbnail-ready:photo", useUnmergedTree = true).assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(1, thumbnails)
            assertEquals(1, requests)
        }
        compose.onNodeWithTag("library-sort-filter").performClick()
        compose.onNodeWithTag("library-refresh").performClick()
        compose.waitUntil(5000) {
            compose.onAllNodesWithTag("library-thumbnail-ready:photo", useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        compose.runOnIdle {
            assertEquals(2, thumbnails)
            assertEquals(2, requests)
        }
    }

    @Test fun sharedViewerKeepsLibraryReadOnlyAndRetriesActivePhoto() {
        var attempts = 0
        compose.setContent {
            MaterialTheme {
                LibraryBrowserDialog("Models", onClose = {}, load = {
                    LibraryListing.snapshot(listOf(
                        LibraryListing.Entry("photo", "Photo.jpg", "image/jpeg", null),
                        LibraryListing.Entry("next", "Z.jpg", "image/jpeg", null)
                    ), false)
                }, photoModel = {
                    attempts++
                    error("Unavailable")
                })
            }
        }
        compose.onNodeWithTag("library-entry:photo").performClick()
        compose.onNodeWithTag("library-photo-controls-top").assertIsDisplayed()
        compose.onNodeWithTag("fullscreen-photo-selection").assertDoesNotExist()
        compose.onNodeWithTag("library-photo-retry").assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(2, attempts) }
        compose.onNodeWithTag("library-photo-pager").performTouchInput {
            click(Offset(30f, 160f))
        }
        compose.waitUntil(5000) {
            compose.onAllNodesWithTag("library-photo-controls-top").fetchSemanticsNodes().isEmpty()
        }
        compose.onNodeWithTag("library-photo-pager").performTouchInput {
            click(Offset(30f, 160f))
        }
        compose.waitUntil(5000) {
            compose.onAllNodesWithTag("library-photo-controls-top").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("library-photo-close").performClick()
        compose.onNodeWithTag("library-entry:photo").assertIsDisplayed()
    }

}
