package com.example.notes

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.AnnotatedString
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The whole application, from the screen to Room, on the JVM with Robolectric. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class MainActivityTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val field get() = compose.onNodeWithContentDescription("New note")

    private fun assertField(text: String) {
        field.assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString(text)))
    }

    private fun typeAndAdd(text: String) {
        field.performTextInput(text)
        compose.onNodeWithText("Add").performClick()
    }

    private fun add(text: String) {
        typeAndAdd(text)
        compose.waitUntilExactlyOneExists(hasContentDescription("Delete $text"), 5_000)
    }

    @Test
    fun startsEmpty() {
        compose.waitUntilExactlyOneExists(hasText("No notes yet"), 5_000)
        assertField("")
    }

    @Test
    fun addsATrimmedNoteAndEmptiesTheField() {
        typeAndAdd("  Buy milk ")
        compose.waitUntilExactlyOneExists(hasText("Buy milk"), 5_000)
        compose.onNodeWithContentDescription("Delete Buy milk").assertIsDisplayed()
        assertField("")
    }

    @Test
    fun ignoresBlankText() {
        typeAndAdd("   ")
        compose.waitUntilExactlyOneExists(hasText("No notes yet"), 5_000)
        assertField("   ")
    }

    @Test
    fun showsTheNewestFirstAndDeletesTheChosenNote() {
        add("Buy milk")
        add("Call Ann")
        val newest = compose.onNodeWithText("Call Ann").getUnclippedBoundsInRoot()
        val oldest = compose.onNodeWithText("Buy milk").getUnclippedBoundsInRoot()
        assertTrue(newest.bottom <= oldest.top)

        compose.onNodeWithContentDescription("Delete Buy milk").performClick()
        compose.waitUntilDoesNotExist(hasText("Buy milk"), 5_000)
        compose.onNodeWithText("Call Ann").assertIsDisplayed()
    }

    @Test
    fun revealsANoteAddedWhileTheListIsScrolled() {
        repeat(20) { add("Note $it") }
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(19)
        add("Latest")
        compose.onNodeWithText("Latest").assertIsDisplayed()
    }

    @Test
    fun keepsTheDraftAndTheNotesWhenRecreated() {
        add("Buy milk")
        field.performTextInput("Draft")
        compose.activityRule.scenario.recreate()
        compose.waitUntilExactlyOneExists(hasText("Buy milk"), 5_000)
        assertField("Draft")
    }
}
