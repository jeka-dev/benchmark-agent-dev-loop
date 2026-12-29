package com.example.notes

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Drives the whole application on the JVM, with Robolectric. */
@RunWith(AndroidJUnit4::class)
class NotesScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val field get() = compose.onNodeWithContentDescription("New note")

    private fun fieldContains(text: String) =
        SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString(text))

    private fun add(text: String) {
        field.performTextInput(text)
        compose.onNodeWithText("Add").performClick()
    }

    private fun waitForNote(text: String) = compose.waitUntil(TIMEOUT) {
        compose.onAllNodes(hasContentDescription("Delete $text")).fetchSemanticsNodes().size == 1
    }

    /** The notes are loaded asynchronously, and the message only shows afterwards. */
    private fun waitUntilEmpty() = compose.waitUntil(TIMEOUT) {
        compose.onAllNodes(hasText("No notes yet")).fetchSemanticsNodes().size == 1
    }

    @Test
    fun `the application starts empty`() {
        waitUntilEmpty()
        field.assert(fieldContains(""))
    }

    @Test
    fun `adding shows the trimmed note and empties the field`() {
        add("  Buy milk ")
        waitForNote("Buy milk")
        compose.onNodeWithText("Buy milk").assertIsDisplayed()
        field.assert(fieldContains(""))
    }

    @Test
    fun `adding a blank text leaves the field as it is`() {
        waitUntilEmpty()
        add("   ")
        field.assert(fieldContains("   "))
        compose.onNodeWithText("No notes yet").assertIsDisplayed()
    }

    @Test
    fun `the newest note is above the others`() {
        add("Older")
        waitForNote("Older")
        add("Newer")
        waitForNote("Newer")
        compose.waitForIdle()
        val newer = compose.onNodeWithText("Newer").getUnclippedBoundsInRoot()
        val older = compose.onNodeWithText("Older").getUnclippedBoundsInRoot()
        assertTrue(newer.bottom <= older.top)
    }

    @Test
    fun `a new note is scrolled to when the list is longer than the screen`() {
        for (i in 1..20) {
            add("Note $i")
            waitForNote("Note $i")
            compose.onNodeWithText("Note $i").assertIsDisplayed()
        }
    }

    @Test
    fun `the delete button deletes its note only`() {
        add("Buy milk")
        waitForNote("Buy milk")
        add("Call mum")
        waitForNote("Call mum")

        compose.onNodeWithContentDescription("Delete Buy milk").performClick()

        compose.waitUntil(TIMEOUT) {
            compose.onAllNodes(hasText("Buy milk")).fetchSemanticsNodes().isEmpty()
        }
        compose.onNodeWithText("Call mum").assertIsDisplayed()
    }

    private fun clickAndWaitFor(clicked: String, expected: String) {
        compose.onNodeWithContentDescription(clicked).performClick()
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodes(hasContentDescription(expected)).fetchSemanticsNodes().size == 1
        }
        compose.waitForIdle()
    }

    private fun assertAbove(upper: String, lower: String) {
        val upperBounds = compose.onNodeWithText(upper).getUnclippedBoundsInRoot()
        val lowerBounds = compose.onNodeWithText(lower).getUnclippedBoundsInRoot()
        assertTrue(upperBounds.bottom <= lowerBounds.top)
    }

    @Test
    fun `pinning moves the note to the top, and unpinning moves it back`() {
        for (text in listOf("Older", "Newer")) {
            add(text)
            waitForNote(text)
        }

        clickAndWaitFor("Pin Older", "Unpin Older")
        assertAbove("Older", "Newer")
        compose.onNodeWithContentDescription("Pin Newer").assertIsDisplayed()

        clickAndWaitFor("Unpin Older", "Pin Older")
        assertAbove("Newer", "Older")
    }

    @Test
    fun `a pinned note is visible at the top of a list longer than the screen`() {
        for (i in 1..12) {
            add("Note $i")
            waitForNote("Note $i")
        }
        compose.waitForIdle()

        clickAndWaitFor("Pin Note 10", "Unpin Note 10")

        compose.onNodeWithText("Note 10").assertIsDisplayed()
        assertAbove("Note 10", "Note 12")
    }

    @Test
    fun `a new note is scrolled to below many pinned notes`() {
        val application = compose.activity.application as NotesApplication
        runBlocking {
            for (i in 1..12) {
                application.database.noteDao().insert(Note(text = "Note $i", pinned = true))
            }
        }
        waitForNote("Note 12")
        compose.waitForIdle()

        add("New")
        waitForNote("New")
        compose.waitForIdle()
        compose.onNodeWithText("New").assertIsDisplayed()
    }

    private fun waitForText(text: String) {
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodes(hasText(text)).fetchSemanticsNodes().size == 1
        }
        compose.waitForIdle()
    }

    @Test
    fun `the sort button switches the order, which is kept when the screen is recreated`() {
        for (text in listOf("apple", "Banana")) {
            add(text)
            waitForNote(text)
        }
        waitForText("Sort: newest")
        assertAbove("Banana", "apple")

        compose.onNodeWithText("Sort: newest").performClick()
        waitForText("Sort: A-Z")
        assertAbove("apple", "Banana")

        compose.activityRule.scenario.recreate()
        waitForText("Sort: A-Z")
        assertAbove("apple", "Banana")

        compose.onNodeWithText("Sort: A-Z").performClick()
        waitForText("Sort: newest")
        assertAbove("Banana", "apple")
    }

    @Test
    fun `changing the order shows the top of the list`() {
        for (i in 10..30) {
            add("Note $i")
            waitForNote("Note $i")
        }
        waitForText("Sort: newest")

        compose.onNodeWithText("Sort: newest").performClick()
        waitForText("Sort: A-Z")

        compose.onNodeWithText("Note 10").assertIsDisplayed()
    }

    /** Recreating goes through the saved state, as a rotation and a restored process do. */
    @Test
    fun `the text being typed is kept when the activity is recreated`() {
        field.performTextInput(" Buy mi")

        compose.activityRule.scenario.recreate()
        field.assert(fieldContains(" Buy mi"))

        compose.onNodeWithText("Add").performClick()
        waitForNote("Buy mi")
        field.assert(fieldContains(""))
    }

    private companion object {
        const val TIMEOUT = 10_000L
    }
}
