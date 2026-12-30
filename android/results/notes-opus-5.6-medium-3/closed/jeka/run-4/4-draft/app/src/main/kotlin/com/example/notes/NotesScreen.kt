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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun NotesScreen(viewModel: NotesViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    NotesScreen(
        state,
        onAdd = viewModel::add,
        onDelete = viewModel::delete,
        onTogglePinned = viewModel::togglePinned,
        onToggleSortOrder = viewModel::toggleSortOrder,
    )
}

/**
 * @param state null while it is loading.
 * @param onAdd returns true when the text is accepted: the field is then emptied.
 */
@Composable
fun NotesScreen(
    state: NotesState?,
    onAdd: (String) -> Boolean,
    onDelete: (Note) -> Unit,
    onTogglePinned: (Note) -> Unit,
    onToggleSortOrder: () -> Unit,
) {
    // safeDrawing includes the keyboard, so it never hides the end of the list
    Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { insets ->
        Column(Modifier.fillMaxSize().padding(insets)) {
            NewNote(onAdd)
            if (state != null) {
                SortButton(state.sortOrder, onToggleSortOrder, Modifier.align(Alignment.End).padding(horizontal = 16.dp))
                NoteList(state, onDelete, onTogglePinned)
            }
        }
    }
}

@Composable
private fun SortButton(sortOrder: SortOrder, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val label = when (sortOrder) {
        SortOrder.NEWEST -> R.string.sort_newest
        SortOrder.ALPHABETICAL -> R.string.sort_alphabetical
    }
    TextButton(onClick, modifier) { Text(stringResource(label)) }
}

@Composable
private fun NewNote(onAdd: (String) -> Boolean) {
    var text by rememberSaveable { mutableStateOf("") }
    val description = stringResource(R.string.new_note)
    Row(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.weight(1f).semantics { contentDescription = description },
            placeholder = { Text(stringResource(R.string.new_note_hint)) },
            maxLines = 4,
        )
        Button(onClick = { if (onAdd(text)) text = "" }) {
            Text(stringResource(R.string.add))
        }
    }
}

@Composable
private fun NoteList(state: NotesState, onDelete: (Note) -> Unit, onTogglePinned: (Note) -> Unit) {
    val notes = state.notes
    // Another order starts from the top
    val listState = key(state.sortOrder) { rememberLazyListState() }

    // By default, the list follows its first visible note when the notes move. At the top, stay at the top instead,
    // so that a note just added or pinned is not hidden above
    remember(notes) {
        Snapshot.withoutReadObservation {
            if (listState.firstVisibleItemIndex == 0) {
                listState.requestScrollToItem(0, listState.firstVisibleItemScrollOffset)
            }
        }
    }

    // Show the note that was just added, if it is out of the screen
    var newestSeen by rememberSaveable { mutableLongStateOf(0L) }
    val newest = notes.maxOfOrNull { it.id } ?: 0L
    LaunchedEffect(newest) {
        if (newest > newestSeen) {
            if (newestSeen > 0L) {
                withFrameNanos {} // The layout of the new list
                if (!listState.isFullyVisible(newest)) listState.scrollToItem(notes.indexOfFirst { it.id == newest })
            }
            newestSeen = newest
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(notes, key = { it.id }) { note ->
            NoteItem(note, onDelete = { onDelete(note) }, onTogglePinned = { onTogglePinned(note) })
        }
    }
}

@Composable
private fun NoteItem(note: Note, onDelete: () -> Unit, onTogglePinned: () -> Unit) {
    val deleteDescription = stringResource(R.string.delete_note, note.text)
    val pinDescription = stringResource(if (note.pinned) R.string.unpin_note else R.string.pin_note, note.text)
    Card(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(start = 16.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(note.text, Modifier.weight(1f))
            IconButton(
                onClick = onTogglePinned,
                modifier = Modifier.semantics { contentDescription = pinDescription },
            ) {
                val icon = if (note.pinned) R.drawable.ic_pin_filled else R.drawable.ic_pin_outline
                Icon(painterResource(icon), contentDescription = null)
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

private fun LazyListState.isFullyVisible(key: Any): Boolean = with(layoutInfo) {
    visibleItemsInfo.any {
        it.key == key && it.offset >= viewportStartOffset && it.offset + it.size <= viewportEndOffset
    }
}
