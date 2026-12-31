package com.example.notes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/**
 * @param state what to show, or `null` while it is loading
 * @param onAdd returns `true` if the text has been accepted, so that the field can be emptied
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotesScreen(
    state: NotesState?,
    onAdd: (String) -> Boolean,
    onToggleSortOrder: () -> Unit,
    onTogglePinned: (Note) -> Unit,
    onDelete: (Note) -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = { if (state != null) SortButton(state.order, onToggleSortOrder) },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .imePadding(),
        ) {
            NewNote(onAdd)
            when {
                state == null -> Unit
                state.notes.isEmpty() -> Text(
                    text = stringResource(R.string.no_notes),
                    modifier = Modifier.padding(16.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                else -> NoteList(state, onTogglePinned, onDelete)
            }
        }
    }
}

@Composable
private fun SortButton(order: SortOrder, onClick: () -> Unit) {
    val label = when (order) {
        SortOrder.NEWEST -> R.string.sort_newest
        SortOrder.ALPHABETICAL -> R.string.sort_alphabetical
    }
    TextButton(onClick = onClick) { Text(stringResource(label)) }
}

@Composable
private fun NewNote(onAdd: (String) -> Boolean) {
    var text by rememberSaveable { mutableStateOf("") }
    val description = stringResource(R.string.new_note)
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.weight(1f).semantics { contentDescription = description },
            maxLines = 4,
        )
        Button(onClick = { if (onAdd(text)) text = "" }) {
            Text(stringResource(R.string.add))
        }
    }
}

@Composable
private fun NoteList(state: NotesState, onTogglePinned: (Note) -> Unit, onDelete: (Note) -> Unit) {
    val notes = state.notes
    val listState = rememberLazyListState()

    // Another order starts from its top.
    var lastOrder by rememberSaveable { mutableStateOf(state.order) }
    LaunchedEffect(state.order) {
        if (state.order != lastOrder) {
            lastOrder = state.order
            listState.scrollToItem(0)
        }
    }

    // A new note can be anywhere in the list: scroll to it, unless it is already visible.
    val newestId = notes.maxOf { it.id }
    var lastSeenId by rememberSaveable { mutableLongStateOf(newestId) }
    LaunchedEffect(newestId) {
        if (newestId > lastSeenId) {
            lastSeenId = newestId
            withFrameNanos { } // Until the new list is laid out
            val index = notes.indexOfFirst { it.id == newestId }
            if (!listState.isFullyVisible(index)) listState.scrollToItem(index)
        }
    }

    // No keys: with them, the list would follow a note that moves when it is pinned or unpinned.
    LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
        items(notes) { note ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(note.text, Modifier.weight(1f).padding(vertical = 12.dp))
                IconButton(onClick = { onTogglePinned(note) }) {
                    Icon(
                        painter = painterResource(if (note.pinned) R.drawable.ic_pinned else R.drawable.ic_pin),
                        contentDescription = stringResource(
                            if (note.pinned) R.string.unpin_note else R.string.pin_note,
                            note.text,
                        ),
                    )
                }
                IconButton(onClick = { onDelete(note) }) {
                    Icon(
                        painter = painterResource(R.drawable.ic_delete),
                        contentDescription = stringResource(R.string.delete_note, note.text),
                    )
                }
            }
            HorizontalDivider()
        }
    }
}

private fun LazyListState.isFullyVisible(index: Int): Boolean {
    val item = layoutInfo.visibleItemsInfo.find { it.index == index } ?: return false
    return item.offset >= layoutInfo.viewportStartOffset &&
        item.offset + item.size <= layoutInfo.viewportEndOffset
}
