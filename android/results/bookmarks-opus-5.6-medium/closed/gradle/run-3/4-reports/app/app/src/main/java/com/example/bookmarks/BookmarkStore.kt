package com.example.bookmarks

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/** The [id] grows with each bookmark saved. */
data class Bookmark(val id: Long, val title: String, val address: String, val favorite: Boolean = false)

/**
 * The bookmarks kept on the device.
 *
 * The calls are synchronous: each one is a few short statements on a small local table, and a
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

    /** Adds a bookmark, or replaces the one of the same address: see [savingOf]. */
    fun save(draft: Draft) = inTransaction {
        val saving = savingOf(draft, all())
        saving.replaced.forEach(::delete)
        insert(id = null, saving.title, saving.address, saving.favorite)
    }

    /** Brings a deleted bookmark back as it was, its id included, which gives its place: see [replacedByUndo]. */
    fun undo(deletion: Deletion) = inTransaction {
        replacedByUndo(deletion, all()).forEach(::delete)
        with(deletion.bookmark) { insert(id, title, address, favorite) }
    }

    /** Without [id], the bookmark gets a new one. */
    private fun insert(id: Long?, title: String, address: String, favorite: Boolean) {
        val values = ContentValues().apply {
            if (id != null) put("id", id)
            put("title", title)
            put("address", address)
            put("favorite", if (favorite) 1 else 0)
        }
        writableDatabase.insertOrThrow("bookmark", null, values)
    }

    private fun inTransaction(block: () -> Unit) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            block()
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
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
