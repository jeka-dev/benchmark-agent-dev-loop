package com.example.notes

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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

    private val field get() = compose.onNodeWithContentDescription("New note")

    private fun assertFieldText(text: String) {
        field.assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString(text)))
    }

    private fun add(text: String) {
        field.performTextInput(text)
        compose.onNodeWithText("Add").performClick()
    }

    private fun waitForNote(text: String) =
        compose.waitUntilExactlyOneExists(hasContentDescription("Delete $text"), 5_000)

    @Test
    fun `adds the trimmed note and empties the field`() {
        add("  Buy milk ")
        waitForNote("Buy milk")
        compose.onNodeWithText("Buy milk").assertIsDisplayed()
        assertFieldText("")
    }

    @Test
    fun `does nothing when the text is blank`() {
        add("   ")
        assertFieldText("   ")
        compose.onNodeWithContentDescription("Delete", substring = true).assertDoesNotExist()
    }

    @Test
    fun `shows the newest note first`() {
        add("one")
        waitForNote("one")
        add("two")
        waitForNote("two")
        assertTrue(top("two") < top("one"))
    }

    @Test
    fun `shows the note just added when the list is longer than the screen`() {
        for (i in 1..20) {
            add("note $i")
            waitForNote("note $i")
        }
        compose.onNodeWithText("note 20").assertIsDisplayed()
    }

    private fun top(text: String) = compose.onNodeWithText(text).getUnclippedBoundsInRoot().top

    @Test
    fun `pins and unpins the note`() {
        for (text in listOf("one", "two")) {
            add(text)
            waitForNote(text)
        }
        compose.onNodeWithContentDescription("Pin one").performClick()
        compose.waitUntilExactlyOneExists(hasContentDescription("Unpin one"), 5_000)
        compose.onNodeWithContentDescription("Pin one").assertDoesNotExist()
        assertTrue(top("one") < top("two"))

        compose.onNodeWithContentDescription("Unpin one").performClick()
        compose.waitUntilExactlyOneExists(hasContentDescription("Pin one"), 5_000)
        assertTrue(top("two") < top("one"))
    }

    @Test
    fun `stays at the top of a long list when a note is pinned, unpinned or added`() {
        for (i in 1..20) {
            add("note $i")
            waitForNote("note $i")
        }
        compose.onNodeWithContentDescription("Pin note 19").performClick()
        compose.waitUntilExactlyOneExists(hasContentDescription("Unpin note 19"), 5_000)
        compose.onNodeWithText("note 19").assertIsDisplayed()

        add("last")
        waitForNote("last")
        compose.onNodeWithText("note 19").assertIsDisplayed()
        compose.onNodeWithText("last").assertIsDisplayed()

        compose.onNodeWithContentDescription("Unpin note 19").performClick()
        compose.waitUntilExactlyOneExists(hasContentDescription("Pin note 19"), 5_000)
        compose.onNodeWithText("last").assertIsDisplayed()
    }

    @Test
    fun `deletes the note`() {
        add("Buy milk")
        waitForNote("Buy milk")
        add("Call Bob")
        waitForNote("Call Bob")
        compose.onNodeWithContentDescription("Delete Buy milk").performClick()
        compose.waitUntilDoesNotExist(hasText("Buy milk"), 5_000)
        compose.onNodeWithText("Call Bob").assertIsDisplayed()
    }
}
