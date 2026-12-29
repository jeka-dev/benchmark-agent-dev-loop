package com.example.expenses

import android.Manifest.permission.POST_NOTIFICATIONS
import android.app.LocaleManager
import android.os.LocaleList
import androidx.annotation.RequiresApi
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until

private val instrumentation get() = InstrumentationRegistry.getInstrumentation()

/** Changes the language of the application, as the settings of Android 13 do. */
@RequiresApi(33)
fun setApplicationLanguage(tag: String) {
    instrumentation.targetContext.getSystemService(LocaleManager::class.java).applicationLocales =
        LocaleList.forLanguageTags(tag)
}

/** Allows the notifications, so that the application does not ask for it over its screen. */
@RequiresApi(33)
fun allowNotifications() =
    instrumentation.uiAutomation.grantRuntimePermission(instrumentation.targetContext.packageName, POST_NOTIFICATIONS)

fun UiDevice.find(selector: BySelector): UiObject2 =
    checkNotNull(wait(Until.findObject(selector), 10_000)) { "$selector is not shown" }

/** Compose exposes the description on a child of the text field. */
fun UiDevice.type(field: String, text: String) {
    find(By.desc(field)).parent.text = text
    find(By.text(text))
}

fun MainActivity.deleteAllExpenses() {
    val book = (application as ExpensesApplication).book
    book.expenses.forEach { book.delete(it.id) }
}
