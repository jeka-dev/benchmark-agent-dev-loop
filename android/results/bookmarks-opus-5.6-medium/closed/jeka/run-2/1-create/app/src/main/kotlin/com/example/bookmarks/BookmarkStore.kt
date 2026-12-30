package com.example.bookmarks

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class Bookmark(val id: Long, val title: String, val address: String)

/** The bookmarks kept on the device. A change is on disk when the function returns. */
class BookmarkStore(context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE bookmark (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL, address TEXT NOT NULL)"
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    /** Newest first. */
    fun all(): List<Bookmark> =
        readableDatabase.rawQuery("SELECT id, title, address FROM bookmark ORDER BY id DESC", null).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(Bookmark(cursor.getLong(0), cursor.getString(1), cursor.getString(2)))
                }
            }
        }

    fun add(input: BookmarkInput) {
        val values = ContentValues().apply {
            put("title", input.title)
            put("address", input.address)
        }
        writableDatabase.insertOrThrow("bookmark", null, values)
    }

    fun delete(id: Long) {
        writableDatabase.delete("bookmark", "id = ?", arrayOf(id.toString()))
    }

    companion object {
        const val DATABASE_NAME = "bookmarks.db"
    }
}
