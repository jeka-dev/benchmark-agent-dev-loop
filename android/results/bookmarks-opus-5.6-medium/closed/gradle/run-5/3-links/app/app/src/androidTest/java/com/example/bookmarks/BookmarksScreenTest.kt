package com.example.bookmarks

import android.content.Intent
import android.net.Uri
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
import androidx.compose.ui.test.performTextReplacement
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
    fun deleteSavedBookmarks() {
        application.repository.bookmarks.value
            .filter { it.title.startsWith(title) }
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

    @Test
    fun fillsTheFieldsWithALink() {
        val linkTitle = "$title é & more"
        val linkAddress = "$address?a=1&b=2#c"
        val link = "bookmarks://add?title=${Uri.encode(linkTitle)}&url=${Uri.encode(linkAddress)}"
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(link))
            .addCategory(Intent.CATEGORY_BROWSABLE)
            .setPackage(application.packageName)
        // Null when the application does not open the link.
        val target = intent.resolveActivity(application.packageManager)
        assertEquals(MainActivity::class.java.name, target?.className)

        ActivityScenario.launch<MainActivity>(intent.setComponent(target)).use {
            assertField("Title", linkTitle)
            assertField("Address", linkAddress)
            assertTrue(!isInTheList(linkTitle))
        }
    }

    @Test
    fun searchesTheBookmarks() {
        ActivityScenario.launch(MainActivity::class.java).use {
            save("$title one", "$address/first")
            save("$title two", "$address/second")

            compose.onNodeWithContentDescription("Search").performTextInput("$title ONE".uppercase())
            compose.onNodeWithText("$title one").assertIsDisplayed()
            compose.onNodeWithText("$title two").assertDoesNotExist()

            compose.onNodeWithContentDescription("Search")
                .performTextReplacement("$address/SECOND".uppercase())
            compose.onNodeWithText("$title one").assertDoesNotExist()
            compose.onNodeWithText("$title two").assertIsDisplayed()

            compose.onNodeWithContentDescription("Search").performTextReplacement(" ")
            compose.onNodeWithText("$title one").assertIsDisplayed()
            compose.onNodeWithText("$title two").assertIsDisplayed()
        }
    }

    @Test
    fun putsTheFavoritesFirst() {
        ActivityScenario.launch(MainActivity::class.java).use {
            val older = "$title older"
            val newer = "$title newer"
            save(older, "$address/older")
            save(newer, "$address/newer")
            assertTrue(top(newer) < top(older))

            compose.onNodeWithContentDescription("Favorite $older").performClick()
            compose.waitUntil(5_000) { isDescribed("Unfavorite $older") }
            assertTrue(top(older) < top(newer))

            compose.onNodeWithContentDescription("Unfavorite $older").performClick()
            compose.waitUntil(5_000) { isDescribed("Favorite $older") }
            assertTrue(top(newer) < top(older))
        }
    }

    private fun save(title: String, address: String) {
        compose.onNodeWithContentDescription("Title").performTextInput(title)
        compose.onNodeWithContentDescription("Address").performTextInput(address)
        compose.onNodeWithText("Save").performClick()
        compose.waitUntil(5_000) { isInTheList(title) }
    }

    private fun top(text: String): Float =
        compose.onNodeWithText(text).fetchSemanticsNode().boundsInRoot.top

    private fun isInTheList(title: String): Boolean = isDescribed("Delete $title")

    private fun isDescribed(description: String): Boolean =
        compose.onAllNodesWithContentDescription(description).fetchSemanticsNodes().isNotEmpty()

    private fun assertField(name: String, value: String) {
        compose.onNodeWithContentDescription(name).assert(
            SemanticsMatcher("contains exactly '$value'") {
                it.config.getOrNull(SemanticsProperties.EditableText)?.text == value
            },
        )
    }
}
