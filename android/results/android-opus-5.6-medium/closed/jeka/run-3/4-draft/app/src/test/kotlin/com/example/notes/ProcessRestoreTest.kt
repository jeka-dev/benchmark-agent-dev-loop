package com.example.notes

import android.os.Bundle
import android.os.Parcel
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric

/** Android stops the process, then restores the activity from its saved state: nothing else is left in memory. */
@RunWith(AndroidJUnit4::class)
class ProcessRestoreTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    @Test
    fun keepsTheTextBeingTyped() {
        val saved = Bundle()
        val stopped = Robolectric.buildActivity(MainActivity::class.java).setup()
        compose.onNode(hasSetTextAction()).performTextInput("  Draft ")
        compose.waitForIdle()
        stopped.pause().stop().saveInstanceState(saved).destroy()

        Robolectric.buildActivity(MainActivity::class.java).setup(saved.throughParcel())

        compose.onNode(hasSetTextAction()).assertTextEquals("  Draft ", includeEditableText = true)
    }

    /** Copies the state as bytes, as the system does: objects kept by reference would hide a loss. */
    private fun Bundle.throughParcel(): Bundle {
        val written = Parcel.obtain()
        written.writeBundle(this)
        val bytes = written.marshall()
        written.recycle()
        val read = Parcel.obtain()
        read.unmarshall(bytes, 0, bytes.size)
        read.setDataPosition(0)
        return read.readBundle(MainActivity::class.java.classLoader)!!.also { read.recycle() }
    }
}
