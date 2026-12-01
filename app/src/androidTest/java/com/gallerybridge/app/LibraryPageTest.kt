package com.gallerybridge.app

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.gallerybridge.app.ui.LibraryStorageChooser
import com.gallerybridge.app.ui.LibraryBrowserDialog
import com.gallerybridge.app.network.LibraryListing
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class LibraryPageTest {
    @get:Rule val compose = createComposeRule()

    @Test fun chooserKeepsSourcesSeparateAndAllowsSetup() {
        var action = ""
        compose.setContent {
            MaterialTheme {
                LibraryStorageChooser(false, false, "", true, "Models",
                    onAndroid = { action = "android" }, onMail = { action = "mail" },
                    onFolderSettings = { action = "android-settings" }, onMailSettings = {})
            }
        }
        compose.onNodeWithTag("library-source-android-open").assertIsNotEnabled()
        compose.onNodeWithTag("library-source-android-settings").performClick()
        compose.runOnIdle { assertEquals("android-settings", action) }
        compose.onNodeWithTag("library-source-mail-open").performClick()
        compose.runOnIdle { assertEquals("mail", action) }
    }

    @Test fun embeddedBrowserNavigatesUpAndReturnsToChooser() {
        var closed = 0
        compose.setContent {
            MaterialTheme {
                LibraryBrowserDialog("Models", onClose = { closed++ }, load = { id ->
                    LibraryListing.snapshot(if (id == null) listOf(
                        LibraryListing.Entry("folder", "Folder", "vnd.android.document/directory", null)
                    ) else emptyList(), false)
                }, photoModel = { "" }, embedded = true)
            }
        }
        compose.onNodeWithTag("library-entry:folder").performClick()
        compose.onNodeWithTag("library-empty").assertIsDisplayed()
        compose.onNodeWithText("Назад").performClick()
        compose.onNodeWithTag("library-entry:folder").assertIsDisplayed()
        compose.runOnIdle { assertEquals(0, closed) }
        compose.onNodeWithTag("library-close").performClick()
        compose.runOnIdle { assertEquals(1, closed) }
    }
}
