package com.example.notes

import android.os.Bundle
import android.os.Parcel
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric

/** The text being typed, when Android stops the process in the background, then restores the application. */
@RunWith(AndroidJUnit4::class)
class DraftRestorationTest {

    @get:Rule
    val rule = createEmptyComposeRule()

    @Test
    fun `keeps the text being typed when the process is stopped and restored`() {
        val saved = Bundle()
        val before = Robolectric.buildActivity(MainActivity::class.java).setup()
        rule.onNodeWithContentDescription("New note").performTextInput("Draft")
        rule.waitForIdle()
        before.pause().stop().saveInstanceState(saved).destroy()

        // A new activity, which gets nothing from the former one but the serialized state
        Robolectric.buildActivity(MainActivity::class.java).setup(saved.serializedCopy()).use {
            rule.onNodeWithContentDescription("New note").assertTextEquals("Draft")
        }
    }

    private fun Bundle.serializedCopy(): Bundle {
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
