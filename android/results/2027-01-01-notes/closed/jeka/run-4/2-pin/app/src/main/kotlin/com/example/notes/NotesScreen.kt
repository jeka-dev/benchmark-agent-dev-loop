package com.example.notes

import androidx.annotation.DrawableRes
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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

/** [onAdd] returns whether the text was accepted: the field is then emptied. */
@Composable
fun NotesScreen(
    notes: List<Note>,
    onAdd: (String) -> Boolean,
    onTogglePin: (Note) -> Unit,
    onDelete: (Note) -> Unit,
) {
    Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { insets ->
        Column(Modifier.fillMaxSize().padding(insets)) {
            NewNote(onAdd)
            NoteList(notes, onTogglePin, onDelete)
        }
    }
}

@Composable
private fun NewNote(onAdd: (String) -> Boolean) {
    var draft by rememberSaveable { mutableStateOf("") }
    val description = stringResource(R.string.new_note)
    Row(
        Modifier.fillMaxWidth().padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = draft,
            onValueChange = { draft = it },
            modifier = Modifier.weight(1f).semantics { contentDescription = description },
            placeholder = { Text(stringResource(R.string.new_note_hint)) },
            maxLines = 4,
        )
        Button(onClick = { if (onAdd(draft)) draft = "" }) {
            Text(stringResource(R.string.add))
        }
    }
}

@Composable
private fun NoteList(notes: List<Note>, onTogglePin: (Note) -> Unit, onDelete: (Note) -> Unit) {
    val listState = rememberLazyListState()

    // By default, the list follows its first visible note when it moves. Stay at the same place instead:
    // at the top, a note that has just been pinned is then visible.
    val pinnedIds = notes.filter { it.pinned }.map { it.id }
    DisposableEffect(pinnedIds) {
        listState.requestScrollToItem(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
        onDispose { }
    }

    // Show a note that has just been added, below the pinned ones. Not when the application starts.
    val newestId = notes.maxOfOrNull { it.id } ?: 0
    var lastShownId by rememberSaveable { mutableLongStateOf(0) }
    LaunchedEffect(newestId) {
        if (newestId > lastShownId) {
            val isStart = lastShownId == 0L
            lastShownId = newestId
            if (!isStart) listState.scrollToItem(notes.indexOfFirst { it.id == newestId })
        }
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(notes, key = { it.id }) { note ->
            NoteItem(note, onTogglePin = { onTogglePin(note) }, onDelete = { onDelete(note) })
        }
    }
}

@Composable
private fun NoteItem(note: Note, onTogglePin: () -> Unit, onDelete: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(note.text, Modifier.weight(1f).padding(vertical = 12.dp))
            if (note.pinned) {
                NoteButton(R.drawable.ic_unpin, stringResource(R.string.unpin_note, note.text), onTogglePin)
            } else {
                NoteButton(R.drawable.ic_pin, stringResource(R.string.pin_note, note.text), onTogglePin)
            }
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
