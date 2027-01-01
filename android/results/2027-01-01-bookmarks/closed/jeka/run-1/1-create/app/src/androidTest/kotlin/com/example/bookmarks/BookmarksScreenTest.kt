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

    @Test
    fun savedBookmarkIsInTheList() {
        // Unique, as the bookmarks of the device are kept from a run to the next
        val title = "Site ${System.nanoTime()}"
        val address = "https://example.com/${System.nanoTime()}"
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithContentDescription("Title").performTextInput("  $title ")
            compose.onNodeWithContentDescription("Address").performTextInput(" $address ")
            compose.onNodeWithText("Save").performClick()

            compose.waitUntilAtLeastOneExists(hasContentDescription("Delete $title"), TIMEOUT)
            compose.onNodeWithText(title).assertIsDisplayed()
            compose.onNodeWithText(address).assertIsDisplayed()
            compose.onNodeWithContentDescription("Title").assertTextContains("")
            compose.onNodeWithContentDescription("Address").assertTextContains("")

            compose.onNodeWithContentDescription("Delete $title").performClick()
            compose.waitUntilDoesNotExist(hasText(title), TIMEOUT)
        }
    }

    @Test
    fun wrongAddressShowsInvalidBookmark() {
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithText("Invalid bookmark").assertDoesNotExist()
            compose.onNodeWithContentDescription("Title").performTextInput("My site")
            compose.onNodeWithContentDescription("Address").performTextInput("example.com")
            compose.onNodeWithText("Save").performClick()

            compose.onNodeWithText("Invalid bookmark").assertIsDisplayed()
            compose.onNodeWithContentDescription("Title").assertTextContains("My site")
            compose.onNodeWithContentDescription("Address").assertTextContains("example.com")
            compose.onNodeWithContentDescription("Delete My site").assertDoesNotExist()
        }
    }

    @Test
    fun sharedTextFillsTheFields() {
        // No explicit class: the intent filter of the manifest is tested too
        val share = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .setPackage(InstrumentationRegistry.getInstrumentation().targetContext.packageName)
            .putExtra(Intent.EXTRA_SUBJECT, "Shared page")
            .putExtra(Intent.EXTRA_TEXT, "Look at https://example.com/shared and http://example.com/other")
        ActivityScenario.launch<MainActivity>(share).use {
            compose.onNodeWithContentDescription("Title").assertTextContains("Shared page")
            compose.onNodeWithContentDescription("Address").assertTextContains("https://example.com/shared")
            compose.onNodeWithContentDescription("Delete Shared page").assertDoesNotExist()
        }
    }

    private companion object {
        const val TIMEOUT = 5_000L
    }
}
