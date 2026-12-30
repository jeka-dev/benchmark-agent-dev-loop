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
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/**
 * @param cards null while they are loading
 * @param importedCount null when there is no import to report
 */
@Composable
fun CardsScreen(
    cards: List<Card>?,
    importedCount: Int?,
    onAdd: (Card) -> Unit,
    onDelete: (Card) -> Unit,
    onReview: () -> Unit,
) {
    // safeDrawing includes the keyboard: the end of the list stays reachable when it is open
    Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            NewCardForm(onAdd)
            if (cards != null) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        cardCountLabel(cards.size),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    OutlinedButton(onClick = onReview) { Text("Review") }
                }
                if (importedCount != null) Text(importedLabel(importedCount))
                LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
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
private fun NewCardForm(onAdd: (Card) -> Unit) {
    var question by rememberSaveable { mutableStateOf("") }
    var answer by rememberSaveable { mutableStateOf("") }

    CardField("Question", question, onValueChange = { question = it })
    CardField("Answer", answer, onValueChange = { answer = it })
    Button(
        onClick = {
            newCard(question, answer)?.let { card ->
                onAdd(card)
                question = ""
                answer = ""
            }
        },
    ) {
        Text("Add")
    }
}

@Composable
private fun CardField(name: String, value: String, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(name) },
        maxLines = 3,
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = name },
    )
}

@Composable
private fun CardRow(card: Card, onDelete: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(card.question, Modifier.weight(1f).padding(vertical = 12.dp))
        IconButton(
            onClick = onDelete,
            modifier = Modifier.semantics { contentDescription = "Delete ${card.question}" },
        ) {
            Icon(painterResource(R.drawable.ic_delete), contentDescription = null)
        }
    }
}
