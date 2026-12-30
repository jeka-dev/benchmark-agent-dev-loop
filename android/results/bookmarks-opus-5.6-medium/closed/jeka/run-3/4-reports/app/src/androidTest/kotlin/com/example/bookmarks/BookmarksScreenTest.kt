package com.example.bookmarks

import android.accessibilityservice.AccessibilityService
import android.app.ActivityManager
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.net.Uri
import android.os.SystemClock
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
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class BookmarksScreenTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    // The bookmarks outlive a run of the tests: each test only looks at its own, and deletes them.
    private val uniqueTitle = "Bookmark ${System.nanoTime()}"

    @After
    fun deleteTestBookmarks() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val dao = (context.applicationContext as BookmarksApplication).database.bookmarks()
        dao.newestFirst().first().filter { it.title.startsWith(uniqueTitle) }.forEach { dao.delete(it.id) }
    }

    @Test
    fun savedBookmarkIsInTheList() {
        val address = "https://example.com/${System.nanoTime()}"
        ActivityScenario.launch(MainActivity::class.java).use {
            save(uniqueTitle, address)

            compose.onNodeWithContentDescription("Delete $uniqueTitle").assertIsDisplayed()
            compose.onNodeWithText(uniqueTitle).assertIsDisplayed()
            compose.onNodeWithText(address).assertIsDisplayed()
            // Both fields are empty: only their label is left.
            compose.onNodeWithContentDescription("Title").assertTextContains("")
            compose.onNodeWithContentDescription("Address").assertTextContains("")
        }
    }

    @Test
    fun invalidBookmarkIsReported() {
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithText("Invalid bookmark").assertDoesNotExist()
            compose.onNodeWithContentDescription("Title").performTextInput(uniqueTitle)
            compose.onNodeWithContentDescription("Address").performTextInput("example.com")
            compose.onNodeWithText("Save").performClick()

            compose.onNodeWithText("Invalid bookmark").assertIsDisplayed()
            compose.onNodeWithContentDescription("Title").assertTextContains(uniqueTitle)
            compose.onNodeWithContentDescription("Address").assertTextContains("example.com")
            compose.onNodeWithContentDescription("Delete $uniqueTitle").assertDoesNotExist()
        }
    }

    @Test
    fun sharedTextFillsTheFields() {
        // No explicit activity: the manifest has to declare that the application receives it.
        val share = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .setPackage(InstrumentationRegistry.getInstrumentation().targetContext.packageName)
            .putExtra(Intent.EXTRA_SUBJECT, uniqueTitle)
            .putExtra(Intent.EXTRA_TEXT, "Read https://example.com/shared, then https://example.org")
        ActivityScenario.launch<MainActivity>(share).use {
            compose.onNodeWithContentDescription("Title").assertTextContains(uniqueTitle)
            compose.onNodeWithContentDescription("Address").assertTextContains("https://example.com/shared")
            compose.onNodeWithContentDescription("Delete $uniqueTitle").assertDoesNotExist()
        }
    }

    @Test
    fun linkFillsTheFields() {
        // No explicit activity: the manifest has to declare that the application opens it, from a browser too.
        val address = "https://example.com/linked?a=1&b=2"
        val link = Uri.parse("bookmarks://add?title=${Uri.encode("$uniqueTitle & é")}&url=${Uri.encode(address)}")
        val view = Intent(Intent.ACTION_VIEW, link)
            .addCategory(Intent.CATEGORY_BROWSABLE)
            .setPackage(InstrumentationRegistry.getInstrumentation().targetContext.packageName)
        ActivityScenario.launch<MainActivity>(view).use {
            compose.onNodeWithContentDescription("Title").assertTextContains("$uniqueTitle & é")
            compose.onNodeWithContentDescription("Address").assertTextContains(address)
            compose.onNodeWithContentDescription("Delete $uniqueTitle & é").assertDoesNotExist()
        }
    }

    @Test
    fun searchFiltersTheList() {
        ActivityScenario.launch(MainActivity::class.java).use {
            save("$uniqueTitle Apple", "https://example.com/fruit")
            save("$uniqueTitle Carrot", "https://example.com/vegetable")

            compose.onNodeWithContentDescription("Search").performTextInput("$uniqueTitle APPLE")

            compose.onNodeWithText("$uniqueTitle Apple").assertIsDisplayed()
            compose.onNodeWithText("$uniqueTitle Carrot").assertDoesNotExist()
        }
    }

    @Test
    fun favoritesComeFirst() {
        val older = "$uniqueTitle older"
        val newer = "$uniqueTitle newer"
        ActivityScenario.launch(MainActivity::class.java).use {
            save(older, "https://example.com/older")
            save(newer, "https://example.com/newer")
            compose.onNodeWithContentDescription("Search").performTextInput(uniqueTitle)
            assertAbove(newer, older)

            compose.onNodeWithContentDescription("Favorite $older").performClick()
            waitFor("Unfavorite $older")
            assertAbove(older, newer)

            compose.onNodeWithContentDescription("Unfavorite $older").performClick()
            waitFor("Favorite $older")
            assertAbove(newer, older)
        }
    }

    @Test
    fun turningThePhoneKeepsWhatIsTyped() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            compose.onNodeWithContentDescription("Title").performTextInput(uniqueTitle)
            compose.onNodeWithContentDescription("Address").performTextInput("https://example.com/typed")
            compose.onNodeWithContentDescription("Search").performTextInput("searched")

            fun isLandscape(): Boolean {
                var orientation = 0
                scenario.onActivity { orientation = it.resources.configuration.orientation }
                return orientation == Configuration.ORIENTATION_LANDSCAPE
            }
            assertTrue("The test starts in portrait", !isLandscape())
            scenario.onActivity { it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE }
            compose.waitUntil(timeoutMillis = 10_000) { isLandscape() }

            compose.onNodeWithContentDescription("Title").assertTextContains(uniqueTitle)
            compose.onNodeWithContentDescription("Address").assertTextContains("https://example.com/typed")
            compose.onNodeWithContentDescription("Search").assertTextContains("searched")
        }
    }

    @Test
    fun sharedTextReachesTheScreenAlreadyOpen() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            compose.onNodeWithContentDescription("Title").performTextInput("draft")

            // The user leaves the application, still open, for the browser.
            instrumentation.uiAutomation.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
            val deadline = SystemClock.uptimeMillis() + 10_000
            while (scenario.state != Lifecycle.State.CREATED && SystemClock.uptimeMillis() < deadline) SystemClock.sleep(50)
            assertEquals(Lifecycle.State.CREATED, scenario.state)

            // As the share sheet of a browser does, it asks for a task of its own.
            context.startActivity(
                Intent(Intent.ACTION_SEND)
                    .setType("text/plain")
                    .setPackage(context.packageName)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
                    .putExtra(Intent.EXTRA_SUBJECT, uniqueTitle)
                    .putExtra(Intent.EXTRA_TEXT, "https://example.com/shared")
            )

            compose.waitUntilExactlyOneExists(hasText(uniqueTitle), timeoutMillis = 20_000)
            compose.onNodeWithContentDescription("Address").assertTextContains("https://example.com/shared")
            val openScreens = context.getSystemService(ActivityManager::class.java).appTasks
                .sumOf { it.taskInfo.numActivities }
            assertEquals("A second screen was opened", 1, openScreens)
        }
    }

    @Test
    fun undoBringsBackTheDeletedBookmark() {
        val (first, second, third) = listOf("first", "second", "third").map { "$uniqueTitle $it" }
        ActivityScenario.launch(MainActivity::class.java).use {
            listOf(first, second, third).forEach { save(it, "https://example.com/${it.substringAfterLast(' ')}") }
            compose.onNodeWithContentDescription("Search").performTextInput(uniqueTitle)
            Espresso.closeSoftKeyboard()
            listOf(first, second).forEach {
                compose.onNodeWithContentDescription("Favorite $it").performClick()
                waitFor("Unfavorite $it")
            }

            compose.onNodeWithContentDescription("Delete $first").performClick()
            compose.waitUntilExactlyOneExists(hasText("Undo"), timeoutMillis = 5_000)
            compose.waitUntilDoesNotExist(hasContentDescription("Delete $first"), timeoutMillis = 5_000)
            compose.mainClock.advanceTimeBy(5_000)
            compose.onNodeWithText("Undo").assertIsDisplayed().performClick()

            waitFor("Unfavorite $first")
            assertAbove(second, first)
            assertAbove(first, third)
            compose.onNodeWithText("Undo").assertDoesNotExist()
        }
    }

    private fun save(title: String, address: String) {
        compose.onNodeWithContentDescription("Title").performTextInput(title)
        compose.onNodeWithContentDescription("Address").performTextInput(address)
        compose.onNodeWithText("Save").performClick()
        waitFor("Delete $title")
    }

    private fun waitFor(description: String) =
        compose.waitUntilExactlyOneExists(hasContentDescription(description), timeoutMillis = 5_000)

    private fun assertAbove(first: String, second: String) {
        fun top(title: String) = compose.onNodeWithText(title).fetchSemanticsNode().positionInRoot.y
        assertTrue("$first is not above $second", top(first) < top(second))
    }
}
