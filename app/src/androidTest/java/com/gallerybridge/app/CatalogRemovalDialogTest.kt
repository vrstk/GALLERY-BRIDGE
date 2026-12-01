package com.gallerybridge.app

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.assertIsDisplayed
import com.gallerybridge.app.core.CatalogRemoval
import com.gallerybridge.app.ui.CatalogRemovalDialog
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class CatalogRemovalDialogTest {
    @get:Rule val compose = createComposeRule()

    @Test fun removalRequiresSecondConfirmationAndSendsOnlySelectedUrls() {
        val a = "https://example.com/a"
        val b = "https://example.com/b"
        var removed = emptyList<String>()
        compose.setContent {
            MaterialTheme {
                CatalogRemovalDialog(
                    listOf(CatalogRemoval.Row("a", "A", listOf(a)),
                        CatalogRemoval.Row("b", "B", listOf(b))),
                    false, onDismiss = {}, onRemove = { removed = it; true })
            }
        }
        compose.onNodeWithTag("catalog-remove:a").performClick()
        compose.onNodeWithTag("catalog-remove-confirm").performClick()
        compose.onNodeWithText("Убрать записи из каталога?").assertIsDisplayed()
        compose.runOnIdle { assertEquals(emptyList<String>(), removed) }
        compose.onNodeWithTag("catalog-remove-confirm").performClick()
        compose.runOnIdle { assertEquals(listOf(a), removed) }
    }
}
