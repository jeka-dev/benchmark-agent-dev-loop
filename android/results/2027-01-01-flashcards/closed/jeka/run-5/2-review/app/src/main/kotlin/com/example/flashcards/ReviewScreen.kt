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
import androidx.compose.ui.Alignment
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
                Text(review.resultText, style = MaterialTheme.typography.headlineSmall)
                Button(onClick = onBackToList) { Text(stringResource(R.string.back_to_list)) }
            } else {
                Text(review.positionText, style = MaterialTheme.typography.titleMedium)
                // The key scrolls back to the top for each card
                key(review.positionText) {
                    CardTexts(card, review.isAnswerShown, Modifier.weight(1f))
                }
                ReviewButtons(review.isAnswerShown, onShowAnswer, onKnown, onAgain)
            }
        }
    }
}

@Composable
private fun CardTexts(card: Card, isAnswerShown: Boolean, modifier: Modifier) {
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

@Composable
private fun ReviewButtons(
    isAnswerShown: Boolean,
    onShowAnswer: () -> Unit,
    onKnown: () -> Unit,
    onAgain: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isAnswerShown) {
            OutlinedButton(onAgain, Modifier.weight(1f)) { Text(stringResource(R.string.again)) }
            Button(onKnown, Modifier.weight(1f)) { Text(stringResource(R.string.known)) }
        } else {
            Button(onShowAnswer, Modifier.weight(1f)) { Text(stringResource(R.string.show_answer)) }
        }
    }
}
