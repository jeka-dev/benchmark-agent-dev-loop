package com.example.flashcards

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
        setContent {
            FlashcardsTheme {
                FlashcardsApp(viewModel)
            }
        }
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
