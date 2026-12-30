package com.example.flashcards

import androidx.room.Entity
import androidx.room.PrimaryKey

/** A flashcard. The ids increase, so they also give the order in which the cards were added. */
@Entity(tableName = "card")
data class Card(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val question: String,
    val answer: String,
)

/** Creates a card from what the user typed, or returns null when the question or the answer is blank. */
fun newCard(question: String, answer: String): Card? =
    if (question.isBlank() || answer.isBlank()) null
    else Card(question = question.trim(), answer = answer.trim())

/**
 * The number of cards, as shown to the user. This is not a `plurals` resource, because these follow the grammar
 * of the language of the device: in French, 0 would give "0 card".
 */
fun cardCountText(count: Int): String = if (count == 1) "1 card" else "$count cards"
