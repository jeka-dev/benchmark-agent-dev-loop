package com.example.bookmarks

import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class BookmarksScreenTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Before
    fun startWithoutBookmark() {
        BookmarkDatabase.get(context).clearAllTables()
    }

    @Test
    fun savesABookmark() = onScreen(Intent(context, MainActivity::class.java)) {
        compose.onNodeWithContentDescription("Title").performTextInput(" My site ")
        compose.onNodeWithContentDescription("Address").performTextInput(" https://example.com ")
        compose.onNodeWithText("Save").performClick()

        // The fields are empty again, so these texts can only be those of the list.
        compose.waitUntilExactlyOneExists(hasText("My site"), TIMEOUT)
        compose.onNodeWithText("My site").assertIsDisplayed()
        compose.onNodeWithText("https://example.com").assertIsDisplayed()
        compose.onNodeWithContentDescription("Delete My site").assertIsDisplayed()
    }

    @Test
    fun refusesAnInvalidBookmark() = onScreen(Intent(context, MainActivity::class.java)) {
        compose.onNodeWithContentDescription("Title").performTextInput("My site")
        compose.onNodeWithContentDescription("Address").performTextInput("example.com")
        compose.onNodeWithText("Save").performClick()

        compose.onNodeWithText("Invalid bookmark").assertIsDisplayed()
        compose.onNodeWithContentDescription("Title").assertTextContains("My site")
        compose.onNodeWithContentDescription("Address").assertTextContains("example.com")
        compose.onNodeWithContentDescription("Delete My site").assertDoesNotExist()
    }

    @Test
    fun receivesASharedText() {
        val share = Intent(context, MainActivity::class.java)
            .setAction(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_SUBJECT, "My site")
            .putExtra(Intent.EXTRA_TEXT, "Look at https://example.com/a, it is great")
        onScreen(share) {
            compose.onNodeWithContentDescription("Title").assertTextContains("My site")
            compose.onNodeWithContentDescription("Address").assertTextContains("https://example.com/a")
            compose.onNodeWithContentDescription("Delete My site").assertDoesNotExist()
        }
    }

    private fun onScreen(intent: Intent, check: () -> Unit) {
        ActivityScenario.launch<MainActivity>(intent).use { check() }
    }

    private companion object {
        const val TIMEOUT = 5_000L
    }
}
