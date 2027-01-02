package com.example.flashcards

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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

@Composable
fun ReviewScreen(
    review: Review,
    onShowAnswer: () -> Unit,
    onKnown: () -> Unit,
    onAgain: () -> Unit,
    onBackToList: () -> Unit,
) {
    Scaffold { insets ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(insets)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            val card = review.currentCard
            if (card == null) {
                Text(
                    review.summaryLabel,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.headlineSmall,
                )
                Button(onClick = onBackToList, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.back_to_list))
                }
            } else {
                Text(review.positionLabel, style = MaterialTheme.typography.titleMedium)
                // The next card starts at the top, even if this one was scrolled
                key(review.index) {
                    CardContent(card, review.isAnswerShown, Modifier.weight(1f))
                }
                if (review.isAnswerShown) {
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        OutlinedButton(onClick = onAgain, modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.again))
                        }
                        Button(onClick = onKnown, modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.known))
                        }
                    }
                } else {
                    Button(onClick = onShowAnswer, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.show_answer))
                    }
                }
            }
        }
    }
}

@Composable
private fun CardContent(card: Card, isAnswerShown: Boolean, modifier: Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(card.question, style = MaterialTheme.typography.headlineMedium)
        if (isAnswerShown) {
            HorizontalDivider()
            Text(card.answer, style = MaterialTheme.typography.headlineSmall)
        }
    }
}
