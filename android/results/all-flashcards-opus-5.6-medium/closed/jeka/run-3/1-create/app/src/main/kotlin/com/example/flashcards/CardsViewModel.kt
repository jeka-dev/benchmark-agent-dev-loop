package com.example.flashcards

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CardsViewModel(private val dao: CardDao) : ViewModel() {

    /** `null` until the cards are loaded. */
    val cards: StateFlow<List<Card>?> =
        dao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Returns `false`, without adding anything, when the question or the answer is blank. */
    fun add(question: String, answer: String): Boolean {
        val card = newCard(question, answer) ?: return false
        viewModelScope.launch { dao.insert(card) }
        return true
    }

    fun delete(card: Card) {
        viewModelScope.launch { dao.delete(card.id) }
    }
}
