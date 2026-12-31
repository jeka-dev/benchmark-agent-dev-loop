package com.example.flashcards

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CardsViewModel(application: Application) : AndroidViewModel(application) {

    private val dao = (application as FlashcardsApplication).database.cardDao()

    /** The cards in the order they were added, or `null` until they are loaded. */
    val cards: StateFlow<List<Card>?> =
        dao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Returns `false`, without adding anything, if the question or the answer is blank. */
    fun add(question: String, answer: String): Boolean {
        val card = newCard(question, answer) ?: return false
        viewModelScope.launch { dao.insert(card) }
        return true
    }

    fun delete(card: Card) {
        viewModelScope.launch { dao.delete(card.id) }
    }
}
