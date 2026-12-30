package com.example.flashcards

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/**
 * [importedCount] is null when there is no import to report. [onAdd] returns whether the card was
 * added.
 */
@Composable
fun CardsScreen(
    cards: List<Card>,
    importedCount: Int?,
    onAdd: (question: String, answer: String) -> Boolean,
    onDelete: (id: Long) -> Unit,
    onReview: () -> Unit,
) {
    var question by rememberSaveable { mutableStateOf("") }
    var answer by rememberSaveable { mutableStateOf("") }

    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.safeDrawingPadding()) {
            // Outside of the list, to be visible wherever it is scrolled.
            if (importedCount != null) {
                Text(
                    text = importLabel(importedCount),
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier
                        .padding(start = 16.dp, top = 16.dp, end = 16.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            // The form scrolls with the cards, so that they stay reachable in landscape or above
            // the keyboard.
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item(key = "form") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        CardField(stringResource(R.string.question), question) { question = it }
                        CardField(stringResource(R.string.answer), answer) { answer = it }
                        Button(
                            onClick = {
                                if (onAdd(question, answer)) {
                                    question = ""
                                    answer = ""
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(R.string.add))
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = cardCountLabel(cards.size),
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedButton(onClick = onReview) {
                                Text(stringResource(R.string.review))
                            }
                        }
                    }
                }
                items(cards, key = { it.id }) { card ->
                    CardRow(card, onDelete = { onDelete(card.id) })
                }
            }
        }
    }
}

@Composable
private fun CardField(name: String, value: String, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        // The content description already names the field: the label is only for the eyes.
        label = { Text(name, Modifier.clearAndSetSemantics {}) },
        maxLines = 4,
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = name },
    )
}

@Composable
private fun CardRow(card: Card, onDelete: () -> Unit) {
    val deleteDescription = stringResource(R.string.delete_card, card.question)
    OutlinedCard(Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 16.dp, top = 4.dp, end = 4.dp, bottom = 4.dp),
        ) {
            Text(card.question, Modifier.weight(1f))
            IconButton(
                onClick = onDelete,
                modifier = Modifier.semantics { contentDescription = deleteDescription },
            ) {
                Icon(painterResource(R.drawable.ic_delete), contentDescription = null)
            }
        }
    }
}
