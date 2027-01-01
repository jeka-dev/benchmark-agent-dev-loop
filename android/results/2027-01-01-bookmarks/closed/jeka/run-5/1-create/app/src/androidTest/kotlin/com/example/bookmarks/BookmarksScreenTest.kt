package com.example.bookmarks

import android.content.Intent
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
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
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
            compose.onNodeWithContentDescription("Title").performTextInput(title)
            compose.onNodeWithContentDescription("Address").performTextInput(address)
            compose.onNodeWithText("Save").performClick()

            // Only there once the bookmark is in the list: until then, the texts could be those of the fields.
            val deleteButton = hasContentDescription("Delete $title")
            compose.waitUntilExactlyOneExists(deleteButton, TIMEOUT)
            compose.onNodeWithText(title).assertIsDisplayed()
            compose.onNodeWithText(address).assertIsDisplayed()

            // Leaves the device as it was.
            compose.onNode(deleteButton).performClick()
            compose.waitUntilDoesNotExist(hasText(title), TIMEOUT)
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

    private fun intent(action: String) =
        Intent(InstrumentationRegistry.getInstrumentation().targetContext, MainActivity::class.java).setAction(action)

    private companion object {
        const val TIMEOUT = 5_000L
    }
}
