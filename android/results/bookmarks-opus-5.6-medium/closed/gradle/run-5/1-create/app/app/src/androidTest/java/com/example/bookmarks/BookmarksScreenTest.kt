package com.example.bookmarks

import android.content.Intent
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.util.UUID
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BookmarksScreenTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val application = ApplicationProvider.getApplicationContext<BookmarksApplication>()

    // Unique, so that the tests do not depend on the bookmarks already on the device.
    private val title = "Example ${UUID.randomUUID()}"
    private val address = "https://example.com/${UUID.randomUUID()}"

    @After
    fun deleteSavedBookmark() {
        application.repository.bookmarks.value
            .filter { it.title == title }
            .forEach { application.repository.delete(it.id) }
    }

    @Test
    fun savesABookmarkAndShowsItInTheList() {
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithContentDescription("Title").performTextInput("  $title ")
            compose.onNodeWithContentDescription("Address").performTextInput(" $address ")
            compose.onNodeWithText("Save").performClick()

            compose.waitUntil(5_000) { isInTheList(title) }
            compose.onNodeWithText(title).assertIsDisplayed()
            compose.onNodeWithText(address).assertIsDisplayed()
            assertField("Title", "")
            assertField("Address", "")
        }
    }

    @Test
    fun showsThatABookmarkIsInvalid() {
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithText("Invalid bookmark").assertDoesNotExist()
            compose.onNodeWithContentDescription("Title").performTextInput(title)
            compose.onNodeWithContentDescription("Address").performTextInput("example.com")
            compose.onNodeWithText("Save").performClick()

            compose.onNodeWithText("Invalid bookmark").assertIsDisplayed()
            assertField("Title", title)
            assertField("Address", "example.com")
            assertTrue(!isInTheList(title))
        }
    }

    @Test
    fun fillsTheFieldsWithASharedText() {
        val intent = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .setPackage(application.packageName)
            .putExtra(Intent.EXTRA_SUBJECT, title)
            .putExtra(Intent.EXTRA_TEXT, "Look at $address and https://example.org")
        // Null when the application does not propose itself for a shared text.
        val target = intent.resolveActivity(application.packageManager)
        assertEquals(MainActivity::class.java.name, target?.className)

        ActivityScenario.launch<MainActivity>(intent.setComponent(target)).use {
            assertField("Title", title)
            assertField("Address", address)
            assertTrue(!isInTheList(title))
        }
    }

    private fun isInTheList(title: String): Boolean =
        compose.onAllNodesWithContentDescription("Delete $title")
            .fetchSemanticsNodes().isNotEmpty()

    private fun assertField(name: String, value: String) {
        compose.onNodeWithContentDescription(name).assert(
            SemanticsMatcher("contains exactly '$value'") {
                it.config.getOrNull(SemanticsProperties.EditableText)?.text == value
            },
        )
    }
}
