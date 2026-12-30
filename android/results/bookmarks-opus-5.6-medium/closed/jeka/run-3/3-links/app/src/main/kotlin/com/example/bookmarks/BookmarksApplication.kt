package com.example.bookmarks

import android.app.Application
import androidx.room.Room

class BookmarksApplication : Application() {
    val database: BookmarkDatabase by lazy {
        Room.databaseBuilder(this, BookmarkDatabase::class.java, "bookmarks.db")
            .addMigrations(MIGRATION_1_2)
            .build()
    }
}
