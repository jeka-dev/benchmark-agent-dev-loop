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
        enableEdgeToEdge()
        // Not again when the activity is recreated, nor when it is reopened from the recent applications
        val fromHistory = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (savedInstanceState == null && !fromHistory) importSharedText(intent)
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
        if (intent.action == Intent.ACTION_SEND) {
            viewModel.importText(intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString().orEmpty())
        }
    }
}

@Composable
private fun FlashcardsApp(viewModel: CardsViewModel) {
    val cards by viewModel.cards.collectAsStateWithLifecycle()
    val review by viewModel.review.collectAsStateWithLifecycle()
    val importedCount by viewModel.importedCount.collectAsStateWithLifecycle()
    // Keeps what is typed, and the position in the list, during a review
    val stateHolder = rememberSaveableStateHolder()

    when (val currentReview = review) {
        null -> stateHolder.SaveableStateProvider("list") {
            CardsScreen(
                cards,
                importedCount,
                onAdd = viewModel::add,
                onDelete = viewModel::delete,
                onReview = viewModel::startReview,
            )
        }
        else -> {
            BackHandler(onBack = viewModel::leaveReview)
            ReviewScreen(
                currentReview,
                onShowAnswer = viewModel::showAnswer,
                onKnown = viewModel::markKnown,
                onAgain = viewModel::markAgain,
                onBackToList = viewModel::leaveReview,
            )
        }
    }
}
