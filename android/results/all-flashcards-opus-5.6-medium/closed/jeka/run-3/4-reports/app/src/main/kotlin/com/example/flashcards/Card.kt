package com.example.flashcards

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity
data class Card(
    val question: String,
    val answer: String,
    /** Given by the database, increasing: it is also the order in which the cards were added. */
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
)

/** The card to add for these inputs, trimmed, or `null` when one of them is blank. */
fun newCard(question: String, answer: String): Card? =
    if (question.isBlank() || answer.isBlank()) null else Card(question.trim(), answer.trim())

fun cardCountText(count: Int): String = if (count == 1) "1 card" else "$count cards"
