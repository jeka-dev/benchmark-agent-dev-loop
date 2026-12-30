package com.example.flashcards

data class Card(val question: String, val answer: String)

fun add(all: List<Card>, question: String, answer: String) =
    if (question.isBlank() || answer.isBlank()) all else all + Card(question.trim(), answer.trim())

/** Adds the cards of a shared text, one per line, as 'question;answer'. */
fun import(all: List<Card>, text: String) = text.lines().fold(all) { cards, line ->
    val question = line.substringBefore(';').trim()
    if (';' !in line || cards.any { it.question.equals(question, true) }) cards else add(cards, question, line.substringAfter(';'))
}

fun count(number: Int) = if (number == 1) "1 card" else "$number cards"

/** The cards left to review, the current one first. */
data class Review(val left: List<Card>, val position: Int = 1, val again: Int = 0, val answered: Boolean = false) {
    val total get() = position + left.size - 1
    fun known() = Review(left.drop(1), position + 1, again)
    fun again() = Review(left.drop(1) + left.first(), position + 1, again + 1)
    fun summary() = "Finished: ${position - 1 - again} known, $again again"
}

/** One line per text: a question or an answer typed in a field, or in a line of a shared text, has no line break. */
fun toText(all: List<Card>) = all.joinToString("\n") { "${it.question}\n${it.answer}" }

fun fromText(text: String) = if (text.isEmpty()) emptyList() else text.split("\n").chunked(2) { (question, answer) -> Card(question, answer) }
