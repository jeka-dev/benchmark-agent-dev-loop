package com.example.bookmarks

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class Bookmark(
    val id: Long,
    val title: String,
    val address: String,
    val isFavorite: Boolean = false,
)

/**
 * The bookmarks, kept in a database.
 *
 * Calls are made on the main thread on purpose: each one touches a single row of a small table, and
 * the bookmark is on disk by the time the fields are emptied.
 */
class BookmarkStore(context: Context) {
    private val database = BookmarkDatabase(context)
    private val _bookmarks by lazy { MutableStateFlow(readAll()) }

    /** The newest first. */
    val bookmarks: StateFlow<List<Bookmark>> get() = _bookmarks.asStateFlow()

    fun add(bookmark: NewBookmark) {
        val values = ContentValues().apply {
            put("title", bookmark.title)
            put("address", bookmark.address)
        }
        database.writableDatabase.insertOrThrow("bookmark", null, values)
        _bookmarks.value = readAll()
    }

    fun setFavorite(id: Long, isFavorite: Boolean) {
        val values = ContentValues().apply { put("favorite", if (isFavorite) 1 else 0) }
        database.writableDatabase.update("bookmark", values, "id = ?", arrayOf(id.toString()))
        _bookmarks.value = readAll()
    }

    fun delete(id: Long) {
        database.writableDatabase.delete("bookmark", "id = ?", arrayOf(id.toString()))
        _bookmarks.value = readAll()
    }

    private fun readAll(): List<Bookmark> =
        database.readableDatabase
            .rawQuery("SELECT id, title, address, favorite FROM bookmark ORDER BY id DESC", null)
            .use { cursor ->
                buildList {
                    while (cursor.moveToNext()) {
                        add(
                            Bookmark(
                                id = cursor.getLong(0),
                                title = cursor.getString(1),
                                address = cursor.getString(2),
                                isFavorite = cursor.getInt(3) != 0,
                            )
                        )
                    }
                }
            }
}

private class BookmarkDatabase(context: Context) :
    SQLiteOpenHelper(context, "bookmarks.db", null, 2) {

    override fun onCreate(db: SQLiteDatabase) {
        // AUTOINCREMENT never reuses an id, so the ids give the order of creation.
        db.execSQL(
            "CREATE TABLE bookmark (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL, address TEXT NOT NULL, " +
                "favorite INTEGER NOT NULL DEFAULT 0)"
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Version 1 had no favorites.
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE bookmark ADD COLUMN favorite INTEGER NOT NULL DEFAULT 0")
        }
    }
}
