package com.example.flashcards

import android.app.Application
import androidx.room.Room

class FlashcardsApplication : Application() {

    /** Replaced by a database in memory in the instrumented tests. */
    lateinit var database: CardDatabase

    override fun onCreate() {
        super.onCreate()
        database = Room.databaseBuilder(this, CardDatabase::class.java, "flashcards.db").build()
    }
}
