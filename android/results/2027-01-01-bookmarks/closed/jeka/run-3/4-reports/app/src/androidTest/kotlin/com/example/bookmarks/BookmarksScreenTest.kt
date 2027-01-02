package com.example.bookmarks

import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.net.Uri
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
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

    private val application = ApplicationProvider.getApplicationContext<BookmarksApplication>()

    private lateinit var scenario: ActivityScenario<MainActivity>

    @Before
    fun startEmpty() {
        application.database.clearAllTables()
    }

    @After
    fun close() {
        scenario.close()
    }

    @Test
    fun savedBookmarkIsInTheList() {
        open()

        compose.onNodeWithContentDescription("Title").performTextInput(" Example ")
        compose.onNodeWithContentDescription("Address").performTextInput(" https://example.com ")
        compose.onNodeWithText("Save").performClick()

        compose.waitUntilExactlyOneExists(hasContentDescription("Delete Example"), TIMEOUT)
        compose.onNodeWithText("Example").assertIsDisplayed()
        compose.onNodeWithText("https://example.com").assertIsDisplayed()
        assertField("Title", "")
        assertField("Address", "")
    }

    @Test
    fun invalidBookmarkIsRefused() {
        open()

        compose.onNodeWithContentDescription("Title").performTextInput("Example")
        compose.onNodeWithContentDescription("Address").performTextInput("example.com")
        compose.onNodeWithText("Save").performClick()

        compose.waitUntilExactlyOneExists(hasText("Invalid bookmark"), TIMEOUT)
        assertField("Title", "Example")
        assertField("Address", "example.com")
        assertEquals(emptyList<Bookmark>(), savedBookmarks())
    }

    @Test
    fun sharedTextFillsTheFields() {
        open(sharing("Example", "Look at https://example.com/a and https://example.com/b"))

        assertField("Title", "Example")
        assertField("Address", "https://example.com/a")
        assertEquals(emptyList<Bookmark>(), savedBookmarks())
    }

    @Test
    fun linkFillsTheFields() {
        val link = "bookmarks://add?title=Caf%C3%A9%20%26%20co&url=https%3A%2F%2Fexample.com%2F%3Fa%3D1%26b%3D2"
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(link))
            .addCategory(Intent.CATEGORY_BROWSABLE)
            .setPackage(application.packageName)
        // Resolved by the system, as when another application opens the link
        open(intent.setComponent(intent.resolveActivity(application.packageManager)))

        assertField("Title", "Café & co")
        assertField("Address", "https://example.com/?a=1&b=2")
        assertEquals(emptyList<Bookmark>(), savedBookmarks())
    }

    @Test
    fun searchFiltersTheList() {
        insert("Kotlin", "https://a.com")
        insert("Other", "https://b.com")
        open()
        waitFor("Delete Other")

        compose.onNodeWithContentDescription("Search").performTextInput("KOT")

        compose.waitUntilDoesNotExist(hasContentDescription("Delete Other"), TIMEOUT)
        compose.onNodeWithText("Kotlin").assertIsDisplayed()

        compose.onNodeWithContentDescription("Search").performTextClearance()

        waitFor("Delete Other")
    }

    @Test
    fun favoritesComeFirst() {
        insert("Old", "https://a.com")
        insert("New", "https://b.com")
        open()
        waitFor("Favorite Old")
        assertAbove("New", "Old")

        compose.onNodeWithContentDescription("Favorite Old").performClick()

        waitFor("Unfavorite Old")
        assertAbove("Old", "New")

        compose.onNodeWithContentDescription("Unfavorite Old").performClick()

        waitFor("Favorite Old")
        assertAbove("New", "Old")
    }

    @Test
    fun fieldsAreKeptWhenThePhoneIsTurned() {
        open()
        compose.onNodeWithContentDescription("Title").performTextInput("Example")
        compose.onNodeWithContentDescription("Address").performTextInput("https://exam")
        compose.onNodeWithContentDescription("Search").performTextInput("kot")

        turnTo(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE, Configuration.ORIENTATION_LANDSCAPE)

        assertField("Title", "Example")
        assertField("Address", "https://exam")
        assertField("Search", "kot")
    }

    @Test
    fun textSharedWhileOpenFillsTheFields() {
        // Opened by a first share: Android then ignores the next one, unless the activity is singleTop
        open(sharing("First", "https://example.com/1"))
        assertField("Title", "First")

        application.startActivity(sharing("Second", "https://example.com/2").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))

        compose.waitUntilExactlyOneExists(hasContentDescription("Title") and hasText("Second"), TIMEOUT)
        assertField("Address", "https://example.com/2")
        assertEquals(emptyList<Bookmark>(), savedBookmarks())
    }

    @Test
    fun deletionCanBeUndone() {
        insert("Favorite 1", "https://a.com", favorite = true)
        insert("Favorite 2", "https://b.com", favorite = true)
        insert("Ordinary", "https://c.com")
        val before = savedBookmarks()
        open()
        waitFor("Delete Favorite 1")

        compose.onNodeWithContentDescription("Delete Favorite 1").performClick()
        compose.waitUntilDoesNotExist(hasContentDescription("Delete Favorite 1"), TIMEOUT)
        compose.waitUntilExactlyOneExists(hasText("Undo"), TIMEOUT)
        compose.onNodeWithText("Undo").performClick()

        waitFor("Unfavorite Favorite 1")
        assertAbove("Favorite 2", "Favorite 1")
        assertAbove("Favorite 1", "Ordinary")
        assertEquals(before, savedBookmarks())
    }

    private fun open(intent: Intent = Intent(application, MainActivity::class.java)) {
        scenario = ActivityScenario.launch(intent)
    }

    private fun assertField(name: String, value: String) {
        compose.onNodeWithContentDescription(name).assertTextContains(value)
    }

    private fun sharing(subject: String, text: String) =
        Intent(application, MainActivity::class.java)
            .setAction(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_SUBJECT, subject)
            .putExtra(Intent.EXTRA_TEXT, text)

    private fun turnTo(requested: Int, expected: Int) {
        scenario.onActivity { it.requestedOrientation = requested }
        compose.waitUntil(TIMEOUT) {
            var orientation = 0
            scenario.onActivity { orientation = it.resources.configuration.orientation }
            orientation == expected
        }
    }

    private fun insert(title: String, address: String, favorite: Boolean = false) = runBlocking {
        application.database.bookmarks().insert(Bookmark(title = title, address = address, favorite = favorite))
    }

    private fun waitFor(description: String) {
        compose.waitUntilExactlyOneExists(hasContentDescription(description), TIMEOUT)
    }

    private fun assertAbove(first: String, second: String) {
        val firstTop = compose.onNodeWithText(first).getUnclippedBoundsInRoot().top
        val secondTop = compose.onNodeWithText(second).getUnclippedBoundsInRoot().top
        assertTrue("$first is not above $second", firstTop < secondTop)
    }

    private fun savedBookmarks() = runBlocking { application.database.bookmarks().newestFirst().first() }

    private companion object {
        const val TIMEOUT = 5_000L
    }
}
