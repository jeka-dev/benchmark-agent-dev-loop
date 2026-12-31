package com.example.flashcards

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.material3.Card as CardSurface

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FlashcardsScreen(viewModel: FlashcardsViewModel) {
    val loadedCards by viewModel.cards.collectAsStateWithLifecycle()
    val importedCount by viewModel.importedCount.collectAsStateWithLifecycle()
    val cards = loadedCards.orEmpty()
    val listState = rememberLazyListState()
    var scrollToNewCard by remember { mutableStateOf(false) }

    LaunchedEffect(cards.size) {
        if (scrollToNewCard && cards.isNotEmpty()) {
            scrollToNewCard = false
            listState.animateScrollToItem(cards.lastIndex)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = {
                    loadedCards?.let {
                        Text(
                            text = cardCountLabel(it.size),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(horizontal = 8.dp),
                        )
                    }
                    TextButton(onClick = viewModel::startReview) { Text(stringResource(R.string.review)) }
                },
            )
        },
        // Includes the keyboard, so that it never covers the list.
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { insets ->
        Column(Modifier.fillMaxSize().padding(insets)) {
            CardForm(
                onAdd = { question, answer ->
                    viewModel.add(question, answer).also { added -> if (added) scrollToNewCard = true }
                },
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            importedCount?.let {
                Text(
                    text = importedCountLabel(it),
                    color = MaterialTheme.colorScheme.primary,
                    // Read by the screen readers when it appears.
                    modifier = Modifier
                        .padding(start = 16.dp, top = 16.dp, end = 16.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().weight(1f),
            ) {
                items(cards, key = { it.id }) { card ->
                    CardRow(card, onDelete = { viewModel.delete(card) })
                }
            }
        }
    }
}

/** The fields are emptied when [onAdd] returns true, meaning that the card is added. */
@Composable
private fun CardForm(onAdd: (question: String, answer: String) -> Boolean, modifier: Modifier = Modifier) {
    var question by rememberSaveable { mutableStateOf("") }
    var answer by rememberSaveable { mutableStateOf("") }
    val add = {
        if (onAdd(question, answer)) {
            question = ""
            answer = ""
        }
    }

    BoxWithConstraints(modifier.fillMaxWidth()) {
        if (maxWidth >= 600.dp) {
            // On one line, to leave some height to the list in landscape.
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CardField(stringResource(R.string.question), question, { question = it }, ImeAction.Next, Modifier.weight(1f))
                CardField(stringResource(R.string.answer), answer, { answer = it }, ImeAction.Done, Modifier.weight(1f))
                Button(onClick = add) { Text(stringResource(R.string.add)) }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CardField(stringResource(R.string.question), question, { question = it }, ImeAction.Next, Modifier.fillMaxWidth())
                CardField(stringResource(R.string.answer), answer, { answer = it }, ImeAction.Done, Modifier.fillMaxWidth())
                Button(onClick = add, modifier = Modifier.align(Alignment.End)) { Text(stringResource(R.string.add)) }
            }
        }
    }
}

@Composable
private fun CardField(
    name: String,
    value: String,
    onValueChange: (String) -> Unit,
    imeAction: ImeAction,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(name) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Sentences,
            imeAction = imeAction,
        ),
        modifier = modifier.semantics { contentDescription = name },
    )
}

@Composable
private fun CardRow(card: Card, onDelete: () -> Unit) {
    CardSurface(Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 16.dp, top = 4.dp, end = 4.dp, bottom = 4.dp),
        ) {
            Text(card.question, Modifier.weight(1f))
            IconButton(onClick = onDelete) {
                Icon(
                    painter = painterResource(R.drawable.ic_delete),
                    contentDescription = stringResource(R.string.delete_card, card.question),
                )
            }
        }
    }
}
