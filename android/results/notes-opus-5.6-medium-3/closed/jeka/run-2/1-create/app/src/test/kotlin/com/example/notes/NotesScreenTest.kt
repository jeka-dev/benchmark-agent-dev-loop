package com.example.notes

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.AnnotatedString
import androidx.test.ext.junit.runners.AndroidJUnit4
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

    private fun type(text: String) =
        compose.onNodeWithContentDescription("New note").performTextInput(text)

    private fun clickAdd() = compose.onNodeWithText("Add").performClick()

    private fun assertField(text: String) = compose.onNodeWithContentDescription("New note")
        .assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString(text)))

    private fun add(text: String) {
        type(text)
        clickAdd()
        compose.waitUntilExactlyOneExists(hasContentDescription("Delete $text"), 5_000)
    }

    private fun waitForNoNotes() =
        compose.waitUntilExactlyOneExists(hasText("No notes yet"), 5_000)

    @Test
    fun `adds a note, then empties the field`() {
        waitForNoNotes()
        type("  Buy milk ")
        clickAdd()
        compose.waitUntilExactlyOneExists(hasContentDescription("Delete Buy milk"), 5_000)
        compose.onNodeWithText("Buy milk").assertIsDisplayed()
        assertField("")
    }

    @Test
    fun `does nothing when the text is blank`() {
        waitForNoNotes()
        type("   ")
        clickAdd()
        compose.waitForIdle()
        waitForNoNotes()
        assertField("   ")
    }

    @Test
    fun `shows the newest first, and deletes a note`() {
        add("first")
        add("second")
        val top = { text: String -> compose.onNodeWithText(text).getUnclippedBoundsInRoot().top }
        assertTrue(top("second") < top("first"))

        compose.onNodeWithContentDescription("Delete second").performClick()
        compose.waitUntilDoesNotExist(hasText("second"), 5_000)
        compose.onNodeWithText("first").assertIsDisplayed()
    }

    @Test
    fun `shows the added note when the list was scrolled down`() {
        repeat(20) { add("note $it") }
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(19)
        add("last")
        compose.onNodeWithText("last").assertIsDisplayed()
    }
}
