package com.example.flashcards

data class Card(val id: Long, val question: String, val answer: String)

/**
 * Not a plural resource: Android picks the plural form with the language of the device, and
 * would write "0 card" on a French one.
 */
fun cardCountLabel(count: Int): String = if (count == 1) "1 card" else "$count cards"
