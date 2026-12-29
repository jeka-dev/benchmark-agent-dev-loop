package com.example.expenses

import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import org.junit.Test
import org.junit.runner.RunWith

/**
 * With UI Automator, as the Compose test rule can wait forever when the system recreates the
 * activity, which it does when the language changes.
 */
@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 33)
class LanguageTest {
    private val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())

    @Test
    fun followsTheLanguage() {
        allowNotifications()
        setApplicationLanguage("en")
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { it.deleteAllExpenses() }
            with(device) {
                find(By.text("Total: 0.00 €"))
                type("Label", "Bread")
                type("Amount", "12,5")
                find(By.text("Add")).click()
                find(By.text("Total: 12.50 €"))

                setApplicationLanguage("fr-CA")
                find(By.text("Total : 12,50 €"))
                find(By.text("12,50 €"))
                find(By.desc("Supprimer Bread"))
                type("Libellé", "Lait")
                type("Montant", "7.80")
                find(By.text("Ajouter")).click()
                find(By.text("Total : 20,30 €"))

                setApplicationLanguage("de")
                find(By.text("Total: 20.30 €"))
                find(By.text("7.80 €"))
                find(By.desc("Delete Lait"))
            }
        }
    }
}
