package com.example.flashcards

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

/** @param card the current card of the review, null when it is finished */
@Composable
fun ReviewScreen(review: Review, card: Card?, onChange: (Review) -> Unit, onBackToList: () -> Unit) {
    Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { insets ->
        Column(
            modifier = Modifier.fillMaxSize().padding(insets).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (review.isFinished) {
                Text(review.finishedLabel, Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
                Button(onClick = onBackToList, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.back_to_list))
                }
            } else if (card != null) {
                Text(review.positionLabel, style = MaterialTheme.typography.titleMedium)
                // The scroll position starts again from the top with each card
                key(review.index) {
                    Column(
                        modifier = Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Text(card.question, style = MaterialTheme.typography.headlineSmall)
                        if (review.answerShown) {
                            HorizontalDivider()
                            Text(card.answer, style = MaterialTheme.typography.headlineSmall)
                        }
                    }
                }
                ReviewButtons(review, onChange)
            }
        }
    }
}

@Composable
private fun ReviewButtons(review: Review, onChange: (Review) -> Unit) {
    if (review.answerShown) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            OutlinedButton(onClick = { onChange(review.again()) }, modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.again))
            }
            Button(onClick = { onChange(review.known()) }, modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.known))
            }
        }
    } else {
        Button(onClick = { onChange(review.showAnswer()) }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.show_answer))
        }
    }
}
