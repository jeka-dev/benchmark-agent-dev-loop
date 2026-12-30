package com.example.bookmarks

import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class BookmarksScreenTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val application = ApplicationProvider.getApplicationContext<BookmarksApplication>()
    private val store = application.store

    @Before
    fun deleteBookmarks() {
        store.bookmarks.value.forEach { store.delete(it.id) }
    }

    @Test
    fun savedBookmarkIsListed() {
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithContentDescription("Title").performTextInput(" Kotlin ")
            compose.onNodeWithContentDescription("Address").performTextInput(" https://kotlinlang.org ")
            compose.onNodeWithText("Save").performClick()

            compose.onNodeWithText("Kotlin").assertIsDisplayed()
            compose.onNodeWithText("https://kotlinlang.org").assertIsDisplayed()
            compose.onNodeWithContentDescription("Delete Kotlin").assertIsDisplayed()
            compose.onNodeWithContentDescription("Title").assertTextEquals("")
            compose.onNodeWithContentDescription("Address").assertTextEquals("")
        }
    }

    @Test
    fun invalidBookmarkIsReported() {
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithText("Invalid bookmark").assertDoesNotExist()
            compose.onNodeWithContentDescription("Title").performTextInput("Kotlin")
            compose.onNodeWithContentDescription("Address").performTextInput("kotlinlang.org")
            compose.onNodeWithText("Save").performClick()

            compose.onNodeWithText("Invalid bookmark").assertIsDisplayed()
            compose.onNodeWithContentDescription("Title").assertTextEquals("Kotlin")
            compose.onNodeWithContentDescription("Address").assertTextEquals("kotlinlang.org")
            assertEquals(emptyList<Bookmark>(), store.bookmarks.value)
        }
    }

    @Test
    fun sharedTextFillsTheFields() {
        val share = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .setPackage(application.packageName)
            .putExtra(Intent.EXTRA_SUBJECT, "Kotlin")
            .putExtra(Intent.EXTRA_TEXT, "Have a look at https://kotlinlang.org today")
        // Goes through the intent filter, as the list of the applications to share with does.
        val component = share.resolveActivity(application.packageManager)
        assertNotNull(component)

        ActivityScenario.launch<MainActivity>(share.setComponent(component)).use {
            compose.onNodeWithContentDescription("Title").assertTextEquals("Kotlin")
            compose.onNodeWithContentDescription("Address").assertTextEquals("https://kotlinlang.org")
            assertEquals(emptyList<Bookmark>(), store.bookmarks.value)
        }
    }

    @Test
    fun linkFillsTheFields() {
        val link = "bookmarks://add?title=Kotlin%20%26%20Compose" +
            "&url=https%3A%2F%2Fkotlinlang.org%2F%3Fa%3D1%26b%3D2"
        val view = Intent(Intent.ACTION_VIEW, Uri.parse(link))
            .addCategory(Intent.CATEGORY_BROWSABLE)
            .setPackage(application.packageName)
        // Goes through the intent filter, as a link opened from another application does.
        val component = view.resolveActivity(application.packageManager)
        assertNotNull(component)

        ActivityScenario.launch<MainActivity>(view.setComponent(component)).use {
            compose.onNodeWithContentDescription("Title").assertTextEquals("Kotlin & Compose")
            compose.onNodeWithContentDescription("Address")
                .assertTextEquals("https://kotlinlang.org/?a=1&b=2")
            assertEquals(emptyList<Bookmark>(), store.bookmarks.value)
        }
    }

    @Test
    fun searchFiltersTheList() {
        store.add(NewBookmark("Kotlin", "https://kotlinlang.org"))
        store.add(NewBookmark("Gradle", "https://gradle.org"))
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithContentDescription("Search").performTextInput("KOTLINLANG")

            compose.onNodeWithText("Kotlin").assertIsDisplayed()
            compose.onNodeWithText("Gradle").assertDoesNotExist()

            compose.onNodeWithContentDescription("Search").performTextClearance()

            compose.onNodeWithText("Kotlin").assertIsDisplayed()
            compose.onNodeWithText("Gradle").assertIsDisplayed()
        }
    }

    @Test
    fun favoriteComesFirst() {
        store.add(NewBookmark("Kotlin", "https://kotlinlang.org"))
        store.add(NewBookmark("Gradle", "https://gradle.org"))
        ActivityScenario.launch(MainActivity::class.java).use {
            assertIsAbove("Gradle", "Kotlin")

            compose.onNodeWithContentDescription("Favorite Kotlin").performClick()
            compose.onNodeWithContentDescription("Unfavorite Kotlin").assertIsDisplayed()
            assertIsAbove("Kotlin", "Gradle")

            compose.onNodeWithContentDescription("Unfavorite Kotlin").performClick()
            compose.onNodeWithContentDescription("Favorite Kotlin").assertIsDisplayed()
            assertIsAbove("Gradle", "Kotlin")
        }
    }

    @Test
    fun rotationKeepsTheFieldsAndTheSearch() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            compose.onNodeWithContentDescription("Title").performTextInput("Kotlin")
            compose.onNodeWithContentDescription("Address").performTextInput("https://kotl")
            compose.onNodeWithContentDescription("Search").performTextInput("gradle")
            var before: MainActivity? = null
            scenario.onActivity {
                before = it
                it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            }
            compose.waitUntil(TIMEOUT) {
                var isRotated = false
                scenario.onActivity {
                    isRotated = it !== before &&
                        it.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
                }
                isRotated
            }

            compose.onNodeWithContentDescription("Title").assertTextEquals("Kotlin")
            compose.onNodeWithContentDescription("Address").assertTextEquals("https://kotl")
            compose.onNodeWithContentDescription("Search").assertTextEquals("gradle")
        }
    }

    @Test
    fun sharedTextFillsTheFieldsOfTheOpenScreen() {
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithContentDescription("Title").performTextInput("Gradle")
            compose.onNodeWithContentDescription("Address").performTextInput("https://gradle.org")

            application.startActivity(
                Intent(Intent.ACTION_SEND)
                    .setClass(application, MainActivity::class.java)
                    .setType("text/plain")
                    .putExtra(Intent.EXTRA_SUBJECT, "Kotlin")
                    .putExtra(Intent.EXTRA_TEXT, "https://kotlinlang.org")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            compose.waitUntil(TIMEOUT) {
                compose.onAllNodesWithText("Kotlin").fetchSemanticsNodes().isNotEmpty()
            }

            compose.onNodeWithContentDescription("Title").assertTextEquals("Kotlin")
            compose.onNodeWithContentDescription("Address").assertTextEquals("https://kotlinlang.org")
        }
    }

    @Test
    fun undoBringsTheDeletedBookmarkBack() {
        listOf("Gradle", "Kotlin", "Compose").forEach {
            store.add(NewBookmark(it, "https://$it.example", isFavorite = true))
        }
        val before = store.bookmarks.value
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithContentDescription("Delete Kotlin").performClick()
            compose.onNodeWithText("Kotlin").assertDoesNotExist()
            compose.mainClock.advanceTimeBy(5_000)
            compose.onNodeWithText("Undo").assertIsDisplayed().performClick()

            compose.onNodeWithContentDescription("Unfavorite Kotlin").assertIsDisplayed()
            assertIsAbove("Compose", "Kotlin")
            assertIsAbove("Kotlin", "Gradle")
            compose.onNodeWithText("Undo").assertDoesNotExist()
            assertEquals(before, store.bookmarks.value)
        }
    }

    private fun assertIsAbove(first: String, second: String) {
        val (firstTop, secondTop) = listOf(first, second).map {
            compose.onNodeWithText(it).fetchSemanticsNode().positionInRoot.y
        }
        assertTrue("$first is not above $second", firstTop < secondTop)
    }

    private companion object {
        const val TIMEOUT = 10_000L
    }
}
