package com.example.bookmarks

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/** Keeps the bookmarks in a SQLite database. A change is on disk when its method returns. */
class BookmarkStore(context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        // AUTOINCREMENT: an id is never reused, so the order of the ids is the order of creation.
        db.execSQL(
            "CREATE TABLE bookmark (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL, address TEXT NOT NULL, " +
                "favorite INTEGER NOT NULL DEFAULT 0)",
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Version 1 had no favorites: its bookmarks become ordinary ones.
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
                            ),
                        )
                    }
                }
            }

    /** Adds a bookmark, which becomes the newest, and deletes those it replaces: all or nothing. */
    fun add(draft: BookmarkDraft, replaced: List<Bookmark>): Bookmark {
        val values = ContentValues().apply {
            put("title", draft.title)
            put("address", draft.address)
            put("favorite", if (draft.isFavorite) 1 else 0)
        }
        val id = writableDatabase.transaction {
            replaced.forEach { delete(it.id) }
            insertOrThrow("bookmark", null, values)
        }
        return Bookmark(id, draft.title, draft.address, draft.isFavorite)
    }

    /** Puts a deleted bookmark back as it was, and deletes those it replaces: all or nothing. */
    fun restore(bookmark: Bookmark, replaced: List<Bookmark>) {
        val values = ContentValues().apply {
            put("id", bookmark.id)
            put("title", bookmark.title)
            put("address", bookmark.address)
            put("favorite", if (bookmark.isFavorite) 1 else 0)
        }
        writableDatabase.transaction {
            replaced.forEach { delete(it.id) }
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

    private inline fun <T> SQLiteDatabase.transaction(block: SQLiteDatabase.() -> T): T {
        beginTransaction()
        try {
            return block().also { setTransactionSuccessful() }
        } finally {
            endTransaction()
        }
    }

    companion object {
        const val DATABASE_NAME = "bookmarks.db"
        private const val VERSION = 2
    }
}
