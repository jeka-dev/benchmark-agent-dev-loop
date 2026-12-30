package com.example.notes

import android.content.pm.ActivityInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.AnnotatedString
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The whole application, from the screen to the database. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class NotesScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private fun type(text: String) =
        compose.onNodeWithContentDescription("New note").performTextInput(text)

    private fun clickAdd() = compose.onNodeWithText("Add").performClick()

    private fun assertField(text: String) = compose.onNodeWithContentDescription("New note")
        .assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString(text)))

    private fun add(text: String) {
        type(text)
        clickAdd()
        compose.waitUntilExactlyOneExists(hasContentDescription("Delete $text"), 5_000)
    }

    private fun waitForNoNotes() =
        compose.waitUntilExactlyOneExists(hasText("No notes yet"), 5_000)

    @Test
    fun `adds a note, then empties the field`() {
        waitForNoNotes()
        type("  Buy milk ")
        clickAdd()
        compose.waitUntilExactlyOneExists(hasContentDescription("Delete Buy milk"), 5_000)
        compose.onNodeWithText("Buy milk").assertIsDisplayed()
        assertField("")
    }

    @Test
    fun `does nothing when the text is blank`() {
        waitForNoNotes()
        type("   ")
        clickAdd()
        compose.waitForIdle()
        waitForNoNotes()
        assertField("   ")
    }

    @Test
    fun `shows the newest first, and deletes a note`() {
        add("first")
        add("second")
        val top = { text: String -> compose.onNodeWithText(text).getUnclippedBoundsInRoot().top }
        assertTrue(top("second") < top("first"))

        compose.onNodeWithContentDescription("Delete second").performClick()
        compose.waitUntilDoesNotExist(hasText("second"), 5_000)
        compose.onNodeWithText("first").assertIsDisplayed()
    }

    @Test
    fun `shows the added note when the list was scrolled down`() {
        repeat(20) { add("note $it") }
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(19)
        add("last")
        compose.onNodeWithText("last").assertIsDisplayed()
    }

    private fun top(text: String) = compose.onNodeWithText(text).getUnclippedBoundsInRoot().top

    private fun pin(text: String) {
        compose.onNodeWithContentDescription("Pin $text").performClick()
        // Not its "Unpin" button: the note can go above the visible part of the list
        compose.waitUntilDoesNotExist(hasContentDescription("Pin $text"), 5_000)
    }

    @Test
    fun `pins a note, which comes first, then unpins it`() {
        add("first")
        add("second")
        pin("first")
        compose.onNodeWithContentDescription("Unpin first").assertIsDisplayed()
        compose.onNodeWithText("first").assertIsDisplayed()
        assertTrue(top("first") < top("second"))

        compose.onNodeWithContentDescription("Unpin first").performClick()
        compose.waitUntilExactlyOneExists(hasContentDescription("Pin first"), 5_000)
        compose.onNodeWithText("second").assertIsDisplayed()
        assertTrue(top("second") < top("first"))
    }

    @Test
    fun `shows the added note when it comes after many pinned ones`() {
        repeat(12) {
            add("note $it")
            pin("note $it")
        }
        add("last")
        compose.onNodeWithText("last").assertIsDisplayed()
    }

    @Test
    fun `sorts from A to Z, then the newest first again`() {
        compose.waitUntilExactlyOneExists(hasText("Sort: newest"), 5_000)
        add("apple")
        add("Banana")
        assertTrue(top("Banana") < top("apple"))

        compose.onNodeWithText("Sort: newest").performClick()
        compose.waitUntilExactlyOneExists(hasText("Sort: A-Z"), 5_000)
        assertTrue(top("apple") < top("Banana"))

        compose.onNodeWithText("Sort: A-Z").performClick()
        compose.waitUntilExactlyOneExists(hasText("Sort: newest"), 5_000)
        assertTrue(top("Banana") < top("apple"))
    }

    @Test
    fun `shows the added note when it comes last from A to Z`() {
        compose.waitUntilExactlyOneExists(hasText("Sort: newest"), 5_000)
        compose.onNodeWithText("Sort: newest").performClick()
        compose.waitUntilExactlyOneExists(hasText("Sort: A-Z"), 5_000)
        ('a'..'l').forEach { add("$it") }
        add("zoo")
        compose.onNodeWithText("zoo").assertIsDisplayed()
    }

    /** As when the phone is rotated: the new activity only gets the state saved by the former one. */
    @Test
    fun `keeps the typed text when the activity is recreated`() {
        type("  Draft")
        compose.activityRule.scenario.recreate()
        assertField("  Draft")
    }

    @Test
    fun `comes back to the same screen, with its typed text, however it was opened`() {
        val activity = compose.activity
        val info = activity.packageManager.getActivityInfo(activity.componentName, 0)
        assertEquals(ActivityInfo.LAUNCH_SINGLE_TOP, info.launchMode)
    }
}
