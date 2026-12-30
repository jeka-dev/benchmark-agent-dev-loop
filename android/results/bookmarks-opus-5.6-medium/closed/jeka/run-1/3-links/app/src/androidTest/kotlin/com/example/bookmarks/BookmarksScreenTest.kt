package com.example.bookmarks

import android.content.Intent
import android.net.Uri
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BookmarksScreenTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val application = ApplicationProvider.getApplicationContext<BookmarksApplication>()
    private var scenario: ActivityScenario<MainActivity>? = null

    @Before
    fun startEmpty() = runBlocking { application.bookmarkDao.deleteAll() }

    @After
    fun close() {
        scenario?.close()
    }

    @Test
    fun savedBookmarkIsInTheList() {
        launch(Intent(application, MainActivity::class.java))

        compose.onNodeWithContentDescription("Title").performTextInput(" Kotlin ")
        compose.onNodeWithContentDescription("Address").performTextInput(" https://kotlinlang.org ")
        compose.onNodeWithText("Save").performClick()

        waitForText("Kotlin")
        compose.onNodeWithText("Kotlin").assertIsDisplayed()
        compose.onNodeWithText("https://kotlinlang.org").assertIsDisplayed()
        compose.onNodeWithContentDescription("Delete Kotlin").assertIsDisplayed()
        assertField("Title", "")
        assertField("Address", "")
    }

    @Test
    fun invalidBookmarkIsRefused() {
        launch(Intent(application, MainActivity::class.java))

        compose.onNodeWithContentDescription("Title").performTextInput("Kotlin")
        compose.onNodeWithContentDescription("Address").performTextInput("kotlinlang.org")
        compose.onNodeWithText("Save").performClick()

        compose.onNodeWithText("Invalid bookmark").assertIsDisplayed()
        assertField("Title", "Kotlin")
        assertField("Address", "kotlinlang.org")
        assertNothingSaved()
    }

    @Test
    fun sharedTextFillsTheFields() {
        // Without the name of the activity: it is found from its intent filter, as when another app shares.
        launch(
            Intent(Intent.ACTION_SEND)
                .setPackage(application.packageName)
                .setType("text/plain")
                .putExtra(Intent.EXTRA_SUBJECT, "Kotlin")
                .putExtra(Intent.EXTRA_TEXT, "Have a look at https://kotlinlang.org and http://example.com"),
        )

        assertField("Title", "Kotlin")
        assertField("Address", "https://kotlinlang.org")
        assertNothingSaved()
    }

    @Test
    fun linkFillsTheFields() {
        // Without the name of the activity, as for a link opened by a browser.
        launch(
            Intent(
                Intent.ACTION_VIEW,
                Uri.parse("bookmarks://add?title=Caf%C3%A9%20%26%20co&url=https%3A%2F%2Fexample.com%2F%3Fa%3D1%26b%3D2"),
            )
                .addCategory(Intent.CATEGORY_BROWSABLE)
                .setPackage(application.packageName),
        )

        assertField("Title", "Café & co")
        assertField("Address", "https://example.com/?a=1&b=2")
        assertNothingSaved()
    }

    @Test
    fun searchFiltersTheList() {
        saveBeforeStart("Kotlin", "Android")
        launch(Intent(application, MainActivity::class.java))
        waitForText("Kotlin")

        compose.onNodeWithContentDescription("Search").performTextInput("kOT")

        compose.onNodeWithText("Kotlin").assertIsDisplayed()
        compose.onNodeWithText("Android").assertDoesNotExist()

        compose.onNodeWithContentDescription("Search").performTextClearance()

        compose.onNodeWithText("Android").assertIsDisplayed()
    }

    @Test
    fun favoriteComesFirst() {
        saveBeforeStart("Older", "Newer")
        launch(Intent(application, MainActivity::class.java))
        waitForText("Older")
        assertTrue(top("Newer") < top("Older"))

        compose.onNodeWithContentDescription("Favorite Older").performClick()
        waitForDescription("Unfavorite Older")
        assertTrue(top("Older") < top("Newer"))

        compose.onNodeWithContentDescription("Unfavorite Older").performClick()
        waitForDescription("Favorite Older")
        assertTrue(top("Newer") < top("Older"))
    }

    private fun saveBeforeStart(vararg titles: String) = runBlocking {
        titles.forEach { application.bookmarkDao.insert(Bookmark(title = it, address = "https://example.com")) }
    }

    private fun waitForText(text: String) =
        compose.waitUntil(5_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    private fun waitForDescription(description: String) = compose.waitUntil(5_000) {
        compose.onAllNodesWithContentDescription(description).fetchSemanticsNodes().isNotEmpty()
    }

    private fun top(text: String) = compose.onNodeWithText(text).fetchSemanticsNode().boundsInRoot.top

    private fun launch(intent: Intent) {
        scenario = ActivityScenario.launch(intent)
    }

    private fun assertField(description: String, expected: String) {
        compose.onNodeWithContentDescription(description).assert(
            SemanticsMatcher("the field holds '$expected'") {
                it.config.getOrNull(SemanticsProperties.EditableText)?.text == expected
            },
        )
    }

    private fun assertNothingSaved() = runBlocking {
        assertEquals(emptyList<Bookmark>(), application.bookmarkDao.observeAll().first())
    }
}
