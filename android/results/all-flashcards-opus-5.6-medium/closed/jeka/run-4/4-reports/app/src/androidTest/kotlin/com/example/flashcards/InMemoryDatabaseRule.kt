package com.example.flashcards

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.rules.ExternalResource

/** Makes the application use an empty database in memory: the cards of the device are left untouched. */
class InMemoryDatabaseRule : ExternalResource() {

    val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as FlashcardsApplication
    private val deviceDatabase = app.database

    override fun before() {
        app.database = Room.inMemoryDatabaseBuilder(app, CardDatabase::class.java).build()
    }

    override fun after() {
        app.database.close()
        app.database = deviceDatabase
    }

    fun insert(question: String, answer: String) = runBlocking {
        app.database.cardDao().insert(Card(question = question, answer = answer))
    }
}
