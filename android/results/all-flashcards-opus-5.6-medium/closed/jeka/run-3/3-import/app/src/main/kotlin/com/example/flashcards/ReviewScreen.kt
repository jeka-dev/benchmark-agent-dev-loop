package com.example.flashcards

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

@Composable
fun ColumnScope.ReviewScreen(
    review: Review,
    onShowAnswer: () -> Unit,
    onKnown: () -> Unit,
    onAgain: () -> Unit,
    onClose: () -> Unit,
) {
    val card = review.card
    if (card == null) {
        Text(review.summaryText, Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
        Button(onClose, Modifier.fillMaxWidth()) { Text(stringResource(R.string.back_to_list)) }
        return
    }
    Text(review.positionText, style = MaterialTheme.typography.titleMedium)
    // The buttons stay on screen, however long the card is. Each card starts from its top.
    key(review.positionText) {
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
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
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onAgain, Modifier.weight(1f)) { Text(stringResource(R.string.again)) }
            Button(onKnown, Modifier.weight(1f)) { Text(stringResource(R.string.known)) }
        }
    } else {
        Button(onShowAnswer, Modifier.fillMaxWidth()) { Text(stringResource(R.string.show_answer)) }
    }
}
