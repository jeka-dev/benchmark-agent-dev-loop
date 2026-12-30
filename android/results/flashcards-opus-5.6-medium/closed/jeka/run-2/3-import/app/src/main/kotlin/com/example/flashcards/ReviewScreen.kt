package com.example.flashcards

import androidx.activity.compose.BackHandler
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
import androidx.compose.ui.unit.dp

@Composable
fun ReviewScreen(review: Review, onChange: (Review.() -> Review) -> Unit, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    Scaffold { insets ->
        Column(
            Modifier.fillMaxSize().padding(insets).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            val card = review.card
            if (card == null) {
                Text(review.resultText, Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
                Button(onClick = onClose, modifier = Modifier.fillMaxWidth()) { Text("Back to the list") }
            } else {
                Text(review.positionText, style = MaterialTheme.typography.titleMedium)
                // A long text scrolls, and the buttons stay visible. Each card starts from the top.
                key(review.positionText) {
                    Column(
                        Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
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
                        OutlinedButton(onClick = { onChange { again() } }, Modifier.weight(1f)) { Text("Again") }
                        Button(onClick = { onChange { known() } }, Modifier.weight(1f)) { Text("Known") }
                    }
                } else {
                    Button(onClick = { onChange { showAnswer() } }, Modifier.fillMaxWidth()) { Text("Show answer") }
                }
            }
        }
    }
}
