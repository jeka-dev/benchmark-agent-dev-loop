package com.example.expenses

import android.app.LocaleManager
import android.os.LocaleList
import androidx.annotation.RequiresApi
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import org.junit.Test
import org.junit.runner.RunWith

/** Changes the language of the application, as the settings of Android 13 do. */
@RequiresApi(33)
fun setApplicationLanguage(tag: String) {
    val context = InstrumentationRegistry.getInstrumentation().targetContext
    context.getSystemService(LocaleManager::class.java).applicationLocales = LocaleList.forLanguageTags(tag)
}

/**
 * With UI Automator, as the Compose test rule can wait forever when the system recreates the
 * activity, which it does when the language changes.
 */
@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 33)
class LanguageTest {
    private val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())

    private fun find(selector: BySelector): UiObject2 =
        checkNotNull(device.wait(Until.findObject(selector), 10_000)) { "$selector is not shown" }

    /** Compose exposes the description on a child of the text field. */
    private fun type(field: String, text: String) {
        find(By.desc(field)).parent.text = text
        find(By.text(text))
    }

    @Test
    fun followsTheLanguage() {
        setApplicationLanguage("en")
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val book = (activity.application as ExpensesApplication).book
                book.expenses.forEach { book.delete(it.id) }
            }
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
