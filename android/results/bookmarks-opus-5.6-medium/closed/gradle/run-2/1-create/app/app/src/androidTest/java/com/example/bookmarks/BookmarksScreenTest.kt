package com.example.bookmarks

import android.content.Context
import android.content.Intent
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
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

    private fun assertField(name: String, value: String) {
        compose.onNodeWithContentDescription(name).assert(
            SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString(value))
        )
    }
}
