package com.example.flashcards

import android.app.Application
import androidx.room.Room
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class FlashcardsApplication : Application() {
    val database: CardDatabase by lazy {
        Room.databaseBuilder(this, CardDatabase::class.java, "flashcards.db").build()
    }

    /** For the writes: they must complete even when the screen is closed right after. */
    val writeScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
}
