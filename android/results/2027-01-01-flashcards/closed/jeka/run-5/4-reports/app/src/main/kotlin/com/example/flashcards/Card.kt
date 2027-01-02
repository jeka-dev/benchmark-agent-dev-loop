package com.example.flashcards

import androidx.room.Entity
import androidx.room.PrimaryKey

/** The ids increase with each card, so they give the order in which the cards were added. */
@Entity(tableName = "card")
data class Card(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val question: String,
    val answer: String,
)

/** Returns the card made of the trimmed texts, or `null` when one of them is blank. */
fun newCardOrNull(question: String, answer: String): Card? {
    if (question.isBlank() || answer.isBlank()) return null
    return Card(question = question.trim(), answer = answer.trim())
}

fun cardCountText(count: Int): String = if (count == 1) "1 card" else "$count cards"
