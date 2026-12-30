package com.example.flashcards

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CardsViewModel(application: Application) : AndroidViewModel(application) {
    private val dao = CardDatabase.get(application).cardDao()

    /** Null until the cards are read from the database. */
    val cards: StateFlow<List<Card>?> =
        dao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun add(card: Card) {
        viewModelScope.launch { dao.insert(card) }
    }

    fun delete(card: Card) {
        viewModelScope.launch { dao.delete(card.id) }
    }
}
