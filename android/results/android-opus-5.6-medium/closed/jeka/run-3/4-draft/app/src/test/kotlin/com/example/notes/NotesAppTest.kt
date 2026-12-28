package com.example.notes

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The whole application, from the screen to the database, on the JVM with Robolectric. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class NotesAppTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun startsEmpty() {
        compose.waitUntilExactlyOneExists(hasText("No notes yet"), TIMEOUT)
        compose.onNodeWithContentDescription("New note").assertIsDisplayed()
        compose.onNodeWithText("Add").assertIsDisplayed()
    }

    @Test
    fun addShowsTheTrimmedNoteAndEmptiesTheField() {
        add("  Buy milk  ")
        waitForNote("Buy milk")
        compose.onNodeWithText("Buy milk").assertIsDisplayed()
        assertEquals("", fieldText())
    }

    @Test
    fun addDoesNothingWhenTheTextIsBlank() {
        add("   ")
        assertEquals("   ", fieldText())
        compose.waitUntilExactlyOneExists(hasText("No notes yet"), TIMEOUT)
    }

    @Test
    fun showsTheNewestNoteFirst() {
        listOf("One", "Two").forEach { add(it); waitForNote(it) }
        assertTrue(top("Two") < top("One"))
    }

    @Test
    fun revealsTheNewNoteWhenTheListIsLong() {
        (1..20).forEach { add("Note $it"); waitForNote("Note $it") }
        compose.onNodeWithText("Note 20").assertIsDisplayed()
    }

    @Test
    fun deleteRemovesTheNote() {
        listOf("One", "Two").forEach { add(it); waitForNote(it) }
        compose.onNodeWithContentDescription("Delete One").performClick()
        compose.waitUntilDoesNotExist(hasText("One"), TIMEOUT)
        compose.onNodeWithText("Two").assertIsDisplayed()
    }

    @Test
    fun pinMovesTheNoteFirstAndUnpinMovesItBack() {
        listOf("One", "Two").forEach { add(it); waitForNote(it) }

        compose.onNodeWithContentDescription("Pin One").performClick()
        compose.waitUntilExactlyOneExists(hasContentDescription("Unpin One"), TIMEOUT)
        compose.onNodeWithContentDescription("Pin One").assertDoesNotExist()
        compose.onNodeWithContentDescription("Pin Two").assertIsDisplayed()
        assertTrue(top("One") < top("Two"))

        compose.onNodeWithContentDescription("Unpin One").performClick()
        compose.waitUntilExactlyOneExists(hasContentDescription("Pin One"), TIMEOUT)
        assertTrue(top("Two") < top("One"))
    }

    @Test
    fun theListStaysAtTheTopWhenItsFirstNoteIsUnpinned() {
        (1..20).forEach { add("Note $it"); waitForNote("Note $it") }
        compose.onNodeWithContentDescription("Pin Note 20").performClick()
        compose.waitUntilExactlyOneExists(hasContentDescription("Unpin Note 20"), TIMEOUT)
        compose.onNodeWithContentDescription("Pin Note 19").performClick()
        compose.waitUntilExactlyOneExists(hasContentDescription("Unpin Note 19"), TIMEOUT)

        compose.onNodeWithContentDescription("Unpin Note 20").performClick()
        compose.waitUntilExactlyOneExists(hasContentDescription("Pin Note 20"), TIMEOUT)

        compose.onNodeWithText("Note 19").assertIsDisplayed()
        assertTrue(top("Note 19") < top("Note 20"))
    }

    @Test
    fun revealsTheNewNoteBelowManyPinnedOnes() {
        (1..15).forEach {
            add("Note $it")
            waitForNote("Note $it")
            compose.onNodeWithContentDescription("Pin Note $it").performClick()
            compose.waitForIdle()
        }
        add("New")
        waitForNote("New")
        compose.onNodeWithText("New").assertIsDisplayed()
    }

    @Test
    fun theSortButtonSwitchesTheOrder() {
        listOf("apple", "Banana").forEach { add(it); waitForNote(it) }
        compose.onNodeWithText("Sort: newest").assertIsDisplayed()
        assertTrue(top("Banana") < top("apple"))

        compose.onNodeWithText("Sort: newest").performClick()
        compose.waitUntilExactlyOneExists(hasText("Sort: A-Z"), TIMEOUT)
        compose.onNodeWithText("Sort: newest").assertDoesNotExist()
        assertTrue(top("apple") < top("Banana"))

        compose.onNodeWithText("Sort: A-Z").performClick()
        compose.waitUntilExactlyOneExists(hasText("Sort: newest"), TIMEOUT)
        assertTrue(top("Banana") < top("apple"))
    }

    @Test
    fun switchingTheOrderShowsTheTopOfTheListAndANewNoteIsRevealedInIt() {
        ('a'..'t').forEach { add("Note $it"); waitForNote("Note $it") }

        compose.onNodeWithText("Sort: newest").performClick()
        compose.waitUntilExactlyOneExists(hasText("Sort: A-Z"), TIMEOUT)
        compose.onNodeWithText("Note a").assertIsDisplayed()

        add("Note z")
        waitForNote("Note z")
        compose.onNodeWithText("Note z").assertIsDisplayed()
    }

    @Test
    fun keepsTheTextBeingTypedWhenTheActivityIsRecreated() {
        compose.onNodeWithContentDescription("New note").performTextInput("Draft")
        compose.activityRule.scenario.recreate()
        compose.waitForIdle()
        assertEquals("Draft", fieldText())
    }

    private fun add(text: String) {
        compose.onNodeWithContentDescription("New note").performTextInput(text)
        compose.onNodeWithText("Add").performClick()
    }

    private fun waitForNote(text: String) =
        compose.waitUntilExactlyOneExists(hasContentDescription("Delete $text"), TIMEOUT)

    private fun top(text: String) = compose.onNodeWithText(text).fetchSemanticsNode().boundsInRoot.top

    private fun fieldText() = compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.EditableText))
        .fetchSemanticsNode().config.getOrNull(SemanticsProperties.EditableText)?.text

    private companion object {
        const val TIMEOUT = 5_000L
    }
}
