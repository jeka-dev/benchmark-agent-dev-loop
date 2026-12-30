package com.example.bookmarks

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BookmarksScreenTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val launcherIntent =
        Intent(ApplicationProvider.getApplicationContext<Context>(), MainActivity::class.java)

    @Test
    fun savedBookmarkIsInTheList() {
        // Unique, as the bookmarks of the former runs may still be there
        val title = "Site ${System.nanoTime()}"
        val address = "https://example.com/${System.nanoTime()}"
        ActivityScenario.launch<MainActivity>(launcherIntent).use {
            compose.onNodeWithContentDescription("Title").performTextInput(title)
            compose.onNodeWithContentDescription("Address").performTextInput(address)
            compose.onNodeWithText("Save").performClick()

            // Both are also the texts of the fields, until these are emptied
            val delete = compose.onNodeWithContentDescription("Delete $title")
            compose.waitUntil(5_000) { delete.isDisplayed() }
            compose.onNodeWithText(title).assertIsDisplayed()
            compose.onNodeWithText(address).assertIsDisplayed()

            delete.performClick()
            compose.waitUntil(5_000) { compose.onAllNodes(hasText(title)).fetchSemanticsNodes().isEmpty() }
        }
    }

    @Test
    fun invalidBookmarkIsReported() {
        ActivityScenario.launch<MainActivity>(launcherIntent).use {
            compose.onNodeWithContentDescription("Title").performTextInput("My site")
            compose.onNodeWithContentDescription("Address").performTextInput("example.com")
            compose.onNodeWithText("Invalid bookmark").assertDoesNotExist()
            compose.onNodeWithText("Save").performClick()

            compose.onNodeWithText("Invalid bookmark").assertIsDisplayed()
            compose.onNodeWithContentDescription("Title").assertTextContains("My site")
            compose.onNodeWithContentDescription("Address").assertTextContains("example.com")
        }
    }

    @Test
    fun sharedTextFillsTheFields() {
        val intent = Intent(launcherIntent)
            .setAction(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_SUBJECT, "Shared site")
            .putExtra(Intent.EXTRA_TEXT, "Have a look at https://example.com/shared and https://example.com/other")
        ActivityScenario.launch<MainActivity>(intent).use {
            compose.onNodeWithContentDescription("Title").assertTextContains("Shared site")
            compose.onNodeWithContentDescription("Address").assertTextContains("https://example.com/shared")
            compose.onNodeWithContentDescription("Delete Shared site").assertDoesNotExist()
        }
    }

    @Test
    fun linkFillsTheFields() {
        val link = Uri.parse("bookmarks://add?title=Linked%20site%20%26%20co&url=https%3A%2F%2Fexample.com%2F%3Fa%3D1%26b%3D2")
        val context = ApplicationProvider.getApplicationContext<Context>()
        val intent = Intent(Intent.ACTION_VIEW, link).addCategory(Intent.CATEGORY_BROWSABLE).setPackage(context.packageName)
        // As Android does for the other applications: null if the link is not declared in the manifest
        intent.component = intent.resolveActivity(context.packageManager)
        ActivityScenario.launch<MainActivity>(intent).use {
            compose.onNodeWithContentDescription("Title").assertTextContains("Linked site & co")
            compose.onNodeWithContentDescription("Address").assertTextContains("https://example.com/?a=1&b=2")
            compose.onNodeWithContentDescription("Delete Linked site & co").assertDoesNotExist()
        }
    }

    @Test
    fun searchFiltersTheList() {
        val one = "One ${System.nanoTime()}"
        val two = "Two ${System.nanoTime()}"
        ActivityScenario.launch<MainActivity>(launcherIntent).use {
            save(one)
            save(two)

            compose.onNodeWithContentDescription("Search").performTextInput(one.uppercase())
            compose.onNodeWithContentDescription("Delete $two").assertDoesNotExist()
            compose.onNodeWithContentDescription("Delete $one").assertIsDisplayed()

            compose.onNodeWithContentDescription("Search").performTextClearance()
            compose.onNodeWithContentDescription("Delete $two").assertIsDisplayed()

            delete(one)
            delete(two)
        }
    }

    @Test
    fun favoritesComeFirst() {
        val older = "Older ${System.nanoTime()}"
        val newer = "Newer ${System.nanoTime()}"
        ActivityScenario.launch<MainActivity>(launcherIntent).use {
            save(older)
            save(newer)
            assertTrue(top(newer) < top(older))

            compose.onNodeWithContentDescription("Favorite $older").performClick()
            waitFor("Unfavorite $older")
            assertTrue(top(older) < top(newer))

            compose.onNodeWithContentDescription("Unfavorite $older").performClick()
            waitFor("Favorite $older")
            assertTrue(top(newer) < top(older))

            delete(older)
            delete(newer)
        }
    }

    private fun save(title: String) {
        compose.onNodeWithContentDescription("Title").performTextInput(title)
        compose.onNodeWithContentDescription("Address").performTextInput("https://example.com/${System.nanoTime()}")
        compose.onNodeWithText("Save").performClick()
        waitFor("Delete $title")
    }

    private fun delete(title: String) {
        compose.onNodeWithContentDescription("Delete $title").performClick()
        compose.waitUntil(5_000) { compose.onAllNodes(hasText(title)).fetchSemanticsNodes().isEmpty() }
    }

    private fun waitFor(description: String) =
        compose.waitUntil(5_000) { compose.onNodeWithContentDescription(description).isDisplayed() }

    private fun top(title: String) = compose.onNodeWithText(title).fetchSemanticsNode().boundsInRoot.top
}
