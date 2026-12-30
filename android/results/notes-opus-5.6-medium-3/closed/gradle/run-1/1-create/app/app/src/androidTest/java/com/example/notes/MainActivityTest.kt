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
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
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
    val emptyDatabase = object : ExternalResource() {
        override fun before() = ApplicationProvider.getApplicationContext<NotesApplication>()
            .database.clearAllTables()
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

    @Test
    fun theNotesAreStillThereWhenTheActivityIsStartedAgain() {
        add("Buy milk")

        rule.activityRule.scenario.recreate()

        rule.waitUntilExactlyOneExists(hasText("Buy milk"), TIMEOUT)
    }

    @Test
    fun aNewNoteIsVisibleAtTheTopOfALongList() {
        repeat(20) { add("Note $it") }

        rule.onNodeWithText("Note 19").assertIsDisplayed()
        val newest = rule.onNodeWithText("Note 19").fetchSemanticsNode().positionInRoot.y
        val previous = rule.onNodeWithText("Note 18").fetchSemanticsNode().positionInRoot.y
        assertTrue(newest < previous)
    }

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
