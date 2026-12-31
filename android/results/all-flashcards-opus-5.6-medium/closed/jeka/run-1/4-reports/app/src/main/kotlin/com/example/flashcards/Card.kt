package com.example.flashcards

import androidx.room.Entity
import androidx.room.PrimaryKey

/** The ids increase, and are never reused: they give the order in which the cards were added. */
@Entity(tableName = "card")
data class Card(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val question: String,
    val answer: String,
)

/** Returns the card to add for what the user typed, or `null` if the question or the answer is blank. */
fun newCard(question: String, answer: String): Card? =
    if (question.isBlank() || answer.isBlank()) null
    else Card(question = question.trim(), answer = answer.trim())

fun cardCountLabel(count: Int): String = if (count == 1) "1 card" else "$count cards"
