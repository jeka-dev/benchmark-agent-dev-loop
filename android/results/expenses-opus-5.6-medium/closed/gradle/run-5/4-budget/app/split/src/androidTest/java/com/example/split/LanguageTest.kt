package com.example.split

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
        setApplicationLanguage("fr")
        ActivityScenario.launch(MainActivity::class.java).use {
            find(By.text("Partager")).click()
            find(By.text("Montant ou nombre invalide"))
            type("Montant", "10,00")
            type("Personnes", "3")
            find(By.text("Partager")).click()
            find(By.text("Chacun paie 3,34 €"))

            // The result that is already shown follows the language too.
            setApplicationLanguage("de")
            find(By.text("Each pays 3.34 €"))
            find(By.desc("People"))
        }
    }
}
