package com.example.bookmarks

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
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
