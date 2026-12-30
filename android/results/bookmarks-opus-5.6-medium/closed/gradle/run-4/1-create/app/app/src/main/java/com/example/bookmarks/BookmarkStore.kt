package com.example.bookmarks

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class Bookmark(val id: Long, val title: String, val address: String)

/** Keeps the bookmarks in a SQLite database. A change is on disk when its method returns. */
class BookmarkStore(context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        // AUTOINCREMENT: an id is never reused, so the order of the ids is the order of creation.
        db.execSQL(
            "CREATE TABLE bookmark (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL, address TEXT NOT NULL)",
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    /** All the bookmarks, the newest first. */
    fun all(): List<Bookmark> =
        readableDatabase.rawQuery("SELECT id, title, address FROM bookmark ORDER BY id DESC", null)
            .use { cursor ->
                buildList {
                    while (cursor.moveToNext()) {
                        add(Bookmark(cursor.getLong(0), cursor.getString(1), cursor.getString(2)))
                    }
                }
            }

    fun add(draft: BookmarkDraft): Bookmark {
        val values = ContentValues().apply {
            put("title", draft.title)
            put("address", draft.address)
        }
        val id = writableDatabase.insertOrThrow("bookmark", null, values)
        return Bookmark(id, draft.title, draft.address)
    }

    fun delete(id: Long) {
        writableDatabase.delete("bookmark", "id = ?", arrayOf(id.toString()))
    }

    companion object {
        const val DATABASE_NAME = "bookmarks.db"
    }
}
