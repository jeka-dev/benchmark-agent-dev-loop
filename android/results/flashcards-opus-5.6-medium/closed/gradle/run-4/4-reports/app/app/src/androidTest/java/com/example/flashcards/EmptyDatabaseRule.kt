package com.example.flashcards

import androidx.test.platform.app.InstrumentationRegistry
import org.junit.rules.ExternalResource

/** To run before the activity starts, so that each test begins without any card. */
class EmptyDatabaseRule : ExternalResource() {
    override fun before() {
        InstrumentationRegistry.getInstrumentation().targetContext
            .deleteDatabase(FlashcardDatabase.NAME)
    }
}
