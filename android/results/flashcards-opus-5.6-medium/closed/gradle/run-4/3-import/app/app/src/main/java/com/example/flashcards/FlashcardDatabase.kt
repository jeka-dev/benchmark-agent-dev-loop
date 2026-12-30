package com.example.flashcards

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/** Keeps the cards on the device. */
class FlashcardDatabase(context: Context) : SQLiteOpenHelper(context, NAME, null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        // AUTOINCREMENT never reuses an id, so the order of the ids is the order of addition.
        db.execSQL(
            "CREATE TABLE cards (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "question TEXT NOT NULL, " +
                "answer TEXT NOT NULL)",
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    fun cards(): List<Flashcard> =
        readableDatabase.rawQuery("SELECT id, question, answer FROM cards ORDER BY id", null).use { rows ->
            buildList {
                while (rows.moveToNext()) {
                    add(Flashcard(rows.getLong(0), rows.getString(1), rows.getString(2)))
                }
            }
        }

    fun add(draft: CardDraft): Flashcard {
        val values = ContentValues().apply {
            put("question", draft.question)
            put("answer", draft.answer)
        }
        val id = writableDatabase.insertOrThrow("cards", null, values)
        return Flashcard(id, draft.question, draft.answer)
    }

    /** Adds all the cards, or none if it fails. */
    fun addAll(drafts: List<CardDraft>): List<Flashcard> {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val cards = drafts.map(::add)
            db.setTransactionSuccessful()
            return cards
        } finally {
            db.endTransaction()
        }
    }

    fun delete(id: Long) {
        writableDatabase.delete("cards", "id = ?", arrayOf(id.toString()))
    }

    companion object {
        const val NAME = "flashcards.db"
    }
}
