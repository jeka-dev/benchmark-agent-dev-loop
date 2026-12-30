package com.example.notes

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The whole application, from the screen to the database, on the JVM. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class NotesScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val field get() = compose.onNodeWithContentDescription("New note")

    private fun add(text: String) {
        field.performTextInput(text)
        compose.onNodeWithText("Add").performClick()
    }

    private fun waitForNote(text: String) =
        compose.waitUntilAtLeastOneExists(hasContentDescription("Delete $text"), 10_000)

    @Test
    fun isEmptyAtFirst() {
        compose.waitUntilAtLeastOneExists(hasText("No notes yet"), 10_000)
    }

    @Test
    fun addTrimsTheNoteAndEmptiesTheField() {
        add("  Buy milk ")
        waitForNote("Buy milk")
        compose.onNodeWithText("Buy milk").assertIsDisplayed()
        field.assertTextEquals("")
    }

    @Test
    fun addDoesNothingWhenBlank() {
        compose.waitUntilAtLeastOneExists(hasText("No notes yet"), 10_000)
        add("   ")
        compose.waitForIdle()
        field.assertTextEquals("   ")
        compose.onNodeWithText("No notes yet").assertIsDisplayed()
    }

    @Test
    fun newestIsAboveAndDeleteRemovesTheNote() {
        add("first")
        waitForNote("first")
        add("second")
        waitForNote("second")
        val first = compose.onNodeWithText("first").getUnclippedBoundsInRoot()
        val second = compose.onNodeWithText("second").getUnclippedBoundsInRoot()
        assertTrue(second.top < first.top)

        compose.onNodeWithContentDescription("Delete second").performClick()
        compose.waitUntilDoesNotExist(hasText("second"), 10_000)
        compose.onNodeWithText("first").assertIsDisplayed()
    }

    @Test
    fun newNoteIsVisibleWhenTheListIsLong() {
        for (i in 1..20) {
            add("note $i")
            waitForNote("note $i")
        }
        compose.onNodeWithText("note 20").assertIsDisplayed()
    }

    @Test
    fun typedTextIsKeptWhenTheActivityIsRecreated() {
        field.performTextInput("draft")
        compose.activityRule.scenario.recreate()
        field.assertTextEquals("draft")
    }
}
