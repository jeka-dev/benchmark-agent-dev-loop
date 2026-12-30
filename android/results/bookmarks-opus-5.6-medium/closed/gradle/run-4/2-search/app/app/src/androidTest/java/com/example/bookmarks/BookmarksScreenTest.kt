package com.example.bookmarks

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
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

    private val context: Context = ApplicationProvider.getApplicationContext()
    private var scenario: ActivityScenario<MainActivity>? = null

    @Before
    fun startWithoutBookmark() {
        context.deleteDatabase(BookmarkStore.DATABASE_NAME)
    }

    @After
    fun closeScreen() {
        scenario?.close()
    }

    @Test
    fun savedBookmarkIsListed() {
        scenario = ActivityScenario.launch(MainActivity::class.java)

        field("Title").performTextInput("  Example ")
        field("Address").performTextInput(" https://example.com ")
        compose.onNodeWithText("Save").performClick()

        compose.onNodeWithText("Example").assertIsDisplayed()
        compose.onNodeWithText("https://example.com").assertIsDisplayed()
        compose.onNodeWithContentDescription("Delete Example").assertIsDisplayed()
        field("Title").assertTextEquals("")
        field("Address").assertTextEquals("")
    }

    @Test
    fun invalidBookmarkIsReported() {
        scenario = ActivityScenario.launch(MainActivity::class.java)

        field("Title").performTextInput("Example")
        field("Address").performTextInput("example.com")
        compose.onNodeWithText("Invalid bookmark").assertDoesNotExist()
        compose.onNodeWithText("Save").performClick()

        compose.onNodeWithText("Invalid bookmark").assertIsDisplayed()
        field("Title").assertTextEquals("Example")
        field("Address").assertTextEquals("example.com")
        compose.onNodeWithContentDescription("Delete Example").assertDoesNotExist()
    }

    @Test
    fun sharedTextFillsTheFields() {
        val share = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .setPackage(context.packageName)
            .putExtra(Intent.EXTRA_SUBJECT, "Example")
            .putExtra(Intent.EXTRA_TEXT, "Look at https://example.com/page and https://example.org")
        // Goes through the intent filter, as the share sheet does.
        val target = checkNotNull(
            context.packageManager.resolveActivity(share, PackageManager.MATCH_DEFAULT_ONLY),
        ).activityInfo
        scenario = ActivityScenario.launch(share.setClassName(target.packageName, target.name))

        field("Title").assertTextEquals("Example")
        field("Address").assertTextEquals("https://example.com/page")
        compose.onNodeWithContentDescription("Delete Example").assertDoesNotExist()
    }

    @Test
    fun searchFiltersTheList() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
        save("Kotlin", "https://kotlinlang.org")
        save("News", "https://news.example")

        field("Search").performTextInput("KOTLINLANG")
        compose.onNodeWithText("Kotlin").assertIsDisplayed()
        compose.onNodeWithText("News").assertDoesNotExist()

        field("Search").performTextClearance()
        compose.onNodeWithText("Kotlin").assertIsDisplayed()
        compose.onNodeWithText("News").assertIsDisplayed()
    }

    @Test
    fun favoritesComeFirstAndAreKept() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
        save("Old", "https://old.example")
        save("New", "https://new.example")
        assertIsAbove("New", "Old")

        compose.onNodeWithContentDescription("Favorite Old").performClick()
        assertIsAbove("Old", "New")

        scenario?.close()
        scenario = ActivityScenario.launch(MainActivity::class.java)
        assertIsAbove("Old", "New")

        compose.onNodeWithContentDescription("Unfavorite Old").performClick()
        compose.onNodeWithContentDescription("Favorite Old").assertIsDisplayed()
        assertIsAbove("New", "Old")
    }

    private fun save(title: String, address: String) {
        field("Title").performTextInput(title)
        field("Address").performTextInput(address)
        compose.onNodeWithText("Save").performClick()
    }

    private fun assertIsAbove(first: String, second: String) {
        val (firstTop, secondTop) = listOf(first, second)
            .map { compose.onNodeWithText(it).getUnclippedBoundsInRoot().top }
        assertTrue("$first is not above $second", firstTop < secondTop)
    }

    private fun field(description: String) =
        compose.onNodeWithContentDescription(description).assert(hasSetTextAction())
}
