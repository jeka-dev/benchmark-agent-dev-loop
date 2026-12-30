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
fun ReviewScreen(review: Review, onChange: (Review) -> Unit, onClose: () -> Unit) {
    Surface(Modifier.fillMaxSize()) {
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .safeDrawingPadding()
                .padding(16.dp),
        ) {
            val card = review.card
            if (card == null) {
                Text(review.summaryLabel, style = MaterialTheme.typography.titleLarge)
                Button(onClick = onClose, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.back_to_list))
                }
            } else {
                Text(review.positionLabel, style = MaterialTheme.typography.titleMedium)
                // Only the card scrolls, so that the buttons stay reachable under a long text. The
                // key makes each card start from its top.
                key(review.positionLabel) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                    ) {
                        Text(card.question, style = MaterialTheme.typography.headlineSmall)
                        if (review.answerShown) {
                            HorizontalDivider()
                            Text(card.answer, style = MaterialTheme.typography.headlineSmall)
                        }
                    }
                }
                if (review.answerShown) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton({ onChange(review.again()) }, Modifier.weight(1f)) {
                            Text(stringResource(R.string.again))
                        }
                        Button({ onChange(review.known()) }, Modifier.weight(1f)) {
                            Text(stringResource(R.string.known))
                        }
                    }
                } else {
                    Button({ onChange(review.showAnswer()) }, Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.show_answer))
                    }
                }
            }
        }
    }
}
