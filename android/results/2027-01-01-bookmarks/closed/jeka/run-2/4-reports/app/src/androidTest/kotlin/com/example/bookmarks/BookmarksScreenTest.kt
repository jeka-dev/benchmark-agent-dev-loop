package com.example.bookmarks

import android.app.UiAutomation
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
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

    @Test
    fun opensALink() {
        val link = Uri.parse("bookmarks://add?title=Caf%C3%A9%20%26%20bar&url=https%3A%2F%2Fexample.com%2F%3Fa%3D1%26b%3D2")
        // Without the class of the activity: the manifest has to declare the link.
        onScreen(Intent(Intent.ACTION_VIEW, link).setPackage(context.packageName)) {
            compose.onNodeWithContentDescription("Title").assertTextContains("Café & bar")
            compose.onNodeWithContentDescription("Address").assertTextContains("https://example.com/?a=1&b=2")
            compose.onNodeWithContentDescription("Delete Café & bar").assertDoesNotExist()
        }
    }

    @Test
    fun searchesTheBookmarks() = onScreen(Intent(context, MainActivity::class.java)) {
        save("Kotlin", "https://kotlinlang.org")
        save("My site", "https://example.com")

        compose.onNodeWithContentDescription("Search").performTextInput("EXAMPLE")
        compose.onNodeWithText("My site").assertIsDisplayed()
        compose.onNodeWithText("Kotlin").assertDoesNotExist()

        compose.onNodeWithContentDescription("Search").performTextClearance()
        compose.onNodeWithText("Kotlin").assertIsDisplayed()
    }

    @Test
    fun putsTheFavoritesFirst() = onScreen(Intent(context, MainActivity::class.java)) {
        save("Older", "https://example.com/1")
        save("Newer", "https://example.com/2")
        assertAbove("Newer", "Older")

        compose.onNodeWithContentDescription("Favorite Older").performClick()
        compose.waitUntilExactlyOneExists(hasContentDescription("Unfavorite Older"), TIMEOUT)
        assertAbove("Older", "Newer")

        compose.onNodeWithContentDescription("Unfavorite Older").performClick()
        compose.waitUntilExactlyOneExists(hasContentDescription("Favorite Older"), TIMEOUT)
        assertAbove("Newer", "Older")
    }

    @Test
    fun keepsWhatIsTypedWhenThePhoneTurns() = onScreen(Intent(context, MainActivity::class.java)) { scenario ->
        compose.onNodeWithContentDescription("Title").performTextInput("My site")
        compose.onNodeWithContentDescription("Address").performTextInput("https://exam")
        compose.onNodeWithContentDescription("Search").performTextInput("kotlin")

        val device = InstrumentationRegistry.getInstrumentation().uiAutomation
        device.setRotation(UiAutomation.ROTATION_FREEZE_90)
        try {
            compose.waitUntil(TIMEOUT) {
                var orientation = 0
                scenario.onActivity { orientation = it.resources.configuration.orientation }
                orientation == Configuration.ORIENTATION_LANDSCAPE
            }
            assertFieldContains("Title", "My site")
            assertFieldContains("Address", "https://exam")
            assertFieldContains("Search", "kotlin")

            // The cursor is kept too: what is typed next follows.
            compose.onNodeWithContentDescription("Search").performTextInput(" jvm")
            assertFieldContains("Search", "kotlin jvm")
        } finally {
            device.setRotation(UiAutomation.ROTATION_FREEZE_0)
            device.setRotation(UiAutomation.ROTATION_UNFREEZE)
        }
    }

    @Test
    fun showsTheFieldsOfATextSharedWhileTheListIsScrolled() {
        runBlocking {
            repeat(30) {
                BookmarkDatabase.get(context).bookmarks().save(BookmarkDraft("Site $it", "https://example.com/$it"))
            }
        }
        onScreen(Intent(context, MainActivity::class.java)) {
            compose.waitUntilExactlyOneExists(hasText("Site 29"), TIMEOUT)
            compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Site 0"))
            compose.onNodeWithContentDescription("Title").assertIsNotDisplayed()

            context.startActivity(
                Intent(context, MainActivity::class.java)
                    .setAction(Intent.ACTION_SEND)
                    .setType("text/plain")
                    .putExtra(Intent.EXTRA_SUBJECT, "Shared")
                    .putExtra(Intent.EXTRA_TEXT, "https://example.com/shared")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )

            compose.waitUntilExactlyOneExists(hasText("https://example.com/shared"), TIMEOUT)
            compose.onNodeWithContentDescription("Title").assertIsDisplayed().assertTextContains("Shared")
            compose.onNodeWithContentDescription("Address").assertIsDisplayed()
        }
    }

    @Test
    fun bringsADeletedBookmarkBack() = onScreen(Intent(context, MainActivity::class.java)) {
        save("First", "https://example.com/1")
        save("Second", "https://example.com/2")
        save("Third", "https://example.com/3")
        for (title in listOf("First", "Second", "Third")) {
            compose.onNodeWithContentDescription("Favorite $title").performClick()
            compose.waitUntilExactlyOneExists(hasContentDescription("Unfavorite $title"), TIMEOUT)
        }

        compose.onNodeWithContentDescription("Delete Second").performClick()
        compose.waitUntilDoesNotExist(hasText("Second"), TIMEOUT)
        compose.onNodeWithText("Undo").performClick()

        compose.waitUntilExactlyOneExists(hasContentDescription("Unfavorite Second"), TIMEOUT)
        assertAbove("Third", "Second")
        assertAbove("Second", "First")
    }

    private fun assertFieldContains(field: String, text: String) {
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasContentDescription(field))
        compose.onNodeWithContentDescription(field).assertTextContains(text)
    }

    private fun save(title: String, address: String) {
        compose.onNodeWithContentDescription("Title").performTextInput(title)
        compose.onNodeWithContentDescription("Address").performTextInput(address)
        compose.onNodeWithText("Save").performClick()
        compose.waitUntilExactlyOneExists(hasContentDescription("Delete $title"), TIMEOUT)
    }

    private fun assertAbove(first: String, second: String) {
        val (firstTop, secondTop) = listOf(first, second)
            .map { compose.onNodeWithText(it).getUnclippedBoundsInRoot().top }
        assertTrue("$first is not above $second", firstTop < secondTop)
    }

    private fun onScreen(intent: Intent, check: (ActivityScenario<MainActivity>) -> Unit) {
        ActivityScenario.launch<MainActivity>(intent).use(check)
    }

    private companion object {
        const val TIMEOUT = 5_000L
    }
}
