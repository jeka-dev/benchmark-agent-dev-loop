package com.example.notes

import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTextInput
import com.example.notes.data.Note
import com.example.notes.data.SortOrder
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The text being typed is kept when the activity is recreated, as when the phone is rotated. */
@RunWith(RobolectricTestRunner::class)
class DraftRecreationTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun `keeps the draft when the activity is recreated`() {
        compose.onNodeWithContentDescription("New note").performTextInput("draft")
        compose.activityRule.scenario.recreate()
        compose.onNodeWithContentDescription("New note").assertTextContains("draft")
    }
}

/** The text being typed is part of the saved state, which outlives the process. */
@RunWith(RobolectricTestRunner::class)
class DraftRestorationTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `keeps the draft when only the saved state is left, and the notes load later`() {
        val loaded = NotesState(listOf(Note(1, "Note")), SortOrder.NEWEST)
        var state: NotesState? = loaded
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            NotesScreen(state, onAdd = { true }, onTogglePin = {}, onDelete = {}, onSwitchSortOrder = {})
        }
        compose.onNodeWithContentDescription("New note").performTextInput("draft")

        state = null // not loaded yet in the new process
        restoration.emulateSavedInstanceStateRestore()

        compose.onNodeWithContentDescription("New note").assertTextContains("draft")
    }
}
