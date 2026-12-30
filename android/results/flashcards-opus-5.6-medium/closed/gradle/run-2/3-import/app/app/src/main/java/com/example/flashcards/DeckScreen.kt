package com.example.flashcards

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** [onAdd] returns whether the card was added. */
@Composable
fun DeckScreen(
    deck: Deck,
    importedCount: Int?,
    onAdd: (question: String, answer: String) -> Boolean,
    onDelete: (Card) -> Unit,
    onReview: () -> Unit,
) {
    var question by rememberSaveable { mutableStateOf("") }
    var answer by rememberSaveable { mutableStateOf("") }

    Surface(Modifier.fillMaxSize()) {
        // The form scrolls with the cards, to stay reachable on a low screen with the keyboard open.
        LazyColumn(Modifier.safeDrawingPadding()) {
            item(key = "form") {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CardTextField(stringResource(R.string.question), question) { question = it }
                    CardTextField(stringResource(R.string.answer), answer) { answer = it }
                    Button(
                        onClick = {
                            if (onAdd(question, answer)) {
                                question = ""
                                answer = ""
                            }
                        },
                        modifier = Modifier.align(Alignment.End),
                    ) {
                        Text(stringResource(R.string.add))
                    }
                }
            }
            stickyHeader(key = "count") {
                Surface(Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = cardCountLabel(deck.cards.size),
                                style = MaterialTheme.typography.titleMedium,
                            )
                            if (importedCount != null) {
                                Text(
                                    text = importLabel(importedCount),
                                    modifier = Modifier.semantics {
                                        liveRegion = LiveRegionMode.Polite
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }
                        FilledTonalButton(onClick = onReview) {
                            Text(stringResource(R.string.review))
                        }
                    }
                }
            }
            items(deck.cards, key = { it.id }) { card ->
                CardRow(card, onDelete = { onDelete(card) })
            }
        }
    }
}

@Composable
private fun CardTextField(name: String, value: String, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = name },
        // The content description already names the field: do not announce it twice.
        label = { Text(name, Modifier.clearAndSetSemantics {}) },
        maxLines = 4,
    )
}

@Composable
private fun CardRow(card: Card, onDelete: () -> Unit) {
    val deleteDescription = stringResource(R.string.delete_card, card.question)
    Row(
        modifier = Modifier.padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(card.question, Modifier.weight(1f).padding(vertical = 12.dp))
        IconButton(
            onClick = onDelete,
            modifier = Modifier.semantics { contentDescription = deleteDescription },
        ) {
            Icon(painterResource(R.drawable.ic_delete), contentDescription = null)
        }
    }
    HorizontalDivider()
}
