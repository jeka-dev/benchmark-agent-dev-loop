package com.example.bookmarks

import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.net.Uri
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.text.AnnotatedString
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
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

    @Before
    fun startWithoutBookmarks() {
        context.deleteDatabase(BookmarkStore.DATABASE_NAME)
    }

    @Test
    fun savedBookmarkIsInTheList() {
        ActivityScenario.launch(MainActivity::class.java).use {
            field("Title").performTextInput(" My site ")
            field("Address").performTextInput(" https://example.com/a ")
            compose.onNodeWithText("Save").performClick()

            compose.onNodeWithText("My site").assertIsDisplayed()
            compose.onNodeWithText("https://example.com/a").assertIsDisplayed()
            compose.onNodeWithContentDescription("Delete My site").assertIsDisplayed()
            field("Title").assert(hasEditableText(""))
            field("Address").assert(hasEditableText(""))
        }
    }

    @Test
    fun invalidBookmarkIsReported() {
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithText("Invalid bookmark").assertDoesNotExist()
            field("Title").performTextInput("My site")
            field("Address").performTextInput("example.com")
            compose.onNodeWithText("Save").performClick()

            compose.onNodeWithText("Invalid bookmark").assertIsDisplayed()
            field("Title").assert(hasEditableText("My site"))
            field("Address").assert(hasEditableText("example.com"))
            assertNoBookmark()
        }
    }

    @Test
    fun sharedTextFillsTheFields() {
        // Implicit, so that the intent filter of the application is used.
        val share = Intent(Intent.ACTION_SEND)
            .setPackage(context.packageName)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_SUBJECT, "Shared page")
            .putExtra(Intent.EXTRA_TEXT, "Look at https://example.com/shared and https://example.com/other")
        ActivityScenario.launch<MainActivity>(share).use {
            field("Title").assert(hasEditableText("Shared page"))
            field("Address").assert(hasEditableText("https://example.com/shared"))
            assertNoBookmark()
        }
    }

    @Test
    fun linkFillsTheFields() {
        openLink("bookmarks://add?title=Caf%C3%A9%20%26%20bar&url=https%3A%2F%2Fexample.com%2F%3Fa%3D1%26b%3D2").use {
            field("Title").assert(hasEditableText("Café & bar"))
            field("Address").assert(hasEditableText("https://example.com/?a=1&b=2"))
            assertNoBookmark()
        }
        openLink("bookmarks://add?title=Alone").use {
            field("Title").assert(hasEditableText("Alone"))
            field("Address").assert(hasEditableText(""))
        }
    }

    // Implicit, so that the intent filter of the application is used.
    private fun openLink(link: String) = ActivityScenario.launch<MainActivity>(
        Intent(Intent.ACTION_VIEW, Uri.parse(link))
            .addCategory(Intent.CATEGORY_BROWSABLE)
            .setPackage(context.packageName)
    )

    @Test
    fun searchShowsOnlyMatchingBookmarks() {
        ActivityScenario.launch(MainActivity::class.java).use {
            save("Kotlin", "https://example.com/a")
            save("Gradle", "https://example.com/b")

            field("Search").performTextInput("kotl")
            compose.onNodeWithText("Kotlin").assertIsDisplayed()
            compose.onNodeWithText("Gradle").assertDoesNotExist()

            field("Search").performTextReplacement("COM/B")
            compose.onNodeWithText("Gradle").assertIsDisplayed()
            compose.onNodeWithText("Kotlin").assertDoesNotExist()

            field("Search").performTextClearance()
            assertInOrder("Gradle", "Kotlin")
        }
    }

    @Test
    fun favoritesComeFirstAndAreKept() {
        ActivityScenario.launch(MainActivity::class.java).use {
            save("Old", "https://example.com/old")
            save("New", "https://example.com/new")
            assertInOrder("New", "Old")

            compose.onNodeWithContentDescription("Favorite Old").performClick()
            assertInOrder("Old", "New")
        }
        // Another screen, which reads the bookmarks again.
        ActivityScenario.launch(MainActivity::class.java).use {
            assertInOrder("Old", "New")

            compose.onNodeWithContentDescription("Unfavorite Old").performClick()
            assertInOrder("New", "Old")
            compose.onNodeWithContentDescription("Favorite Old").assertIsDisplayed()
        }
    }

    @Test
    fun fieldsAndSearchAreKeptWhenThePhoneIsTurned() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            field("Title").performTextInput("My site")
            field("Address").performTextInput("https://exam")
            field("Search").performTextInput("kotl")

            scenario.onActivity { it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE }
            compose.waitUntil(timeoutMillis = 10_000) {
                var orientation = 0
                scenario.onActivity { orientation = it.resources.configuration.orientation }
                orientation == Configuration.ORIENTATION_LANDSCAPE
            }

            field("Title").assert(hasEditableText("My site"))
            field("Address").assert(hasEditableText("https://exam"))
            field("Search").assert(hasEditableText("kotl"))
        }
    }

    @Test
    fun textSharedWhileTheApplicationIsOpenFillsTheFields() {
        ActivityScenario.launch(MainActivity::class.java).use {
            field("Title").performTextInput("Being typed")
            field("Address").performTextInput("https://example.com/typed")

            context.startActivity(
                Intent(Intent.ACTION_SEND)
                    .setPackage(context.packageName)
                    .setType("text/plain")
                    .putExtra(Intent.EXTRA_SUBJECT, "Shared page")
                    .putExtra(Intent.EXTRA_TEXT, "https://example.com/shared")
                    // The last two are those the share sheet of Android adds.
                    .addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_NEW_DOCUMENT or
                            Intent.FLAG_ACTIVITY_MULTIPLE_TASK
                    )
            )

            compose.waitUntil(timeoutMillis = 10_000) {
                compose.onAllNodes(hasEditableText("Shared page")).fetchSemanticsNodes().isNotEmpty()
            }
            field("Title").assert(hasEditableText("Shared page"))
            field("Address").assert(hasEditableText("https://example.com/shared"))
        }
    }

    @Test
    fun deletedBookmarkIsBroughtBack() {
        ActivityScenario.launch(MainActivity::class.java).use {
            save("First", "https://example.com/1")
            save("Second", "https://example.com/2")
            save("Third", "https://example.com/3")
            compose.onNodeWithContentDescription("Favorite First").performClick()
            compose.onNodeWithContentDescription("Favorite Second").performClick()

            compose.onNodeWithContentDescription("Delete First").performClick()
            compose.onNodeWithText("First").assertDoesNotExist()
            compose.mainClock.advanceTimeBy(5_000)
            compose.onNodeWithText("Undo").assertIsDisplayed().performClick()

            assertInOrder("Second", "First")
            assertInOrder("First", "Third")
            compose.onNodeWithContentDescription("Unfavorite First").assertIsDisplayed()
            compose.onNodeWithText("Undo").assertDoesNotExist()
        }
    }

    private fun save(title: String, address: String) {
        field("Title").performTextInput(title)
        field("Address").performTextInput(address)
        compose.onNodeWithText("Save").performClick()
    }

    private fun assertInOrder(first: String, second: String) {
        val firstTop = compose.onNodeWithText(first).getBoundsInRoot().top
        val secondTop = compose.onNodeWithText(second).getBoundsInRoot().top
        assertTrue("$first is not above $second", firstTop < secondTop)
    }

    private fun field(description: String) = compose.onNodeWithContentDescription(description)

    private fun assertNoBookmark() {
        compose.onAllNodesWithContentDescription("Delete ", substring = true).assertCountEquals(0)
    }

    private fun hasEditableText(text: String) =
        SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString(text))
}
