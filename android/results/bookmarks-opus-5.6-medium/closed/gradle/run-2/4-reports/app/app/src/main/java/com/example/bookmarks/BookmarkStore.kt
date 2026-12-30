package com.example.bookmarks

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/** A bookmark kept by the application. The newer it is, the greater its [id]. */
data class Bookmark(
    val id: Long,
    val title: String,
    val address: String,
    val isFavorite: Boolean = false,
)

/**
 * The bookmarks, in a SQLite database.
 *
 * The calls are synchronous: each one touches a single small table, and a bookmark is
 * thus on disk as soon as the screen shows it.
 */
class BookmarkStore(context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE bookmark (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL, " +
                "address TEXT NOT NULL, favorite INTEGER NOT NULL DEFAULT 0)"
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Version 1 had no favorites.
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE bookmark ADD COLUMN favorite INTEGER NOT NULL DEFAULT 0")
        }
    }

    fun all(): List<Bookmark> =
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
                            )
                        )
                    }
                }
            }

    fun save(draft: BookmarkDraft) {
        val bookmark = bookmarkToWrite(draft, all())
        val values = ContentValues().apply {
            put("title", bookmark.title)
            put("address", bookmark.address)
            put("favorite", if (bookmark.isFavorite) 1 else 0)
        }
        writableDatabase.transaction {
            bookmark.replacedIds.forEach(::delete)
            // A new row, thus a new id: this is what makes it the newest.
            insertOrThrow("bookmark", null, values)
        }
    }

    fun setFavorite(id: Long, isFavorite: Boolean) {
        val values = ContentValues().apply { put("favorite", if (isFavorite) 1 else 0) }
        writableDatabase.update("bookmark", values, "id = ?", arrayOf(id.toString()))
    }

    fun delete(id: Long) {
        writableDatabase.delete("bookmark", "id = ?", arrayOf(id.toString()))
    }

    /** Brings a deleted bookmark back. It has the same id, thus the same place. */
    fun undo(deletion: Deletion) {
        val replacedIds = idsReplacedByUndo(deletion, all())
        val values = ContentValues().apply {
            put("id", deletion.bookmark.id)
            put("title", deletion.bookmark.title)
            put("address", deletion.bookmark.address)
            put("favorite", if (deletion.bookmark.isFavorite) 1 else 0)
        }
        writableDatabase.transaction {
            replacedIds.forEach(::delete)
            insertOrThrow("bookmark", null, values)
        }
    }

    private fun SQLiteDatabase.transaction(block: SQLiteDatabase.() -> Unit) {
        beginTransaction()
        try {
            block()
            setTransactionSuccessful()
        } finally {
            endTransaction()
        }
    }

    companion object {
        const val DATABASE_NAME = "bookmarks.db"
        private const val VERSION = 2
    }
}
