package com.example.flashcards

import android.content.Context
import android.content.Intent
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.rules.ExternalResource

val targetContext: Context
    get() = InstrumentationRegistry.getInstrumentation().targetContext

/** Runs before the activity starts, so that each test begins without any card. */
class EmptyStoreRule : ExternalResource() {
    override fun before() {
        targetContext.deleteDatabase(CardStore.DATABASE_NAME)
    }
}

/** What another application sends to share a text, once the user has chosen this one. */
fun shareIntent(text: String): Intent =
    Intent(Intent.ACTION_SEND)
        .setType("text/plain")
        .setPackage(targetContext.packageName)
        .putExtra(Intent.EXTRA_TEXT, text)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
