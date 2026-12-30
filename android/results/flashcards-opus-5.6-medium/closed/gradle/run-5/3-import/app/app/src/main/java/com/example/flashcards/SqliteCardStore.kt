package com.example.flashcards

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * Keeps the cards in a SQLite database.
 *
 * The calls are synchronous on purpose: each one is a single short transaction, and a card shown
 * on the screen is then always already saved.
 */
class SqliteCardStore(context: Context) :
    SQLiteOpenHelper(context, DATABASE_NAME, null, 1), CardStore {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE card (id INTEGER PRIMARY KEY, question TEXT NOT NULL, answer TEXT NOT NULL)"
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    override fun load(): List<Card> =
        readableDatabase.rawQuery("SELECT id, question, answer FROM card ORDER BY id", null).use {
            buildList {
                while (it.moveToNext()) add(Card(it.getLong(0), it.getString(1), it.getString(2)))
            }
        }

    override fun insert(newCards: List<NewCard>): List<Card> {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val cards = newCards.map { (question, answer) ->
                val values = ContentValues().apply {
                    put("question", question)
                    put("answer", answer)
                }
                Card(db.insertOrThrow("card", null, values), question, answer)
            }
            db.setTransactionSuccessful()
            return cards
        } finally {
            db.endTransaction()
        }
    }

    override fun delete(id: Long) {
        writableDatabase.delete("card", "id = ?", arrayOf(id.toString()))
    }

    companion object {
        const val DATABASE_NAME = "flashcards.db"
    }
}
