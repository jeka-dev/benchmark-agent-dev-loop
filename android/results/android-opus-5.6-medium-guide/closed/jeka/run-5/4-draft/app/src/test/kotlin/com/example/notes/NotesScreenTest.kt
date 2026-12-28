package com.example.notes

import android.content.pm.ActivityInfo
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
import org.junit.Assert.assertNotSame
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

    @Test
    fun `pins a note, then unpins it`() {
        addAll("One", "Two")
        compose.onNodeWithContentDescription("Pin One").performClick()
        waitForCount(hasContentDescription("Unpin One"), 1)
        assertEquals(0, count(hasContentDescription("Pin One")))
        compose.onNodeWithContentDescription("Pin Two").assertIsDisplayed()
        assertTrue(top("One") < top("Two"))

        compose.onNodeWithContentDescription("Unpin One").performClick()
        waitForCount(hasContentDescription("Pin One"), 1)
        assertTrue(top("Two") < top("One"))
    }

    @Test
    fun `stays at the top of a long list when a note is pinned, then unpinned`() {
        addAll(*Array(20) { "Note ${it + 1}" })
        compose.onNodeWithContentDescription("Pin Note 18").performClick()
        waitForCount(hasContentDescription("Unpin Note 18"), 1)
        compose.onNodeWithText("Note 18").assertIsDisplayed()

        compose.onNodeWithContentDescription("Unpin Note 18").performClick()
        waitForCount(hasContentDescription("Pin Note 18"), 1)
        compose.onNodeWithText("Note 20").assertIsDisplayed()
    }

    @Test
    fun `shows the added note when the pinned ones fill the screen`() {
        val count = 15
        for (i in 1..count) {
            addAll("Note $i")
            compose.onNodeWithContentDescription("Pin Note $i").performClick()
            compose.onNode(hasScrollToIndexAction()).performScrollToIndex(0) // where the pinned note goes
            waitForCount(hasContentDescription("Unpin Note $i"), 1)
        }
        addAll("Last")
        compose.onNodeWithText("Last").assertIsDisplayed()
    }

    @Test
    fun `switches the sort order, and shows the start of the list`() {
        waitForCount(hasText("Sort: newest"), 1)
        addAll("apple", *Array(18) { "Note ${it + 1}" }, "Zoo")
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(19)

        compose.onNodeWithText("Sort: newest").performClick()
        waitForCount(hasText("Sort: A-Z"), 1)
        assertEquals(0, count(hasText("Sort: newest")))
        compose.onNodeWithText("apple").assertIsDisplayed()

        addAll("Zebra") // near the end
        compose.onNodeWithText("Zebra").assertIsDisplayed()

        compose.onNodeWithText("Sort: A-Z").performClick()
        waitForCount(hasText("Sort: newest"), 1)
        assertTrue(top("Zebra") < top("Zoo"))
    }

    /** The path of a rotation, and of a restoration after the process was stopped: through the saved state. */
    @Test
    fun `keeps the text being typed when the activity is recreated`() {
        compose.onNodeWithContentDescription("New note").performTextInput("Buy mi")
        val before = compose.activity
        compose.activityRule.scenario.recreate()
        compose.waitForIdle()
        assertNotSame(before, compose.activity)
        assertEquals("Buy mi", fieldText())
    }

    @Test
    fun `is not opened a second time above itself`() {
        val activity = compose.activity
        val info = activity.packageManager.getActivityInfo(activity.componentName, 0)
        assertEquals(ActivityInfo.LAUNCH_SINGLE_TOP, info.launchMode)
    }

    private fun addAll(vararg texts: String) = texts.forEach {
        add(it)
        waitForCount(hasContentDescription("Pin $it"), 1)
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
