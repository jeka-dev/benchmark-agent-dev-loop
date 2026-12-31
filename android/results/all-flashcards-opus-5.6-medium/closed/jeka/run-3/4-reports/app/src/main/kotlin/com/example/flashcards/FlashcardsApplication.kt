package com.example.flashcards

import android.app.Application
import androidx.room.Room

class FlashcardsApplication : Application() {

    /** The tests replace it with a database in memory. */
    lateinit var database: CardDatabase

    override fun onCreate() {
        super.onCreate()
        database = Room.databaseBuilder(this, CardDatabase::class.java, "flashcards.db").build()
    }
}
