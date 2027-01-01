package com.example.bookmarks

import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.net.Uri
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.getUnclippedBoundsInRoot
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

    @Test
    fun searchShowsOnlyTheMatchingBookmarks() {
        val id = System.nanoTime()
        ActivityScenario.launch(MainActivity::class.java).use {
            save("Alpha $id", "https://example.com/$id/first")
            save("Beta $id", "https://example.com/$id/second")

            compose.onNodeWithContentDescription("Search").performTextInput("ALPHA $id")
            compose.waitUntilDoesNotExist(hasText("Beta $id"), TIMEOUT)
            compose.onNodeWithText("Alpha $id").assertIsDisplayed()

            compose.onNodeWithContentDescription("Search").performTextReplacement("$id/SECOND")
            compose.waitUntilAtLeastOneExists(hasText("Beta $id"), TIMEOUT)
            compose.onNodeWithText("Alpha $id").assertDoesNotExist()

            compose.onNodeWithContentDescription("Search").performTextReplacement("$id")
            delete("Alpha $id")
            delete("Beta $id")
        }
    }

    @Test
    fun favoriteComesFirst() {
        val id = System.nanoTime()
        ActivityScenario.launch(MainActivity::class.java).use {
            // The other bookmarks of the device are left out
            compose.onNodeWithContentDescription("Search").performTextInput("$id")
            save("Old $id", "https://example.com/$id/old")
            save("New $id", "https://example.com/$id/new")
            assertTrue(top("New $id") < top("Old $id"))

            compose.onNodeWithContentDescription("Favorite Old $id").performClick()
            compose.waitUntilAtLeastOneExists(hasContentDescription("Unfavorite Old $id"), TIMEOUT)
            assertTrue(top("Old $id") < top("New $id"))

            compose.onNodeWithContentDescription("Unfavorite Old $id").performClick()
            compose.waitUntilAtLeastOneExists(hasContentDescription("Favorite Old $id"), TIMEOUT)
            assertTrue(top("New $id") < top("Old $id"))

            delete("Old $id")
            delete("New $id")
        }
    }

    @Test
    fun linkFillsTheFields() {
        val link = "bookmarks://add?title=Caf%C3%A9%20%26%20th%C3%A9&url=https%3A%2F%2Fexample.com%2Flink%3Fa%3D1%26b%3D2"
        val open = Intent(Intent.ACTION_VIEW, Uri.parse(link))
            .addCategory(Intent.CATEGORY_BROWSABLE)
            .setPackage(InstrumentationRegistry.getInstrumentation().targetContext.packageName)
        ActivityScenario.launch<MainActivity>(open).use {
            compose.onNodeWithContentDescription("Title").assertTextContains("Café & thé")
            compose.onNodeWithContentDescription("Address").assertTextContains("https://example.com/link?a=1&b=2")
            compose.onNodeWithContentDescription("Delete Café & thé").assertDoesNotExist()
        }
    }

    @Test
    fun rotationKeepsTheFieldsAndTheSearch() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            compose.onNodeWithContentDescription("Title").performTextInput("Half a ti")
            compose.onNodeWithContentDescription("Address").performTextInput("https://exam")
            compose.onNodeWithContentDescription("Search").performTextInput("some")
            var before: MainActivity? = null
            scenario.onActivity {
                before = it
                it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            }
            compose.waitUntil(TIMEOUT) {
                var rotated = false
                scenario.onActivity {
                    rotated = it !== before &&
                        it.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
                }
                rotated
            }

            compose.onNodeWithContentDescription("Title").assertTextContains("Half a ti")
            compose.onNodeWithContentDescription("Address").assertTextContains("https://exam")
            compose.onNodeWithContentDescription("Search").assertTextContains("some")
        }
    }

    @Test
    fun textSharedWhileTheApplicationIsOpenFillsTheFields() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithContentDescription("Title").performTextInput("Typed before")
            context.startActivity(
                Intent(Intent.ACTION_SEND)
                    .setType("text/plain")
                    .setPackage(context.packageName)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    .putExtra(Intent.EXTRA_SUBJECT, "Second page")
                    .putExtra(Intent.EXTRA_TEXT, "https://example.com/second")
            )

            compose.waitUntilAtLeastOneExists(hasText("Second page"), TIMEOUT)
            compose.onNodeWithContentDescription("Title").assertTextContains("Second page")
            compose.onNodeWithContentDescription("Address").assertTextContains("https://example.com/second")
        }
    }

    @Test
    fun undoBringsTheDeletedBookmarkBack() {
        val id = System.nanoTime()
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithContentDescription("Search").performTextInput("$id")
            save("Old $id", "https://example.com/$id/old")
            save("New $id", "https://example.com/$id/new")
            for (title in listOf("Old $id", "New $id")) {
                compose.onNodeWithContentDescription("Favorite $title").performClick()
                compose.waitUntilAtLeastOneExists(hasContentDescription("Unfavorite $title"), TIMEOUT)
            }

            delete("Old $id")
            compose.waitUntilAtLeastOneExists(hasText("Undo"), TIMEOUT)
            compose.onNodeWithText("Undo").performClick()

            compose.waitUntilAtLeastOneExists(hasContentDescription("Unfavorite Old $id"), TIMEOUT)
            assertTrue(top("New $id") < top("Old $id"))
            compose.waitUntilDoesNotExist(hasText("Undo"), TIMEOUT)

            delete("Old $id")
            delete("New $id")
        }
    }

    private fun save(title: String, address: String) {
        compose.onNodeWithContentDescription("Title").performTextInput(title)
        compose.onNodeWithContentDescription("Address").performTextInput(address)
        compose.onNodeWithText("Save").performClick()
        compose.waitUntilAtLeastOneExists(hasText(title), TIMEOUT)
    }

    private fun delete(title: String) {
        compose.waitUntilAtLeastOneExists(hasContentDescription("Delete $title"), TIMEOUT)
        compose.onNodeWithContentDescription("Delete $title").performClick()
        compose.waitUntilDoesNotExist(hasText(title), TIMEOUT)
    }

    private fun top(title: String) = compose.onNodeWithText(title).getUnclippedBoundsInRoot().top

    private companion object {
        const val TIMEOUT = 5_000L
    }
}
