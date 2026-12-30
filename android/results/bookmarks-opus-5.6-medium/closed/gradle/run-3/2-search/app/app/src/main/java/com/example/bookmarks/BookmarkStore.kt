package com.example.bookmarks

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/** The [id] grows with each bookmark added. */
data class Bookmark(val id: Long, val title: String, val address: String, val favorite: Boolean = false)

/**
 * The bookmarks kept on the device.
 *
 * The calls are synchronous: each one is a single short statement on a small local table, and a
 * bookmark shown on the screen is thereby always one already written.
 */
class BookmarkStore(context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, 2) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE bookmark (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "title TEXT NOT NULL, " +
                "address TEXT NOT NULL, " +
                "favorite INTEGER NOT NULL DEFAULT 0)"
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Version 1 had no favorites.
        if (oldVersion < 2) db.execSQL("ALTER TABLE bookmark ADD COLUMN favorite INTEGER NOT NULL DEFAULT 0")
    }

    /** All the bookmarks, in no particular order: see [shownBookmarks]. */
    fun all(): List<Bookmark> =
        readableDatabase.rawQuery("SELECT id, title, address, favorite FROM bookmark", null).use {
            buildList {
                while (it.moveToNext()) {
                    add(Bookmark(it.getLong(0), it.getString(1), it.getString(2), it.getInt(3) != 0))
                }
            }
        }

    fun add(draft: Draft) {
        val values = ContentValues().apply {
            put("title", draft.title)
            put("address", draft.address)
        }
        writableDatabase.insertOrThrow("bookmark", null, values)
    }

    fun setFavorite(bookmark: Bookmark, favorite: Boolean) {
        val values = ContentValues().apply { put("favorite", if (favorite) 1 else 0) }
        writableDatabase.update("bookmark", values, "id = ?", arrayOf(bookmark.id.toString()))
    }

    fun delete(bookmark: Bookmark) {
        writableDatabase.delete("bookmark", "id = ?", arrayOf(bookmark.id.toString()))
    }

    companion object {
        const val DATABASE_NAME = "bookmarks.db"
    }
}
