package com.example.bookmarks

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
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

        launchFromOutside(share).use {
            assertFieldHolds("Title", "Kotlin")
            assertFieldHolds("Address", "https://kotlinlang.org")
            compose.onNodeWithContentDescription("Delete Kotlin").assertDoesNotExist()
        }
    }

    @Test
    fun linkFillsTheFields() {
        val link = "bookmarks://add?title=Kotlin%20%26%20co&url=https%3A%2F%2Fkotlinlang.org%2F%3Fa%3D1%26b%3D2"

        launchFromOutside(Intent(Intent.ACTION_VIEW, Uri.parse(link)).addCategory(Intent.CATEGORY_BROWSABLE)).use {
            assertFieldHolds("Title", "Kotlin & co")
            assertFieldHolds("Address", "https://kotlinlang.org/?a=1&b=2")
            compose.onNodeWithContentDescription("Delete Kotlin & co").assertDoesNotExist()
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

    @Test
    fun turningThePhoneKeepsTheFieldsAndTheSearch() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            field("Title").performTextInput("Kotlin")
            field("Address").performTextInput("https://kotl")
            field("Search").performTextInput("lang")

            scenario.recreate()

            assertFieldHolds("Title", "Kotlin")
            assertFieldHolds("Address", "https://kotl")
            assertFieldHolds("Search", "lang")
        }
    }

    @Test
    fun textSharedWhileOpenFillsTheFields() {
        fun share(name: String) = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_SUBJECT, name)
            .putExtra(Intent.EXTRA_TEXT, "https://example.com/$name")

        // Opened by a first share: Android then takes the second one for the same launch.
        launchFromOutside(share("first")).use {
            assertFieldHolds("Title", "first")

            context.startActivity(toThisApplication(share("second")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))

            compose.waitUntilExactlyOneExists(hasContentDescription("Title") and hasText("second"), TIMEOUT)
            assertFieldHolds("Address", "https://example.com/second")
        }
    }

    @Test
    fun undoBringsTheBookmarkBack() {
        runBlocking {
            val dao = BookmarkDatabase.get(context).bookmarks()
            listOf("Oldest", "Middle", "Newest").forEach {
                dao.insert(Bookmark(title = it, address = "https://example.com/$it", favorite = true))
            }
        }
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitUntilExactlyOneExists(hasText("Middle"), TIMEOUT)
            compose.onNodeWithText("Undo").assertDoesNotExist()

            compose.onNodeWithContentDescription("Delete Middle").performClick()
            compose.waitUntilExactlyOneExists(hasText("Undo"), TIMEOUT)
            compose.waitUntilDoesNotExist(hasText("Middle"), TIMEOUT)

            compose.onNodeWithText("Undo").performClick()
            compose.waitUntilExactlyOneExists(hasContentDescription("Unfavorite Middle"), TIMEOUT)
            assertIsAbove("Newest", "Middle")
            assertIsAbove("Middle", "Oldest")
            compose.onNodeWithText("Undo").assertDoesNotExist()
        }
    }

    /** Finds the activity as another application does, from what the manifest declares. */
    private fun toThisApplication(intent: Intent): Intent {
        val target = context.packageManager
            .queryIntentActivities(Intent(intent).setPackage(context.packageName), PackageManager.MATCH_DEFAULT_ONLY)
            .single().activityInfo
        return Intent(intent).setComponent(ComponentName(target.packageName, target.name))
    }

    private fun launchFromOutside(intent: Intent) =
        ActivityScenario.launch<MainActivity>(toThisApplication(intent))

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
