package com.example.flashcards

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel

/**
 * The cards shown on the screen. Each change is one small write, done before the screen
 * shows it, so that a card the user sees is never lost when the application is stopped.
 */
class FlashcardsViewModel(application: Application) : AndroidViewModel(application) {

    private val database = FlashcardDatabase(application)

    var cards by mutableStateOf(database.cards())
        private set

    /** Returns whether the card was added: it is not when one of the texts is blank. */
    fun add(question: String, answer: String): Boolean {
        val draft = cardDraftOf(question, answer) ?: return false
        cards = cards + database.add(draft)
        return true
    }

    fun delete(card: Flashcard) {
        database.delete(card.id)
        cards = cards.filterNot { it.id == card.id }
    }

    override fun onCleared() {
        database.close()
    }
}
