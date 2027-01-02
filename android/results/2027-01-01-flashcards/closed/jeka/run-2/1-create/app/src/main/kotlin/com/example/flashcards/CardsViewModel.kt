package com.example.flashcards

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class CardsViewModel(application: Application) : AndroidViewModel(application) {

    private val dao = CardDatabase.get(application).cardDao()

    /** The cards in the order they were added, or null until they are loaded. */
    val cards: StateFlow<List<Card>?> =
        dao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Returns false, without adding anything, if the question or the answer is blank. */
    fun add(question: String, answer: String): Boolean {
        val card = newCard(question, answer) ?: return false
        write { dao.insert(card) }
        return true
    }

    fun delete(card: Card) = write { dao.delete(card) }

    /** Completes the change even if the user leaves the screen just after asking for it. */
    private fun write(change: suspend () -> Unit) {
        viewModelScope.launch { withContext(NonCancellable) { change() } }
    }
}
