package com.example.bookmarks

import android.app.Application
import androidx.room.Room
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class BookmarksApplication : Application() {

    val bookmarkDao: BookmarkDao by lazy {
        Room.databaseBuilder(this, BookmarkDatabase::class.java, "bookmarks.db")
            .addMigrations(MIGRATION_1_2)
            .build()
            .bookmarkDao()
    }

    private val writeScope = CoroutineScope(SupervisorJob() + Dispatchers.Default.limitedParallelism(1))
    private val writeLock = Mutex()

    /**
     * Writes one after the other, in the order of the calls: an undo never overtakes its deletion. The write completes
     * even when the screen is closed meanwhile.
     */
    fun write(block: suspend BookmarkDao.() -> Unit) {
        writeScope.launch { writeLock.withLock { bookmarkDao.block() } }
    }
}
