package com.example.flashcards

import android.content.Intent
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.runner.RunWith

/** The application is opened by a shared text, instead of its icon. */
@RunWith(AndroidJUnit4::class)
class OpenedBySharedTextTest : ScreenTest() {

    override fun launchIntent() = sharedText("one;1\ntwo;2")

    /** Without the right launch mode, Android only brings the application to the front, without the new text. */
    @Test
    fun importsASecondTextWhileTheApplicationIsOpen() {
        waitForText("2 cards imported")

        context.startActivity(sharedText("three;3").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))

        waitForText("1 card imported")
        waitForText("3 cards")
    }

    @Test
    fun turningThePhoneDoesNotImportAgain() {
        waitForText("2 cards imported")
        compose.onNodeWithContentDescription("Delete one").performClick()
        waitForText("1 card")

        turnPhone()

        // The database writes one after the other: a second import would be done before this card is added
        addCard("three", "3")
        waitForText("2 cards")
        compose.onNodeWithContentDescription("Delete one").assertDoesNotExist()
    }
}
