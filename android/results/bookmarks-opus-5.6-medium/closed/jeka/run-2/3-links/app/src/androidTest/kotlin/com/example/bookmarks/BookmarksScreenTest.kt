package com.example.bookmarks

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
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

    // Empty: each test starts the activity itself, once the bookmarks of the former one are deleted.
    @get:Rule
    val compose = createEmptyComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private var scenario: ActivityScenario<MainActivity>? = null

    @Before
    fun deleteBookmarks() {
        context.deleteDatabase(BookmarkStore.DATABASE_NAME)
    }

    @After
    fun closeScreen() {
        scenario?.close()
        deleteBookmarks()
    }

    @Test
    fun savedBookmarkIsInTheList() {
        open(Intent(context, MainActivity::class.java))

        field("Title").performTextInput(" Example ")
        field("Address").performTextInput(" https://example.com ")
        compose.onNodeWithText("Save").performClick()

        compose.onNodeWithText("Example").assertIsDisplayed()
        compose.onNodeWithText("https://example.com").assertIsDisplayed()
        compose.onNodeWithContentDescription("Delete Example").assertIsDisplayed()
        field("Title").assert(hasInput(""))
        field("Address").assert(hasInput(""))
    }

    @Test
    fun invalidBookmarkIsReported() {
        open(Intent(context, MainActivity::class.java))

        field("Title").performTextInput("Example")
        field("Address").performTextInput("example.com")
        compose.onNodeWithText("Save").performClick()

        compose.onNodeWithText("Invalid bookmark").assertIsDisplayed()
        compose.onNodeWithContentDescription("Delete Example").assertDoesNotExist()
        field("Title").assert(hasInput("Example"))
        field("Address").assert(hasInput("example.com"))
    }

    @Test
    fun sharedTextFillsTheFields() {
        // No component: the intent goes through the filter of the manifest, as from another application.
        open(
            Intent(Intent.ACTION_SEND)
                .setType("text/plain")
                .setPackage(context.packageName)
                .putExtra(Intent.EXTRA_SUBJECT, "Example")
                .putExtra(Intent.EXTRA_TEXT, "Look at https://example.com/a and https://example.com/b")
        )

        field("Title").assert(hasInput("Example"))
        field("Address").assert(hasInput("https://example.com/a"))
        compose.onNodeWithContentDescription("Delete Example").assertDoesNotExist()
    }

    @Test
    fun linkFillsTheFields() {
        val link = "bookmarks://add?title=Tom%20%26%20Co&url=https%3A%2F%2Fexample.com%2F%3Fa%3D1%26b%3D2"
        open(Intent(Intent.ACTION_VIEW, Uri.parse(link)).setPackage(context.packageName))

        field("Title").assert(hasInput("Tom & Co"))
        field("Address").assert(hasInput("https://example.com/?a=1&b=2"))
        compose.onNodeWithContentDescription("Delete Tom & Co").assertDoesNotExist()
    }

    @Test
    fun searchFiltersTheList() {
        open(Intent(context, MainActivity::class.java))
        save("Kotlin", "https://lang.org")
        save("Mobile", "https://android.com")

        field("Search").performTextInput("KOTLIN")
        compose.onNodeWithText("Kotlin").assertIsDisplayed()
        compose.onNodeWithText("Mobile").assertDoesNotExist()

        field("Search").performTextReplacement("Android")
        compose.onNodeWithText("Mobile").assertIsDisplayed()
        compose.onNodeWithText("Kotlin").assertDoesNotExist()

        field("Search").performTextClearance()
        assertInOrder("Mobile", "Kotlin")
    }

    @Test
    fun favoritesComeFirstAndAreKept() {
        open(Intent(context, MainActivity::class.java))
        save("Old", "https://old.com")
        save("New", "https://new.com")
        assertInOrder("New", "Old")

        compose.onNodeWithContentDescription("Favorite Old").performClick()
        assertInOrder("Old", "New")

        scenario?.close()
        open(Intent(context, MainActivity::class.java))
        assertInOrder("Old", "New")

        compose.onNodeWithContentDescription("Unfavorite Old").performClick()
        compose.onNodeWithContentDescription("Favorite Old").assertIsDisplayed()
        assertInOrder("New", "Old")
    }

    private fun save(title: String, address: String) {
        field("Title").performTextInput(title)
        field("Address").performTextInput(address)
        compose.onNodeWithText("Save").performClick()
    }

    private fun assertInOrder(first: String, second: String) {
        val (top, bottom) = listOf(first, second).map {
            compose.onNodeWithText(it).assertIsDisplayed().fetchSemanticsNode().positionInRoot.y
        }
        assertTrue("$first is above $second", top < bottom)
    }

    private fun open(intent: Intent) {
        scenario = ActivityScenario.launch(intent)
    }

    private fun field(name: String) = compose.onNodeWithContentDescription(name)

    /** The text of the field alone, without its label. */
    private fun hasInput(expected: String) = SemanticsMatcher("input is '$expected'") {
        it.config.getOrNull(SemanticsProperties.EditableText)?.text == expected
    }
}
