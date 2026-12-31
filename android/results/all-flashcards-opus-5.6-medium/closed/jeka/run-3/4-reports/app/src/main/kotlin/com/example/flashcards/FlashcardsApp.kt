package com.example.flashcards

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** Shows the review when there is one in progress, otherwise the list of the cards. */
@Composable
fun FlashcardsApp(viewModel: CardsViewModel) {
    val cards by viewModel.cards.collectAsStateWithLifecycle()
    val review by viewModel.review.collectAsStateWithLifecycle()
    val importedCount by viewModel.importedCount.collectAsStateWithLifecycle()
    // Keeps what is typed, and the position in the list, during a review
    val savedStates = rememberSaveableStateHolder()
    MaterialTheme(if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
        Scaffold { insets ->
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(insets)
                    .consumeWindowInsets(insets)
                    .imePadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val current = review
                if (current == null) {
                    savedStates.SaveableStateProvider("list") {
                        CardsScreen(
                            cards,
                            importedCount,
                            onAdd = viewModel::add,
                            onDelete = viewModel::delete,
                            onReview = viewModel::startReview,
                        )
                    }
                } else {
                    BackHandler(onBack = viewModel::closeReview)
                    ReviewScreen(
                        current,
                        onShowAnswer = viewModel::showAnswer,
                        onKnown = viewModel::markKnown,
                        onAgain = viewModel::markAgain,
                        onClose = viewModel::closeReview,
                    )
                }
            }
        }
    }
}
