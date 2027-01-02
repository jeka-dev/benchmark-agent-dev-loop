package com.example.bookmarks

import android.app.Application
import androidx.room.Room
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class BookmarksApplication : Application() {

    val database: BookmarkDatabase by lazy {
        Room.databaseBuilder(this, BookmarkDatabase::class.java, "bookmarks.db")
            .addMigrations(MIGRATION_1_2)
            .build()
    }

    private val writeScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val writeLock = Mutex()

    /** Runs the writes one by one, in the order of the calls. They complete even if the screen is closed meanwhile. */
    fun write(action: suspend BookmarkDao.() -> Unit) {
        writeScope.launch(start = CoroutineStart.UNDISPATCHED) {
            writeLock.withLock { database.bookmarks().action() }
        }
    }
}
