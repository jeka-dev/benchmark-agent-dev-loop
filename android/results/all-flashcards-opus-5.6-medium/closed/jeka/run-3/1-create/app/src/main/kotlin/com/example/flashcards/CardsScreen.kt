package com.example.flashcards

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun CardsScreen(viewModel: CardsViewModel) {
    val cards by viewModel.cards.collectAsStateWithLifecycle()
    MaterialTheme(if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
        Scaffold { insets ->
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(insets)
                    .consumeWindowInsets(insets)
                    .imePadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AddCardForm(onAdd = viewModel::add)
                cards?.let {
                    Text(cardCountText(it.size), style = MaterialTheme.typography.titleMedium)
                    CardList(it, onDelete = viewModel::delete, Modifier.weight(1f))
                }
            }
        }
    }
}

/** [onAdd] returns whether the card was accepted: the fields are emptied only in this case. */
@Composable
private fun AddCardForm(onAdd: (question: String, answer: String) -> Boolean) {
    var question by rememberSaveable { mutableStateOf("") }
    var answer by rememberSaveable { mutableStateOf("") }
    InputField(stringResource(R.string.question), question, onValueChange = { question = it })
    InputField(stringResource(R.string.answer), answer, onValueChange = { answer = it })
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
private fun InputField(name: String, value: String, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(name) },
        singleLine = true,
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = name },
    )
}

@Composable
private fun CardList(cards: List<Card>, onDelete: (Card) -> Unit, modifier: Modifier = Modifier) {
    LazyColumn(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(cards, key = { it.id }) { card ->
            OutlinedCard(Modifier.fillMaxWidth()) {
                Row(
                    Modifier.padding(start = 16.dp, top = 4.dp, end = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(card.question, Modifier.weight(1f))
                    val description = stringResource(R.string.delete_card, card.question)
                    IconButton(
                        onClick = { onDelete(card) },
                        modifier = Modifier.semantics { contentDescription = description },
                    ) {
                        Icon(painterResource(R.drawable.ic_delete), contentDescription = null)
                    }
                }
            }
        }
    }
}
