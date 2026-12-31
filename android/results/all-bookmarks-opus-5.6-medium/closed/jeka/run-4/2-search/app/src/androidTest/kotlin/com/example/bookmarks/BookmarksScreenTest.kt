package com.example.bookmarks

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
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
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalTestApi::class)
class BookmarksScreenTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Before
    fun removeAllBookmarks() {
        BookmarkDatabase.get(context).clearAllTables()
    }

    @Test
    fun savedBookmarkIsInTheList() {
        ActivityScenario.launch(MainActivity::class.java).use {
            field("Title").performTextInput(" Kotlin ")
            field("Address").performTextInput(" https://kotlinlang.org ")
            compose.onNodeWithText("Save").performClick()

            compose.waitUntilExactlyOneExists(hasText("Kotlin"), TIMEOUT)
            compose.onNodeWithText("Kotlin").assertIsDisplayed()
            compose.onNodeWithText("https://kotlinlang.org").assertIsDisplayed()
            compose.onNodeWithContentDescription("Delete Kotlin").assertIsDisplayed()
            assertFieldHolds("Title", "")
            assertFieldHolds("Address", "")
        }
    }

    @Test
    fun invalidBookmarkIsReported() {
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithText("Invalid bookmark").assertDoesNotExist()
            field("Title").performTextInput("Kotlin")
            field("Address").performTextInput("kotlinlang.org")
            compose.onNodeWithText("Save").performClick()

            compose.onNodeWithText("Invalid bookmark").assertIsDisplayed()
            assertFieldHolds("Title", "Kotlin")
            assertFieldHolds("Address", "kotlinlang.org")
            compose.onNodeWithContentDescription("Delete Kotlin").assertDoesNotExist()
        }
    }

    @Test
    fun sharedTextFillsTheFields() {
        val share = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_SUBJECT, "Kotlin")
            .putExtra(Intent.EXTRA_TEXT, "Have a look at https://kotlinlang.org and https://example.com")
        // Found as the share sheet does, from what the manifest declares.
        val target = context.packageManager
            .queryIntentActivities(Intent(share).setPackage(context.packageName), 0)
            .single().activityInfo
        share.component = ComponentName(target.packageName, target.name)

        ActivityScenario.launch<MainActivity>(share).use {
            assertFieldHolds("Title", "Kotlin")
            assertFieldHolds("Address", "https://kotlinlang.org")
            compose.onNodeWithContentDescription("Delete Kotlin").assertDoesNotExist()
        }
    }

    @Test
    fun searchFiltersTheList() {
        insert("Kotlin", "Android")
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitUntilExactlyOneExists(hasText("Kotlin"), TIMEOUT)
            compose.onNodeWithText("Android").assertIsDisplayed()

            field("Search").performTextInput("KOTL")

            compose.onNodeWithText("Kotlin").assertIsDisplayed()
            compose.onNodeWithText("Android").assertDoesNotExist()
        }
    }

    @Test
    fun favoritesComeFirst() {
        insert("Oldest", "Newest")
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitUntilExactlyOneExists(hasText("Oldest"), TIMEOUT)
            assertIsAbove("Newest", "Oldest")

            compose.onNodeWithContentDescription("Favorite Oldest").performClick()
            compose.waitUntilExactlyOneExists(hasContentDescription("Unfavorite Oldest"), TIMEOUT)
            assertIsAbove("Oldest", "Newest")

            compose.onNodeWithContentDescription("Unfavorite Oldest").performClick()
            compose.waitUntilExactlyOneExists(hasContentDescription("Favorite Oldest"), TIMEOUT)
            assertIsAbove("Newest", "Oldest")
        }
    }

    private fun insert(vararg titles: String) = runBlocking {
        val dao = BookmarkDatabase.get(context).bookmarks()
        titles.forEach { dao.insert(Bookmark(title = it, address = "https://example.com")) }
    }

    private fun assertIsAbove(first: String, second: String) {
        val (firstTop, secondTop) = listOf(first, second)
            .map { compose.onNodeWithText(it).fetchSemanticsNode().positionInRoot.y }
        assertTrue("$first is above $second", firstTop < secondTop)
    }

    private fun field(name: String) = compose.onNodeWithContentDescription(name)

    private fun assertFieldHolds(name: String, value: String) {
        val text = field(name).fetchSemanticsNode().config[SemanticsProperties.EditableText]
        assertEquals(value, text.text)
    }

    private companion object {
        const val TIMEOUT = 5_000L
    }
}
