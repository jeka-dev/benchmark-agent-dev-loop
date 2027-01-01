package com.example.bookmarks

import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.net.Uri
import androidx.compose.ui.test.ExperimentalTestApi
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

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class BookmarksScreenTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val application = ApplicationProvider.getApplicationContext<BookmarksApplication>()
    private var scenario: ActivityScenario<MainActivity>? = null

    @Before
    fun removeBookmarks() = application.database.clearAllTables()

    @After
    fun closeScreen() {
        scenario?.close()
    }

    @Test
    fun savedBookmarkIsInTheList() {
        launch(Intent(application, MainActivity::class.java))

        compose.onNodeWithContentDescription("Title").performTextInput(" Example ")
        compose.onNodeWithContentDescription("Address").performTextInput("https://example.com ")
        compose.onNodeWithText("Save").performClick()

        compose.waitUntilExactlyOneExists(hasText("Example"), TIMEOUT_MILLIS)
        compose.onNodeWithText("Example").assertIsDisplayed()
        compose.onNodeWithText("https://example.com").assertIsDisplayed()
        compose.onNodeWithContentDescription("Delete Example").assertIsDisplayed()
        compose.onNodeWithContentDescription("Title").assertTextEquals("")
        compose.onNodeWithContentDescription("Address").assertTextEquals("")
    }

    @Test
    fun invalidBookmarkIsReported() {
        launch(Intent(application, MainActivity::class.java))
        compose.onNodeWithText("Invalid bookmark").assertDoesNotExist()

        compose.onNodeWithContentDescription("Title").performTextInput("Example")
        compose.onNodeWithContentDescription("Address").performTextInput("example.com")
        compose.onNodeWithText("Save").performClick()

        compose.onNodeWithText("Invalid bookmark").assertIsDisplayed()
        compose.onNodeWithContentDescription("Title").assertTextEquals("Example")
        compose.onNodeWithContentDescription("Address").assertTextEquals("example.com")
        compose.onNodeWithContentDescription("Delete Example").assertDoesNotExist()
    }

    @Test
    fun sharedTextFillsTheFields() {
        val share = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .addCategory(Intent.CATEGORY_DEFAULT)
            .setPackage(application.packageName)
            .putExtra(Intent.EXTRA_SUBJECT, "Example")
            .putExtra(Intent.EXTRA_TEXT, "Look at https://example.com/page and http://other.org")
        // Found through the intent filter, as for the share sheet
        val component = checkNotNull(share.resolveActivity(application.packageManager)) { "Not proposed" }
        launch(share.setComponent(component))

        compose.onNodeWithContentDescription("Title").assertTextEquals("Example")
        compose.onNodeWithContentDescription("Address").assertTextEquals("https://example.com/page")
        compose.onNodeWithContentDescription("Delete Example").assertDoesNotExist()
    }

    @Test
    fun linkFillsTheFields() {
        val link = Uri.parse("bookmarks://add?title=Tom%20%26%20Co&url=https%3A%2F%2Fexample.com%2F%3Fa%3D1%26b%3D2")
        val view = Intent(Intent.ACTION_VIEW, link)
            .addCategory(Intent.CATEGORY_DEFAULT)
            .addCategory(Intent.CATEGORY_BROWSABLE)
            .setPackage(application.packageName)
        // Found through the intent filter, as from another application
        val component = checkNotNull(view.resolveActivity(application.packageManager)) { "Link not opened" }
        launch(view.setComponent(component))

        compose.onNodeWithContentDescription("Title").assertTextEquals("Tom & Co")
        compose.onNodeWithContentDescription("Address").assertTextEquals("https://example.com/?a=1&b=2")
        compose.onNodeWithContentDescription("Delete Tom & Co").assertDoesNotExist()
    }

    @Test
    fun searchShowsOnlyTheMatchingBookmarks() {
        launch(Intent(application, MainActivity::class.java))
        save("Kotlin", "https://kotlinlang.org")
        save("Android", "https://developer.android.com")

        compose.onNodeWithContentDescription("Search").performTextInput("LANG.org")
        compose.onNodeWithText("Kotlin").assertIsDisplayed()
        compose.onNodeWithText("Android").assertDoesNotExist()

        compose.onNodeWithContentDescription("Search").performTextClearance()
        compose.onNodeWithText("Kotlin").assertIsDisplayed()
        compose.onNodeWithText("Android").assertIsDisplayed()
    }

    @Test
    fun favoriteComesFirstUntilItIsOrdinaryAgain() {
        launch(Intent(application, MainActivity::class.java))
        save("Older", "https://example.com/older")
        save("Newer", "https://example.com/newer")
        assertTrue(top("Newer") < top("Older"))

        compose.onNodeWithContentDescription("Favorite Older").performClick()
        compose.waitUntilExactlyOneExists(hasContentDescription("Unfavorite Older"), TIMEOUT_MILLIS)
        assertTrue(top("Older") < top("Newer"))

        compose.onNodeWithContentDescription("Unfavorite Older").performClick()
        compose.waitUntilExactlyOneExists(hasContentDescription("Favorite Older"), TIMEOUT_MILLIS)
        assertTrue(top("Newer") < top("Older"))
    }

    @Test
    fun turningTheScreenKeepsTheFieldsAndTheSearch() {
        launch(Intent(application, MainActivity::class.java))
        compose.onNodeWithContentDescription("Title").performTextInput("Draft")
        compose.onNodeWithContentDescription("Address").performTextInput("https://dra")
        compose.onNodeWithContentDescription("Search").performTextInput("kot")

        turnTo(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE, Configuration.ORIENTATION_LANDSCAPE)
        assertFields(title = "Draft", address = "https://dra", search = "kot")
        turnTo(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, Configuration.ORIENTATION_PORTRAIT)
        assertFields(title = "Draft", address = "https://dra", search = "kot")
    }

    @Test
    fun textSharedWhileTheApplicationIsOpenFillsTheFields() {
        launch(Intent(application, MainActivity::class.java))
        compose.onNodeWithContentDescription("Title").performTextInput("Draft")

        application.startActivity(
            Intent(Intent.ACTION_SEND)
                .setType("text/plain")
                .setPackage(application.packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra(Intent.EXTRA_SUBJECT, "Page")
                .putExtra(Intent.EXTRA_TEXT, "https://example.com/page")
        )

        compose.waitUntilExactlyOneExists(hasText("https://example.com/page"), TIMEOUT_MILLIS)
        assertFields(title = "Page", address = "https://example.com/page", search = "")
    }

    @Test
    fun undoBringsTheDeletedBookmarkBackAtItsPlace() {
        launch(Intent(application, MainActivity::class.java))
        listOf("One", "Two", "Three").forEach { title ->
            save(title, "https://example.com/$title")
            compose.onNodeWithContentDescription("Favorite $title").performClick()
            compose.waitUntilExactlyOneExists(hasContentDescription("Unfavorite $title"), TIMEOUT_MILLIS)
        }
        compose.onNodeWithText("Undo").assertDoesNotExist()

        compose.onNodeWithContentDescription("Delete Two").performClick()
        compose.waitUntilDoesNotExist(hasText("Two"), TIMEOUT_MILLIS)
        compose.onNodeWithText("Undo").performClick()

        compose.waitUntilExactlyOneExists(hasText("Two"), TIMEOUT_MILLIS)
        compose.onNodeWithContentDescription("Unfavorite Two").assertIsDisplayed()
        assertTrue(top("Three") < top("Two"))
        assertTrue(top("Two") < top("One"))
        compose.onNodeWithText("Undo").assertDoesNotExist()
    }

    private fun turnTo(requested: Int, expected: Int) {
        checkNotNull(scenario).onActivity { it.requestedOrientation = requested }
        compose.waitUntil(TIMEOUT_MILLIS) {
            var orientation = Configuration.ORIENTATION_UNDEFINED
            checkNotNull(scenario).onActivity { orientation = it.resources.configuration.orientation }
            orientation == expected
        }
    }

    private fun assertFields(title: String, address: String, search: String) {
        compose.onNodeWithContentDescription("Title").assertTextEquals(title)
        compose.onNodeWithContentDescription("Address").assertTextEquals(address)
        compose.onNodeWithContentDescription("Search").assertTextEquals(search)
    }

    private fun save(title: String, address: String) {
        compose.onNodeWithContentDescription("Title").performTextInput(title)
        compose.onNodeWithContentDescription("Address").performTextInput(address)
        compose.onNodeWithText("Save").performClick()
        compose.waitUntilExactlyOneExists(hasText(title), TIMEOUT_MILLIS)
    }

    private fun top(text: String) = compose.onNodeWithText(text).getUnclippedBoundsInRoot().top

    private fun launch(intent: Intent) {
        scenario = ActivityScenario.launch(intent)
    }

    private companion object {
        const val TIMEOUT_MILLIS = 5_000L
    }
}
