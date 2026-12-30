package com.example.notes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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

@Composable
fun NotesScreen(
    draft: String,
    state: NotesUiState,
    onDraftChange: (String) -> Unit,
    onAdd: () -> Unit,
    onToggleSortOrder: () -> Unit,
    onTogglePinned: (Note) -> Unit,
    onDelete: (Note) -> Unit,
) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.safeDrawingPadding()) {
            NoteInput(draft, onDraftChange, onAdd)
            SortButton(state.sortOrder, onToggleSortOrder)
            NoteList(state, onTogglePinned, onDelete)
        }
    }
}

@Composable
private fun NoteInput(draft: String, onDraftChange: (String) -> Unit, onAdd: () -> Unit) {
    val description = stringResource(R.string.new_note)
    Row(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = draft,
            onValueChange = onDraftChange,
            modifier = Modifier.weight(1f).semantics { contentDescription = description },
            placeholder = { Text(stringResource(R.string.new_note_hint)) },
            maxLines = 4,
        )
        Button(onClick = onAdd) { Text(stringResource(R.string.add)) }
    }
}

@Composable
private fun SortButton(sortOrder: SortOrder?, onToggle: () -> Unit) {
    // Keeps its place while the order is loading, instead of showing one that may be wrong.
    Box(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 16.dp), Alignment.CenterEnd) {
        if (sortOrder != null) {
            TextButton(onClick = onToggle) {
                Text(
                    stringResource(
                        when (sortOrder) {
                            SortOrder.NEWEST -> R.string.sort_newest
                            SortOrder.ALPHABETICAL -> R.string.sort_alphabetical
                        },
                    ),
                )
            }
        }
    }
}

@Composable
private fun NoteList(
    state: NotesUiState,
    onTogglePinned: (Note) -> Unit,
    onDelete: (Note) -> Unit,
) {
    val notes = state.notes
    val listState = rememberLazyListState()

    // The list would follow its first note to its new place: show the top of the new order instead.
    var lastSortOrder by rememberSaveable { mutableStateOf(state.sortOrder) }
    LaunchedEffect(state.sortOrder) {
        val isChanged = lastSortOrder != null && state.sortOrder != null && lastSortOrder != state.sortOrder
        if (state.sortOrder != null) lastSortOrder = state.sortOrder
        if (isChanged) listState.scrollToItem(0)
    }

    // Show the note just added: from the top of the list if possible, else at its place in the order.
    // When the application starts, the list stays at the top.
    val newestId = notes.maxOfOrNull { it.id } ?: 0
    var lastSeenId by rememberSaveable { mutableLongStateOf(0) }
    LaunchedEffect(newestId) {
        if (newestId > lastSeenId) {
            val isAdded = lastSeenId > 0
            lastSeenId = newestId
            if (isAdded) {
                listState.scrollToItem(0)
                val layout = listState.layoutInfo
                val isVisible = layout.visibleItemsInfo.any {
                    it.key == newestId && it.offset + it.size <= layout.viewportEndOffset
                }
                if (!isVisible) listState.scrollToItem(notes.indexOfFirst { it.id == newestId })
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(notes, key = { it.id }) { note ->
            NoteItem(note, onTogglePinned = { onTogglePinned(note) }, onDelete = { onDelete(note) })
        }
    }
}

@Composable
private fun NoteItem(note: Note, onTogglePinned: () -> Unit, onDelete: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(start = 16.dp, top = 4.dp, end = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(note.text, Modifier.weight(1f))
            IconButton(onClick = onTogglePinned) {
                Icon(
                    painter = painterResource(
                        if (note.pinned) R.drawable.ic_pin_filled else R.drawable.ic_pin_outline,
                    ),
                    contentDescription = stringResource(
                        if (note.pinned) R.string.unpin_note else R.string.pin_note,
                        note.text,
                    ),
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    painter = painterResource(R.drawable.ic_delete),
                    contentDescription = stringResource(R.string.delete_note, note.text),
                )
            }
        }
    }
}
