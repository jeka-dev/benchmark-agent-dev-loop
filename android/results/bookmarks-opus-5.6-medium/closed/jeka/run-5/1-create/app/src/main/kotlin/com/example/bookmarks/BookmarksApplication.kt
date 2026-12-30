package com.example.bookmarks

import android.app.Application
import androidx.room.Room
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

class BookmarksApplication : Application() {

    val repository by lazy {
        BookmarkRepository(Room.databaseBuilder(this, BookmarkDatabase::class.java, "bookmarks.db").build().bookmarks())
    }
}

class BookmarkRepository(private val dao: BookmarkDao) {

    // Lives as long as the process, so that leaving the screen doesn't cancel a write.
    // One write at a time, to keep them in the order of the user's actions.
    private val writes = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))

    val newestFirst: Flow<List<Bookmark>> = dao.newestFirst()

    fun add(title: String, address: String) {
        writes.launch { dao.insert(Bookmark(title = title, address = address)) }
    }

    fun delete(bookmark: Bookmark) {
        writes.launch { dao.delete(bookmark.id) }
    }
}
