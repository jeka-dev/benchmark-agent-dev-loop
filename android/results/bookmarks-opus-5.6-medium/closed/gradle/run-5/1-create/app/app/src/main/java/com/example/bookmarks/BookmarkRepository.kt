package com.example.bookmarks

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class Bookmark(val id: Long, val title: String, val address: String)

/**
 * The stored bookmarks. There is one repository for the whole process: its changes are applied one
 * after the other, away from the main thread, and are completed even when the screen is closed.
 */
class BookmarkRepository(context: Context) {
    private val database = BookmarkDatabase(context)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
    private val _bookmarks = MutableStateFlow(emptyList<Bookmark>())

    /** The bookmarks, the newest first. */
    val bookmarks: StateFlow<List<Bookmark>> = _bookmarks.asStateFlow()

    init {
        change { }
    }

    fun add(bookmark: NewBookmark) = change {
        val values = ContentValues().apply {
            put("title", bookmark.title)
            put("address", bookmark.address)
        }
        insertOrThrow("bookmark", null, values)
    }

    fun delete(id: Long) = change {
        delete("bookmark", "id = ?", arrayOf(id.toString()))
    }

    private fun change(block: SQLiteDatabase.() -> Unit) {
        scope.launch {
            database.writableDatabase.block()
            _bookmarks.value = database.readBookmarks()
        }
    }
}

private class BookmarkDatabase(context: Context) :
    SQLiteOpenHelper(context, "bookmarks.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE bookmark (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL, address TEXT NOT NULL)",
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    fun readBookmarks(): List<Bookmark> =
        readableDatabase.rawQuery("SELECT id, title, address FROM bookmark ORDER BY id DESC", null)
            .use { cursor ->
                buildList {
                    while (cursor.moveToNext()) {
                        add(Bookmark(cursor.getLong(0), cursor.getString(1), cursor.getString(2)))
                    }
                }
            }
}
