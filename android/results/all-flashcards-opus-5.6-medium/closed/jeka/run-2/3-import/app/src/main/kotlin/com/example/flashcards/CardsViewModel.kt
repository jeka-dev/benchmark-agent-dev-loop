package com.example.flashcards

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CardsViewModel(private val dao: CardDao, private val writeScope: CoroutineScope) : ViewModel() {

    /** The cards in the order they were added, or null while they are being loaded. */
    val cards: StateFlow<List<Card>?> =
        dao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _importedCount = MutableStateFlow<Int?>(null)

    /** How many cards the last shared text added, or null once the user has done something else. */
    val importedCount: StateFlow<Int?> = _importedCount.asStateFlow()

    /** Returns false, without adding anything, when the question or the answer is blank. */
    fun add(question: String, answer: String): Boolean {
        val card = newCard(question, answer) ?: return false
        clearImportedCount()
        writeScope.launch { dao.insert(card) }
        return true
    }

    fun delete(card: Card) {
        clearImportedCount()
        writeScope.launch { dao.delete(card.id) }
    }

    fun importText(text: String) {
        writeScope.launch { _importedCount.value = dao.importText(text) }
    }

    fun clearImportedCount() {
        _importedCount.value = null
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as FlashcardsApplication
                CardsViewModel(app.database.cardDao(), app.writeScope)
            }
        }
    }
}
