package com.example.bookmarks

import android.app.Application
import androidx.room.Room
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class BookmarksApplication : Application() {

    private val dao by lazy {
        Room.databaseBuilder(this, BookmarkDatabase::class.java, "bookmarks.db")
            .addMigrations(MIGRATION_1_2)
            .build()
            .bookmarks()
    }

    // Writes are done one by one, in order, and complete even if the screen is closed meanwhile
    private val writes = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))

    val bookmarks by lazy { dao.all() }

    fun save(bookmark: Bookmark) {
        writes.launch { dao.save(bookmark) }
    }

    fun setFavorite(bookmark: Bookmark, isFavorite: Boolean) {
        writes.launch { dao.setFavorite(bookmark.id, isFavorite) }
    }

    fun delete(bookmark: Bookmark) {
        writes.launch { dao.delete(bookmark.id) }
    }

    fun restore(deletion: Deletion) {
        writes.launch { dao.restore(deletion) }
    }
}
