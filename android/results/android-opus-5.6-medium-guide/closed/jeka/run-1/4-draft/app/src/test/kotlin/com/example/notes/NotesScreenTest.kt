package com.example.notes

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The whole application, from the screen to the database. */
@RunWith(AndroidJUnit4::class)
class NotesScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val field get() = compose.onNodeWithContentDescription("New note")

    private fun deleteButtons() = compose.onAllNodesWithContentDescription("Delete ", substring = true)

    private fun waitForNotes(count: Int) = compose.waitUntil(10_000) {
        deleteButtons().fetchSemanticsNodes().size == count
    }

    private fun add(text: String) {
        field.performTextInput(text)
        compose.onNodeWithText("Add").performClick()
    }

    @Test
    fun addsListsAndDeletesNotes() {
        deleteButtons().assertCountEquals(0)

        add("  Buy milk ")
        waitForNotes(1)
        field.assertTextEquals("")
        compose.onNodeWithText("Buy milk").assertIsDisplayed()

        add("Call Bob")
        waitForNotes(2)
        assertTrue("The newest note must be above", top("Call Bob") < top("Buy milk"))

        compose.onNodeWithContentDescription("Delete Buy milk").performClick()
        waitForNotes(1)
        compose.onNodeWithText("Buy milk").assertDoesNotExist()
        compose.onNodeWithText("Call Bob").assertIsDisplayed()

        // Leaves the text as it is, and adds nothing
        add("   ")
        compose.waitForIdle()
        field.assertTextEquals("   ")
        deleteButtons().assertCountEquals(1)
    }

    @Test
    fun pinsAndUnpinsNotes() {
        add("Buy milk")
        waitForNotes(1)
        add("Call Bob")
        waitForNotes(2)

        compose.onNodeWithContentDescription("Pin Buy milk").performClick()
        waitForDescription("Unpin Buy milk")
        compose.onNodeWithContentDescription("Pin Buy milk").assertDoesNotExist()
        compose.onNodeWithContentDescription("Pin Call Bob").assertIsDisplayed()
        assertTrue("The pinned note must be above", top("Buy milk") < top("Call Bob"))

        compose.onNodeWithContentDescription("Unpin Buy milk").performClick()
        waitForDescription("Pin Buy milk")
        assertTrue("The newest note must be above", top("Call Bob") < top("Buy milk"))
    }

    @Test
    fun switchesTheOrder() {
        waitForText("Sort: newest")
        add("apple")
        waitForNotes(1)
        add("Banana")
        waitForNotes(2)
        assertTrue("The newest note must be above", top("Banana") < top("apple"))

        compose.onNodeWithText("Sort: newest").performClick()
        waitForText("Sort: A-Z")
        compose.onNodeWithText("Sort: newest").assertDoesNotExist()
        assertTrue("The notes must be in alphabetical order", top("apple") < top("Banana"))

        compose.onNodeWithText("Sort: A-Z").performClick()
        waitForText("Sort: newest")
        assertTrue("The newest note must be above", top("Banana") < top("apple"))
    }

    /** Recreated from its saved state, as after a rotation, or when Android restores a process it has stopped. */
    @Test
    fun keepsTheTextBeingTypedWhenTheActivityIsRecreated() {
        field.performTextInput("  Buy mi")
        repeat(2) {
            compose.activityRule.scenario.recreate()
            compose.waitForIdle()
            field.assertTextEquals("  Buy mi")
        }
        deleteButtons().assertCountEquals(0)
    }

    private fun waitForText(text: String) = compose.waitUntil(10_000) {
        compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    }

    private fun top(text: String) = compose.onNodeWithText(text).fetchSemanticsNode().positionInRoot.y

    private fun waitForDescription(description: String) = compose.waitUntil(10_000) {
        compose.onAllNodesWithContentDescription(description).fetchSemanticsNodes().isNotEmpty()
    }
}
