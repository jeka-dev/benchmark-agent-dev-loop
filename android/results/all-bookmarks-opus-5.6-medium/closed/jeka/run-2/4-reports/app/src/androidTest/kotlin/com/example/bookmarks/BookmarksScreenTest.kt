package com.example.bookmarks

import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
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
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class BookmarksScreenTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Before
    fun startWithoutBookmark() {
        BookmarkDatabase.get(context).clearAllTables()
    }

    @Test
    fun savedBookmarkIsInTheList() {
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithContentDescription("Title").performTextInput("Kotlin")
            compose.onNodeWithContentDescription("Address").performTextInput("https://kotlinlang.org")
            compose.onNodeWithText("Save").performClick()

            // The button exists only in the list, the fields have the same texts before they are emptied
            compose.waitUntilExactlyOneExists(
                hasContentDescription("Delete Kotlin"), 5_000
            )
            compose.onNodeWithText("Kotlin").assertIsDisplayed()
            compose.onNodeWithText("https://kotlinlang.org").assertIsDisplayed()
        }
    }

    @Test
    fun wrongAddressShowsInvalidBookmark() {
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithContentDescription("Title").performTextInput("Kotlin")
            compose.onNodeWithContentDescription("Address").performTextInput("kotlinlang.org")
            compose.onNodeWithText("Save").performClick()

            compose.onNodeWithText("Invalid bookmark").assertIsDisplayed()
            compose.onNodeWithContentDescription("Title").assertTextContains("Kotlin")
            compose.onNodeWithContentDescription("Address").assertTextContains("kotlinlang.org")
            compose.onNodeWithContentDescription("Delete Kotlin").assertDoesNotExist()
        }
    }

    @Test
    fun sharedTextFillsTheFields() {
        val intent = Intent(context, MainActivity::class.java)
            .setAction(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_SUBJECT, "Kotlin")
            .putExtra(Intent.EXTRA_TEXT, "Have a look at https://kotlinlang.org today")
        ActivityScenario.launch<MainActivity>(intent).use {
            compose.onNodeWithContentDescription("Title").assertTextContains("Kotlin")
            compose.onNodeWithContentDescription("Address").assertTextContains("https://kotlinlang.org")
            compose.onNodeWithContentDescription("Delete Kotlin").assertDoesNotExist()
        }
    }

    @Test
    fun searchShowsOnlyTheMatchingBookmarks() {
        insert("Kotlin", "JeKa")
        ActivityScenario.launch(MainActivity::class.java).use {
            waitFor("Delete Kotlin")
            compose.onNodeWithContentDescription("Search").performTextInput("KOT")

            compose.onNodeWithContentDescription("Delete Kotlin").assertIsDisplayed()
            compose.onNodeWithContentDescription("Delete JeKa").assertDoesNotExist()

            compose.onNodeWithContentDescription("Search").performTextClearance()
            compose.onNodeWithContentDescription("Delete JeKa").assertIsDisplayed()
        }
    }

    @Test
    fun favoriteComesFirstUntilItIsOrdinaryAgain() {
        insert("Old", "New")
        ActivityScenario.launch(MainActivity::class.java).use {
            waitFor("Favorite Old")
            assertAbove("New", "Old")

            compose.onNodeWithContentDescription("Favorite Old").performClick()
            waitFor("Unfavorite Old")
            assertAbove("Old", "New")

            compose.onNodeWithContentDescription("Unfavorite Old").performClick()
            waitFor("Favorite Old")
            assertAbove("New", "Old")
        }
    }

    @Test
    fun linkFillsTheFields() {
        val link = "bookmarks://add?title=Kotlin%20%26%20Compose&url=https%3A%2F%2Fexample.com%2F%3Fa%3D1%26b%3D2"
        // Without the class of the activity, as another application does
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(link)).setPackage(context.packageName)
        ActivityScenario.launch<MainActivity>(intent).use {
            compose.onNodeWithContentDescription("Title").assertTextContains("Kotlin & Compose")
            compose.onNodeWithContentDescription("Address").assertTextContains("https://example.com/?a=1&b=2")
            compose.onNodeWithContentDescription("Delete Kotlin & Compose").assertDoesNotExist()
        }
    }

    @Test
    fun rotationKeepsTheFieldsAndTheSearch() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            compose.onNodeWithContentDescription("Title").performTextInput("Kotlin")
            compose.onNodeWithContentDescription("Address").performTextInput("https://kotl")
            compose.onNodeWithContentDescription("Search").performTextInput("jeka")

            var before: MainActivity? = null
            scenario.onActivity {
                before = it
                it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            }
            compose.waitUntil(10_000) {
                var rotated = false
                scenario.onActivity {
                    rotated = it !== before &&
                        it.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
                }
                rotated
            }

            compose.onNodeWithContentDescription("Title").assertTextContains("Kotlin")
            compose.onNodeWithContentDescription("Address").assertTextContains("https://kotl")
            compose.onNodeWithContentDescription("Search").assertTextContains("jeka")
        }
    }

    @Test
    fun textSharedWhileTheApplicationIsOpenFillsTheFields() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            compose.onNodeWithContentDescription("Title").performTextInput("Typed before")

            var launchIntent: Intent? = null
            scenario.onActivity { launchIntent = it.intent }
            context.startActivity(
                Intent(Intent.ACTION_SEND)
                    .setPackage(context.packageName)
                    .setType("text/plain")
                    .putExtra(Intent.EXTRA_SUBJECT, "Kotlin")
                    .putExtra(Intent.EXTRA_TEXT, "https://kotlinlang.org")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )

            compose.waitUntilExactlyOneExists(hasText("https://kotlinlang.org"), 5_000)
            compose.onNodeWithContentDescription("Title").assertTextContains("Kotlin")
            compose.onNodeWithContentDescription("Address").assertTextContains("https://kotlinlang.org")
            // ActivityScenario recognizes its activity by the intent that launched it
            scenario.onActivity { it.intent = launchIntent }
        }
    }

    @Test
    fun undoBringsTheBookmarkBackAtItsPlaceStillFavorite() {
        insert("Oldest", "Middle", "Newest", favorite = true)
        ActivityScenario.launch(MainActivity::class.java).use {
            waitFor("Delete Middle")
            compose.onNodeWithContentDescription("Delete Middle").performClick()
            compose.waitUntilExactlyOneExists(hasText("Undo"), 5_000)
            compose.onNodeWithContentDescription("Delete Middle").assertDoesNotExist()

            compose.onNodeWithText("Undo").performClick()

            waitFor("Unfavorite Middle")
            assertAbove("Newest", "Middle")
            assertAbove("Middle", "Oldest")
            compose.onNodeWithText("Undo").assertDoesNotExist()
        }
    }

    private fun insert(vararg titles: String, favorite: Boolean = false) = runBlocking {
        titles.forEach {
            BookmarkDatabase.get(context).bookmarks()
                .insert(Bookmark(title = it, address = "https://example.com/$it", favorite = favorite))
        }
    }

    private fun waitFor(description: String) =
        compose.waitUntilExactlyOneExists(hasContentDescription(description), 5_000)

    private fun assertAbove(first: String, second: String) {
        val tops = listOf(first, second).map { compose.onNodeWithText(it).fetchSemanticsNode().positionInRoot.y }
        assertTrue("$first is not above $second", tops[0] < tops[1])
    }
}
