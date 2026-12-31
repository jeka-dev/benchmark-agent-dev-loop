package com.example.flashcards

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
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory

class MainActivity : ComponentActivity() {

    private val viewModel: CardsViewModel by viewModels {
        viewModelFactory {
            initializer { CardsViewModel((application as FlashcardsApplication).database.cardDao()) }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme(if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
                FlashcardsApp(viewModel)
            }
        }
    }
}

@Composable
private fun FlashcardsApp(viewModel: CardsViewModel) {
    val cards by viewModel.cards.collectAsStateWithLifecycle()
    val review by viewModel.review.collectAsStateWithLifecycle()
    // Keeps the typed texts and the scroll position of the list during a review
    val stateHolder = rememberSaveableStateHolder()

    when (val current = review) {
        null -> stateHolder.SaveableStateProvider("list") {
            CardsScreen(
                cards,
                onAdd = viewModel::add,
                onDelete = viewModel::delete,
                onReview = viewModel::startReview,
            )
        }

        else -> {
            BackHandler(onBack = viewModel::closeReview)
            ReviewScreen(
                current,
                onShowAnswer = viewModel::showAnswer,
                onKnown = viewModel::markKnown,
                onAgain = viewModel::markAgain,
                onBackToList = viewModel::closeReview,
            )
        }
    }
}
