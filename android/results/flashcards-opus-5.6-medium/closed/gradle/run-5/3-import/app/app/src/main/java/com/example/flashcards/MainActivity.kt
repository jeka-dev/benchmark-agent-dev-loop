package com.example.flashcards

import android.app.Application
import android.content.Intent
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
        private set

    /** How many cards the last import added, until the next action of the user. */
    var importedCount: Int? by mutableStateOf(null)
        private set

    fun add(question: String, answer: String): Boolean {
        val added = deck.add(question, answer)
        if (added) importedCount = null
        return added
    }

    fun delete(id: Long) {
        importedCount = null
        deck.delete(id)
    }

    /** Imports a shared text and shows the result on the list, leaving any review in progress. */
    fun importText(text: String) {
        review = null
        importedCount = deck.importText(text)
    }

    fun startReview() {
        val started = Review.start(deck.cards) ?: return
        importedCount = null
        review = started
    }

    fun updateReview(next: Review) {
        review = next
    }

    fun closeReview() {
        review = null
    }

    override fun onCleared() = store.close()
}

class MainActivity : ComponentActivity() {
    private val viewModel: DeckViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The intent stays the same when the activity is recreated or reopened from the recent
        // applications: importing it again would bring deleted cards back.
        val fromHistory = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (savedInstanceState == null && !fromHistory) importSharedText(intent)
        enableEdgeToEdge()
        setContent {
            MaterialTheme(if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
                App(viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        importSharedText(intent)
    }

    private fun importSharedText(intent: Intent) {
        if (intent.action != Intent.ACTION_SEND) return
        // Not getStringExtra, which ignores the texts with a style.
        viewModel.importText(intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString().orEmpty())
    }
}

@Composable
private fun App(viewModel: DeckViewModel) {
    // Keeps the text being typed and the scroll position of the list during a review.
    val savedScreens = rememberSaveableStateHolder()
    val review = viewModel.review
    if (review == null) {
        savedScreens.SaveableStateProvider("list") {
            CardsScreen(
                cards = viewModel.deck.cards,
                importedCount = viewModel.importedCount,
                onAdd = viewModel::add,
                onDelete = viewModel::delete,
                onReview = viewModel::startReview,
            )
        }
    } else {
        BackHandler(onBack = viewModel::closeReview)
        ReviewScreen(review, onChange = viewModel::updateReview, onClose = viewModel::closeReview)
    }
}
