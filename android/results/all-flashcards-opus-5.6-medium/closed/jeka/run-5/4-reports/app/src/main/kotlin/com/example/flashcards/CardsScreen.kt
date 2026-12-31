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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/**
 * @param cards the cards to list, or null until they are loaded
 * @param importedCount how many cards were just imported, or null when there is nothing to tell
 * @param onAdd returns whether the card is accepted, in which case the fields are emptied
 */
@Composable
fun CardsScreen(
    cards: List<Card>?,
    importedCount: Int?,
    onAdd: (question: String, answer: String) -> Boolean,
    onDelete: (Card) -> Unit,
    onReview: () -> Unit,
) {
    Surface(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.safeDrawingPadding().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CardForm(onAdd)
            if (cards != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        cardCountText(cards.size),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    FilledTonalButton(onClick = onReview) { Text(stringResource(R.string.review)) }
                }
                if (importedCount != null) {
                    Text(
                        importedText(importedCount),
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                LazyColumn(Modifier.weight(1f)) {
                    items(cards, key = { it.id }) { card ->
                        CardRow(card, onDelete = { onDelete(card) })
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}

@Composable
private fun CardForm(onAdd: (question: String, answer: String) -> Boolean) {
    var question by rememberSaveable { mutableStateOf("") }
    var answer by rememberSaveable { mutableStateOf("") }

    CardTextField(question, onValueChange = { question = it }, name = stringResource(R.string.question))
    CardTextField(answer, onValueChange = { answer = it }, name = stringResource(R.string.answer))
    Button(
        onClick = {
            if (onAdd(question, answer)) {
                question = ""
                answer = ""
            }
        },
    ) {
        Text(stringResource(R.string.add))
    }
}

@Composable
private fun CardTextField(value: String, onValueChange: (String) -> Unit, name: String) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = name },
        label = { Text(name) },
        maxLines = 3,
    )
}

@Composable
private fun CardRow(card: Card, onDelete: () -> Unit) {
    val deleteDescription = stringResource(R.string.delete_card, card.question)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(card.question, Modifier.weight(1f).padding(vertical = 12.dp))
        IconButton(
            onClick = onDelete,
            modifier = Modifier.semantics { contentDescription = deleteDescription },
        ) {
            Icon(painterResource(R.drawable.ic_delete), contentDescription = null)
        }
    }
}
