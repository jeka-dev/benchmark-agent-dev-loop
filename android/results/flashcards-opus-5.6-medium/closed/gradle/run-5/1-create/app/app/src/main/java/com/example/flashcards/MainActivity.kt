package com.example.flashcards

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.lifecycle.AndroidViewModel

/** Keeps the deck across configuration changes. */
class DeckViewModel(application: Application) : AndroidViewModel(application) {
    private val store = SqliteCardStore(application)
    val deck = Deck(store)

    override fun onCleared() = store.close()
}

class MainActivity : ComponentActivity() {
    private val viewModel: DeckViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme(if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
                val deck = viewModel.deck
                CardsScreen(cards = deck.cards, onAdd = deck::add, onDelete = deck::delete)
            }
        }
    }
}
