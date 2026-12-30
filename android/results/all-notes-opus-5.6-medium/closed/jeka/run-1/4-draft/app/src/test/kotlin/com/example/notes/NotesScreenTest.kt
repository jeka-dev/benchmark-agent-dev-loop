package com.example.notes

import android.content.pm.ActivityInfo
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The whole application, from the screen to the database, on the JVM. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class NotesScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val field get() = compose.onNodeWithContentDescription("New note")

    private fun add(text: String) {
        field.performTextInput(text)
        compose.onNodeWithText("Add").performClick()
    }

    private fun waitForNote(text: String) =
        compose.waitUntilAtLeastOneExists(hasContentDescription("Delete $text"), 10_000)

    @Test
    fun isEmptyAtFirst() {
        compose.waitUntilAtLeastOneExists(hasText("No notes yet"), 10_000)
    }

    @Test
    fun addTrimsTheNoteAndEmptiesTheField() {
        add("  Buy milk ")
        waitForNote("Buy milk")
        compose.onNodeWithText("Buy milk").assertIsDisplayed()
        field.assertTextEquals("")
    }

    @Test
    fun addDoesNothingWhenBlank() {
        compose.waitUntilAtLeastOneExists(hasText("No notes yet"), 10_000)
        add("   ")
        compose.waitForIdle()
        field.assertTextEquals("   ")
        compose.onNodeWithText("No notes yet").assertIsDisplayed()
    }

    @Test
    fun newestIsAboveAndDeleteRemovesTheNote() {
        add("first")
        waitForNote("first")
        add("second")
        waitForNote("second")
        val first = compose.onNodeWithText("first").getUnclippedBoundsInRoot()
        val second = compose.onNodeWithText("second").getUnclippedBoundsInRoot()
        assertTrue(second.top < first.top)

        compose.onNodeWithContentDescription("Delete second").performClick()
        compose.waitUntilDoesNotExist(hasText("second"), 10_000)
        compose.onNodeWithText("first").assertIsDisplayed()
    }

    @Test
    fun newNoteIsVisibleWhenTheListIsLong() {
        for (i in 1..20) {
            add("note $i")
            waitForNote("note $i")
        }
        compose.onNodeWithText("note 20").assertIsDisplayed()
    }

    @Test
    fun typedTextIsKeptWhenTheActivityIsRecreated() {
        field.performTextInput("draft")
        compose.activityRule.scenario.recreate()
        field.assertTextEquals("draft")
    }

    private fun click(description: String) = compose.onNodeWithContentDescription(description).performClick()

    private fun waitForDescription(description: String) =
        compose.waitUntilAtLeastOneExists(hasContentDescription(description), 10_000)

    private fun top(text: String) = compose.onNodeWithText(text).getUnclippedBoundsInRoot().top

    @Test
    fun pinMovesTheNoteFirstAndUnpinMovesItBack() {
        for (text in listOf("first", "second")) {
            add(text)
            waitForNote(text)
        }
        click("Pin first")
        waitForDescription("Unpin first")
        compose.onNodeWithContentDescription("Pin first").assertDoesNotExist()
        compose.onNodeWithContentDescription("Pin second").assertIsDisplayed()
        compose.waitForIdle()
        assertTrue(top("first") < top("second"))

        click("Unpin first")
        waitForDescription("Pin first")
        compose.waitForIdle()
        assertTrue(top("second") < top("first"))
    }

    @Test
    fun pinnedNoteStaysVisibleWhenTheListIsLong() {
        for (i in 1..20) {
            add("note $i")
            waitForNote("note $i")
        }
        click("Pin note 18")
        waitForDescription("Unpin note 18")
        compose.waitForIdle()
        compose.onNodeWithText("note 18").assertIsDisplayed()
        assertTrue(top("note 18") < top("note 20"))
    }

    @Test
    fun newNoteIsVisibleBelowManyPinnedNotes() {
        val repository = (compose.activity.application as NotesApplication).repository
        runBlocking {
            for (i in 1..12) repository.add("note $i")
            repository.notes.first().items.forEach { repository.setPinned(it, true) }
        }
        waitForDescription("Unpin note 12")
        add("new")
        waitForNote("new")
        compose.waitForIdle()
        compose.onNodeWithText("new").assertIsDisplayed()
    }

    @Test
    fun sortButtonSwitchesTheOrder() {
        for (text in listOf("banana", "Cherry", "apple")) {
            add(text)
            waitForNote(text)
        }
        compose.onNodeWithText("Sort: newest").performClick()
        compose.waitUntilAtLeastOneExists(hasText("Sort: A-Z"), 10_000)
        compose.onNodeWithText("Sort: newest").assertDoesNotExist()
        assertTrue(top("apple") < top("banana") && top("banana") < top("Cherry"))

        compose.onNodeWithText("Sort: A-Z").performClick()
        compose.waitUntilAtLeastOneExists(hasText("Sort: newest"), 10_000)
        assertTrue(top("apple") < top("Cherry") && top("Cherry") < top("banana"))
    }

    @Test
    fun newNoteIsVisibleAtTheEndOfALongAlphabeticalList() {
        val repository = (compose.activity.application as NotesApplication).repository
        runBlocking {
            for (i in 10..30) repository.add("note $i")
            repository.switchOrder()
        }
        compose.waitUntilAtLeastOneExists(hasText("Sort: A-Z"), 10_000)
        waitForDescription("Pin note 10")
        add("zoo")
        waitForNote("zoo")
        compose.waitForIdle()
        compose.onNodeWithText("zoo").assertIsDisplayed()
    }

    /** Otherwise, a start by something else than the home screen opens a second screen, without the text being typed. */
    @Test
    fun startingAgainReusesTheScreen() {
        val activity = compose.activity
        val info = activity.packageManager.getActivityInfo(activity.componentName, 0)
        assertEquals(ActivityInfo.LAUNCH_SINGLE_TOP, info.launchMode)
    }
}
