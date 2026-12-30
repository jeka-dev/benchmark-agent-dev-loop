package com.example.flashcards

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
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

@Composable
fun FlashcardsTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme(),
        content = content,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FlashcardsScreen(
    deck: Deck,
    importedCount: Int?,
    onAdd: (question: String, answer: String) -> Unit,
    onDelete: (id: Long) -> Unit,
    onReview: () -> Unit,
) {
    var question by rememberSaveable { mutableStateOf("") }
    var answer by rememberSaveable { mutableStateOf("") }

    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.app_name)) }) },
    ) { insets ->
        Column(
            Modifier
                .padding(insets)
                .consumeWindowInsets(insets)
                .imePadding()
        ) {
            // Above the list, to be visible wherever the list is scrolled.
            if (importedCount != null) ImportedBanner(importedCount)
            // The form scrolls with the cards, to leave them room in landscape or with a large font.
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item(key = "form") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        CardTextField(stringResource(R.string.question), question) { question = it }
                        CardTextField(stringResource(R.string.answer), answer) { answer = it }
                        Button(
                            onClick = {
                                onAdd(question, answer)
                                question = ""
                                answer = ""
                            },
                            enabled = Deck.isValid(question, answer),
                            modifier = Modifier.align(Alignment.End),
                        ) {
                            Text(stringResource(R.string.add))
                        }
                    }
                }
                item(key = "count") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            deck.countLabel,
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        FilledTonalButton(onClick = onReview, enabled = deck.cards.isNotEmpty()) {
                            Text(stringResource(R.string.review))
                        }
                    }
                }
                items(deck.cards, key = { it.id }) { card ->
                    CardRow(card.question, onDelete = { onDelete(card.id) })
                }
            }
        }
    }
}

@Composable
private fun ImportedBanner(count: Int) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            Deck.importedLabel(count),
            modifier = Modifier
                .padding(16.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}

@Composable
private fun CardTextField(name: String, value: String, onValueChange: (String) -> Unit) {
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
private fun CardRow(question: String, onDelete: () -> Unit) {
    val deleteDescription = stringResource(R.string.delete_card, question)
    Card(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(start = 16.dp, top = 4.dp, end = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(question, Modifier.weight(1f))
            IconButton(
                onClick = onDelete,
                modifier = Modifier.semantics { contentDescription = deleteDescription },
            ) {
                Icon(painterResource(R.drawable.ic_delete), contentDescription = null)
            }
        }
    }
}
