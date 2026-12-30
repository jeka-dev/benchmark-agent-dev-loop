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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp

/** [onAdd] returns whether the card was added: the fields are emptied only then. */
@Composable
fun FlashcardsScreen(
    cards: List<Card>,
    importedCount: Int?,
    onAdd: (question: String, answer: String) -> Boolean,
    onDelete: (Card) -> Unit,
    onReview: () -> Unit,
) {
    Surface(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .safeDrawingPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            NewCard(onAdd)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    cardCountLabel(cards.size),
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                )
                OutlinedButton(onReview) {
                    Text(stringResource(R.string.review))
                }
            }
            if (importedCount != null) {
                Text(importedLabel(importedCount), color = MaterialTheme.colorScheme.primary)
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

@Composable
private fun NewCard(onAdd: (question: String, answer: String) -> Boolean) {
    var question by rememberSaveable { mutableStateOf("") }
    var answer by rememberSaveable { mutableStateOf("") }

    CardField(stringResource(R.string.question), question, ImeAction.Next) { question = it }
    CardField(stringResource(R.string.answer), answer, ImeAction.Done) { answer = it }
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
}

@Composable
private fun CardField(
    name: String,
    value: String,
    imeAction: ImeAction,
    onValueChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = name },
        label = { Text(name) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = imeAction),
    )
}

@Composable
private fun CardRow(card: Card, onDelete: () -> Unit) {
    val deleteLabel = stringResource(R.string.delete_card, card.question)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(card.question, Modifier.weight(1f).padding(vertical = 12.dp))
        IconButton(
            onClick = onDelete,
            modifier = Modifier.semantics { contentDescription = deleteLabel },
        ) {
            Icon(painterResource(R.drawable.ic_delete), contentDescription = null)
        }
    }
}
