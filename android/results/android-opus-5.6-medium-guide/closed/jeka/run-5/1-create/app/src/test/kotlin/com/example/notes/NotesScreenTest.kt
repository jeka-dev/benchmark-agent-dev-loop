package com.example.notes

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The whole application, from the screen to the database. */
@RunWith(AndroidJUnit4::class)
class NotesScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val anyDeleteButton = SemanticsMatcher("is a Delete button") { node ->
        node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty().any { it.startsWith("Delete ") }
    }

    @After
    fun tearDown() = (compose.activity.application as NotesApplication).database.close()

    @Test
    fun `adds a trimmed note and empties the field`() {
        add("  Buy milk ")
        waitForCount(hasText("Buy milk") and !hasContentDescription("New note"), 1)
        compose.onNodeWithContentDescription("Delete Buy milk").assertIsDisplayed()
        assertEquals("", fieldText())
    }

    @Test
    fun `does nothing when the text is blank`() {
        add("   ")
        compose.waitForIdle()
        assertEquals("   ", fieldText())
        assertEquals(0, count(anyDeleteButton))
    }

    @Test
    fun `shows the newest first, and deletes`() {
        add("One")
        waitForCount(anyDeleteButton, 1)
        add("Two")
        waitForCount(anyDeleteButton, 2)
        assertTrue(top("Two") < top("One"))

        compose.onNodeWithContentDescription("Delete Two").performClick()
        waitForCount(hasContentDescription("Delete Two"), 0)
        compose.onNodeWithText("One").assertIsDisplayed()
    }

    @Test
    fun `shows the added note when the list was scrolled`() {
        for (i in 1..20) {
            add("Note $i")
            waitForCount(hasContentDescription("Delete Note $i"), 1)
        }
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(19)
        add("Last")
        waitForCount(hasContentDescription("Delete Last"), 1)
        compose.onNodeWithText("Last").assertIsDisplayed()
    }

    private fun add(text: String) {
        compose.onNodeWithContentDescription("New note").performTextInput(text)
        compose.onNodeWithText("Add").performClick()
    }

    private fun fieldText() = compose.onNodeWithContentDescription("New note")
        .fetchSemanticsNode().config[SemanticsProperties.EditableText].text

    private fun top(text: String) = compose.onNodeWithText(text).fetchSemanticsNode().boundsInRoot.top

    private fun count(matcher: SemanticsMatcher) = compose.onAllNodes(matcher).fetchSemanticsNodes().size

    private fun waitForCount(matcher: SemanticsMatcher, expected: Int) =
        compose.waitUntil(10_000) { count(matcher) == expected }
}
