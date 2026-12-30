package com.example.bookmarks

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class Bookmark(val id: Long, val title: String, val address: String)

/**
 * The bookmarks kept on the device.
 *
 * The calls are synchronous: each one is a single short statement on a small local table, and a
 * bookmark shown on the screen is thereby always one already written.
 */
class BookmarkStore(context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE bookmark (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "title TEXT NOT NULL, " +
                "address TEXT NOT NULL)"
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    /** All the bookmarks, the newest first. */
    fun all(): List<Bookmark> =
        readableDatabase.rawQuery("SELECT id, title, address FROM bookmark ORDER BY id DESC", null).use {
            buildList {
                while (it.moveToNext()) add(Bookmark(it.getLong(0), it.getString(1), it.getString(2)))
            }
        }

    fun add(draft: Draft) {
        val values = ContentValues().apply {
            put("title", draft.title)
            put("address", draft.address)
        }
        writableDatabase.insertOrThrow("bookmark", null, values)
    }

    fun delete(bookmark: Bookmark) {
        writableDatabase.delete("bookmark", "id = ?", arrayOf(bookmark.id.toString()))
    }

    companion object {
        const val DATABASE_NAME = "bookmarks.db"
    }
}
