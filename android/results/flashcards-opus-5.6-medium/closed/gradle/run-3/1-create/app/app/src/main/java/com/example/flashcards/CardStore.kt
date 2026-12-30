package com.example.flashcards

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * Keeps the cards in a SQLite database. Writes are synchronous, so that a card
 * shown on the screen is already saved if the application is stopped.
 */
class CardStore(context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE card (id INTEGER PRIMARY KEY, question TEXT NOT NULL, answer TEXT NOT NULL)"
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    fun load(): List<Card> =
        readableDatabase.rawQuery("SELECT id, question, answer FROM card ORDER BY id", null).use {
            buildList {
                while (it.moveToNext()) add(Card(it.getLong(0), it.getString(1), it.getString(2)))
            }
        }

    fun insert(card: Card) {
        val values = ContentValues().apply {
            put("id", card.id)
            put("question", card.question)
            put("answer", card.answer)
        }
        writableDatabase.insertOrThrow("card", null, values)
    }

    fun delete(id: Long) {
        writableDatabase.delete("card", "id = ?", arrayOf(id.toString()))
    }

    companion object {
        const val DATABASE_NAME = "flashcards.db"
    }
}
