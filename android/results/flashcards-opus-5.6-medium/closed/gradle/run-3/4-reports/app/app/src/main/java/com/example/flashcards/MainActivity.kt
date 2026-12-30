package com.example.flashcards

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder

class MainActivity : ComponentActivity() {

    private val viewModel: DeckViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Android gives the same intent again when it recreates the activity, or when the user
        // reopens it from the recent applications: its text is already imported.
        val isFromHistory = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (savedInstanceState == null && !isFromHistory) importSharedText(intent)
        setContent {
            FlashcardsTheme {
                FlashcardsApp(viewModel)
            }
        }
    }

    /** Receives the texts shared while the application is already open. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        importSharedText(intent)
    }

    private fun importSharedText(intent: Intent) {
        if (intent.action != Intent.ACTION_SEND) return
        viewModel.import(intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString().orEmpty())
    }
}

@Composable
private fun FlashcardsApp(viewModel: DeckViewModel) {
    // Keeps the scroll position and the texts being typed in the list during a review.
    val stateHolder = rememberSaveableStateHolder()
    val review = viewModel.review

    if (review == null) {
        stateHolder.SaveableStateProvider("list") {
            FlashcardsScreen(
                deck = viewModel.deck,
                importedCount = viewModel.importedCount,
                onAdd = viewModel::add,
                onDelete = viewModel::delete,
                onReview = viewModel::startReview,
            )
        }
    } else {
        BackHandler(onBack = viewModel::closeReview)
        ReviewScreen(
            review = review,
            onShowAnswer = viewModel::showAnswer,
            onKnown = viewModel::markKnown,
            onAgain = viewModel::markAgain,
            onBackToList = viewModel::closeReview,
        )
    }
}
