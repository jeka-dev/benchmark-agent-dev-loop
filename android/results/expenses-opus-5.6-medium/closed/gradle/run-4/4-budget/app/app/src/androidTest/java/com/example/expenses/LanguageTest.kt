package com.example.expenses

import android.app.LocaleManager
import android.os.LocaleList
import android.os.SystemClock
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Changes the language of the application while it is running. */
@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 33)
class LanguageTest {

    @get:Rule
    val rule = createEmptyComposeRule()

    private lateinit var scenario: ActivityScenario<MainActivity>

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val localeManager = context.getSystemService(LocaleManager::class.java)

    @Before
    fun start() {
        allowNotifications()
        clearNotifications()
        context.deleteDatabase("expenses.db")
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    @After
    fun stop() {
        scenario.close()
        localeManager.applicationLocales = LocaleList.getEmptyLocaleList()
    }

    private fun currentButton(): String {
        var text = ""
        scenario.onActivity { text = it.getString(R.string.add) }
        return text
    }

    /** [button] is the text of the button in the new language. */
    private fun switchTo(language: String, button: String) {
        localeManager.applicationLocales = LocaleList.forLanguageTags(language)
        // Not rule.waitUntil: it can wait forever for the screen that is being replaced.
        val deadline = SystemClock.uptimeMillis() + 20_000
        while (currentButton() != button) {
            check(SystemClock.uptimeMillis() < deadline) { "The language is still not $language" }
            Thread.sleep(100)
        }
        rule.waitForIdle()
    }

    @Test
    fun expensesAreRightInBothLanguages() {
        switchTo("fr-FR", "Ajouter")
        add("Libellé", "Pain", "Montant", "12,5", "Ajouter")
        add("Libellé", "Lait", "Montant", "7.80", "Ajouter")
        rule.onNodeWithText("12,50 €").assertIsDisplayed()
        rule.onNodeWithText("7,80 €").assertIsDisplayed()
        rule.onNodeWithText("Total : 20,30 €").assertIsDisplayed()

        switchTo("de-DE", "Add")
        rule.onNodeWithText("12.50 €").assertIsDisplayed()
        rule.onNodeWithText("Total: 20.30 €").assertIsDisplayed()
        add("Label", "Tea", "Amount", "1,05", "Add")
        rule.onNodeWithText("Total: 21.35 €").assertIsDisplayed()

        switchTo("fr-CA", "Ajouter")
        rule.onNodeWithText("1,05 €").assertIsDisplayed()
        rule.onNodeWithContentDescription("Supprimer Pain").performClick()
        rule.onNodeWithText("Total : 8,85 €").assertIsDisplayed()
        rule.onNodeWithContentDescription("Supprimer Lait").performClick()
        rule.onNodeWithContentDescription("Supprimer Tea").performClick()
        rule.onNodeWithText("Total : 0,00 €").assertIsDisplayed()

        add("Libellé", "Loyer", "Montant", "100,5", "Ajouter")
        assertNotification("Budget dépassé", "Total : 100,50 €")
    }

    private fun add(labelField: String, label: String, amountField: String, amount: String, button: String) {
        rule.onNodeWithContentDescription(labelField).performTextReplacement(label)
        rule.onNodeWithContentDescription(amountField).performTextReplacement(amount)
        rule.onNodeWithText(button).performClick()
    }
}
