package com.example.bookmarks

import android.app.Activity
import android.app.UiAutomation
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.AnnotatedString
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import org.junit.After
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class BookmarksScreenTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()

    // Differs at each run, as the bookmarks stay on the device
    private val title = "Bookmark ${System.nanoTime()}"

    private var scenario: ActivityScenario<MainActivity>? = null

    @After
    fun closeScreen() {
        scenario?.close()
    }

    @Test
    fun savedBookmarkIsInTheList() {
        open(Intent(context, MainActivity::class.java))
        val address = "https://example.com/${System.nanoTime()}"

        compose.onNodeWithContentDescription("Title").performTextInput(" $title ")
        compose.onNodeWithContentDescription("Address").performTextInput(" $address ")
        compose.onNodeWithText("Save").performClick()

        compose.waitUntilExactlyOneExists(hasText(title), TIMEOUT)
        compose.onNodeWithText(title).assertIsDisplayed()
        compose.onNodeWithText(address).assertIsDisplayed()
        assertField("Title", "")
        assertField("Address", "")

        compose.onNodeWithContentDescription("Delete $title").performClick()
        compose.waitUntilDoesNotExist(hasText(title), TIMEOUT)
    }

    @Test
    fun invalidBookmarkIsReported() {
        open(Intent(context, MainActivity::class.java))

        compose.onNodeWithContentDescription("Title").performTextInput(title)
        compose.onNodeWithContentDescription("Address").performTextInput("example.com")
        compose.onNodeWithText("Save").performClick()

        compose.onNodeWithText("Invalid bookmark").assertIsDisplayed()
        assertField("Title", title)
        assertField("Address", "example.com")
        compose.onNode(hasContentDescription("Delete $title")).assertDoesNotExist()
    }

    @Test
    fun sharedTextFillsTheFields() {
        // Without the class of the activity, so that Android finds it from the manifest
        open(
            Intent(Intent.ACTION_SEND)
                .setPackage(context.packageName)
                .setType("text/plain")
                .putExtra(Intent.EXTRA_SUBJECT, title)
                .putExtra(Intent.EXTRA_TEXT, "Have a look at https://example.com/shared and http://example.org")
        )

        assertField("Title", title)
        assertField("Address", "https://example.com/shared")
        compose.onNode(hasContentDescription("Delete $title")).assertDoesNotExist()
    }

    @Test
    fun linkFillsTheFields() {
        val link = "bookmarks://add?title=${Uri.encode("$title & co")}&url=${Uri.encode("https://example.com/?a=1&b=2")}"
        open(
            Intent(Intent.ACTION_VIEW, Uri.parse(link))
                .setPackage(context.packageName)
                .addCategory(Intent.CATEGORY_BROWSABLE)
        )

        assertField("Title", "$title & co")
        assertField("Address", "https://example.com/?a=1&b=2")
        compose.onNode(hasContentDescription("Delete $title & co")).assertDoesNotExist()
    }

    @Test
    fun searchOnlyShowsTheMatchingBookmarks() {
        open(Intent(context, MainActivity::class.java))
        save("$title apple")
        save("$title pear")

        compose.onNodeWithContentDescription("Search").performTextInput("$title APPLE".uppercase())
        compose.waitUntilDoesNotExist(hasContentDescription("Delete $title pear"), TIMEOUT)
        compose.onNodeWithContentDescription("Delete $title apple").assertIsDisplayed()

        compose.onNodeWithContentDescription("Search").performTextClearance()
        compose.waitUntilExactlyOneExists(hasContentDescription("Delete $title pear"), TIMEOUT)

        delete("$title apple")
        delete("$title pear")
    }

    @Test
    fun favoriteComesFirst() {
        open(Intent(context, MainActivity::class.java))
        save("$title old")
        save("$title new")
        assertIsAbove("$title new", "$title old")

        compose.onNodeWithContentDescription("Favorite $title old").performClick()
        compose.waitUntilExactlyOneExists(hasContentDescription("Unfavorite $title old"), TIMEOUT)
        assertIsAbove("$title old", "$title new")

        compose.onNodeWithContentDescription("Unfavorite $title old").performClick()
        compose.waitUntilExactlyOneExists(hasContentDescription("Favorite $title old"), TIMEOUT)
        assertIsAbove("$title new", "$title old")

        delete("$title old")
        delete("$title new")
    }

    @Test
    fun turningThePhoneKeepsTheFieldsAndTheSearch() {
        open(Intent(context, MainActivity::class.java))
        compose.onNodeWithContentDescription("Title").performTextInput(title)
        compose.onNodeWithContentDescription("Address").performTextInput("https://exam")
        compose.onNodeWithContentDescription("Search").performTextInput("kotlin")

        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        try {
            automation.setRotation(UiAutomation.ROTATION_FREEZE_90)
            compose.waitUntil("The screen has turned", TIMEOUT) { isLandscape() }

            assertField("Title", title)
            assertField("Address", "https://exam")
            assertField("Search", "kotlin")
        } finally {
            automation.setRotation(UiAutomation.ROTATION_FREEZE_0)
            compose.waitUntil("The screen has turned back", TIMEOUT) { !isLandscape() }
            automation.setRotation(UiAutomation.ROTATION_UNFREEZE)
        }
    }

    @Test
    fun textSharedFromAnotherTaskFillsTheFieldsOfTheOpenApplication() {
        open(Intent(context, MainActivity::class.java))
        compose.onNodeWithContentDescription("Title").performTextInput("Typed before")
        val opened = resumedActivity()

        // Stands for the browser: an activity in a task of its own, that starts the share from there
        val browser = InstrumentationRegistry.getInstrumentation().startActivitySync(
            Intent(context, ComponentActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
        )
        try {
            browser.startActivity(
                Intent(Intent.ACTION_SEND)
                    .setPackage(context.packageName)
                    .setType("text/plain")
                    .putExtra(Intent.EXTRA_SUBJECT, title)
                    .putExtra(Intent.EXTRA_TEXT, "https://example.com/shared")
            )
            compose.waitUntilExactlyOneExists(hasEditableText(title), TIMEOUT)
            assertField("Title", title)
            assertField("Address", "https://example.com/shared")
            // Not in a second screen, that would leave the fields of the first one unchanged
            assertSame(opened, resumedActivity())
        } finally {
            browser.finishAndRemoveTask()
        }
    }

    @Test
    fun undoBringsTheDeletedBookmarkBack() {
        open(Intent(context, MainActivity::class.java))
        listOf("old", "middle", "new").forEach { save("$title $it") }
        listOf("old", "middle").forEach {
            compose.onNodeWithContentDescription("Favorite $title $it").performClick()
            compose.waitUntilExactlyOneExists(hasContentDescription("Unfavorite $title $it"), TIMEOUT)
        }

        delete("$title old")
        Thread.sleep(5_000)
        compose.onNodeWithText("Undo").assertIsDisplayed().performClick()

        compose.waitUntilExactlyOneExists(hasContentDescription("Unfavorite $title old"), TIMEOUT)
        assertIsAbove("$title middle", "$title old")
        assertIsAbove("$title old", "$title new")

        listOf("old", "middle", "new").forEach { delete("$title $it") }
    }

    private fun resumedActivity(): Activity {
        var activity: Activity? = null
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            activity = ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED).single()
        }
        return checkNotNull(activity)
    }

    private fun isLandscape(): Boolean {
        var orientation = Configuration.ORIENTATION_UNDEFINED
        scenario?.onActivity { orientation = it.resources.configuration.orientation }
        return orientation == Configuration.ORIENTATION_LANDSCAPE
    }

    private fun save(title: String) {
        compose.onNodeWithContentDescription("Title").performTextInput(title)
        compose.onNodeWithContentDescription("Address").performTextInput("https://example.com/${System.nanoTime()}")
        compose.onNodeWithText("Save").performClick()
        compose.waitUntilExactlyOneExists(hasText(title), TIMEOUT)
    }

    private fun delete(title: String) {
        compose.onNodeWithContentDescription("Delete $title").performClick()
        compose.waitUntilDoesNotExist(hasText(title), TIMEOUT)
    }

    private fun assertIsAbove(title: String, other: String) {
        fun top(text: String) = compose.onNodeWithText(text).fetchSemanticsNode().positionInRoot.y
        assertTrue("$title is above $other", top(title) < top(other))
    }

    private fun open(intent: Intent) {
        scenario = ActivityScenario.launch(intent)
    }

    private fun assertField(name: String, value: String) {
        compose.onNodeWithContentDescription(name).assert(hasEditableText(value))
    }

    private fun hasEditableText(value: String) =
        SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString(value))

    private companion object {
        const val TIMEOUT = 5_000L
    }
}
