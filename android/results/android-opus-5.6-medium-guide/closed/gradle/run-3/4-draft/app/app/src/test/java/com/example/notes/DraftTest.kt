package com.example.notes

import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The text being typed is kept when Android recreates the activity, as when the phone is rotated. */
@RunWith(AndroidJUnit4::class)
class DraftRecreatedActivityTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun `the text being typed is kept when the activity is recreated`() {
        compose.onNodeWithContentDescription("New note").performTextInput("Buy mi")
        compose.activityRule.scenario.recreate()
        compose.onNodeWithContentDescription("New note").assertTextEquals("Buy mi")
    }
}

/** The text being typed is part of the saved state, which Android restores in a new process. */
@RunWith(AndroidJUnit4::class)
class DraftSavedStateTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `the text being typed is restored from the saved state`() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            NotesScreen(
                notes = emptyList(),
                sortOrder = SortOrder.NEWEST,
                onSwitchSortOrder = {},
                onAdd = { true },
                onTogglePin = {},
                onDelete = {},
            )
        }
        compose.onNodeWithContentDescription("New note").performTextInput("Buy mi")
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithContentDescription("New note").assertTextEquals("Buy mi")
    }
}
