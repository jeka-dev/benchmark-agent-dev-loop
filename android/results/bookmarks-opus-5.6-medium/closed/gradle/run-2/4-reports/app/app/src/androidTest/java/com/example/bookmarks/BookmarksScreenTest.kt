package com.example.bookmarks

import android.app.UiAutomation
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.AnnotatedString
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val TIMEOUT_MILLIS = 20_000L

@RunWith(AndroidJUnit4::class)
class BookmarksScreenTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Before
    fun startEmpty() {
        context.deleteDatabase(BookmarkStore.DATABASE_NAME)
    }

    @Test
    fun savedBookmarkIsInTheList() {
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithContentDescription("Title").performTextInput(" My page ")
            compose.onNodeWithContentDescription("Address").performTextInput(" https://example.com/page ")
            compose.onNodeWithText("Save").performClick()

            compose.onNodeWithText("My page").assertIsDisplayed()
            compose.onNodeWithText("https://example.com/page").assertIsDisplayed()
            compose.onNodeWithContentDescription("Delete My page").assertIsDisplayed()
            assertField("Title", "")
            assertField("Address", "")
        }
    }

    @Test
    fun invalidBookmarkIsReported() {
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithText("Invalid bookmark").assertDoesNotExist()
            compose.onNodeWithContentDescription("Title").performTextInput("My page")
            compose.onNodeWithContentDescription("Address").performTextInput("example.com")
            compose.onNodeWithText("Save").performClick()

            compose.onNodeWithText("Invalid bookmark").assertIsDisplayed()
            compose.onNodeWithContentDescription("Delete My page").assertDoesNotExist()
            assertField("Title", "My page")
            assertField("Address", "example.com")
        }
    }

    @Test
    fun sharedTextFillsTheFields() {
        // Without naming the activity: this also checks that the application accepts the text.
        val share = Intent(Intent.ACTION_SEND)
            .setPackage(context.packageName)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_SUBJECT, "Shared page")
            .putExtra(Intent.EXTRA_TEXT, "Look at https://example.com/shared and http://other.example")

        ActivityScenario.launch<MainActivity>(share).use {
            assertField("Title", "Shared page")
            assertField("Address", "https://example.com/shared")
            compose.onNodeWithContentDescription("Delete Shared page").assertDoesNotExist()
        }
    }

    @Test
    fun linkFillsTheFields() {
        // Without naming the activity: this also checks that the application opens the link.
        val link = "bookmarks://add?title=Caf%C3%A9%20%26%20tea" +
            "&url=https%3A%2F%2Fexample.com%2Fa%3Fb%3D1%26c%3D2"
        val view = Intent(Intent.ACTION_VIEW, Uri.parse(link))
            .setPackage(context.packageName)
            .addCategory(Intent.CATEGORY_BROWSABLE)

        ActivityScenario.launch<MainActivity>(view).use {
            assertField("Title", "Café & tea")
            assertField("Address", "https://example.com/a?b=1&c=2")
            compose.onNodeWithContentDescription("Delete Café & tea").assertDoesNotExist()
        }
    }

    @Test
    fun searchFiltersTheList() {
        ActivityScenario.launch(MainActivity::class.java).use {
            save("Kotlin", "https://kotlinlang.org")
            save("Weather", "https://weather.example")

            compose.onNodeWithContentDescription("Search").performTextInput("KOTLINLANG")
            compose.onNodeWithText("Kotlin").assertIsDisplayed()
            compose.onNodeWithText("Weather").assertDoesNotExist()

            compose.onNodeWithContentDescription("Search").performTextClearance()
            compose.onNodeWithText("Weather").assertIsDisplayed()
            assertAbove("Weather", "Kotlin")
        }
    }

    @Test
    fun favoritesComeFirstAndAreKept() {
        ActivityScenario.launch(MainActivity::class.java).use {
            save("Older", "https://older.example")
            save("Newer", "https://newer.example")
            assertAbove("Newer", "Older")

            compose.onNodeWithContentDescription("Favorite Older").performClick()
            assertAbove("Older", "Newer")
        }
        ActivityScenario.launch(MainActivity::class.java).use {
            assertAbove("Older", "Newer")

            compose.onNodeWithContentDescription("Unfavorite Older").performClick()
            compose.onNodeWithContentDescription("Favorite Older").assertIsDisplayed()
            assertAbove("Newer", "Older")
        }
    }

    @Test
    fun turningThePhoneKeepsWhatIsTyped() {
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            compose.onNodeWithContentDescription("Title").performTextInput("My page")
            compose.onNodeWithContentDescription("Address").performTextInput("https://exam")
            compose.onNodeWithContentDescription("Search").performTextInput("kot")
            val before = scenario.orientation()
            try {
                automation.setRotation(UiAutomation.ROTATION_FREEZE_90)
                compose.waitUntil(TIMEOUT_MILLIS) { scenario.orientation() != before }

                assertField("Title", "My page")
                assertField("Address", "https://exam")
                assertField("Search", "kot")
            } finally {
                automation.setRotation(UiAutomation.ROTATION_FREEZE_0)
                automation.setRotation(UiAutomation.ROTATION_UNFREEZE)
            }
        }
    }

    @Test
    fun textSharedWhileOpenFillsTheFields() {
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithContentDescription("Title").performTextInput("Before")
            compose.onNodeWithContentDescription("Address").performTextInput("https://before.example")

            context.startActivity(
                Intent(Intent.ACTION_SEND)
                    .setPackage(context.packageName)
                    .setType("text/plain")
                    .putExtra(Intent.EXTRA_SUBJECT, "Shared page")
                    .putExtra(Intent.EXTRA_TEXT, "https://example.com/shared")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )

            compose.waitUntil(TIMEOUT_MILLIS) {
                compose.onAllNodesWithText("Shared page").fetchSemanticsNodes().isNotEmpty()
            }
            assertField("Title", "Shared page")
            assertField("Address", "https://example.com/shared")
        }
    }

    @Test
    fun deletionCanBeUndone() {
        ActivityScenario.launch(MainActivity::class.java).use {
            save("Older", "https://older.example")
            save("Middle", "https://middle.example")
            save("Newer", "https://newer.example")
            compose.onNodeWithContentDescription("Favorite Middle").performClick()
            compose.onNodeWithContentDescription("Favorite Older").performClick()
            compose.onNodeWithText("Undo").assertDoesNotExist()

            compose.onNodeWithContentDescription("Delete Middle").performClick()
            compose.onNodeWithText("Middle").assertDoesNotExist()
            compose.mainClock.advanceTimeBy(5_000)
            compose.onNodeWithText("Undo").performClick()

            compose.onNodeWithContentDescription("Unfavorite Middle").assertIsDisplayed()
            assertAbove("Middle", "Older")
            assertAbove("Older", "Newer")
            compose.onNodeWithText("Undo").assertDoesNotExist()
        }
    }

    private fun ActivityScenario<MainActivity>.orientation(): Int {
        var orientation = Configuration.ORIENTATION_UNDEFINED
        onActivity { orientation = it.resources.configuration.orientation }
        return orientation
    }

    private fun save(title: String, address: String) {
        compose.onNodeWithContentDescription("Title").performTextInput(title)
        compose.onNodeWithContentDescription("Address").performTextInput(address)
        compose.onNodeWithText("Save").performClick()
    }

    private fun assertAbove(first: String, second: String) {
        val firstTop = compose.onNodeWithText(first).getUnclippedBoundsInRoot().top
        val secondTop = compose.onNodeWithText(second).getUnclippedBoundsInRoot().top
        assertTrue("$first is above $second", firstTop < secondTop)
    }

    private fun assertField(name: String, value: String) {
        compose.onNodeWithContentDescription(name).assert(
            SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString(value))
        )
    }
}
