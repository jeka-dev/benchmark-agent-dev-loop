package com.example.bookmarks

import android.content.Intent
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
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
        open(
            Intent(application, MainActivity::class.java)
                .setAction(Intent.ACTION_SEND)
                .setType("text/plain")
                .putExtra(Intent.EXTRA_SUBJECT, "Example")
                .putExtra(Intent.EXTRA_TEXT, "Look at https://example.com/a and https://example.com/b"),
        )

        assertField("Title", "Example")
        assertField("Address", "https://example.com/a")
        assertEquals(emptyList<Bookmark>(), savedBookmarks())
    }

    private fun open(intent: Intent = Intent(application, MainActivity::class.java)) {
        scenario = ActivityScenario.launch(intent)
    }

    private fun assertField(name: String, value: String) {
        compose.onNodeWithContentDescription(name).assertTextContains(value)
    }

    private fun savedBookmarks() = runBlocking { application.database.bookmarks().newestFirst().first() }

    private companion object {
        const val TIMEOUT = 5_000L
    }
}
