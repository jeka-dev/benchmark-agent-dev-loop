package com.example.flashcards

import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ImportTest : ScreenTest() {

    @Test
    fun sharedTextAddsItsCards() {
        addCard("Capital of France?", "Paris")
        waitForText("1 card")

        rule.activity.startActivity(
            shareIntent("My cards\nCapital of Italy? ; Rome\ncapital of france?;Lyon\nCapital of Spain?;Madrid"),
        )

        waitForText("2 cards imported")
        waitForText("3 cards")
        rule.onNodeWithText("Capital of Italy?").assertIsDisplayed()
        rule.onNodeWithText("Capital of Spain?").assertIsDisplayed()
    }

    /**
     * Report: "When the application is already open, sharing a text to it imports nothing."
     *
     * The application was itself opened by a share: Android can then just bring it to the front, without the new text.
     */
    @Test
    fun textSharedWhileTheApplicationIsOpenIsImported() {
        openByShare("Capital of France?;Paris").use {
            waitForText("1 card imported")

            instrumentation.targetContext.startActivity(
                shareIntent("Capital of Italy?;Rome\nCapital of Spain?;Madrid").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )

            waitForText("2 cards imported")
            waitForText("3 cards")
        }
    }

    /** Report: "I turned my phone after an import, and the cards I had just deleted came back." */
    @Test
    fun importedCardThenDeletedDoesNotComeBackWhenThePhoneIsTurned() {
        openByShare("Capital of France?;Paris\nCapital of Italy?;Rome").use { scenario ->
            waitForText("2 cards imported")
            rule.onNodeWithContentDescription("Delete Capital of Italy?").performClick()
            waitForText("1 card")

            turnToLandscape(scenario)
            turnToPortrait(scenario)

            // The writes are done in order: once this card is there, a new import would be there too
            addCard("Capital of Spain?", "Madrid")
            waitForText("Capital of Spain?")
            rule.onNodeWithText("2 cards").assertIsDisplayed()
            rule.onNodeWithText("Capital of Italy?").assertDoesNotExist()
        }
    }

    /** Closes the application, then opens it by sharing this text. */
    private fun openByShare(text: String): ActivityScenario<MainActivity> {
        rule.activityRule.scenario.close()
        return ActivityScenario.launch(shareIntent(text))
    }

    // Without the name of the activity, to check that Android finds it for a plain text
    private fun shareIntent(text: String) = Intent(Intent.ACTION_SEND)
        .setType("text/plain")
        .setPackage(instrumentation.targetContext.packageName)
        .putExtra(Intent.EXTRA_TEXT, text)
}
