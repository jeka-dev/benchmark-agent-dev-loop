package com.example.flashcards

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun CardsScreen(viewModel: CardsViewModel) {
    val cards by viewModel.cards.collectAsStateWithLifecycle()
    val importedCount by viewModel.importedCount.collectAsStateWithLifecycle()
    var question by rememberSaveable { mutableStateOf("") }
    var answer by rememberSaveable { mutableStateOf("") }

    Scaffold { insets ->
        // The form scrolls with the cards, to stay usable in landscape with the keyboard open.
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(insets)
                .imePadding()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item { Field("Question", question) { question = it } }
            item { Field("Answer", answer) { answer = it } }
            item {
                Button(
                    onClick = {
                        if (viewModel.add(question, answer)) {
                            question = ""
                            answer = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Add") }
            }
            cards?.let { loaded ->
                stickyHeader {
                    Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.background) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                                Text(cardCountText(loaded.size), style = MaterialTheme.typography.titleMedium)
                                importedCount?.let {
                                    Text(
                                        importText(it),
                                        // Announced by the screen readers.
                                        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                            FilledTonalButton(onClick = viewModel::startReview) { Text("Review") }
                        }
                    }
                }
                items(loaded, key = { it.id }) { card ->
                    CardRow(card, onDelete = { viewModel.delete(card) })
                }
            }
        }
    }
}

@Composable
private fun Field(name: String, value: String, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(name) },
        maxLines = 4,
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = name },
    )
}

@Composable
private fun CardRow(card: Card, onDelete: () -> Unit) {
    ElevatedCard(Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(start = 16.dp, top = 4.dp, end = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(card.question, Modifier.weight(1f))
            TextButton(
                onClick = onDelete,
                modifier = Modifier.semantics { contentDescription = "Delete ${card.question}" },
            ) { Text("Delete") }
        }
    }
}
