package com.example.notes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.Card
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
import androidx.compose.runtime.DisposableEffect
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

/**
 * @param state the notes to list, in this order, or null while they are loading
 * @param onAdd returns true if the text has been added: the field is then emptied
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotesScreen(
    state: NotesState?,
    onSwitchSortOrder: () -> Unit,
    onAdd: (String) -> Boolean,
    onTogglePin: (Note) -> Unit,
    onDelete: (Note) -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = { if (state != null) SortButton(state.sortOrder, onSwitchSortOrder) },
            )
        },
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            NewNoteRow(onAdd)
            when {
                state == null -> Unit
                state.notes.isEmpty() -> Text(
                    text = stringResource(R.string.no_notes),
                    modifier = Modifier.padding(16.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                else -> NoteList(state, onTogglePin, onDelete)
            }
        }
    }
}

@Composable
private fun SortButton(sortOrder: SortOrder, onClick: () -> Unit) {
    val label = when (sortOrder) {
        SortOrder.NEWEST -> R.string.sort_newest
        SortOrder.A_TO_Z -> R.string.sort_a_to_z
    }
    TextButton(onClick) { Text(stringResource(label)) }
}

@Composable
private fun NewNoteRow(onAdd: (String) -> Boolean) {
    var draft by rememberSaveable { mutableStateOf("") }
    val description = stringResource(R.string.new_note)
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = draft,
            onValueChange = { draft = it },
            modifier = Modifier.weight(1f).semantics { contentDescription = description },
            placeholder = { Text(stringResource(R.string.new_note_placeholder)) },
            maxLines = 4,
        )
        Button(onClick = { if (onAdd(draft)) draft = "" }) {
            Text(stringResource(R.string.add))
        }
    }
}

@Composable
private fun NoteList(state: NotesState, onTogglePin: (Note) -> Unit, onDelete: (Note) -> Unit) {
    val notes = state.notes
    val listState = rememberLazyListState()
    val newestId = notes.maxOf { it.id }
    var lastNewestId by rememberSaveable { mutableStateOf(newestId) }
    var lastSortOrder by rememberSaveable { mutableStateOf(state.sortOrder) }

    // By default, the list follows its first visible item when it moves: pinning or unpinning it would scroll the
    // list, and a note pinned or added above would be hidden. Show the note just added, or the start of the list in its
    // new order, otherwise don't scroll.
    // Not a LaunchedEffect: the request must be made before the list is laid out with the new notes.
    DisposableEffect(state) {
        if (newestId > lastNewestId) {
            listState.requestScrollToItem(notes.indexOfFirst { it.id == newestId })
        } else if (state.sortOrder != lastSortOrder) {
            listState.requestScrollToItem(0)
        } else {
            listState.requestScrollToItem(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
        }
        lastNewestId = newestId
        lastSortOrder = state.sortOrder
        onDispose { }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(notes, key = { it.id }) { note ->
            NoteCard(note, onTogglePin = { onTogglePin(note) }, onDelete = { onDelete(note) })
        }
    }
}

@Composable
private fun NoteCard(note: Note, onTogglePin: () -> Unit, onDelete: () -> Unit) {
    val pinDescription = stringResource(if (note.pinned) R.string.unpin_note else R.string.pin_note, note.text)
    val deleteDescription = stringResource(R.string.delete_note, note.text)
    Card(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(start = 16.dp, top = 4.dp, end = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(note.text, Modifier.weight(1f).padding(vertical = 8.dp))
            IconButton(
                onClick = onTogglePin,
                modifier = Modifier.semantics { contentDescription = pinDescription },
            ) {
                Icon(
                    painterResource(if (note.pinned) R.drawable.ic_pinned else R.drawable.ic_pin),
                    contentDescription = null,
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.semantics { contentDescription = deleteDescription },
            ) {
                Icon(painterResource(R.drawable.ic_delete), contentDescription = null)
            }
        }
    }
}
