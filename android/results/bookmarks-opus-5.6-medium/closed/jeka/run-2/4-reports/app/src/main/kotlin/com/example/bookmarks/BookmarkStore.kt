package com.example.bookmarks

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/** The id increases with each bookmark: the newest has the greatest one. */
data class Bookmark(val id: Long, val title: String, val address: String, val favorite: Boolean = false)

/** The bookmarks kept on the device. A change is on disk when the function returns. */
class BookmarkStore(context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, 2) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE bookmark (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL, address TEXT NOT NULL, " +
                "favorite INTEGER NOT NULL DEFAULT 0)"
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Version 1 of the database, in version 1.0.0 of the application, had no favorites.
        if (oldVersion < 2) db.execSQL("ALTER TABLE bookmark ADD COLUMN favorite INTEGER NOT NULL DEFAULT 0")
    }

    fun all(): List<Bookmark> =
        readableDatabase.rawQuery("SELECT id, title, address, favorite FROM bookmark", null).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(Bookmark(cursor.getLong(0), cursor.getString(1), cursor.getString(2), cursor.getInt(3) != 0))
                }
            }
        }

    /** Adds the bookmark, or replaces the one that has the same address. Returns its id, the greatest of all. */
    fun save(input: BookmarkInput): Long = inTransaction { db ->
        val bookmark = bookmarkToSave(input, all())
        bookmark.replacedIds.forEach(::delete)
        db.insertOrThrow("bookmark", null, valuesOf(bookmark.title, bookmark.address, bookmark.favorite))
    }

    /** Brings a deleted bookmark back. It keeps its id, thus its place in the list. */
    fun restore(deletion: Deletion) = inTransaction { db ->
        idsReplacedByUndo(deletion, all()).forEach(::delete)
        val bookmark = deletion.bookmark
        val values = valuesOf(bookmark.title, bookmark.address, bookmark.favorite).apply { put("id", bookmark.id) }
        db.insertOrThrow("bookmark", null, values)
    }

    fun setFavorite(id: Long, favorite: Boolean) {
        val values = ContentValues().apply { put("favorite", if (favorite) 1 else 0) }
        writableDatabase.update("bookmark", values, "id = ?", arrayOf(id.toString()))
    }

    fun delete(id: Long) {
        writableDatabase.delete("bookmark", "id = ?", arrayOf(id.toString()))
    }

    private fun valuesOf(title: String, address: String, favorite: Boolean) = ContentValues().apply {
        put("title", title)
        put("address", address)
        put("favorite", if (favorite) 1 else 0)
    }

    private fun <T> inTransaction(action: (SQLiteDatabase) -> T): T {
        val db = writableDatabase
        db.beginTransaction()
        try {
            return action(db).also { db.setTransactionSuccessful() }
        } finally {
            db.endTransaction()
        }
    }

    companion object {
        const val DATABASE_NAME = "bookmarks.db"
    }
}
