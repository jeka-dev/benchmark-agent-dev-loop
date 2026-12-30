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
import androidx.compose.material3.HorizontalDivider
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
            val card = review.current
            if (card == null) {
                Text(
                    text = review.summary,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.headlineSmall,
                )
                Button(onClick = onBackToList, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.back_to_list))
                }
            } else {
                Text(review.positionLabel, style = MaterialTheme.typography.titleMedium)
                // Each card starts scrolled to its top.
                key(review.index) {
                    CardTexts(
                        card = card,
                        answerShown = review.answerShown,
                        modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                    )
                }
                if (review.answerShown) {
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
private fun CardTexts(card: Card, answerShown: Boolean, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(card.question, style = MaterialTheme.typography.headlineSmall)
        if (answerShown) {
            HorizontalDivider()
            Text(card.answer, style = MaterialTheme.typography.bodyLarge)
        }
    }
}
