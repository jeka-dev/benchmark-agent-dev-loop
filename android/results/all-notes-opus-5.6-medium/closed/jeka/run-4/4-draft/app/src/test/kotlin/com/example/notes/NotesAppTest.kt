package com.example.notes

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment

/** The whole application: activity, screen, view model and Room. */
@RunWith(AndroidJUnit4::class)
class NotesAppTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @After
    fun tearDown() = (compose.activity.application as NotesApplication).database.close()

    @Test
    fun `adds trimmed notes, the newest first, and empties the field`() {
        waitForText("No notes yet")
        add("  Buy milk ")
        waitForText("Buy milk")
        assertEquals("", fieldText())

        add("Call Bob")
        waitForText("Call Bob")
        assertAbove("Call Bob", "Buy milk")
    }

    @Test
    fun `does nothing when the text is blank`() {
        waitForText("No notes yet")
        add("   ")
        compose.waitForIdle()
        assertEquals("   ", fieldText())
        compose.onNodeWithText("No notes yet").assertIsDisplayed()
    }

    @Test
    fun `keeps the text being typed when the phone is rotated`() {
        compose.onNodeWithContentDescription("New note").performTextInput("Buy mi")
        val before = compose.activity

        RuntimeEnvironment.setQualifiers("+land")
        compose.activityRule.scenario.recreate()

        assertNotSame("The activity is not recreated", before, compose.activity)
        assertEquals("Buy mi", fieldText())
    }

    @Test
    fun `deletes the note of the button`() {
        add("Buy milk")
        waitForText("Buy milk")
        add("Call Bob")
        waitForText("Call Bob")

        compose.onNodeWithContentDescription("Delete Buy milk").performClick()
        waitForText("Buy milk", count = 0)
        compose.onNodeWithText("Call Bob").assertIsDisplayed()
    }

    @Test
    fun `shows the added note when the list is longer than the screen`() {
        repeat(20) {
            add("Note $it")
            waitForText("Note $it")
            compose.onNodeWithText("Note $it").assertIsDisplayed()
        }
    }

    @Test
    fun `pins and unpins the note of the button`() {
        add("Buy milk")
        waitForText("Buy milk")
        add("Call Bob")
        waitForText("Call Bob")

        compose.onNodeWithContentDescription("Pin Buy milk").performClick()
        waitForDescription("Unpin Buy milk")
        compose.onNodeWithContentDescription("Pin Buy milk").assertDoesNotExist()
        compose.onNodeWithContentDescription("Pin Call Bob").assertIsDisplayed()
        assertAbove("Buy milk", "Call Bob")

        compose.onNodeWithContentDescription("Unpin Buy milk").performClick()
        waitForDescription("Pin Buy milk")
        assertAbove("Call Bob", "Buy milk")
    }

    @Test
    fun `stays at the top of a long list when a note is pinned, added or unpinned`() {
        repeat(20) {
            add("Note $it")
            waitForText("Note $it")
        }
        compose.onNodeWithContentDescription("Pin Note 18").performClick()
        waitForDescription("Unpin Note 18")
        compose.onNodeWithText("Note 18").assertIsDisplayed()
        assertAbove("Note 18", "Note 19")

        add("Last")
        waitForText("Last")
        compose.onNodeWithText("Note 18").assertIsDisplayed()
        assertAbove("Note 18", "Last")

        compose.onNodeWithContentDescription("Unpin Note 18").performClick()
        waitForDescription("Pin Note 18")
        compose.onNodeWithText("Last").assertIsDisplayed()
        assertAbove("Last", "Note 18")
    }

    @Test
    fun `shows the added note when the pinned ones fill the screen`() {
        repeat(20) {
            add("Note $it")
            waitForText("Note $it")
            compose.onNodeWithContentDescription("Pin Note $it").performClick()
            // It moves to the top of the list, which can be out of the screen
            waitForDescription("Pin Note $it", count = 0)
        }
        add("Last")
        waitForText("Last")
        compose.onNodeWithText("Last").assertIsDisplayed()
    }

    @Test
    fun `switches the order with the button`() {
        waitForText("Sort: newest")
        listOf("banana", "Cherry", "apple").forEach {
            add(it)
            waitForText(it)
        }
        assertAbove("apple", "Cherry")
        assertAbove("Cherry", "banana")

        compose.onNodeWithText("Sort: newest").performClick()
        waitForText("Sort: A-Z")
        waitForText("Sort: newest", count = 0)
        assertAbove("apple", "banana")
        assertAbove("banana", "Cherry")

        compose.onNodeWithText("Sort: A-Z").performClick()
        waitForText("Sort: newest")
        assertAbove("Cherry", "banana")
    }

    @Test
    fun `shows the top of a long list when the order changes, and the added note in alphabetical order`() {
        ('a'..'t').forEach {
            add("Note $it")
            waitForText("Note $it")
        }
        compose.onNodeWithText("Sort: newest").performClick()
        waitForText("Sort: A-Z")
        compose.onNodeWithText("Note a").assertIsDisplayed()

        add("Zoo")
        waitForText("Zoo")
        compose.onNodeWithText("Zoo").assertIsDisplayed()

        compose.onNodeWithText("Sort: A-Z").performClick()
        waitForText("Sort: newest")
        compose.onNodeWithText("Zoo").assertIsDisplayed()
        assertAbove("Zoo", "Note t")
    }

    private fun assertAbove(first: String, second: String) {
        val (top, bottom) = listOf(first, second).map { compose.onNodeWithText(it).getUnclippedBoundsInRoot().top }
        assertTrue("$first is not above $second", top < bottom)
    }

    private fun waitForDescription(description: String, count: Int = 1) = compose.waitUntil(10_000) {
        compose.onAllNodesWithContentDescription(description).fetchSemanticsNodes().size == count
    }

    private fun add(text: String) {
        compose.onNodeWithContentDescription("New note").performTextInput(text)
        compose.onNodeWithText("Add").performClick()
    }

    private fun fieldText() = compose.onNodeWithContentDescription("New note")
        .fetchSemanticsNode().config.getOrNull(SemanticsProperties.EditableText)?.text

    private fun waitForText(text: String, count: Int = 1) = compose.waitUntil(10_000) {
        compose.onAllNodesWithText(text).fetchSemanticsNodes().size == count
    }
}
