package com.example.flashcards

import android.app.Application
import androidx.room.Room

class FlashcardsApplication : Application() {

    val database: CardDatabase by lazy {
        Room.databaseBuilder(this, CardDatabase::class.java, "flashcards.db").build()
    }
}
