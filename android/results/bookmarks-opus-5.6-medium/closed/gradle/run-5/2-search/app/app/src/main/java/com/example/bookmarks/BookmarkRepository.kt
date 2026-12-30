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

/**
 * The stored bookmarks. There is one repository for the whole process: its changes are applied one
 * after the other, away from the main thread, and are completed even when the screen is closed.
 */
class BookmarkRepository(context: Context) {
    private val database = BookmarkDatabase(context)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
    private val _bookmarks = MutableStateFlow(emptyList<Bookmark>())

    /** All the bookmarks, in no particular order. */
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

    fun setFavorite(id: Long, isFavorite: Boolean) = change {
        val values = ContentValues().apply { put("favorite", isFavorite) }
        update("bookmark", values, "id = ?", arrayOf(id.toString()))
    }

    private fun change(block: SQLiteDatabase.() -> Unit) {
        scope.launch {
            database.writableDatabase.block()
            _bookmarks.value = database.readBookmarks()
        }
    }
}

private class BookmarkDatabase(context: Context) :
    SQLiteOpenHelper(context, "bookmarks.db", null, 2) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE bookmark (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL, address TEXT NOT NULL, " +
                "favorite INTEGER NOT NULL DEFAULT 0)",
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE bookmark ADD COLUMN favorite INTEGER NOT NULL DEFAULT 0")
        }
    }

    fun readBookmarks(): List<Bookmark> =
        readableDatabase.rawQuery("SELECT id, title, address, favorite FROM bookmark", null)
            .use { cursor ->
                buildList {
                    while (cursor.moveToNext()) {
                        add(
                            Bookmark(
                                id = cursor.getLong(0),
                                title = cursor.getString(1),
                                address = cursor.getString(2),
                                isFavorite = cursor.getInt(3) != 0,
                            ),
                        )
                    }
                }
            }
}
