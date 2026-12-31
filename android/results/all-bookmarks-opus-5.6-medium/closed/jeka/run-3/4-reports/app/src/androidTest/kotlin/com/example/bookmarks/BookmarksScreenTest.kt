package com.example.bookmarks

import android.app.UiAutomation
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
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

    @Test
    fun keepsTheFieldsWhenThePhoneTurns() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
        field("Title").performTextInput("Exam")
        field("Address").performTextInput("https://exam")
        field("Search").performTextInput("loo")

        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        try {
            automation.setRotation(UiAutomation.ROTATION_FREEZE_90)
            compose.waitUntil(10_000) { orientation() == Configuration.ORIENTATION_LANDSCAPE }
            field("Title").assertTextEquals("Exam")
            field("Address").assertTextEquals("https://exam")
            field("Search").assertTextEquals("loo")
        } finally {
            automation.setRotation(UiAutomation.ROTATION_FREEZE_0)
            automation.setRotation(UiAutomation.ROTATION_UNFREEZE)
        }
    }

    @Test
    fun receivesASharedTextWhenAlreadyOpen() {
        BookmarkStore(context).save(List(40) { Bookmark(40L - it, "Site $it", "https://example.com/$it") })
        scenario = ActivityScenario.launch(MainActivity::class.java)
        field("Title").performTextInput("Before")
        // The fields are then out of the screen
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(30)

        context.startActivity(
            Intent(Intent.ACTION_SEND)
                .setType("text/plain")
                .setPackage(context.packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra(Intent.EXTRA_SUBJECT, "Page")
                .putExtra(Intent.EXTRA_TEXT, "https://example.com/page"),
        )
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Page").fetchSemanticsNodes().isNotEmpty() }
        field("Title").assertIsDisplayed().assertTextEquals("Page")
        field("Address").assertIsDisplayed().assertTextEquals("https://example.com/page")
    }

    @Test
    fun undoesADeletion() {
        BookmarkStore(context).save(
            listOf("Third", "Second", "First").mapIndexed { index, title ->
                Bookmark(3L - index, title, "https://$title.example.com", favorite = true)
            },
        )
        scenario = ActivityScenario.launch(MainActivity::class.java)
        compose.onNodeWithText("Undo").assertDoesNotExist()
        compose.onNodeWithContentDescription("Delete Second").performClick()
        compose.onNodeWithText("Second").assertDoesNotExist()

        compose.mainClock.advanceTimeBy(5_000)
        compose.onNodeWithText("Undo").assertIsDisplayed().performClick()
        assertAbove("Third", "Second")
        assertAbove("Second", "First")
        compose.onNodeWithContentDescription("Unfavorite Second").assertIsDisplayed()
        compose.onNodeWithText("Undo").assertDoesNotExist()
    }

    private fun orientation(): Int {
        var orientation = 0
        scenario.onActivity { orientation = it.resources.configuration.orientation }
        return orientation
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
