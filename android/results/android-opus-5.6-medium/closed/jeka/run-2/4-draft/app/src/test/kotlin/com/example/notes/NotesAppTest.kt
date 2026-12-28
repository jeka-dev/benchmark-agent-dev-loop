package com.example.notes

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The whole application, from its screen to its database, on the JVM with Robolectric. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class NotesAppTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val field get() = compose.onNodeWithContentDescription("New note")

    private fun assertFieldContains(expected: String) {
        field.assert(
            SemanticsMatcher("contains '$expected'") {
                it.config.getOrNull(SemanticsProperties.EditableText)?.text == expected
            },
        )
    }

    private fun clickAdd() = compose.onNodeWithText("Add").performClick()

    private fun add(text: String) {
        field.performTextInput(text)
        clickAdd()
        compose.waitUntilAtLeastOneExists(hasContentDescription("Delete ${text.trim()}"), TIMEOUT)
    }

    private fun assertNoteCount(count: Int) {
        compose.onAllNodesWithContentDescription("Delete ", substring = true).assertCountEquals(count)
    }

    private fun assertIsAbove(upper: String, lower: String) {
        val upperBounds = compose.onNodeWithText(upper).getUnclippedBoundsInRoot()
        val lowerBounds = compose.onNodeWithText(lower).getUnclippedBoundsInRoot()
        assertTrue("$upper is above $lower", upperBounds.bottom <= lowerBounds.top)
    }

    @Test
    fun startsEmpty() {
        assertFieldContains("")
        assertNoteCount(0)
    }

    @Test
    fun addsTheTrimmedTextAndEmptiesTheField() {
        add("  Buy milk  ")
        compose.onNodeWithText("Buy milk").assertIsDisplayed()
        compose.onNodeWithContentDescription("Delete Buy milk").assertIsDisplayed()
        assertFieldContains("")
    }

    @Test
    fun doesNothingWhenTheTextIsBlank() {
        clickAdd()
        field.performTextInput("   ")
        clickAdd()
        assertFieldContains("   ")
        // The next note is the only one: the blank ones were not added before it.
        add("Buy milk")
        assertNoteCount(1)
    }

    @Test
    fun showsTheNewestFirst() {
        add("one")
        add("two")
        assertIsAbove("two", "one")
    }

    @Test
    fun showsAnAddedNoteEvenWhenTheListIsLongerThanTheScreen() {
        (1..15).forEach { add("note $it") }
        compose.onNodeWithText("note 15").assertIsDisplayed()
    }

    @Test
    fun deletesTheNote() {
        add("Buy milk")
        add("Call Bob")
        compose.onNodeWithContentDescription("Delete Buy milk").performClick()
        compose.waitUntilDoesNotExist(hasText("Buy milk"), TIMEOUT)
        compose.onNodeWithText("Call Bob").assertIsDisplayed()
        assertNoteCount(1)
    }

    @Test
    fun pinsAndUnpinsTheNote() {
        add("one")
        add("two")
        compose.onNodeWithContentDescription("Pin one").performClick()
        compose.waitUntilAtLeastOneExists(hasContentDescription("Unpin one"), TIMEOUT)
        compose.onNodeWithContentDescription("Pin one").assertDoesNotExist()
        compose.onNodeWithContentDescription("Pin two").assertIsDisplayed()
        assertIsAbove("one", "two")

        compose.onNodeWithContentDescription("Unpin one").performClick()
        compose.waitUntilAtLeastOneExists(hasContentDescription("Pin one"), TIMEOUT)
        compose.onNodeWithContentDescription("Unpin one").assertDoesNotExist()
        assertIsAbove("two", "one")
    }

    @Test
    fun showsANoteThatIsPinnedFromTheTopOfALongList() {
        (1..15).forEach { add("note $it") }
        compose.onNodeWithContentDescription("Pin note 14").performClick()
        compose.waitUntilAtLeastOneExists(hasContentDescription("Unpin note 14"), TIMEOUT)
        compose.onNodeWithText("note 14").assertIsDisplayed()
        assertIsAbove("note 14", "note 15")
    }

    @Test
    fun showsAnAddedNoteEvenBelowMorePinnedNotesThanTheScreenHolds() {
        (1..12).forEach {
            add("note $it")
            compose.onNodeWithContentDescription("Pin note $it").performClick()
            compose.waitUntilAtLeastOneExists(hasText("note $it"), TIMEOUT)
        }
        add("last")
        compose.onNodeWithText("last").assertIsDisplayed()
    }

    private fun switchSortOrder(from: String, to: String) {
        compose.onNodeWithText(from).performClick()
        compose.waitUntilAtLeastOneExists(hasText(to), TIMEOUT)
        compose.onNodeWithText(from).assertDoesNotExist()
    }

    @Test
    fun switchesTheOrderOfTheNotes() {
        add("Apple")
        add("banana")
        assertIsAbove("banana", "Apple")
        switchSortOrder("Sort: newest", "Sort: A-Z")
        assertIsAbove("Apple", "banana")
        switchSortOrder("Sort: A-Z", "Sort: newest")
        assertIsAbove("banana", "Apple")
    }

    @Test
    fun showsAnotherOrderFromItsTopAndAnAddedNoteAtItsPlace() {
        ('a'..'o').forEach { add("note $it") }
        switchSortOrder("Sort: newest", "Sort: A-Z")
        compose.onNodeWithText("note a").assertIsDisplayed()
        add("note z")
        compose.onNodeWithText("note z").assertIsDisplayed()
    }

    @Test
    fun keepsTheNotesAndTheDraftWhenTheActivityIsRecreated() {
        add("Buy milk")
        field.performTextInput("draft")
        compose.activityRule.scenario.recreate()
        compose.waitUntilAtLeastOneExists(hasText("Buy milk"), TIMEOUT)
        assertFieldContains("draft")
    }

    @Test
    fun continuesTheDraftWhereItWasWhenTheActivityIsRecreated() {
        field.performTextInput("Buy ")
        compose.activityRule.scenario.recreate()
        field.performTextInput("milk")
        assertFieldContains("Buy milk")
    }

    private companion object {
        const val TIMEOUT = 5_000L
    }
}
