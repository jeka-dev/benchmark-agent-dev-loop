package com.example.notes.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.notes.R
import com.example.notes.data.Note
import com.example.notes.data.SortOrder

@Composable
fun NotesScreen(viewModel: NotesViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    NotesScreen(
        state = state,
        onAdd = viewModel::add,
        onSwitchSortOrder = viewModel::switchSortOrder,
        onTogglePinned = viewModel::togglePinned,
        onDelete = viewModel::delete,
    )
}

/** [state] is null while it is loading. */
@Composable
fun NotesScreen(
    state: NotesUiState?,
    onAdd: (String) -> Unit,
    onSwitchSortOrder: () -> Unit,
    onTogglePinned: (Note) -> Unit,
    onDelete: (Note) -> Unit,
) {
    // safeDrawing includes the keyboard, so the list stays reachable above it.
    Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { innerPadding ->
        Column(Modifier.fillMaxSize().padding(innerPadding)) {
            NewNoteRow(onAdd)
            if (state != null) {
                SortButton(state.sortOrder, onSwitchSortOrder, Modifier.align(Alignment.End))
                if (state.notes.isEmpty()) {
                    EmptyMessage()
                } else {
                    NoteList(state.notes, state.sortOrder, onTogglePinned, onDelete)
                }
            }
        }
    }
}

@Composable
private fun SortButton(order: SortOrder, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val label = when (order) {
        SortOrder.NEWEST -> R.string.sort_newest
        SortOrder.ALPHABETICAL -> R.string.sort_alphabetical
    }
    TextButton(onClick, modifier.padding(horizontal = 16.dp)) {
        Text(stringResource(label))
    }
}

@Composable
private fun NewNoteRow(onAdd: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val description = stringResource(R.string.new_note)
    Row(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.weight(1f).semantics { contentDescription = description },
            placeholder = { Text(stringResource(R.string.new_note_hint)) },
            maxLines = 4,
        )
        Button(
            onClick = {
                if (text.isNotBlank()) {
                    onAdd(text)
                    text = ""
                }
            },
        ) {
            Text(stringResource(R.string.add))
        }
    }
}

@Composable
private fun EmptyMessage() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(stringResource(R.string.no_notes), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun NoteList(
    notes: List<Note>,
    sortOrder: SortOrder,
    onTogglePinned: (Note) -> Unit,
    onDelete: (Note) -> Unit,
) {
    val listState = rememberLazyListState()

    // A keyed list follows its first visible item when the order changes: it would jump
    // when that note is unpinned, or hide a note pinned above it. Keep the position instead.
    val pinnedIds = notes.filter { it.pinned }.map { it.id }
    DisposableEffect(pinnedIds) {
        listState.requestScrollToItem(
            listState.firstVisibleItemIndex,
            listState.firstVisibleItemScrollOffset,
        )
        onDispose {}
    }

    // Another sort order is shown from its start.
    var shownOrder by rememberSaveable { mutableStateOf(sortOrder) }
    DisposableEffect(sortOrder) {
        if (sortOrder != shownOrder) {
            shownOrder = sortOrder
            listState.requestScrollToItem(0)
        }
        onDispose {}
    }

    // A new note can also be out of sight: scroll to the top, or to the note when it is
    // further down the list. Deletions and rotations don't scroll.
    val newestId = notes.maxOf { it.id }
    var newestSeenId by rememberSaveable { mutableLongStateOf(newestId) }
    LaunchedEffect(newestId) {
        if (newestId > newestSeenId) {
            newestSeenId = newestId
            listState.scrollToItem(0)
            if (!listState.isFullyVisible(newestId)) {
                listState.scrollToItem(notes.indexOfFirst { it.id == newestId })
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(notes, key = Note::id) { note ->
            NoteItem(
                note = note,
                onTogglePinned = { onTogglePinned(note) },
                onDelete = { onDelete(note) },
            )
        }
    }
}

private fun LazyListState.isFullyVisible(key: Any): Boolean =
    layoutInfo.visibleItemsInfo.any {
        it.key == key && it.offset + it.size <= layoutInfo.viewportEndOffset
    }

@Composable
private fun NoteItem(note: Note, onTogglePinned: () -> Unit, onDelete: () -> Unit) {
    val pinDescription =
        stringResource(if (note.pinned) R.string.unpin_note else R.string.pin_note, note.text)
    val deleteDescription = stringResource(R.string.delete_note, note.text)
    Card(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(note.text, Modifier.weight(1f).padding(16.dp))
            IconButton(
                onClick = onTogglePinned,
                modifier = Modifier.semantics { contentDescription = pinDescription },
            ) {
                Icon(
                    painterResource(
                        if (note.pinned) R.drawable.ic_pin_filled else R.drawable.ic_pin_outline,
                    ),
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
