package com.gallerybridge.app

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertDoesNotExist
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.gallerybridge.app.network.LibraryListing
import com.gallerybridge.app.ui.LibraryBrowserDialog
import org.junit.Rule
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
        compose.onNodeWithText("Назад").performClick()
        compose.onNodeWithTag("library-entry:error").performClick()
        compose.onNodeWithTag("library-error").assertIsDisplayed()
        compose.onNodeWithTag("library-empty").assertDoesNotExist()
    }
}
