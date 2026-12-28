package com.example.notes

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Tests the whole application, from its screen to its database, on the JVM. */
@RunWith(AndroidJUnit4::class)
class NotesScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val field get() = compose.onNodeWithContentDescription("New note")

    private fun count(text: String) = compose.onAllNodesWithText(text).fetchSemanticsNodes().size

    private fun clickAdd() = compose.onNodeWithText("Add").performClick()

    private fun add(text: String) {
        field.performTextInput(text)
        clickAdd()
        compose.waitUntil(5_000) { count(text.trim()) == 1 }
    }

    private fun top(text: String) = compose.onNodeWithText(text).getUnclippedBoundsInRoot().top

    @Test
    fun `adds the trimmed text and empties the field`() {
        add("  Buy milk ")
        compose.onNodeWithText("Buy milk").assertIsDisplayed()
        field.assertTextEquals("")
    }

    @Test
    fun `does nothing when the text is blank`() {
        field.performTextInput("   ")
        clickAdd()
        field.assertTextEquals("   ")
        add("Buy milk")
        compose.onAllNodesWithContentDescription("Delete", substring = true).assertCountEquals(1)
    }

    @Test
    fun `shows the newest first`() {
        add("one")
        add("two")
        assertTrue(top("two") < top("one"))
    }

    @Test
    fun `deletes the note of the button`() {
        add("Buy milk")
        add("Call Bob")
        compose.onNodeWithContentDescription("Delete Buy milk").performClick()
        compose.waitUntil(5_000) { count("Buy milk") == 0 }
        compose.onNodeWithText("Call Bob").assertIsDisplayed()
    }

    @Test
    fun `scrolls to the note just added`() {
        (1..30).forEach { add("note $it") }
        compose.onNodeWithText("note 30").assertIsDisplayed()
    }

    @Test
    fun `keeps the notes and the text being typed when recreated`() {
        add("Buy milk")
        field.performTextInput("draft")
        compose.activityRule.scenario.recreate()
        compose.waitUntil(5_000) { count("Buy milk") == 1 }
        field.assertTextEquals("draft")
    }

    private fun click(description: String) = compose.onNodeWithContentDescription(description).performClick()

    private fun waitForButton(description: String) = compose.waitUntil(5_000) {
        compose.onAllNodesWithContentDescription(description).fetchSemanticsNodes().size == 1
    }

    @Test
    fun `pins and unpins the note of the button`() {
        add("one")
        add("two")
        click("Pin one")
        waitForButton("Unpin one")
        compose.onNodeWithContentDescription("Pin one").assertDoesNotExist()
        compose.onNodeWithContentDescription("Pin two").assertIsDisplayed()
        assertTrue(top("one") < top("two"))

        click("Unpin one")
        waitForButton("Pin one")
        assertTrue(top("two") < top("one"))
    }

    @Test
    fun `shows the note just pinned at the top, even when the list is long`() {
        (1..30).forEach { add("note $it") }
        click("Pin note 28")
        waitForButton("Unpin note 28")
        compose.onNodeWithText("note 28").assertIsDisplayed()
        assertTrue(top("note 28") < top("note 30"))
    }

    @Test
    fun `scrolls to the note just added below many pinned ones`() {
        val repository = (compose.activity.application as NotesApplication).repository
        runBlocking {
            (1..20).forEach { repository.add("note $it") }
            repository.notes.first().notes.forEach { repository.setPinned(it, true) }
        }
        waitForButton("Unpin note 20")
        add("last")
        compose.onNodeWithText("last").assertIsDisplayed()
    }

    private fun waitForText(text: String) = compose.waitUntil(5_000) { count(text) == 1 }

    @Test
    fun `switches the order with the button`() {
        waitForText("Sort: newest")
        add("apple")
        add("Banana")
        assertTrue(top("Banana") < top("apple"))

        compose.onNodeWithText("Sort: newest").performClick()
        waitForText("Sort: A-Z")
        compose.onNodeWithText("Sort: newest").assertDoesNotExist()
        assertTrue(top("apple") < top("Banana"))

        compose.onNodeWithText("Sort: A-Z").performClick()
        waitForText("Sort: newest")
        assertTrue(top("Banana") < top("apple"))
    }

    @Test
    fun `scrolls to the note just added at the end of the alphabet`() {
        val repository = (compose.activity.application as NotesApplication).repository
        runBlocking {
            repository.switchSortOrder()
            (1..30).forEach { repository.add("note $it") }
        }
        waitForText("note 1")
        add("zebra")
        compose.onNodeWithText("zebra").assertIsDisplayed()
    }
}
