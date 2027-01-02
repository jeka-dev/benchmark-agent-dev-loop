package com.example.flashcards

import androidx.activity.compose.BackHandler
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

@Composable
fun ReviewScreen(
    review: Review,
    onShowAnswer: () -> Unit,
    onKnown: () -> Unit,
    onAgain: () -> Unit,
    onClose: () -> Unit,
) {
    BackHandler(onBack = onClose)

    Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { insets ->
        Column(
            modifier = Modifier.fillMaxSize().padding(insets).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            val card = review.card
            if (card == null) {
                Text(
                    review.summaryLabel,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.headlineSmall,
                )
                Button(onClick = onClose, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.back_to_list))
                }
            } else {
                Text(review.positionLabel, style = MaterialTheme.typography.titleMedium)
                // A new card starts scrolled to its top
                key(review.positionLabel) {
                    CardContent(card, review.answerShown, Modifier.weight(1f))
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
private fun CardContent(card: Card, answerShown: Boolean, modifier: Modifier) {
    Column(
        modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(card.question, style = MaterialTheme.typography.headlineMedium)
        if (answerShown) {
            HorizontalDivider()
            Text(card.answer, style = MaterialTheme.typography.headlineSmall)
        }
    }
}
