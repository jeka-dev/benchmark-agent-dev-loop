package com.example.flashcards

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme(if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
                FlashcardsApp()
            }
        }
    }
}

@Composable
private fun FlashcardsApp(viewModel: CardsViewModel = viewModel()) {
    val cards by viewModel.cards.collectAsStateWithLifecycle()
    val review by viewModel.review.collectAsStateWithLifecycle()
    // Keeps what is typed, and the position in the list, during a review
    val stateHolder = rememberSaveableStateHolder()

    when (val currentReview = review) {
        null -> stateHolder.SaveableStateProvider("list") {
            CardsScreen(
                cards,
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
