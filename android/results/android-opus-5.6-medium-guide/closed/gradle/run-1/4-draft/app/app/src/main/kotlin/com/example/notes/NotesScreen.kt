package com.example.notes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
 * @param state null while it is loading
 * @param onAdd returns whether the text was accepted, in which case the field is emptied
 */
@Composable
fun NotesScreen(
    state: NotesState?,
    onAdd: (String) -> Boolean,
    onSwitchSortOrder: () -> Unit,
    onTogglePinned: (Note) -> Unit,
    onDelete: (Note) -> Unit,
) {
    Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            NewNote(onAdd)
            if (state == null) return@Column
            SortButton(state.sortOrder, onSwitchSortOrder)
            if (state.notes.isEmpty()) {
                Text(
                    text = stringResource(R.string.no_notes),
                    modifier = Modifier.padding(16.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                // Another order is another list, shown from its top.
                key(state.sortOrder) { NoteList(state.notes, onTogglePinned, onDelete) }
            }
        }
    }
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
            placeholder = { Text(stringResource(R.string.new_note_placeholder)) },
            maxLines = 4,
        )
        Button(onClick = { if (onAdd(text)) text = "" }) {
            Text(stringResource(R.string.add))
        }
    }
}

@Composable
private fun SortButton(sortOrder: SortOrder, onClick: () -> Unit) {
    TextButton(onClick, Modifier.padding(horizontal = 16.dp)) {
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

@Composable
private fun NoteList(
    notes: List<Note>,
    onTogglePinned: (Note) -> Unit,
    onDelete: (Note) -> Unit,
) {
    val listState = rememberLazyListState()
    val newestId = notes.maxOf { it.id }
    var lastNewestId by rememberSaveable { mutableStateOf(newestId) }

    // By default the list follows its first visible note when it moves, so pinning a note would leave
    // it out of sight, above. Keep the scroll position instead.
    DisposableEffect(notes) {
        listState.requestScrollToItem(
            listState.firstVisibleItemIndex,
            listState.firstVisibleItemScrollOffset,
        )
        onDispose {}
    }

    // Show a new note: from the top of the list, unless the pinned notes fill the screen.
    LaunchedEffect(newestId) {
        if (newestId > lastNewestId) {
            listState.scrollToItem(0)
            val layout = listState.layoutInfo
            val item = layout.visibleItemsInfo.find { it.key == newestId }
            if (item == null || item.offset + item.size > layout.viewportEndOffset) {
                listState.scrollToItem(notes.indexOfFirst { it.id == newestId })
            }
        }
        lastNewestId = newestId
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(notes, key = { it.id }) { note ->
            NoteItem(
                note = note,
                onTogglePinned = { onTogglePinned(note) },
                onDelete = { onDelete(note) },
            )
        }
    }
}

@Composable
private fun NoteItem(note: Note, onTogglePinned: () -> Unit, onDelete: () -> Unit) {
    val pinDescription =
        stringResource(if (note.pinned) R.string.unpin_note else R.string.pin_note, note.text)
    val deleteDescription = stringResource(R.string.delete_note, note.text)

    Card(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(start = 16.dp, top = 4.dp, end = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(note.text, Modifier.weight(1f).padding(vertical = 8.dp))
            IconButton(
                onClick = onTogglePinned,
                modifier = Modifier.semantics { contentDescription = pinDescription },
            ) {
                Icon(
                    painterResource(if (note.pinned) R.drawable.ic_pin_filled else R.drawable.ic_pin),
                    contentDescription = null,
                    tint = if (note.pinned) MaterialTheme.colorScheme.primary else LocalContentColor.current,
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
