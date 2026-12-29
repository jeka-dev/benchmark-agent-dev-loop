package com.example.expenses

import android.content.res.Configuration
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescriptionExactly
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.util.Locale
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FrenchTest {

    @get:Rule(order = 0)
    val permission = allowNotifications()

    @get:Rule(order = 1)
    val rule = createAndroidComposeRule<MainActivity>()

    private var language by mutableStateOf("fr-FR")

    /**
     * Shows the screen in [language]. Changing the language of the device instead restarts the
     * activity behind the back of the rule, which then sometimes waits forever.
     */
    @Before
    fun showScreen() {
        val repository = (rule.activity.application as ExpensesApplication).repository
        rule.waitUntil(5_000) { repository.expenses.value != null }
        repository.expenses.value!!.forEach { repository.delete(it.id) }
        rule.waitUntil(5_000) { repository.expenses.value!!.isEmpty() }
        rule.runOnUiThread {
            rule.activity.setContent {
                val configuration = Configuration(LocalConfiguration.current)
                configuration.setLocale(Locale.forLanguageTag(language))
                val context = LocalContext.current.createConfigurationContext(configuration)
                CompositionLocalProvider(
                    LocalConfiguration provides configuration,
                    LocalContext provides context,
                    LocalResources provides context.resources,
                ) {
                    val expenses by repository.expenses.collectAsState()
                    ExpensesScreen(expenses, repository::add, repository::delete)
                }
            }
        }
    }

    private fun waitFor(matcher: SemanticsMatcher) = rule.waitUntil(5_000) {
        rule.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()
    }

    private fun type(field: String, text: String) =
        rule.onNode(hasSetTextAction() and hasContentDescriptionExactly(field))
            .performTextReplacement(text)

    private fun click(button: String) =
        rule.onNode(hasText(button) and hasClickAction()).performClick()

    @Test
    fun isInFrenchThenInEnglish() {
        waitFor(hasText("Total : 0,00 €"))
        type("Libellé", "Pain")
        type("Montant", "12,5")
        click("Ajouter")
        waitFor(hasText("Total : 12,50 €"))
        type("Libellé", "Lait")
        type("Montant", "7.80")
        click("Ajouter")
        waitFor(hasText("Total : 20,30 €"))
        waitFor(hasText("12,50 €"))
        waitFor(hasContentDescriptionExactly("Supprimer Pain"))

        // Not translated: in English.
        language = "de-DE"
        waitFor(hasText("Total: 20.30 €"))
        waitFor(hasText("12.50 €"))
        waitFor(hasContentDescriptionExactly("Delete Pain"))
    }
}
