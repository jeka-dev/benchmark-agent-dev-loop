package com.example.flashcards

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
    Surface(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.safeDrawingPadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            val card = review.card
            if (card == null) {
                Text(
                    finishedText(review),
                    style = MaterialTheme.typography.headlineSmall,
                )
                Button(onClick = onBackToList) { Text(stringResource(R.string.back_to_list)) }
            } else {
                Text(
                    positionText(review),
                    style = MaterialTheme.typography.titleMedium,
                )
                // Each card starts scrolled to its top
                key(review.position) {
                    CardContent(card, review.answerShown, Modifier.weight(1f))
                }
                if (review.answerShown) {
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        OutlinedButton(onAgain, Modifier.weight(1f)) { Text(stringResource(R.string.again)) }
                        Button(onKnown, Modifier.weight(1f)) { Text(stringResource(R.string.known)) }
                    }
                } else {
                    Button(onShowAnswer, Modifier.fillMaxWidth()) { Text(stringResource(R.string.show_answer)) }
                }
            }
        }
    }
}

@Composable
private fun CardContent(card: Card, answerShown: Boolean, modifier: Modifier) {
    Column(
        modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        Text(card.question, style = MaterialTheme.typography.headlineSmall)
        if (answerShown) {
            Text(card.answer, style = MaterialTheme.typography.bodyLarge)
        }
    }
}
