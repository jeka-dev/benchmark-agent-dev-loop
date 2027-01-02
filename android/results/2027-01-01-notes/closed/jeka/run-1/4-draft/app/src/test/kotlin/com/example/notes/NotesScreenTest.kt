package com.example.notes

import android.content.pm.ActivityInfo
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.AnnotatedString
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The whole application, from the screen to the database. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class NotesScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private fun type(text: String) = compose.onNodeWithContentDescription("New note").performTextInput(text)

    private fun clickAdd() = compose.onNodeWithText("Add").performClick()

    private fun add(text: String) {
        type(text)
        clickAdd()
        compose.waitUntilExactlyOneExists(hasContentDescription("Delete ${text.trim()}"), 5_000)
    }

    private fun assertField(text: String) {
        compose.onNodeWithContentDescription("New note")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString(text)))
    }

    private fun SemanticsNode.top() = boundsInRoot.top

    @Test
    fun addShowsTheTrimmedNoteAndEmptiesTheField() {
        add("  Buy milk ")
        compose.onNodeWithText("Buy milk").assertIsDisplayed()
        assertField("")
    }

    @Test
    fun addDoesNothingWhenTheTextIsBlank() {
        type("   ")
        clickAdd()
        compose.waitForIdle()
        assertField("   ")
        compose.onAllNodesWithContentDescription("Delete", substring = true).assertCountEquals(0)
    }

    @Test
    fun theNewestNoteIsAtTheTop() {
        add("First")
        add("Second")
        val first = compose.onNodeWithText("First").fetchSemanticsNode().top()
        val second = compose.onNodeWithText("Second").fetchSemanticsNode().top()
        assertTrue(second < first)
    }

    @Test
    fun aNewNoteIsVisibleWhenTheListIsLong() {
        (1..30).forEach { add("Note $it") }
        compose.onNodeWithText("Note 30").assertIsDisplayed()
    }

    @Test
    fun deleteRemovesTheNote() {
        add("Buy milk")
        add("Call Bob")
        compose.onNodeWithContentDescription("Delete Buy milk").performClick()
        compose.waitUntilDoesNotExist(hasText("Buy milk"), 5_000)
        compose.onNodeWithText("Call Bob").assertIsDisplayed()
    }

    @Test
    fun notesAndDraftSurviveRecreation() {
        add("Buy milk")
        type("Draft")
        compose.activityRule.scenario.recreate()
        compose.waitUntilExactlyOneExists(hasText("Buy milk"), 5_000)
        assertField("Draft")
    }

    private fun clickPin(from: String, to: String) {
        compose.onNodeWithContentDescription(from).performClick()
        compose.waitUntilExactlyOneExists(hasContentDescription(to), 5_000)
        compose.onAllNodesWithContentDescription(from).assertCountEquals(0)
    }

    private fun top(text: String) = compose.onNodeWithText(text).fetchSemanticsNode().top()

    @Test
    fun pinMovesTheNoteToTheTopAndUnpinMovesItBack() {
        add("First")
        add("Second")
        clickPin("Pin First", "Unpin First")
        assertTrue(top("First") < top("Second"))
        clickPin("Unpin First", "Pin First")
        assertTrue(top("Second") < top("First"))
    }

    @Test
    fun aNotePinnedFromTheTopOfALongListIsVisible() {
        (1..30).forEach { add("Note $it") }
        clickPin("Pin Note 28", "Unpin Note 28")
        compose.onNodeWithText("Note 28").assertIsDisplayed()
        assertTrue(top("Note 28") < top("Note 30"))
        clickPin("Unpin Note 28", "Pin Note 28")
        compose.onNodeWithText("Note 30").assertIsDisplayed()
    }

    @Test
    fun aNewNoteIsVisibleBelowManyPinnedOnes() {
        val dao = (compose.activity.application as NotesApplication).database.noteDao()
        runBlocking { (1..15).forEach { dao.insert(Note(text = "Note $it", pinned = true)) } }
        compose.waitUntilExactlyOneExists(hasContentDescription("Unpin Note 15"), 5_000)
        add("New")
        compose.onNodeWithText("New").assertIsDisplayed()
    }

    private fun clickSort(from: String, to: String) {
        compose.onNodeWithText(from).performClick()
        compose.waitUntilExactlyOneExists(hasText(to), 5_000)
        compose.onAllNodesWithText(from).assertCountEquals(0)
    }

    @Test
    fun theSortButtonSwitchesTheOrder() {
        compose.waitUntilExactlyOneExists(hasText("Sort: newest"), 5_000)
        add("apple")
        add("Banana")
        assertTrue(top("Banana") < top("apple"))
        clickSort("Sort: newest", "Sort: A-Z")
        assertTrue(top("apple") < top("Banana"))
        clickSort("Sort: A-Z", "Sort: newest")
        assertTrue(top("Banana") < top("apple"))
    }

    @Test
    fun aNewNoteIsVisibleInAlphabeticalOrderAndANewOrderIsShownFromItsStart() {
        (10..30).forEach { add("Note $it") }
        clickSort("Sort: newest", "Sort: A-Z")
        compose.onNodeWithText("Note 10").assertIsDisplayed()
        add("Zoo")
        compose.onNodeWithText("Zoo").assertIsDisplayed()
        add("Ant")
        compose.onNodeWithText("Ant").assertIsDisplayed()
        add("Zoo 2")
        clickSort("Sort: A-Z", "Sort: newest")
        compose.onNodeWithText("Zoo 2").assertIsDisplayed()
        compose.onNodeWithText("Ant").assertIsDisplayed()
    }

    /** Otherwise the launcher can open a second screen, above the one that has the text being typed. */
    @Test
    fun theScreenIsNotOpenedTwice() {
        val activity = compose.activity
        val info = activity.packageManager.getActivityInfo(activity.componentName, 0)
        assertEquals(ActivityInfo.LAUNCH_SINGLE_TOP, info.launchMode)
    }
}
