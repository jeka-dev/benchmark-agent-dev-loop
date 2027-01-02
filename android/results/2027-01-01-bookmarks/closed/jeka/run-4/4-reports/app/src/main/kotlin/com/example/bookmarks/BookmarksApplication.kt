package com.example.bookmarks

import android.app.Application
import androidx.room.Room
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class BookmarksApplication : Application() {

    val database: BookmarkDatabase by lazy {
        Room.databaseBuilder(this, BookmarkDatabase::class.java, "bookmarks.db")
            .addMigrations(MIGRATION_1_2)
            .build()
    }

    /** For the writes: they run in order, and complete even when the screen is closed meanwhile. */
    val writeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
}
