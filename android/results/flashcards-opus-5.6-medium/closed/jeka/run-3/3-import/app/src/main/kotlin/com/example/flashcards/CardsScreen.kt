package com.example.flashcards

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp

/**
 * @param cards null while they are loading
 * @param importedCount the number of cards just imported, null when there is nothing to tell
 * @param onAdd receives the question and the answer, and returns true if the card is accepted
 */
@Composable
fun CardsScreen(
    cards: List<Card>?,
    importedCount: Int?,
    onAdd: (String, String) -> Boolean,
    onDelete: (Card) -> Unit,
    onReview: () -> Unit,
) {
    Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { insets ->
        Column(
            modifier = Modifier.fillMaxSize().padding(insets).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AddCardForm(onAdd)
            if (cards != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        cardCountLabel(cards.size),
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Button(onClick = onReview, enabled = cards.isNotEmpty()) {
                        Text(stringResource(R.string.review))
                    }
                }
                if (importedCount != null) {
                    Text(
                        importedLabel(importedCount),
                        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
                    items(cards, key = { it.id }) { card -> CardRow(card, onDelete = { onDelete(card) }) }
                }
            }
        }
    }
}

@Composable
private fun AddCardForm(onAdd: (String, String) -> Boolean) {
    var question by rememberSaveable { mutableStateOf("") }
    var answer by rememberSaveable { mutableStateOf("") }

    CardTextField(stringResource(R.string.question), question, ImeAction.Next) { question = it }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        CardTextField(stringResource(R.string.answer), answer, ImeAction.Done, Modifier.weight(1f)) { answer = it }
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
}

@Composable
private fun CardTextField(
    name: String,
    value: String,
    imeAction: ImeAction,
    modifier: Modifier = Modifier,
    onValueChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth().semantics { contentDescription = name },
        label = { Text(name) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Sentences,
            imeAction = imeAction,
        ),
    )
}

@Composable
private fun CardRow(card: Card, onDelete: () -> Unit) {
    val deleteDescription = stringResource(R.string.delete_card, card.question)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(card.question, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        IconButton(onClick = onDelete, modifier = Modifier.semantics { contentDescription = deleteDescription }) {
            Icon(painterResource(R.drawable.ic_delete), contentDescription = null)
        }
    }
}
