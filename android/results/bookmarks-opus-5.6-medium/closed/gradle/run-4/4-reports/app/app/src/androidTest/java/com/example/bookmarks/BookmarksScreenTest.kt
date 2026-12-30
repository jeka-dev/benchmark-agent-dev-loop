package com.example.bookmarks

import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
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
import org.junit.Assert.assertSame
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
        launchFromAnotherApplication(share)

        field("Title").assertTextEquals("Example")
        field("Address").assertTextEquals("https://example.com/page")
        compose.onNodeWithContentDescription("Delete Example").assertDoesNotExist()
    }

    @Test
    fun linkFillsTheFields() {
        val link = "bookmarks://add?title=Caf%C3%A9%20%26%20bar&url=https%3A%2F%2Fexample.com%2F%3Fa%3D1%26b%3D2"
        launchFromAnotherApplication(
            Intent(Intent.ACTION_VIEW, Uri.parse(link))
                .addCategory(Intent.CATEGORY_BROWSABLE)
                .setPackage(context.packageName),
        )

        field("Title").assertTextEquals("Café & bar")
        field("Address").assertTextEquals("https://example.com/?a=1&b=2")
        compose.onNodeWithContentDescription("Delete Café & bar").assertDoesNotExist()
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

    @Test
    fun rotationKeepsTheFields() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
        field("Title").performTextInput("Example")
        field("Address").performTextInput("https://exam")
        field("Search").performTextInput("query")

        rotateTo(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE, Configuration.ORIENTATION_LANDSCAPE)
        assertFields("Example", "https://exam", "query")

        rotateTo(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, Configuration.ORIENTATION_PORTRAIT)
        assertFields("Example", "https://exam", "query")
    }

    @Test
    fun textSharedToTheOpenScreenFillsTheFields() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
        var opened: MainActivity? = null
        var openedWith: Intent? = null
        scenario?.onActivity {
            opened = it
            openedWith = it.intent
        }
        field("Title").performTextInput("Typed before")

        context.startActivity(
            Intent(Intent.ACTION_SEND)
                .setType("text/plain")
                .setPackage(context.packageName)
                // Chrome shares a page with NEW_DOCUMENT.
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NEW_DOCUMENT)
                .putExtra(Intent.EXTRA_SUBJECT, "Page")
                .putExtra(Intent.EXTRA_TEXT, "https://example.com/page"),
        )
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodes(hasText("Page") and hasSetTextAction()).fetchSemanticsNodes().isNotEmpty()
        }

        assertFields("Page", "https://example.com/page", "")
        // The same screen received it. ActivityScenario recognizes its activity by the intent it had.
        scenario?.onActivity {
            assertSame(opened, it)
            it.intent = openedWith
        }
    }

    @Test
    fun undoBringsTheDeletedBookmarkBack() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
        listOf("A", "B", "C").forEach {
            save(it, "https://$it.example")
            compose.onNodeWithContentDescription("Favorite $it").performClick()
        }
        compose.onNodeWithText("Undo").assertDoesNotExist()

        compose.onNodeWithContentDescription("Delete B").performClick()
        compose.onNodeWithText("B").assertDoesNotExist()
        compose.mainClock.advanceTimeBy(5_000)
        compose.onNodeWithText("Undo").assertIsDisplayed().performClick()

        compose.onNodeWithText("Undo").assertDoesNotExist()
        compose.onNodeWithContentDescription("Unfavorite B").assertIsDisplayed()
        assertIsAbove("C", "B")
        assertIsAbove("B", "A")
    }

    private fun rotateTo(requested: Int, expected: Int) {
        scenario?.onActivity { it.requestedOrientation = requested }
        compose.waitUntil(timeoutMillis = 10_000) {
            var orientation = Configuration.ORIENTATION_UNDEFINED
            scenario?.onActivity { orientation = it.resources.configuration.orientation }
            orientation == expected
        }
    }

    private fun assertFields(title: String, address: String, search: String) {
        field("Title").assertTextEquals(title)
        field("Address").assertTextEquals(address)
        field("Search").assertTextEquals(search)
    }

    /** Goes through the intent filters, as the other applications do. */
    private fun launchFromAnotherApplication(intent: Intent) {
        val target = checkNotNull(
            context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY),
        ).activityInfo
        scenario = ActivityScenario.launch(intent.setClassName(target.packageName, target.name))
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
