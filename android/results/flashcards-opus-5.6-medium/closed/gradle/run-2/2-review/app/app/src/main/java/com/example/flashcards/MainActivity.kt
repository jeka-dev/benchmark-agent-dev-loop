package com.example.flashcards

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

class MainActivity : ComponentActivity() {

    private lateinit var store: DeckStore
    private var deck by mutableStateOf(Deck())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = DeckStore(this)
        deck = store.load()
        enableEdgeToEdge()
        setContent {
            MaterialTheme(if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
                FlashcardsApp(
                    deck = deck,
                    onAdd = { question, answer -> update(deck.add(question, answer)) },
                    onDelete = { card -> update(deck.delete(card.id)) },
                )
            }
        }
    }

    /** Shows and saves [newDeck]. Returns whether it differs from the current one. */
    private fun update(newDeck: Deck): Boolean {
        if (newDeck == deck) return false
        store.save(newDeck)
        deck = newDeck
        return true
    }
}
