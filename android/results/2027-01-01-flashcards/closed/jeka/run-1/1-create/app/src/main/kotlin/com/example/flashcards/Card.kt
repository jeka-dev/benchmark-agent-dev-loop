package com.example.flashcards

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "cards")
data class Card(
    val question: String,
    val answer: String,
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
)

/** The card to add for what the user typed, or null if the question or the answer is blank. */
fun newCard(question: String, answer: String): Card? =
    if (question.isBlank() || answer.isBlank()) null else Card(question.trim(), answer.trim())

/** Not an Android plural: these follow the language of the device, and French, for one, would give "0 card". */
fun cardCountLabel(count: Int): String = if (count == 1) "1 card" else "$count cards"
