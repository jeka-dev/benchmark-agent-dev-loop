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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewScreen(
    review: Review,
    onShowAnswer: () -> Unit,
    onKnown: () -> Unit,
    onAgain: () -> Unit,
    onBackToList: () -> Unit,
) {
    val card = review.currentCard
    Scaffold(
        topBar = {
            TopAppBar(title = { Text(if (card == null) stringResource(R.string.app_name) else review.positionLabel) })
        },
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { insets ->
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize().padding(insets).padding(16.dp),
        ) {
            if (card == null) {
                Text(review.summaryLabel, Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
                Button(onClick = onBackToList, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.back_to_list))
                }
            } else {
                // The key scrolls back to the top at each card.
                key(review.positionLabel) {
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
private fun CardContent(card: Card, isAnswerShown: Boolean, modifier: Modifier = Modifier) {
    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
    ) {
        Text(card.question, style = MaterialTheme.typography.headlineSmall)
        if (isAnswerShown) {
            HorizontalDivider()
            Text(card.answer, style = MaterialTheme.typography.titleLarge)
        }
    }
}
