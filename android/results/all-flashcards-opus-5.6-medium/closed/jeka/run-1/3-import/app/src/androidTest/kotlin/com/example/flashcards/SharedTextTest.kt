package com.example.flashcards

import android.content.Intent
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class SharedTextTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    @Test
    fun importsTheCardsOfASharedText() {
        val application = ApplicationProvider.getApplicationContext<FlashcardsApplication>()
        application.database.clearAllTables()
        runBlocking {
            application.database.cardDao().insert(Card(question = "Capital of Italy?", answer = "Rome"))
        }
        val share = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .setPackage(application.packageName)
            .putExtra(
                Intent.EXTRA_TEXT,
                "My cards\ncapital of italy?;Roma\nCapital of Spain?;Madrid\nCapital of France?;Paris",
            )
        // As the system does to propose the applications that accept a text
        val receiver = share.resolveActivity(application.packageManager)
        assertNotNull("The application does not accept a shared text", receiver)

        ActivityScenario.launch<MainActivity>(share.setComponent(receiver)).use {
            compose.waitUntilExactlyOneExists(hasText("2 cards imported"), timeoutMillis = 10_000)
            compose.waitUntilExactlyOneExists(hasText("3 cards"), timeoutMillis = 10_000)
            compose.onNodeWithText("Capital of Italy?").assertIsDisplayed()
            compose.onNodeWithText("Capital of Spain?").assertIsDisplayed()
            compose.onNodeWithText("Capital of France?").assertIsDisplayed()
        }
    }
}
