package com.example.notes

import android.content.pm.ActivityInfo
import android.os.Bundle
import android.os.Parcel
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner

/** Drives the real activity, down to the Room database. */
@RunWith(RobolectricTestRunner::class)
class NotesScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun `is empty at first start`() {
        compose.onNodeWithContentDescription("New note").assertIsDisplayed()
        compose.onNodeWithText("Add").assertIsDisplayed()
        assertEquals(emptyList<String>(), deleteButtons())
    }

    @Test
    fun `adds the trimmed note and empties the field`() {
        add("  Buy milk ")
        waitForDeleteButtons("Delete Buy milk")
        compose.onNodeWithText("Buy milk").assertIsDisplayed()
        assertEquals("", fieldText())
    }

    @Test
    fun `does nothing when the text is blank`() {
        add("   ")
        assertEquals("   ", fieldText())
        assertEquals(emptyList<String>(), deleteButtons())
    }

    @Test
    fun `shows the newest note first and deletes the chosen one`() {
        listOf("one", "two", "three").forEach(::add)
        waitForDeleteButtons("Delete three", "Delete two", "Delete one")

        compose.onNodeWithContentDescription("Delete two").performClick()
        waitForDeleteButtons("Delete three", "Delete one")
    }

    @Test
    fun `scrolls to a note added when the list is longer than the screen`() {
        (1..30).forEach { add("note $it") }
        compose.waitUntil(5_000) { deleteButtons().firstOrNull() == "Delete note 30" }
        compose.onNodeWithText("note 30").assertIsDisplayed()
    }

    @Test
    fun `keeps the notes when the activity is recreated`() {
        add("Buy milk")
        waitForDeleteButtons("Delete Buy milk")
        compose.activityRule.scenario.recreate()
        waitForDeleteButtons("Delete Buy milk")
    }

    @Test
    fun `pins a note to the top, and unpins it`() {
        listOf("one", "two", "three").forEach(::add)
        waitForDeleteButtons("Delete three", "Delete two", "Delete one")

        compose.onNodeWithContentDescription("Pin one").performClick()
        waitForDeleteButtons("Delete one", "Delete three", "Delete two")
        compose.onNodeWithContentDescription("Pin one").assertDoesNotExist()

        compose.onNodeWithContentDescription("Unpin one").performClick()
        waitForDeleteButtons("Delete three", "Delete two", "Delete one")
        compose.onNodeWithContentDescription("Pin one").assertIsDisplayed()
    }

    @Test
    fun `stays at the top of a long list when its first note is unpinned`() {
        (1..30).forEach { add("note $it") }
        compose.waitUntil(5_000) { deleteButtons().firstOrNull() == "Delete note 30" }
        compose.onNodeWithContentDescription("Pin note 29").performClick()
        compose.waitUntil(5_000) { deleteButtons().firstOrNull() == "Delete note 29" }
        compose.onNodeWithContentDescription("Unpin note 29").performClick()
        compose.waitUntil(5_000) { deleteButtons().take(2) == listOf("Delete note 30", "Delete note 29") }
    }

    @Test
    fun `shows an added note below the pinned ones`() {
        listOf("one", "two").forEach(::add)
        compose.waitUntil(5_000) { deleteButtons().size == 2 }
        compose.onNodeWithContentDescription("Pin one").performClick()
        waitForDeleteButtons("Delete one", "Delete two")
        add("three")
        waitForDeleteButtons("Delete one", "Delete three", "Delete two")
    }

    @Test
    fun `switches the order of the notes`() {
        listOf("banana", "Cherry", "apple").forEach(::add)
        waitForDeleteButtons("Delete apple", "Delete Cherry", "Delete banana")

        compose.onNodeWithText("Sort: newest").performClick()
        waitForDeleteButtons("Delete apple", "Delete banana", "Delete Cherry")
        compose.onNodeWithText("Sort: newest").assertDoesNotExist()

        compose.onNodeWithContentDescription("Pin Cherry").performClick()
        waitForDeleteButtons("Delete Cherry", "Delete apple", "Delete banana")

        compose.onNodeWithText("Sort: A-Z").performClick()
        waitForDeleteButtons("Delete Cherry", "Delete apple", "Delete banana")
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Sort: newest").fetchSemanticsNodes().size == 1 }
    }

    @Test
    fun `shows a note added in alphabetical order in the middle of a long list`() {
        compose.onNodeWithText("Sort: newest").performClick()
        (10..39).forEach { add("note $it") }
        add("note 25 bis")
        compose.waitUntil(5_000) { "Delete note 25 bis" in deleteButtons() }
        compose.onNodeWithText("note 25 bis").assertIsDisplayed()
    }

    @Test
    fun `keeps the text being typed when the activity is recreated, as by a rotation`() {
        type(" Buy milk\nand ")
        compose.activityRule.scenario.recreate()
        compose.waitForIdle()
        assertEquals(" Buy milk\nand ", fieldText())
    }

    @Test
    fun `keeps the text being typed when the process is stopped, then restored`() {
        type(" Buy milk\nand ")
        val saved = Bundle()
        compose.activityRule.scenario.onActivity {
            InstrumentationRegistry.getInstrumentation().callActivityOnSaveInstanceState(it, saved)
        }
        compose.activityRule.scenario.close()

        // A new activity, with nothing but the state which Android keeps outside the process.
        Robolectric.buildActivity(MainActivity::class.java).use {
            it.setup(saved.throughParcel())
            compose.waitForIdle()
            assertEquals(" Buy milk\nand ", fieldText())
        }
    }

    @Test
    fun `is opened again on the same screen, whatever opened it first`() {
        val activity = compose.activity
        val info = activity.packageManager.getActivityInfo(activity.componentName, 0)
        assertEquals(ActivityInfo.LAUNCH_SINGLE_TOP, info.launchMode)
    }

    private fun type(text: String) {
        compose.onNodeWithContentDescription("New note").performTextInput(text)
        compose.waitForIdle()
        assertEquals(text, fieldText())
    }

    private fun Bundle.throughParcel(): Bundle {
        val parcel = Parcel.obtain()
        try {
            parcel.writeBundle(this)
            parcel.setDataPosition(0)
            return parcel.readBundle(MainActivity::class.java.classLoader)!!
        } finally {
            parcel.recycle()
        }
    }

    private fun add(text: String) {
        compose.onNodeWithContentDescription("New note").performTextInput(text)
        compose.onNodeWithText("Add").performClick()
        compose.waitForIdle()
    }

    private fun fieldText() = compose.onNodeWithContentDescription("New note").fetchSemanticsNode()
        .config.getOrNull(SemanticsProperties.EditableText)?.text

    private fun waitForDeleteButtons(vararg expected: String) =
        compose.waitUntil(5_000) { deleteButtons() == expected.toList() }

    /** The content descriptions of the delete buttons, from top to bottom. */
    private fun deleteButtons() = compose.onAllNodesWithContentDescription("Delete ", substring = true)
        .fetchSemanticsNodes()
        .sortedBy { it.positionInRoot.y }
        .map { it.config[SemanticsProperties.ContentDescription].single() }
}
