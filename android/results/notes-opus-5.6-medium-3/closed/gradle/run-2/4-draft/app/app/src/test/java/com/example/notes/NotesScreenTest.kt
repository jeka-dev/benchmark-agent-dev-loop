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
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val TIMEOUT = 5_000L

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
        compose.waitUntilExactlyOneExists(hasText("No notes yet"), TIMEOUT)
        assertFieldContains("")
    }

    @Test
    fun `adds the trimmed text and empties the field`() {
        add("  Buy milk ")
        compose.waitUntilExactlyOneExists(hasText("Buy milk"), TIMEOUT)
        assertFieldContains("")
        compose.onNodeWithContentDescription("Delete Buy milk").assertIsDisplayed()
    }

    @Test
    fun `does nothing when the text is blank`() {
        compose.waitUntilExactlyOneExists(hasText("No notes yet"), TIMEOUT)
        add("   ")
        compose.waitForIdle()
        assertFieldContains("   ")
        compose.onNodeWithText("No notes yet").assertIsDisplayed()
    }

    /** Goes through the saved instance state, as a rotation or a restored process does. */
    @Test
    fun `keeps the text being typed when the activity is recreated`() {
        field.performTextInput(" Buy mi")
        compose.activityRule.scenario.recreate()
        assertFieldContains(" Buy mi")
    }

    @Test
    fun `keeps the field empty after an added note when the activity is recreated`() {
        addAndWait("Buy milk")
        compose.activityRule.scenario.recreate()
        assertFieldContains("")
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
        compose.waitUntilDoesNotExist(hasContentDescription("Delete Buy milk"), TIMEOUT)
        compose.onAllNodesWithText("Buy milk").assertCountEquals(0)
        compose.onNodeWithText("Call Ann").assertIsDisplayed()
    }

    @Test
    fun `pins and unpins the note of the button`() {
        for (text in listOf("a", "b", "c")) addAndWait(text)

        click("Pin a")
        compose.waitUntilExactlyOneExists(hasContentDescription("Unpin a"), TIMEOUT)
        compose.onNodeWithContentDescription("Pin a").assertDoesNotExist()
        compose.waitForIdle()
        assertTrue(top("a") < top("c") && top("c") < top("b"))

        click("Unpin a")
        compose.waitUntilExactlyOneExists(hasContentDescription("Pin a"), TIMEOUT)
        compose.waitForIdle()
        assertTrue(top("c") < top("b") && top("b") < top("a"))
    }

    @Test
    fun `shows a note pinned at the top of a list longer than the screen`() {
        for (i in 1..20) addAndWait("Note $i")
        compose.waitForIdle()
        click("Pin Note 18")
        compose.waitUntilExactlyOneExists(hasContentDescription("Unpin Note 18"), TIMEOUT)
        compose.waitForIdle()
        compose.onNodeWithText("Note 18").assertIsDisplayed()
        assertTrue(top("Note 18") < top("Note 20"))
    }

    @Test
    fun `shows a note added below more pinned notes than the screen holds`() {
        val dao = (compose.activity.application as NotesApplication).database.noteDao()
        runBlocking { for (i in 1..12) dao.insert(Note(text = "Pinned $i", pinned = true)) }
        compose.waitUntilExactlyOneExists(hasContentDescription("Unpin Pinned 12"), TIMEOUT)
        addAndWait("Last")
        compose.waitForIdle()
        compose.onNodeWithText("Last").assertIsDisplayed()
    }

    @Test
    fun `switches the order with the button`() {
        for (text in listOf("banana", "Cherry", "apple")) addAndWait(text)
        assertTrue(top("apple") < top("Cherry") && top("Cherry") < top("banana"))

        compose.onNodeWithText("Sort: newest").performClick()
        compose.waitUntilExactlyOneExists(hasText("Sort: A-Z"), TIMEOUT)
        compose.waitForIdle()
        assertTrue(top("apple") < top("banana") && top("banana") < top("Cherry"))

        compose.onNodeWithText("Sort: A-Z").performClick()
        compose.waitUntilExactlyOneExists(hasText("Sort: newest"), TIMEOUT)
    }

    @Test
    fun `shows the top of the list when the order changes`() {
        for (i in 10..29) addAndWait("Note $i")
        compose.onNodeWithText("Sort: newest").performClick()
        compose.waitUntilExactlyOneExists(hasText("Sort: A-Z"), TIMEOUT)
        compose.waitForIdle()
        compose.onNodeWithText("Note 10").assertIsDisplayed()
    }

    @Test
    fun `shows a note added at the end of the alphabetical order`() {
        for (i in 10..29) addAndWait("Note $i")
        compose.onNodeWithText("Sort: newest").performClick()
        compose.waitUntilExactlyOneExists(hasText("Sort: A-Z"), TIMEOUT)
        addAndWait("Zebra")
        compose.waitForIdle()
        compose.onNodeWithText("Zebra").assertIsDisplayed()
    }

    private fun click(description: String) =
        compose.onNodeWithContentDescription(description).performClick()

    private fun add(text: String) {
        field.performTextInput(text)
        compose.onNodeWithText("Add").performClick()
    }

    private fun addAndWait(text: String) {
        add(text)
        compose.waitUntilExactlyOneExists(hasContentDescription("Delete $text"), TIMEOUT)
    }

    private fun top(text: String) = compose.onNodeWithText(text).fetchSemanticsNode().boundsInRoot.top

    private fun assertFieldContains(text: String) = assertEquals(
        text,
        field.fetchSemanticsNode().config.getOrNull(SemanticsProperties.EditableText)?.text,
    )
}
