package com.example.bookmarks

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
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
    private var scenario: ActivityScenario<MainActivity>? = null

    @Before
    fun startEmpty() = BookmarkStore(context).save(emptyList())

    @After
    fun close() {
        scenario?.close()
    }

    @Test
    fun savedBookmarkIsInTheList() {
        launch()
        compose.onNodeWithContentDescription("Title").performTextInput("Kotlin")
        compose.onNodeWithContentDescription("Address").performTextInput("https://kotlinlang.org")
        compose.onNodeWithText("Save").performClick()

        compose.onNodeWithText("Kotlin").assertIsDisplayed()
        compose.onNodeWithText("https://kotlinlang.org").assertIsDisplayed()
        compose.onNodeWithContentDescription("Delete Kotlin").assertIsDisplayed()
        assertField("Title", "")
        assertField("Address", "")
    }

    @Test
    fun invalidBookmarkIsReported() {
        launch()
        compose.onNodeWithText("Invalid bookmark").assertDoesNotExist()
        compose.onNodeWithContentDescription("Title").performTextInput("Kotlin")
        compose.onNodeWithContentDescription("Address").performTextInput("kotlinlang.org")
        compose.onNodeWithText("Save").performClick()

        compose.onNodeWithText("Invalid bookmark").assertIsDisplayed()
        compose.onNodeWithContentDescription("Delete Kotlin").assertDoesNotExist()
        assertField("Title", "Kotlin")
        assertField("Address", "kotlinlang.org")
    }

    @Test
    fun sharedTextFillsTheFields() {
        launch {
            action = Intent.ACTION_SEND
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Kotlin")
            putExtra(Intent.EXTRA_TEXT, "Have a look at https://kotlinlang.org it is nice")
        }

        assertField("Title", "Kotlin")
        assertField("Address", "https://kotlinlang.org")
        compose.onNodeWithContentDescription("Delete Kotlin").assertDoesNotExist()
    }

    @Test
    fun linkFillsTheFields() {
        val link = "bookmarks://add?title=Kotlin%20%26%20co&url=https%3A%2F%2Fkotlinlang.org%2F%3Fa%3D1%26b%3D2"
        launch {
            action = Intent.ACTION_VIEW
            addCategory(Intent.CATEGORY_BROWSABLE)
            data = Uri.parse(link)
            // As another application does: Android finds the screen from the link
            component = null
            component = resolveActivity(context.packageManager)
        }

        assertField("Title", "Kotlin & co")
        assertField("Address", "https://kotlinlang.org/?a=1&b=2")
        compose.onNodeWithContentDescription("Delete Kotlin & co").assertDoesNotExist()
    }

    @Test
    fun searchFiltersTheList() {
        BookmarkStore(context).save(listOf(news, kotlin))
        launch()
        compose.onNodeWithContentDescription("Search").performTextInput("KOTLINLANG")
        compose.onNodeWithText("Kotlin").assertIsDisplayed()
        compose.onNodeWithText("News").assertDoesNotExist()

        compose.onNodeWithContentDescription("Search").performTextClearance()
        compose.onNodeWithText("Kotlin").assertIsDisplayed()
        compose.onNodeWithText("News").assertIsDisplayed()
    }

    @Test
    fun favoritesComeFirstAndAreKept() {
        BookmarkStore(context).save(listOf(news, kotlin))
        launch()
        assertAbove("News", "Kotlin")
        compose.onNodeWithContentDescription("Favorite Kotlin").performClick()
        assertAbove("Kotlin", "News")

        scenario?.close()
        launch()
        assertAbove("Kotlin", "News")
        compose.onNodeWithContentDescription("Unfavorite Kotlin").performClick()
        compose.onNodeWithContentDescription("Favorite Kotlin").assertIsDisplayed()
        assertAbove("News", "Kotlin")
    }

    private val news = Bookmark(2, "News", "https://example.com")
    private val kotlin = Bookmark(1, "Kotlin", "https://kotlinlang.org")

    private fun assertAbove(first: String, second: String) {
        val (firstTop, secondTop) = listOf(first, second).map {
            compose.onNodeWithText(it).assertIsDisplayed().fetchSemanticsNode().positionInRoot.y
        }
        assertTrue("$first is above $second", firstTop < secondTop)
    }

    private fun launch(configure: Intent.() -> Unit = {}) {
        scenario = ActivityScenario.launch(Intent(context, MainActivity::class.java).apply(configure))
    }

    private fun assertField(name: String, expected: String) {
        compose.onNodeWithContentDescription(name).assert(
            SemanticsMatcher("contains exactly '$expected'") {
                it.config.getOrNull(SemanticsProperties.EditableText)?.text == expected
            },
        )
    }
}
