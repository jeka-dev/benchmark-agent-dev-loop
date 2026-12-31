package com.example.flashcards

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "card")
data class Card(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val question: String,
    val answer: String,
)

/** Returns the card to add for the typed texts, or null when one of them is blank. */
fun newCardOrNull(question: String, answer: String): Card? =
    if (question.isBlank() || answer.isBlank()) null
    else Card(question = question.trim(), answer = answer.trim())

/** Not a plural resource: these follow the language of the device, where 0 may be singular. */
fun cardCountText(count: Int): String = if (count == 1) "1 card" else "$count cards"
