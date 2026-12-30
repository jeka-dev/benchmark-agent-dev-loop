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

    @Test
    fun `the application starts empty`() {
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodes(hasText("No notes yet")).fetchSemanticsNodes().isNotEmpty()
        }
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

    private companion object {
        const val TIMEOUT = 10_000L
    }
}
