package com.example.notes

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The whole application, from the screen to the database, run on the JVM by Robolectric. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class NotesScreenTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val field get() = compose.onNodeWithContentDescription("New note")

    @After
    fun tearDown() = (compose.activity.application as NotesApplication).database.close()

    @Test
    fun `starts empty`() {
        compose.waitUntilExactlyOneExists(hasText("No notes yet"))
        assertFieldContains("")
    }

    @Test
    fun `adds the trimmed text and empties the field`() {
        add("  Buy milk ")
        compose.waitUntilExactlyOneExists(hasText("Buy milk"))
        assertFieldContains("")
        compose.onNodeWithContentDescription("Delete Buy milk").assertIsDisplayed()
    }

    @Test
    fun `does nothing when the text is blank`() {
        compose.waitUntilExactlyOneExists(hasText("No notes yet"))
        add("   ")
        compose.waitForIdle()
        assertFieldContains("   ")
        compose.onNodeWithText("No notes yet").assertIsDisplayed()
    }

    @Test
    fun `shows the newest at the top`() {
        addAndWait("Older")
        addAndWait("Newer")
        compose.waitForIdle()
        assertTrue(top("Newer") < top("Older"))
    }

    @Test
    fun `shows a note added to a list longer than the screen`() {
        for (i in 1..20) addAndWait("Note $i")
        compose.waitForIdle()
        compose.onNodeWithText("Note 20").assertIsDisplayed()
    }

    @Test
    fun `deletes the note of the button`() {
        addAndWait("Buy milk")
        addAndWait("Call Ann")
        compose.onNodeWithContentDescription("Delete Buy milk").performClick()
        compose.waitUntilDoesNotExist(hasContentDescription("Delete Buy milk"))
        compose.onAllNodesWithText("Buy milk").assertCountEquals(0)
        compose.onNodeWithText("Call Ann").assertIsDisplayed()
    }

    private fun add(text: String) {
        field.performTextInput(text)
        compose.onNodeWithText("Add").performClick()
    }

    private fun addAndWait(text: String) {
        add(text)
        compose.waitUntilExactlyOneExists(hasContentDescription("Delete $text"))
    }

    private fun top(text: String) = compose.onNodeWithText(text).fetchSemanticsNode().boundsInRoot.top

    private fun assertFieldContains(text: String) = assertEquals(
        text,
        field.fetchSemanticsNode().config.getOrNull(SemanticsProperties.EditableText)?.text,
    )
}
