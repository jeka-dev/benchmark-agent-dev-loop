package com.example.bookmarks

import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class BookmarksScreenTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val launcherIntent = intent(Intent.ACTION_MAIN)

    // Unique, as the bookmarks of the device are kept from a run to the next.
    private val title = "Test ${System.nanoTime()}"
    private val address = "https://example.com/${System.nanoTime()}"

    @Test
    fun savedBookmarkIsInTheList() {
        ActivityScenario.launch<MainActivity>(launcherIntent).use {
            save(title, address)
            compose.onNodeWithText(title).assertIsDisplayed()
            compose.onNodeWithText(address).assertIsDisplayed()

            // Leaves the device as it was.
            delete(title)
        }
    }

    @Test
    fun invalidBookmarkIsReported() {
        ActivityScenario.launch<MainActivity>(launcherIntent).use {
            compose.onNodeWithText("Invalid bookmark").assertDoesNotExist()
            compose.onNodeWithContentDescription("Title").performTextInput(title)
            compose.onNodeWithContentDescription("Address").performTextInput("example.com")
            compose.onNodeWithText("Save").performClick()

            compose.onNodeWithText("Invalid bookmark").assertIsDisplayed()
            compose.onNodeWithContentDescription("Title").assertTextContains(title)
            compose.onNodeWithContentDescription("Address").assertTextContains("example.com")
            compose.onNodeWithContentDescription("Delete $title").assertDoesNotExist()
        }
    }

    @Test
    fun sharedTextFillsTheFields() {
        val shared = intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_SUBJECT, title)
            .putExtra(Intent.EXTRA_TEXT, "Look at $address, it is great")
        ActivityScenario.launch<MainActivity>(shared).use {
            compose.onNodeWithContentDescription("Title").assertTextContains(title)
            compose.onNodeWithContentDescription("Address").assertTextContains(address)
            compose.onNodeWithContentDescription("Delete $title").assertDoesNotExist()
        }
    }

    @Test
    fun linkFillsTheFields() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val uri = Uri.parse("bookmarks://add?title=${Uri.encode("$title & more")}&url=${Uri.encode("$address?a=1&b=2")}")
        // As a browser does: the system finds the activity from the link.
        val link = Intent(Intent.ACTION_VIEW, uri).addCategory(Intent.CATEGORY_BROWSABLE).setPackage(context.packageName)
        link.component = link.resolveActivity(context.packageManager)
        ActivityScenario.launch<MainActivity>(link).use {
            compose.onNodeWithContentDescription("Title").assertTextContains("$title & more")
            compose.onNodeWithContentDescription("Address").assertTextContains("$address?a=1&b=2")
            compose.onNodeWithContentDescription("Delete $title & more").assertDoesNotExist()
        }
    }

    @Test
    fun searchFiltersTheList() {
        ActivityScenario.launch<MainActivity>(launcherIntent).use {
            save("$title one", "$address/first")
            save("$title two", "$address/second")

            compose.onNodeWithContentDescription("Search").performTextInput("$title ONE".uppercase())
            compose.onNodeWithText("$title one").assertIsDisplayed()
            compose.onNodeWithText("$title two").assertDoesNotExist()

            compose.onNodeWithContentDescription("Search").performTextReplacement("$address/SECOND")
            compose.onNodeWithText("$title two").assertIsDisplayed()
            compose.onNodeWithText("$title one").assertDoesNotExist()

            // Both again, whatever the other bookmarks of the device.
            compose.onNodeWithContentDescription("Search").performTextReplacement(title)
            delete("$title one")
            delete("$title two")
        }
    }

    @Test
    fun favoriteComesFirst() {
        ActivityScenario.launch<MainActivity>(launcherIntent).use {
            save("$title old", "$address/old")
            save("$title new", "$address/new")
            // Only these two, whatever the other bookmarks of the device.
            compose.onNodeWithContentDescription("Search").performTextInput(title)
            assertAbove("$title new", "$title old")

            click("Favorite $title old")
            compose.waitUntilExactlyOneExists(hasContentDescription("Unfavorite $title old"), TIMEOUT)
            assertAbove("$title old", "$title new")

            click("Unfavorite $title old")
            compose.waitUntilExactlyOneExists(hasContentDescription("Favorite $title old"), TIMEOUT)
            assertAbove("$title new", "$title old")

            delete("$title old")
            delete("$title new")
        }
    }

    private fun save(title: String, address: String) {
        compose.onNodeWithContentDescription("Title").performTextInput(title)
        compose.onNodeWithContentDescription("Address").performTextInput(address)
        compose.onNodeWithText("Save").performClick()
        // Only there once the bookmark is in the list: until then, the texts could be those of the fields.
        compose.waitUntilExactlyOneExists(hasContentDescription("Delete $title"), TIMEOUT)
    }

    private fun delete(title: String) {
        click("Delete $title")
        compose.waitUntilDoesNotExist(hasText(title), TIMEOUT)
    }

    private fun click(description: String) {
        compose.onNodeWithContentDescription(description).performClick()
    }

    private fun assertAbove(first: String, second: String) {
        val (top, bottom) = listOf(first, second).map { compose.onNodeWithText(it).fetchSemanticsNode().positionInRoot.y }
        assertTrue("$first is not above $second", top < bottom)
    }

    private fun intent(action: String) =
        Intent(InstrumentationRegistry.getInstrumentation().targetContext, MainActivity::class.java).setAction(action)

    private companion object {
        const val TIMEOUT = 5_000L
    }
}
