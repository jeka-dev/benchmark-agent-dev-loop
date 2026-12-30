package com.example.bookmarks

import android.content.Context
import android.content.Intent
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.AnnotatedString
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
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

    private fun field(description: String) = compose.onNodeWithContentDescription(description)

    private fun assertNoBookmark() {
        compose.onAllNodesWithContentDescription("Delete ", substring = true).assertCountEquals(0)
    }

    private fun hasEditableText(text: String) =
        SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString(text))
}
