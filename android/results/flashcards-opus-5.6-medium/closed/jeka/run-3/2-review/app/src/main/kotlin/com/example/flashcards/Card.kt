package com.example.flashcards

import androidx.room.Entity
import androidx.room.PrimaryKey

/** The id is given by the database, and grows with each added card. */
@Entity(tableName = "card")
data class Card(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val question: String,
    val answer: String,
)

/** Creates a card from what the user typed, or returns null when the question or the answer is blank. */
fun createCard(question: String, answer: String): Card? =
    if (question.isBlank() || answer.isBlank()) null
    else Card(question = question.trim(), answer = answer.trim())

fun cardCountLabel(count: Int): String = if (count == 1) "1 card" else "$count cards"
