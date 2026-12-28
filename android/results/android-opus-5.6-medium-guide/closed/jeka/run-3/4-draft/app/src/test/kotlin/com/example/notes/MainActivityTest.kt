package com.example.notes

import android.content.res.Configuration
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment

/** The whole application, from the screen to the database. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class MainActivityTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    @After
    fun closeDatabase() {
        (rule.activity.application as NotesApplication).database.close()
    }

    private fun type(text: String) = rule.onNodeWithContentDescription("New note").performTextInput(text)

    private fun clickAdd() = rule.onNodeWithText("Add").performClick()

    private fun add(text: String) {
        type(text)
        clickAdd()
        rule.waitUntilExactlyOneExists(hasContentDescription("Delete ${text.trim()}"), TIMEOUT)
    }

    private fun fieldContent() = rule.onNodeWithContentDescription("New note").fetchSemanticsNode()
        .config.getOrNull(SemanticsProperties.EditableText)?.text

    private fun assertNoteCount(count: Int) =
        rule.onAllNodesWithContentDescription("Delete ", substring = true).assertCountEquals(count)

    @Test
    fun `starts without any note`() {
        rule.onNodeWithContentDescription("New note").assertIsDisplayed()
        assertEquals("", fieldContent())
        assertNoteCount(0)
    }

    @Test
    fun `adds the trimmed note and empties the field`() {
        add("  Buy milk ")
        rule.onNodeWithText("Buy milk").assertIsDisplayed()
        assertEquals("", fieldContent())
        assertNoteCount(1)
    }

    @Test
    fun `does nothing when the text is blank`() {
        type("   ")
        clickAdd()
        assertEquals("   ", fieldContent())
        // Inserted after, so a blank note would be there too
        add("Buy milk")
        assertNoteCount(1)
    }

    @Test
    fun `shows the newest note on top`() {
        add("First")
        add("Second")
        val first = rule.onNodeWithText("First").getUnclippedBoundsInRoot()
        val second = rule.onNodeWithText("Second").getUnclippedBoundsInRoot()
        assertTrue(second.top < first.top)
    }

    @Test
    fun `shows a note just added to a list longer than the screen`() {
        repeat(20) { add("Note $it") }
        rule.onNodeWithText("Note 19").assertIsDisplayed()
    }

    @Test
    fun `deletes the note`() {
        add("Buy milk")
        add("Call Bob")
        rule.onNodeWithContentDescription("Delete Buy milk").performClick()
        rule.waitUntilDoesNotExist(hasText("Buy milk"), TIMEOUT)
        rule.onNodeWithText("Call Bob").assertIsDisplayed()
        assertNoteCount(1)
    }

    private fun click(description: String, expected: String) {
        rule.onNodeWithContentDescription(description).performClick()
        rule.waitUntilExactlyOneExists(hasContentDescription(expected), TIMEOUT)
    }

    private fun top(text: String) = rule.onNodeWithText(text).getUnclippedBoundsInRoot().top

    @Test
    fun `pins and unpins a note`() {
        add("First")
        add("Second")
        click("Pin First", expected = "Unpin First")
        rule.onNodeWithContentDescription("Pin Second").assertIsDisplayed()
        assertTrue(top("First") < top("Second"))
        click("Unpin First", expected = "Pin First")
        assertTrue(top("Second") < top("First"))
    }

    @Test
    fun `shows a note just pinned at the top of a list longer than the screen`() {
        repeat(20) { add("Note $it") }
        click("Pin Note 17", expected = "Unpin Note 17")
        rule.onNodeWithText("Note 17").assertIsDisplayed()
        rule.onNodeWithText("Note 19").assertIsDisplayed()
        assertTrue(top("Note 17") < top("Note 19"))
    }

    @Test
    fun `shows a note just added below more pinned notes than the screen holds`() {
        val repository = (rule.activity.application as NotesApplication).repository
        runBlocking {
            repeat(15) { repository.add("Note $it") }
            repository.sortedNotes.first().notes.forEach { repository.setPinned(it, true) }
        }
        rule.waitUntilAtLeastOneExists(hasContentDescription("Unpin ", substring = true), TIMEOUT)
        add("Not pinned")
        rule.onNodeWithText("Not pinned").assertIsDisplayed()
    }

    private fun switchOrder(from: String, to: String) {
        rule.onNodeWithText(from).performClick()
        rule.waitUntilExactlyOneExists(hasText(to), TIMEOUT)
        rule.onNodeWithText(from).assertDoesNotExist()
    }

    @Test
    fun `switches the order of the notes`() {
        rule.waitUntilExactlyOneExists(hasText("Sort: newest"), TIMEOUT)
        listOf("banana", "Cherry", "apple", "Date").forEach { add(it) }
        click("Pin Cherry", expected = "Unpin Cherry")
        fun shown() = listOf("apple", "banana", "Cherry", "Date").sortedBy { top(it) }
        assertEquals(listOf("Cherry", "Date", "apple", "banana"), shown())
        switchOrder("Sort: newest", "Sort: A-Z")
        assertEquals(listOf("Cherry", "apple", "banana", "Date"), shown())
        switchOrder("Sort: A-Z", "Sort: newest")
        assertEquals(listOf("Cherry", "Date", "apple", "banana"), shown())
    }

    @Test
    fun `shows another order from its top, and a note added in the middle of it`() {
        ('a'..'z').forEach { add("$it note") }
        rule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("c note"))
        switchOrder("Sort: newest", "Sort: A-Z")
        rule.onNodeWithText("a note").assertIsDisplayed()
        add("t other")
        rule.onNodeWithText("t other").assertIsDisplayed()
    }

    @Test
    fun `keeps the scroll position when the screen is rotated`() {
        repeat(30) { add("Note $it") }
        rule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Note 0"))
        rule.activityRule.scenario.recreate()
        rule.waitUntilExactlyOneExists(hasText("Note 0"), TIMEOUT)
        rule.onNodeWithText("Note 0").assertIsDisplayed()
    }

    @Test
    fun `keeps the text being typed when the phone is rotated`() {
        type("Draft")
        val portrait = rule.activity
        RuntimeEnvironment.setQualifiers("+land")
        rule.activityRule.scenario.recreate()
        assertNotSame(portrait, rule.activity)
        assertEquals(Configuration.ORIENTATION_LANDSCAPE, rule.activity.resources.configuration.orientation)
        assertEquals("Draft", fieldContent())
    }

    private companion object {
        const val TIMEOUT = 5_000L
    }
}
