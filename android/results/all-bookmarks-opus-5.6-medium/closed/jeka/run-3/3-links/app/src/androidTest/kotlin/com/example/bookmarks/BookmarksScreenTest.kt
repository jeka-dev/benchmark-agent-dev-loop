package com.example.bookmarks

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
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
    private lateinit var scenario: ActivityScenario<MainActivity>

    @Before
    fun startEmpty() = BookmarkStore(context).save(emptyList())

    @After
    fun close() = scenario.close()

    @Test
    fun savesABookmark() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
        field("Title").performTextInput(" Example ")
        field("Address").performTextInput(" https://example.com ")
        compose.onNodeWithText("Save").performClick()

        compose.onNodeWithText("Example").assertIsDisplayed()
        compose.onNodeWithText("https://example.com").assertIsDisplayed()
        compose.onNodeWithContentDescription("Delete Example").assertIsDisplayed()
        field("Title").assertTextEquals("")
        field("Address").assertTextEquals("")
    }

    @Test
    fun refusesAnInvalidBookmark() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
        compose.onNodeWithText("Invalid bookmark").assertDoesNotExist()
        field("Title").performTextInput("Example")
        field("Address").performTextInput("example.com")
        compose.onNodeWithText("Save").performClick()

        compose.onNodeWithText("Invalid bookmark").assertIsDisplayed()
        compose.onNodeWithContentDescription("Delete Example").assertDoesNotExist()
        field("Title").assertTextEquals("Example")
        field("Address").assertTextEquals("example.com")
    }

    @Test
    fun receivesASharedText() {
        val intent = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .setPackage(context.packageName)
            .putExtra(Intent.EXTRA_SUBJECT, "Example")
            .putExtra(Intent.EXTRA_TEXT, "Read this: https://example.com/a, then http://example.com/b")
        // Resolved by the system, as when the user picks the application in the share sheet
        intent.component = checkNotNull(intent.resolveActivity(context.packageManager))
        scenario = ActivityScenario.launch(intent)

        field("Title").assertTextEquals("Example")
        field("Address").assertTextEquals("https://example.com/a")
        compose.onNodeWithContentDescription("Delete Example").assertDoesNotExist()
    }

    @Test
    fun opensALink() {
        val link = "bookmarks://add?title=Caf%C3%A9%20%26%20tea&url=https%3A%2F%2Fexample.com%2F%3Fa%3D1%26b%3D2"
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(link)).addCategory(Intent.CATEGORY_BROWSABLE)
        // Resolved by the system, as from any other application
        intent.component = checkNotNull(intent.resolveActivity(context.packageManager))
        scenario = ActivityScenario.launch(intent)

        field("Title").assertTextEquals("Café & tea")
        field("Address").assertTextEquals("https://example.com/?a=1&b=2")
        compose.onNodeWithContentDescription("Delete Café & tea").assertDoesNotExist()
    }

    @Test
    fun searchesBookmarks() {
        startWithTwoBookmarks()
        field("Search").performTextInput("OLD.EXAMPLE")
        compose.onNodeWithText("Old").assertIsDisplayed()
        compose.onNodeWithText("New").assertDoesNotExist()

        field("Search").performTextClearance()
        compose.onNodeWithText("New").assertIsDisplayed()
    }

    @Test
    fun marksAFavorite() {
        startWithTwoBookmarks()
        assertAbove("New", "Old")
        compose.onNodeWithContentDescription("Favorite Old").performClick()
        assertAbove("Old", "New")

        // Another screen, which reads what is kept on the device
        scenario.close()
        scenario = ActivityScenario.launch(MainActivity::class.java)
        assertAbove("Old", "New")
        compose.onNodeWithContentDescription("Unfavorite Old").performClick()
        assertAbove("New", "Old")
        compose.onNodeWithContentDescription("Favorite Old").assertIsDisplayed()
    }

    private fun startWithTwoBookmarks() {
        BookmarkStore(context).save(
            listOf(Bookmark(2, "New", "https://new.example.com"), Bookmark(1, "Old", "https://old.example.com")),
        )
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    private fun assertAbove(first: String, second: String) {
        val (top, bottom) = listOf(first, second).map { compose.onNodeWithText(it).getUnclippedBoundsInRoot().top }
        assertTrue("$first is not above $second", top < bottom)
    }

    private fun field(name: String) = compose.onNodeWithContentDescription(name)
}
