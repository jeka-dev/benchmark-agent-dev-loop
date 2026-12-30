package com.example.notes

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.delay
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The text being typed is kept when the phone is rotated: the activity is created again. */
@RunWith(AndroidJUnit4::class)
class DraftRotationTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun `the text being typed is kept when the activity is created again`() {
        compose.waitUntil(5_000) { compose.onAllNodes(newNote).fetchSemanticsNodes().isNotEmpty() }
        compose.field().performTextInput("Buy mi")

        compose.activityRule.scenario.recreate()

        compose.field().assertTextEquals("Buy mi")
    }
}

/** The text being typed is kept when the process is stopped, then restored: only the saved state is left. */
@RunWith(AndroidJUnit4::class)
class DraftProcessRestorationTest {
    @get:Rule
    val compose: ComposeContentTestRule = createComposeRule()

    @Test
    fun `the text being typed is kept when the notes are loaded after the restoration`() {
        val tester = StateRestorationTester(compose)
        tester.setContent {
            // As in MainActivity, the screen is only there once the notes are read again.
            var loaded by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) {
                delay(100)
                loaded = true
            }
            if (loaded) {
                NotesScreen(
                    notes = emptyList(),
                    sortOrder = SortOrder.NEWEST,
                    onToggleSortOrder = {},
                    onAdd = { true },
                    onTogglePinned = {},
                    onDelete = {},
                )
            }
        }
        compose.mainClock.advanceTimeBy(200)
        compose.field().performTextInput("Buy mi")

        tester.emulateSavedInstanceStateRestore()
        compose.mainClock.advanceTimeBy(200)

        compose.field().assertTextEquals("Buy mi")
    }
}

private val newNote = hasContentDescription("New note")

private fun ComposeTestRule.field() = onNodeWithContentDescription("New note")
