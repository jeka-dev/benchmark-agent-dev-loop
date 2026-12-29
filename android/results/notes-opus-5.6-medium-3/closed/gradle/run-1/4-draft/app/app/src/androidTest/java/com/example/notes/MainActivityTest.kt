package com.example.notes

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.AnnotatedString
import androidx.datastore.preferences.core.edit
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.notes.data.Note
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith

/** Uses the whole application, from the screen to the database. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class MainActivityTest {

    /** Runs before the activity starts. */
    @get:Rule(order = 0)
    val emptyStorage = object : ExternalResource() {
        override fun before() {
            val application = ApplicationProvider.getApplicationContext<NotesApplication>()
            application.database.clearAllTables()
            runBlocking { application.settingsDataStore.edit { it.clear() } }
        }
    }

    @get:Rule(order = 1)
    val rule = createAndroidComposeRule<MainActivity>()

    private val field get() = rule.onNodeWithContentDescription("New note")

    @Test
    fun theApplicationIsEmptyAtFirst() {
        assertField("")
        rule.onAllNodesWithContentDescription("Delete", substring = true).assertCountEquals(0)
    }

    @Test
    fun addingANoteShowsItAndEmptiesTheField() {
        add("  Buy milk ")

        rule.onNodeWithText("Buy milk").assertIsDisplayed()
        rule.onNodeWithContentDescription("Delete Buy milk").assertIsDisplayed()
        assertField("")
    }

    @Test
    fun addingABlankTextDoesNothing() {
        field.performTextInput("   ")
        rule.onNodeWithText("Add").performClick()
        rule.waitForIdle()

        assertField("   ")
        rule.onAllNodesWithContentDescription("Delete", substring = true).assertCountEquals(0)
    }

    @Test
    fun theDeleteButtonDeletesItsNote() {
        add("Buy milk")
        add("Call Bob")

        rule.onNodeWithContentDescription("Delete Buy milk").performClick()

        rule.waitUntilDoesNotExist(hasText("Buy milk"), TIMEOUT)
        rule.onNodeWithText("Call Bob").assertIsDisplayed()
    }

    /** As after a rotation, or when Android restores the application after stopping its process. */
    @Test
    fun theTextBeingTypedIsKeptWhenTheActivityIsRestored() {
        field.performTextInput(" Buy mi")

        rule.activityRule.scenario.recreate()

        assertField(" Buy mi")
        field.performTextInput("lk")
        rule.onNodeWithText("Add").performClick()
        rule.waitUntilExactlyOneExists(hasContentDescription("Delete Buy milk"), TIMEOUT)
        assertField("")
    }

    @Test
    fun theNotesAreStillThereWhenTheActivityIsStartedAgain() {
        add("Buy milk")

        rule.activityRule.scenario.recreate()

        rule.waitUntilExactlyOneExists(hasText("Buy milk"), TIMEOUT)
    }

    @Test
    fun aNewNoteIsVisibleAtTheTopOfALongList() {
        seed(count = 19)
        add("Note 19")

        rule.onNodeWithText("Note 19").assertIsDisplayed()
        assertTrue(top("Note 19") < top("Note 18"))
    }

    @Test
    fun aPinnedNoteMovesToTheTopAndBack() {
        add("Buy milk")
        add("Call Bob")

        rule.onNodeWithContentDescription("Pin Buy milk").performClick()
        rule.waitUntilExactlyOneExists(hasContentDescription("Unpin Buy milk"), TIMEOUT)
        rule.onNodeWithContentDescription("Pin Buy milk").assertDoesNotExist()
        assertTrue(top("Buy milk") < top("Call Bob"))

        rule.onNodeWithContentDescription("Unpin Buy milk").performClick()
        rule.waitUntilExactlyOneExists(hasContentDescription("Pin Buy milk"), TIMEOUT)
        assertTrue(top("Call Bob") < top("Buy milk"))
    }

    @Test
    fun aNotePinnedInALongListIsVisibleAtTheTop() {
        seed(count = 20)

        rule.onNodeWithContentDescription("Pin Note 15").performClick()

        rule.waitUntilExactlyOneExists(hasContentDescription("Unpin Note 15"), TIMEOUT)
        rule.onNodeWithText("Note 15").assertIsDisplayed()
        assertTrue(top("Note 15") < top("Note 19"))
    }

    @Test
    fun aNewNoteIsVisibleBelowManyPinnedNotes() {
        seed(count = 20, pinned = true)

        add("New")

        rule.onNodeWithText("New").assertIsDisplayed()
    }

    @Test
    fun theSortButtonSwitchesTheOrder() {
        waitForText("Sort: newest")
        add("apple")
        add("Banana")
        assertTrue(top("Banana") < top("apple"))

        rule.onNodeWithText("Sort: newest").performClick()
        waitForText("Sort: A-Z")
        rule.onNodeWithText("Sort: newest").assertDoesNotExist()
        assertTrue(top("apple") < top("Banana"))

        rule.activityRule.scenario.recreate()
        waitForText("Sort: A-Z")

        rule.onNodeWithText("Sort: A-Z").performClick()
        waitForText("Sort: newest")
        assertTrue(top("Banana") < top("apple"))
    }

    @Test
    fun aNewNoteIsVisibleFarInTheAlphabeticalOrder() {
        seed(count = 20)
        rule.onNodeWithText("Sort: newest").performClick()
        waitForText("Sort: A-Z")
        rule.onNodeWithText("Note 0").assertIsDisplayed()

        add("Zebra")

        rule.onNodeWithText("Zebra").assertIsDisplayed()
    }

    private fun waitForText(text: String) = rule.waitUntilExactlyOneExists(hasText(text), TIMEOUT)

    /** Adds "Note 0", "Note 1"... directly to the database. */
    private fun seed(count: Int, pinned: Boolean = false) {
        val dao = ApplicationProvider.getApplicationContext<NotesApplication>().database.noteDao()
        runBlocking { repeat(count) { dao.insert(Note(text = "Note $it", pinned = pinned)) } }
        rule.waitUntilExactlyOneExists(hasText("Note ${count - 1}"), TIMEOUT)
    }

    private fun top(text: String) = rule.onNodeWithText(text).fetchSemanticsNode().positionInRoot.y

    private fun add(text: String) {
        field.performTextInput(text)
        rule.onNodeWithText("Add").performClick()
        rule.waitUntilExactlyOneExists(hasContentDescription("Delete ${text.trim()}"), TIMEOUT)
    }

    private fun assertField(expected: String) {
        val actual = field.fetchSemanticsNode().config.getOrNull(SemanticsProperties.EditableText)
        assertEquals(AnnotatedString(expected), actual)
    }

    private companion object {
        const val TIMEOUT = 5_000L
    }
}
