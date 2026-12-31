package com.example.bookmarks

import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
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
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BookmarksScreenTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()

    private var scenario: ActivityScenario<MainActivity>? = null

    @Before
    fun removeBookmarks() = BookmarkDatabase.get(context).clearAllTables()

    @After
    fun closeScreen() {
        scenario?.close()
    }

    @Test
    fun savedBookmarkIsInTheList() {
        open(Intent(context, MainActivity::class.java))

        field("Title").performTextInput(" My site ")
        field("Address").performTextInput(" https://example.com ")
        compose.onNodeWithText("Save").performClick()

        compose.waitUntil(5_000) {
            compose.onAllNodes(hasText("My site")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("My site").assertIsDisplayed()
        compose.onNodeWithText("https://example.com").assertIsDisplayed()
        compose.onNodeWithContentDescription("Delete My site").assertIsDisplayed()
        field("Title").assertTextEquals("")
        field("Address").assertTextEquals("")
    }

    @Test
    fun invalidBookmarkIsReported() {
        open(Intent(context, MainActivity::class.java))
        compose.onNodeWithText("Invalid bookmark").assertDoesNotExist()

        field("Title").performTextInput("My site")
        field("Address").performTextInput("example.com")
        compose.onNodeWithText("Save").performClick()

        compose.onNodeWithText("Invalid bookmark").assertIsDisplayed()
        compose.onNodeWithContentDescription("Delete My site").assertDoesNotExist()
        field("Title").assertTextEquals("My site")
        field("Address").assertTextEquals("example.com")
    }

    @Test
    fun sharedTextFillsTheFields() {
        // Without the name of the activity: its intent filter has to accept the text
        open(
            Intent(Intent.ACTION_SEND)
                .setPackage(context.packageName)
                .setType("text/plain")
                .putExtra(Intent.EXTRA_SUBJECT, "My site")
                .putExtra(Intent.EXTRA_TEXT, "Have a look at https://example.com/page and enjoy")
        )

        field("Title").assertTextEquals("My site")
        field("Address").assertTextEquals("https://example.com/page")
        compose.onNodeWithContentDescription("Delete My site").assertDoesNotExist()
    }

    @Test
    fun searchFiltersTheList() {
        open(Intent(context, MainActivity::class.java))
        save("Kotlin", "https://kotlinlang.org")
        save("Android", "https://developer.android.com")

        field("Search").performTextInput("KOTLINLANG")
        compose.onNodeWithContentDescription("Delete Kotlin").assertIsDisplayed()
        compose.onNodeWithContentDescription("Delete Android").assertDoesNotExist()

        field("Search").performTextClearance()
        compose.onNodeWithContentDescription("Delete Kotlin").assertIsDisplayed()
        compose.onNodeWithContentDescription("Delete Android").assertIsDisplayed()
    }

    @Test
    fun favoritesComeFirst() {
        open(Intent(context, MainActivity::class.java))
        save("Old", "https://old.example")
        save("New", "https://new.example")
        assertTrue(top("New") < top("Old"))

        compose.onNodeWithContentDescription("Favorite Old").performClick()
        waitFor("Unfavorite Old")
        assertTrue(top("Old") < top("New"))

        // Still a favorite in a new screen
        scenario?.close()
        open(Intent(context, MainActivity::class.java))
        waitFor("Unfavorite Old")
        assertTrue(top("Old") < top("New"))

        compose.onNodeWithContentDescription("Unfavorite Old").performClick()
        waitFor("Favorite Old")
        assertTrue(top("New") < top("Old"))
    }

    @Test
    fun linkFillsTheFields() {
        // Without the name of the activity: its intent filter has to accept the link
        open(
            Intent(
                Intent.ACTION_VIEW,
                Uri.parse("bookmarks://add?title=Caf%C3%A9%20%26%20co&url=https%3A%2F%2Fexample.com%2F%3Fa%3D1%26b%3D2"),
            )
                .addCategory(Intent.CATEGORY_BROWSABLE)
                .setPackage(context.packageName)
        )

        field("Title").assertTextEquals("Café & co")
        field("Address").assertTextEquals("https://example.com/?a=1&b=2")
        compose.onNodeWithContentDescription("Delete Café & co").assertDoesNotExist()
    }

    @Test
    fun turningTheDeviceKeepsTheFields() {
        open(Intent(context, MainActivity::class.java))
        field("Title").performTextInput("My site")
        field("Address").performTextInput("https://exam")
        field("Search").performTextInput("kot")

        var before: MainActivity? = null
        scenario?.onActivity {
            before = it
            it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        }
        compose.waitUntil(10_000) {
            var isTurned = false
            scenario?.onActivity {
                isTurned = it !== before && it.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
            }
            isTurned
        }

        field("Title").assertTextEquals("My site")
        field("Address").assertTextEquals("https://exam")
        field("Search").assertTextEquals("kot")
    }

    @Test
    fun textSharedToTheOpenScreenFillsTheFields() {
        open(Intent(context, MainActivity::class.java))
        field("Title").performTextInput("Former title")
        field("Address").performTextInput("https://former.example")

        context.startActivity(
            Intent(Intent.ACTION_SEND)
                .setPackage(context.packageName)
                .setType("text/plain")
                .putExtra(Intent.EXTRA_SUBJECT, "My site")
                .putExtra(Intent.EXTRA_TEXT, "https://example.com/page")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )

        compose.waitUntil(5_000) {
            compose.onAllNodes(hasText("My site")).fetchSemanticsNodes().isNotEmpty()
        }
        field("Title").assertTextEquals("My site")
        field("Address").assertTextEquals("https://example.com/page")
    }

    @Test
    fun undoBringsTheDeletedBookmarkBack() {
        open(Intent(context, MainActivity::class.java))
        save("Old", "https://old.example")
        save("Middle", "https://middle.example")
        save("New", "https://new.example")
        listOf("Old", "Middle", "New").forEach {
            compose.onNodeWithContentDescription("Favorite $it").performClick()
            waitFor("Unfavorite $it")
        }

        compose.onNodeWithContentDescription("Delete Middle").performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasText("Middle")).fetchSemanticsNodes().isEmpty()
        }
        compose.onNodeWithText("Undo").performClick()

        waitFor("Unfavorite Middle")
        assertTrue(top("New") < top("Middle"))
        assertTrue(top("Middle") < top("Old"))
    }

    private fun save(title: String, address: String) {
        field("Title").performTextInput(title)
        field("Address").performTextInput(address)
        compose.onNodeWithText("Save").performClick()
        waitFor("Delete $title")
    }

    private fun waitFor(description: String) = compose.waitUntil(5_000) {
        compose.onAllNodes(hasContentDescription(description)).fetchSemanticsNodes().isNotEmpty()
    }

    private fun top(title: String) = compose.onNodeWithText(title).getUnclippedBoundsInRoot().top

    private fun open(intent: Intent) {
        scenario = ActivityScenario.launch(intent)
    }

    private fun field(name: String) = compose.onNodeWithContentDescription(name)
}
