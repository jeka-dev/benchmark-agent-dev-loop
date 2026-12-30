package com.example.notes

import android.os.Bundle
import android.os.Parcel
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import org.robolectric.android.controller.ActivityController

/** The text being typed is not lost when Android creates the screen again. */
@RunWith(AndroidJUnit4::class)
class DraftTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    @Test
    fun `is kept when the phone is rotated`() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            field().performTextInput(" Buy mi")

            RuntimeEnvironment.setQualifiers("+land")
            scenario.recreate()

            field().assertTextEquals(" Buy mi")
        }
    }

    @Test
    fun `is kept when Android stops the process, then restores it`() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        field().performTextInput(" Buy mi")
        val saved = leaveAndStop(controller)

        // Nothing but the saved state goes to the new activity: neither the ViewModel, nor any object in memory
        Robolectric.buildActivity(MainActivity::class.java).setup(saved).use {
            field().assertTextEquals(" Buy mi")
        }
    }

    private fun field() = compose.onNodeWithContentDescription("New note")

    private fun leaveAndStop(controller: ActivityController<MainActivity>): Bundle {
        val state = Bundle()
        compose.waitForIdle()
        controller.pause().stop().saveInstanceState(state).destroy()
        return state.throughParcel()
    }

    /** As the system does to keep the state out of the process. */
    private fun Bundle.throughParcel(): Bundle {
        val parcel = Parcel.obtain()
        try {
            parcel.writeBundle(this)
            val bytes = parcel.marshall()
            parcel.setDataPosition(0)
            parcel.unmarshall(bytes, 0, bytes.size)
            parcel.setDataPosition(0)
            return parcel.readBundle(MainActivity::class.java.classLoader)!!
        } finally {
            parcel.recycle()
        }
    }
}
