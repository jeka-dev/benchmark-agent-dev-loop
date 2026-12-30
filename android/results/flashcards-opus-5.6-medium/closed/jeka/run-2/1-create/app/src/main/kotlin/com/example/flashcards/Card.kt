package com.example.flashcards

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity
data class Card(
    val question: String,
    val answer: String,
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
)

/** The card for what the user typed, without leading and trailing spaces, or null when a text is blank. */
fun newCard(question: String, answer: String): Card? =
    if (question.isBlank() || answer.isBlank()) null else Card(question.trim(), answer.trim())

// Not a plurals resource: these follow the language of the device, and some languages would give "0 card".
fun cardCountText(count: Int): String = if (count == 1) "1 card" else "$count cards"
