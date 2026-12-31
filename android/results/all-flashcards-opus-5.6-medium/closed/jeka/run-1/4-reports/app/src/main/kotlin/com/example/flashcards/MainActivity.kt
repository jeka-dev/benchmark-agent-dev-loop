package com.example.flashcards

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
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.lifecycle.compose.collectAsStateWithLifecycle

class MainActivity : ComponentActivity() {

    private val viewModel: CardsViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The same intent comes again after a rotation, or from the recent applications: import its text only once.
        val fromRecents = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (savedInstanceState == null && !fromRecents) importSharedText(intent)
        enableEdgeToEdge()
        setContent {
            MaterialTheme(if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
                FlashcardsApp(viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        importSharedText(intent)
    }

    private fun importSharedText(intent: Intent) {
        if (intent.action != Intent.ACTION_SEND) return
        // Not getStringExtra: it returns null for a text with styles.
        val text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT) ?: ""
        viewModel.importText(text.toString())
    }
}

@Composable
private fun FlashcardsApp(viewModel: CardsViewModel) {
    val cards by viewModel.cards.collectAsStateWithLifecycle()
    val review by viewModel.review.collectAsStateWithLifecycle()
    val importedCount by viewModel.importedCount.collectAsStateWithLifecycle()
    // Keeps what is typed in the list, and its scroll position, during a review.
    val savedScreens = rememberSaveableStateHolder()

    val currentReview = review
    if (currentReview == null) {
        savedScreens.SaveableStateProvider("list") {
            CardsScreen(
                cards = cards,
                importedCount = importedCount,
                onAdd = viewModel::add,
                onDelete = viewModel::delete,
                onReview = viewModel::startReview,
            )
        }
    } else {
        BackHandler(onBack = viewModel::closeReview)
        ReviewScreen(
            review = currentReview,
            onShowAnswer = viewModel::showAnswer,
            onKnown = viewModel::markKnown,
            onAgain = viewModel::markAgain,
            onBackToList = viewModel::closeReview,
        )
    }
}
