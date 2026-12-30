package com.example.flashcards

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.core.database.sqlite.transaction

/** Where the cards are kept between two runs of the application. */
interface CardStore : AutoCloseable {
    /** All the cards, in the order they were added. */
    fun load(): List<Card>

    /** Inserts all the cards, or none if it fails. */
    fun insert(drafts: List<CardDraft>): List<Card>

    fun delete(id: Long)
}

class SqliteCardStore(context: Context) :
    SQLiteOpenHelper(context, DATABASE_NAME, null, 1), CardStore {

    override fun onCreate(db: SQLiteDatabase) {
        // AUTOINCREMENT never reuses an id, so the order of the ids is the order of addition.
        db.execSQL(
            """
            CREATE TABLE card (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                question TEXT NOT NULL,
                answer TEXT NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    override fun load(): List<Card> =
        readableDatabase.rawQuery("SELECT id, question, answer FROM card ORDER BY id", null).use {
            buildList {
                while (it.moveToNext()) add(Card(it.getLong(0), it.getString(1), it.getString(2)))
            }
        }

    override fun insert(drafts: List<CardDraft>): List<Card> =
        writableDatabase.transaction {
            drafts.map { (question, answer) ->
                val values = ContentValues().apply {
                    put("question", question)
                    put("answer", answer)
                }
                Card(insertOrThrow("card", null, values), question, answer)
            }
        }

    override fun delete(id: Long) {
        writableDatabase.delete("card", "id = ?", arrayOf(id.toString()))
    }

    companion object {
        const val DATABASE_NAME = "flashcards.db"
    }
}
