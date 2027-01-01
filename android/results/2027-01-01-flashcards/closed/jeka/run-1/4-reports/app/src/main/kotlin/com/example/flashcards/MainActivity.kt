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

    private val viewModel: CardsViewModel by viewModels { CardsViewModel.Factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Not when the activity is recreated, nor reopened from the recent apps: the text is already imported
        val isReopened = savedInstanceState != null ||
            intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (!isReopened) importSharedText(intent)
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
        viewModel.importText(intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString().orEmpty())
    }
}

@Composable
private fun FlashcardsApp(viewModel: CardsViewModel) {
    val cards by viewModel.cards.collectAsStateWithLifecycle()
    val review by viewModel.review.collectAsStateWithLifecycle()
    val importedCount by viewModel.importedCount.collectAsStateWithLifecycle()
    // Keeps the typed text and the scroll position of the list during a review
    val stateHolder = rememberSaveableStateHolder()

    val currentReview = review
    if (currentReview == null) {
        stateHolder.SaveableStateProvider("list") {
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
