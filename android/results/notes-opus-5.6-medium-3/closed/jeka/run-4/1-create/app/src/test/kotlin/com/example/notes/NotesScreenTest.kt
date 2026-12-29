package com.example.notes

import android.content.ComponentName
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

@RunWith(AndroidJUnit4::class)
class NotesScreenTest {

    /** The empty activity that hosts the screen under test: only the tests need it, so it's not in the manifest. */
    @get:Rule(order = 0)
    val hostActivity = object : ExternalResource() {
        override fun before() {
            val context = ApplicationProvider.getApplicationContext<Context>()
            shadowOf(context.packageManager)
                .addActivityIfNotPresent(ComponentName(context, ComponentActivity::class.java))
        }
    }

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val notes = mutableStateOf(emptyList<Note>())
    private val added = mutableListOf<String>()
    private val deleted = mutableListOf<Note>()

    private fun show(vararg initial: Note, accept: Boolean = true) {
        notes.value = initial.toList()
        compose.setContent {
            NotesScreen(notes.value, onAdd = { added += it; accept }, onDelete = { deleted += it })
        }
    }

    @Test
    fun `Add gives the text, then empties the field`() {
        show()
        field().performTextInput("Buy milk")
        compose.onNodeWithText("Add").performClick()
        assertEquals(listOf("Buy milk"), added)
        assertEquals("", fieldText())
    }

    @Test
    fun `Add leaves the field as it is when the text is refused`() {
        show(accept = false)
        field().performTextInput("  ")
        compose.onNodeWithText("Add").performClick()
        assertEquals("  ", fieldText())
    }

    @Test
    fun `shows the notes in the given order`() {
        show(Note(2, "two"), Note(1, "one"))
        val (two, one) = listOf("two", "one").map { compose.onNodeWithText(it).assertIsDisplayed().fetchSemanticsNode() }
        assertTrue(two.positionInRoot.y < one.positionInRoot.y)
    }

    @Test
    fun `the button of a note deletes this note`() {
        show(Note(2, "100% done"), Note(1, "Buy milk"))
        compose.onNodeWithContentDescription("Delete 100% done").assertIsDisplayed()
        compose.onNodeWithContentDescription("Delete Buy milk").performClick()
        assertEquals(listOf(Note(1, "Buy milk")), deleted)
    }

    @Test
    fun `shows a note just added, even when the list was scrolled`() {
        val many = (50L downTo 1L).map { Note(it, "note $it") }
        show(*many.toTypedArray())
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(40)
        notes.value = listOf(Note(51, "latest")) + many
        compose.onNodeWithText("latest").assertIsDisplayed()
    }

    private fun field() = compose.onNodeWithContentDescription("New note")

    private fun fieldText() =
        field().fetchSemanticsNode().config.getOrNull(SemanticsProperties.EditableText)?.text
}
