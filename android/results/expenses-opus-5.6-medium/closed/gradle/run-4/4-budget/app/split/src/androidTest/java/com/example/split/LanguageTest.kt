package com.example.split

import android.app.LocaleManager
import android.os.LocaleList
import android.os.SystemClock
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Changes the language of the application while it is running. */
@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 33)
class LanguageTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private val localeManager = InstrumentationRegistry.getInstrumentation().targetContext
        .getSystemService(LocaleManager::class.java)

    @After
    fun restoreLanguage() {
        localeManager.applicationLocales = LocaleList.getEmptyLocaleList()
    }

    private fun currentButton(): String {
        var text = ""
        rule.activityRule.scenario.onActivity { text = it.getString(R.string.split) }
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
    fun theResultFollowsTheLanguage() {
        switchTo("fr-FR", "Partager")
        rule.onNodeWithContentDescription("Montant").performTextReplacement("10,00")
        rule.onNodeWithContentDescription("Personnes").performTextReplacement("3")
        rule.onNodeWithText("Partager").performClick()
        rule.onNodeWithText("Chacun paie 3,34 €").assertIsDisplayed()

        switchTo("de-DE", "Split")
        rule.onNodeWithText("Each pays 3.34 €").assertIsDisplayed()
        rule.onNodeWithContentDescription("People").performTextReplacement("0")
        rule.onNodeWithText("Split").performClick()
        rule.onNodeWithText("Invalid").assertIsDisplayed()

        switchTo("fr-CA", "Partager")
        rule.onNodeWithText("Montant ou nombre invalide").assertIsDisplayed()
    }
}
