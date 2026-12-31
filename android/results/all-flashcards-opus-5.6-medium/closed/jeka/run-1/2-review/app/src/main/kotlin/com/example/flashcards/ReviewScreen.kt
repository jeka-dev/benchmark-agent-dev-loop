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
import androidx.compose.ui.unit.dp

@Composable
fun ReviewScreen(
    review: Review,
    onShowAnswer: () -> Unit,
    onKnown: () -> Unit,
    onAgain: () -> Unit,
    onBackToList: () -> Unit,
) {
    Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { insets ->
        Column(
            modifier = Modifier.fillMaxSize().padding(insets).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            val card = review.currentCard
            if (card == null) {
                Text(review.summary, style = MaterialTheme.typography.headlineSmall)
                Button(onClick = onBackToList, modifier = Modifier.fillMaxWidth()) {
                    Text("Back to the list")
                }
            } else {
                Text(review.positionLabel, style = MaterialTheme.typography.titleMedium)
                // The texts scroll, so that the buttons stay visible. Each card starts at the top.
                key(review.index) {
                    Column(
                        modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Text(card.question, style = MaterialTheme.typography.headlineSmall)
                        if (review.answerShown) {
                            HorizontalDivider()
                            Text(card.answer, style = MaterialTheme.typography.headlineSmall)
                        }
                    }
                }
                if (review.answerShown) {
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        OutlinedButton(onClick = onAgain, modifier = Modifier.weight(1f)) { Text("Again") }
                        Button(onClick = onKnown, modifier = Modifier.weight(1f)) { Text("Known") }
                    }
                } else {
                    Button(onClick = onShowAnswer, modifier = Modifier.fillMaxWidth()) { Text("Show answer") }
                }
            }
        }
    }
}
