package com.example.flashcards

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel

class DeckViewModel(application: Application) : AndroidViewModel(application) {

    private val store = CardStore(application)

    var deck by mutableStateOf(Deck(store.load()))
        private set

    fun add(question: String, answer: String) {
        val updated = deck.add(question, answer)
        if (updated == deck) return
        store.insert(updated.cards.last())
        deck = updated
    }

    fun delete(id: Long) {
        store.delete(id)
        deck = deck.delete(id)
    }

    override fun onCleared() = store.close()
}
