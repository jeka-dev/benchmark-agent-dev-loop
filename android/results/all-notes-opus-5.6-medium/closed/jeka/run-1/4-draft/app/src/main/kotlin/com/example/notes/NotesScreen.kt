package com.example.notes

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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

/** The only screen of the application. [notes] is null until they are loaded. */
@Composable
fun NotesScreen(
    notes: SortedNotes?,
    onAdd: (String) -> Unit,
    onSwitchOrder: () -> Unit,
    onTogglePin: (Note) -> Unit,
    onDelete: (Note) -> Unit,
) {
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.safeDrawingPadding().padding(horizontal = 16.dp)) {
            NewNote(onAdd)
            if (notes == null) return@Column
            SortButton(notes.order, onSwitchOrder)
            if (notes.items.isEmpty()) {
                Text(stringResource(R.string.no_notes), Modifier.padding(vertical = 16.dp))
            } else {
                // A new list for each order: it starts at the top
                key(notes.order) { NoteList(notes.items, onTogglePin, onDelete) }
            }
        }
    }
}

@Composable
private fun NewNote(onAdd: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val description = stringResource(R.string.new_note)
    Row(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.weight(1f).semantics { contentDescription = description },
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
private fun SortButton(order: SortOrder, onClick: () -> Unit) {
    TextButton(onClick) {
        Text(
            stringResource(
                when (order) {
                    SortOrder.NEWEST -> R.string.sort_newest
                    SortOrder.ALPHABETICAL -> R.string.sort_alphabetical
                },
            ),
        )
    }
}

@Composable
private fun NoteList(notes: List<Note>, onTogglePin: (Note) -> Unit, onDelete: (Note) -> Unit) {
    val listState = rememberLazyListState()
    // By default, the list follows its first visible item when others are inserted or moved above it.
    // At the top, stay there instead: a note that has just been pinned must not go out of sight.
    remember(notes) {
        Snapshot.withoutReadObservation {
            if (listState.firstVisibleItemIndex == 0) listState.requestScrollToItem(0)
        }
    }
    // A new note is not always the first: scroll to it when it is out of sight.
    val newestId = notes.maxOf { it.id }
    var lastSeenId by rememberSaveable { mutableStateOf(newestId) }
    LaunchedEffect(newestId) {
        if (newestId > lastSeenId) {
            withFrameNanos { } // the layout now includes the new note
            if (!listState.showsEntirely(newestId)) {
                listState.animateScrollToItem(notes.indexOfFirst { it.id == newestId })
            }
        }
        lastSeenId = newestId
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(notes, key = Note::id) { note ->
            NoteItem(note, onTogglePin = { onTogglePin(note) }, onDelete = { onDelete(note) })
        }
    }
}

private fun LazyListState.showsEntirely(key: Any): Boolean {
    val item = layoutInfo.visibleItemsInfo.find { it.key == key } ?: return false
    return item.offset >= layoutInfo.viewportStartOffset && item.offset + item.size <= layoutInfo.viewportEndOffset
}

@Composable
private fun NoteItem(note: Note, onTogglePin: () -> Unit, onDelete: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                note.text,
                Modifier.weight(1f).padding(16.dp),
                style = MaterialTheme.typography.bodyLarge,
            )
            NoteButton(
                icon = if (note.pinned) R.drawable.ic_pinned else R.drawable.ic_pin,
                description = stringResource(if (note.pinned) R.string.unpin_note else R.string.pin_note, note.text),
                onClick = onTogglePin,
            )
            NoteButton(R.drawable.ic_delete, stringResource(R.string.delete_note, note.text), onDelete)
        }
    }
}

@Composable
private fun NoteButton(@DrawableRes icon: Int, description: String, onClick: () -> Unit) {
    IconButton(onClick, Modifier.semantics { contentDescription = description }) {
        Icon(painterResource(icon), contentDescription = null)
    }
}
