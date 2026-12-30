package com.example.bookmarks

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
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

    /** Adds a bookmark, in place of those with the same address. It becomes the newest one. */
    fun save(bookmark: NewBookmark) = change {
        val replaced = readBookmarks().filter { isSameAddress(it.address, bookmark.address) }
        val saved = bookmark.replacing(replaced)
        replaced.forEach { deleteBookmark(it.id) }
        insertBookmark(saved.title, saved.address, saved.isFavorite)
    }

    /** Deletes a bookmark, and returns what [restore] needs. Null when it is already deleted. */
    suspend fun delete(id: Long): Deletion? = scope.async {
        transaction {
            val bookmarks = readBookmarks()
            bookmarks.find { it.id == id }?.let { deleted ->
                deleteBookmark(id)
                Deletion(deleted, lastId = bookmarks.maxOf(Bookmark::id))
            }
        }
    }.await()

    /** Brings a deleted bookmark back. It keeps its id, and so its place in the list. */
    fun restore(deletion: Deletion) = change {
        deletion.savedAgain(readBookmarks()).forEach { deleteBookmark(it.id) }
        val bookmark = deletion.bookmark
        insertBookmark(bookmark.title, bookmark.address, bookmark.isFavorite, bookmark.id)
    }

    fun setFavorite(id: Long, isFavorite: Boolean) = change {
        val values = ContentValues().apply { put("favorite", isFavorite) }
        update("bookmark", values, "id = ?", arrayOf(id.toString()))
    }

    private fun change(block: SQLiteDatabase.() -> Unit) {
        scope.launch { transaction(block) }
    }

    private fun <T> transaction(block: SQLiteDatabase.() -> T): T {
        val db = database.writableDatabase
        db.beginTransaction()
        val result = try {
            db.block().also { db.setTransactionSuccessful() }
        } finally {
            db.endTransaction()
        }
        _bookmarks.value = db.readBookmarks()
        return result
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
}

private fun SQLiteDatabase.insertBookmark(
    title: String,
    address: String,
    isFavorite: Boolean,
    id: Long? = null,
) {
    val values = ContentValues().apply {
        // Without an id, the database gives one that is greater than all the previous ones.
        if (id != null) put("id", id)
        put("title", title)
        put("address", address)
        put("favorite", isFavorite)
    }
    insertOrThrow("bookmark", null, values)
}

private fun SQLiteDatabase.deleteBookmark(id: Long) {
    delete("bookmark", "id = ?", arrayOf(id.toString()))
}

private fun SQLiteDatabase.readBookmarks(): List<Bookmark> =
    rawQuery("SELECT id, title, address, favorite FROM bookmark", null)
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
