package com.example.flashcards

import android.app.Application
import androidx.room.Room
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class FlashcardsApplication : Application() {

    val database: CardDatabase by lazy {
        Room.databaseBuilder(this, CardDatabase::class.java, "flashcards.db").build()
    }

    // Outlives the activity: leaving the screen just after a tap must not cancel the write.
    private val writeScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    fun addCard(card: Card) {
        writeScope.launch { database.cardDao().insert(card) }
    }

    fun deleteCard(card: Card) {
        writeScope.launch { database.cardDao().delete(card) }
    }
}
