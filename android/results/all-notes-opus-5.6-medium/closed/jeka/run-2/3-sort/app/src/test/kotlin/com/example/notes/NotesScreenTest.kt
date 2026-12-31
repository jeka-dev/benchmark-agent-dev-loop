package com.example.notes

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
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

/** The whole application, from the screen to the database, with Robolectric. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class NotesScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun `adds notes, the newest above, and empties the field`() {
        add("  Buy milk  ")
        add("Call Bob")
        compose.onNodeWithContentDescription("New note").assertTextContains("")
        val newest = compose.onNodeWithText("Call Bob").getUnclippedBoundsInRoot()
        val oldest = compose.onNodeWithText("Buy milk").getUnclippedBoundsInRoot()
        assertTrue(newest.top < oldest.top)
    }

    @Test
    fun `deletes the note of the button`() {
        add("Buy milk")
        add("Call Bob")
        compose.onNodeWithContentDescription("Delete Buy milk").performClick()
        compose.waitUntilDoesNotExist(hasText("Buy milk"), TIMEOUT)
        compose.onNodeWithText("Call Bob").assertIsDisplayed()
    }

    @Test
    fun `shows the added note when the list is longer than the screen`() {
        repeat(15) { add("Note $it") }
        compose.onNodeWithText("Note 14").assertIsDisplayed()
    }

    @Test
    fun `pins a note above the newer ones, then unpins it`() {
        add("Buy milk")
        add("Call Bob")
        compose.onNodeWithContentDescription("Pin Buy milk").performClick()
        compose.waitUntilAtLeastOneExists(hasContentDescription("Unpin Buy milk"), TIMEOUT)
        assertTrue(top("Buy milk") < top("Call Bob"))
        compose.onNodeWithContentDescription("Unpin Buy milk").performClick()
        compose.waitUntilAtLeastOneExists(hasContentDescription("Pin Buy milk"), TIMEOUT)
        assertTrue(top("Call Bob") < top("Buy milk"))
    }

    @Test
    fun `shows the added note when the pinned ones fill the screen`() {
        repeat(12) {
            add("Note $it")
            compose.onNodeWithContentDescription("Pin Note $it").performClick()
            // It goes to the top of the list, which may be out of the screen.
            compose.waitUntilDoesNotExist(hasContentDescription("Pin Note $it"), TIMEOUT)
        }
        add("Last")
        compose.onNodeWithText("Last").assertIsDisplayed()
    }

    @Test
    fun `the sort button shows and switches the order`() {
        add("apple")
        add("Banana")
        assertTrue(top("Banana") < top("apple"))
        compose.onNodeWithText("Sort: newest").performClick()
        compose.waitUntilAtLeastOneExists(hasText("Sort: A-Z"), TIMEOUT)
        assertTrue(top("apple") < top("Banana"))
        compose.onNodeWithText("Sort: A-Z").performClick()
        compose.waitUntilAtLeastOneExists(hasText("Sort: newest"), TIMEOUT)
        assertTrue(top("Banana") < top("apple"))
    }

    @Test
    fun `shows the top of the list when the order changes`() {
        repeat(20) { add("Note ${'a' + it}") }
        compose.onNodeWithText("Sort: newest").performClick()
        compose.waitUntilAtLeastOneExists(hasText("Sort: A-Z"), TIMEOUT)
        compose.onNodeWithText("Note a").assertIsDisplayed()
    }

    private fun top(text: String) = compose.onNodeWithText(text).getUnclippedBoundsInRoot().top

    private fun add(text: String) {
        compose.onNodeWithContentDescription("New note").performTextInput(text)
        compose.onNodeWithText("Add").performClick()
        compose.waitUntilAtLeastOneExists(hasContentDescription("Delete ${text.trim()}"), TIMEOUT)
    }

    private companion object {
        const val TIMEOUT = 10_000L
    }
}
