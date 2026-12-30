package com.example.flashcards

import android.app.UiAutomation
import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso.pressBack
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CardsScreenTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val uiAutomation = InstrumentationRegistry.getInstrumentation().uiAutomation

    private lateinit var scenario: ActivityScenario<MainActivity>

    @Before
    fun startEmpty() {
        ApplicationProvider.getApplicationContext<Context>()
            .deleteDatabase(SqliteCardStore.DATABASE_NAME)
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    @After
    fun stop() {
        scenario.close()
        uiAutomation.setRotation(UiAutomation.ROTATION_FREEZE_0)
        uiAutomation.setRotation(UiAutomation.ROTATION_UNFREEZE)
    }

    @Test
    fun addsACard() {
        compose.onNodeWithText("0 cards").assertIsDisplayed()

        addCard("Capital of France?", "Paris")

        compose.onNodeWithText("Capital of France?").assertIsDisplayed()
        compose.onNodeWithText("Paris").assertDoesNotExist()
        compose.onNodeWithText("1 card").assertIsDisplayed()
    }

    @Test
    fun deletesACard() {
        addCard("Capital of France?", "Paris")
        addCard("Capital of Italy?", "Rome")
        compose.onNodeWithText("2 cards").assertIsDisplayed()

        compose.onNodeWithContentDescription("Delete Capital of France?").performClick()

        compose.onNodeWithText("Capital of France?").assertDoesNotExist()
        compose.onNodeWithText("Capital of Italy?").assertIsDisplayed()
        compose.onNodeWithText("1 card").assertIsDisplayed()
    }

    @Test
    fun reviewsCardsAllKnown() {
        addCard("Capital of France?", "Paris")
        addCard("Capital of Italy?", "Rome")
        click("Review")

        assertHiddenCard("1 / 2", "Capital of France?", "Paris")
        click("Show answer")
        compose.onNodeWithText("Paris").assertIsDisplayed()
        compose.onNodeWithText("Show answer").assertDoesNotExist()
        click("Known")

        assertHiddenCard("2 / 2", "Capital of Italy?", "Rome")
        click("Show answer")
        click("Known")

        compose.onNodeWithText("Finished: 2 known, 0 again").assertIsDisplayed()
        click("Back to the list")
        compose.onNodeWithText("2 cards").assertIsDisplayed()
    }

    @Test
    fun reviewsACardMarkedAgain() {
        addCard("Capital of France?", "Paris")
        addCard("Capital of Italy?", "Rome")
        click("Review")

        click("Show answer")
        click("Again")

        assertHiddenCard("2 / 3", "Capital of Italy?", "Rome")
        click("Show answer")
        click("Known")

        assertHiddenCard("3 / 3", "Capital of France?", "Paris")
        click("Show answer")
        click("Known")

        compose.onNodeWithText("Finished: 2 known, 1 again").assertIsDisplayed()
        pressBack()
        compose.onNodeWithText("2 cards").assertIsDisplayed()
    }

    @Test
    fun importsASharedText() {
        addCard("Capital of France?", "Paris")

        val context = ApplicationProvider.getApplicationContext<Context>()
        context.startActivity(
            sharedText(
                "Capital of Italy? ; Rome\nnot a card\ncapital of france?;Lyon\nCapital of Spain?;Madrid"
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithText("2 cards imported").fetchSemanticsNodes().isNotEmpty()
        }

        compose.onNodeWithText("3 cards").assertIsDisplayed()
        compose.onNodeWithText("Capital of France?").assertIsDisplayed()
        compose.onNodeWithText("Capital of Italy?").assertIsDisplayed()
        compose.onNodeWithText("Capital of Spain?").assertIsDisplayed()
    }

    @Test
    fun keepsTheReviewWhenThePhoneIsTurned() {
        addCard("Capital of France?", "Paris")
        addCard("Capital of Italy?", "Rome")
        click("Review")
        click("Show answer")
        click("Again")
        click("Show answer")

        turnPhone(UiAutomation.ROTATION_FREEZE_90)

        compose.onNodeWithText("2 / 3").assertIsDisplayed()
        compose.onNodeWithText("Capital of Italy?").assertIsDisplayed()
        compose.onNodeWithText("Rome").assertIsDisplayed()

        click("Known")
        turnPhone(UiAutomation.ROTATION_FREEZE_0)

        assertHiddenCard("3 / 3", "Capital of France?", "Paris")
        click("Show answer")
        click("Known")
        compose.onNodeWithText("Finished: 2 known, 1 again").assertIsDisplayed()
    }

    @Test
    fun importsATextSharedWhileOpenBehindAnotherApplication() {
        addCard("Capital of France?", "Paris")
        // Another activity covers this one, which is stopped but not destroyed.
        scenario.moveToState(Lifecycle.State.CREATED)

        val context = ApplicationProvider.getApplicationContext<Context>()
        context.startActivity(
            sharedText("Capital of Italy?;Rome").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithText("1 card imported").fetchSemanticsNodes().isNotEmpty()
        }

        compose.onNodeWithText("2 cards").assertIsDisplayed()
        compose.onNodeWithText("Capital of Italy?").assertIsDisplayed()
    }

    @Test
    fun keepsImportedCardsDeletedWhenThePhoneIsTurned() {
        // The application is opened by the shared text.
        scenario.close()
        val context = ApplicationProvider.getApplicationContext<Context>()
        scenario = ActivityScenario.launch(
            sharedText("Capital of France?;Paris\nCapital of Italy?;Rome")
                .setClass(context, MainActivity::class.java)
        )
        compose.onNodeWithText("2 cards imported").assertIsDisplayed()
        compose.onNodeWithContentDescription("Delete Capital of France?").performClick()
        compose.onNodeWithText("1 card").assertIsDisplayed()

        turnPhone(UiAutomation.ROTATION_FREEZE_90)
        compose.onNodeWithText("1 card").assertIsDisplayed()

        turnPhone(UiAutomation.ROTATION_FREEZE_0)
        compose.onNodeWithText("1 card").assertIsDisplayed()
        compose.onNodeWithText("Capital of France?").assertDoesNotExist()
        compose.onNodeWithText("Capital of Italy?").assertIsDisplayed()
    }

    /** Turns the device for real, and waits for the activity to be recreated. */
    private fun turnPhone(rotation: Int) {
        val before = currentActivity()
        uiAutomation.setRotation(rotation)
        compose.waitUntil(timeoutMillis = 10_000) { currentActivity() !== before }
    }

    private fun currentActivity(): MainActivity {
        lateinit var current: MainActivity
        scenario.onActivity { current = it }
        return current
    }

    /** Not aimed at the activity, so that the manifest is tested too. */
    private fun sharedText(text: String): Intent =
        Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .setPackage(ApplicationProvider.getApplicationContext<Context>().packageName)
            .putExtra(Intent.EXTRA_TEXT, text)

    private fun assertHiddenCard(position: String, question: String, answer: String) {
        compose.onNodeWithText(position).assertIsDisplayed()
        compose.onNodeWithText(question).assertIsDisplayed()
        compose.onNodeWithText(answer).assertDoesNotExist()
        compose.onNodeWithText("Known").assertDoesNotExist()
        compose.onNodeWithText("Again").assertDoesNotExist()
    }

    private fun click(text: String) {
        compose.onNodeWithText(text).performClick()
    }

    private fun addCard(question: String, answer: String) {
        compose.onNodeWithContentDescription("Question").performTextInput(question)
        compose.onNodeWithContentDescription("Answer").performTextInput(answer)
        click("Add")
    }
}
