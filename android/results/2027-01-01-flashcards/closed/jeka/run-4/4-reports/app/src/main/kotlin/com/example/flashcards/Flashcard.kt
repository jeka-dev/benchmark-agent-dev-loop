package com.example.flashcards

import androidx.room.Entity
import androidx.room.PrimaryKey

/** The ids always increase, so they also give the order in which the cards were added. */
@Entity(tableName = "flashcards")
data class Flashcard(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val question: String,
    val answer: String,
)

/** Returns the card to add for what the user typed, or `null` if one of the texts is blank. */
fun flashcardOf(question: String, answer: String): Flashcard? =
    if (question.isBlank() || answer.isBlank()) null
    else Flashcard(question = question.trim(), answer = answer.trim())

/** Not a plural resource: some languages of the device would give "0 card". */
fun cardCountText(count: Int): String = if (count == 1) "1 card" else "$count cards"
