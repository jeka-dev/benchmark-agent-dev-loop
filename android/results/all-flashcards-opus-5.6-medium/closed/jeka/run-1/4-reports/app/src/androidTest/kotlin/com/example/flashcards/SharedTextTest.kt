package com.example.flashcards

import android.content.Intent
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class SharedTextTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    @get:Rule
    val phone = PhoneRotation()

    private val application = ApplicationProvider.getApplicationContext<FlashcardsApplication>()

    @Before
    fun startWithoutCards() {
        application.database.clearAllTables()
    }

    @Test
    fun importsTheCardsOfASharedText() {
        runBlocking {
            application.database.cardDao().insert(Card(question = "Capital of Italy?", answer = "Rome"))
        }

        ActivityScenario.launch<MainActivity>(
            share("My cards\ncapital of italy?;Roma\nCapital of Spain?;Madrid\nCapital of France?;Paris"),
        ).use {
            waitForText("2 cards imported")
            waitForText("3 cards")
            compose.onNodeWithText("Capital of Italy?").assertIsDisplayed()
            compose.onNodeWithText("Capital of Spain?").assertIsDisplayed()
            compose.onNodeWithText("Capital of France?").assertIsDisplayed()
        }
    }

    /** The first text opens the application: Android does not deliver a second one to it in every launch mode. */
    @Test
    fun importsATextSharedWhileTheApplicationIsOpen() {
        ActivityScenario.launch<MainActivity>(share("Capital of Italy?;Rome")).use {
            waitForText("1 card imported")

            application.startActivity(
                share("Capital of Spain?;Madrid\nCapital of France?;Paris").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )

            waitForText("2 cards imported")
            waitForText("3 cards")
        }
    }

    @Test
    fun turningThePhoneAfterAnImportDoesNotBringDeletedCardsBack() {
        ActivityScenario.launch<MainActivity>(share("Capital of Italy?;Rome\nCapital of Spain?;Madrid")).use { scenario ->
            waitForText("2 cards imported")
            waitForText("2 cards")
            compose.onNodeWithContentDescription("Delete Capital of Italy?").performClick()
            waitForText("1 card")

            phone.turnToLandscape(scenario)
            waitForText("1 card")
            phone.turnToPortrait(scenario)

            waitForText("1 card")
            compose.onNodeWithText("Capital of Italy?").assertDoesNotExist()
            compose.onNodeWithText("Capital of Spain?").assertIsDisplayed()
        }
    }

    /** The intent of another application, addressed as the system does once the user has chosen this one. */
    private fun share(text: String): Intent {
        val intent = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .setPackage(application.packageName)
            .putExtra(Intent.EXTRA_TEXT, text)
        val receiver = intent.resolveActivity(application.packageManager)
        assertNotNull("The application does not accept a shared text", receiver)
        return intent.setComponent(receiver)
    }

    private fun waitForText(text: String) {
        compose.waitUntilExactlyOneExists(hasText(text), timeoutMillis = 10_000)
    }
}
