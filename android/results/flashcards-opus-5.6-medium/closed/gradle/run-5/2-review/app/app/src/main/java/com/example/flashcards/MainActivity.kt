package com.example.flashcards

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel

/** Keeps the deck and the review in progress across configuration changes. */
class DeckViewModel(application: Application) : AndroidViewModel(application) {
    private val store = SqliteCardStore(application)
    val deck = Deck(store)

    /** The review in progress, or null when the list is shown. */
    var review: Review? by mutableStateOf(null)

    override fun onCleared() = store.close()
}

class MainActivity : ComponentActivity() {
    private val viewModel: DeckViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme(if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
                App(viewModel)
            }
        }
    }
}

@Composable
private fun App(viewModel: DeckViewModel) {
    // Keeps the text being typed and the scroll position of the list during a review.
    val savedScreens = rememberSaveableStateHolder()
    val review = viewModel.review
    if (review == null) {
        savedScreens.SaveableStateProvider("list") {
            val deck = viewModel.deck
            CardsScreen(
                cards = deck.cards,
                onAdd = deck::add,
                onDelete = deck::delete,
                onReview = { viewModel.review = Review.start(deck.cards) },
            )
        }
    } else {
        val close = { viewModel.review = null }
        BackHandler(onBack = close)
        ReviewScreen(review, onChange = { viewModel.review = it }, onClose = close)
    }
}
