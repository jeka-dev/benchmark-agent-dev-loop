package com.example.expenses

import android.app.LocaleManager
import android.content.Context
import android.os.Build
import android.os.LocaleList
import androidx.test.platform.app.InstrumentationRegistry

/** Sets the language of the application, as the system settings do; [tags] is empty to follow the device. */
fun setAppLanguage(tags: String) {
    // Before Android 13, the tests in English need a device in English.
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    val wanted = LocaleList.forLanguageTags(tags)
    context.getSystemService(LocaleManager::class.java).applicationLocales = wanted
    if (wanted.isEmpty) return
    // The new configuration reaches the process a little later.
    val deadline = System.currentTimeMillis() + 10_000
    while (context.applicationContext.resources.configuration.locales[0] != wanted[0]) {
        check(System.currentTimeMillis() < deadline) { "The language is still not $tags" }
        Thread.sleep(50)
    }
}
