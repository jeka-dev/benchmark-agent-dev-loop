package com.example.notes

import androidx.annotation.DrawableRes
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
 * @param notes the notes in the order to show them, or null while they are loading.
 * @param onAdd adds a note, and returns whether the text was accepted.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotesScreen(
    notes: List<Note>?,
    onAdd: (String) -> Boolean,
    onSetPinned: (Note, Boolean) -> Unit,
    onDelete: (Note) -> Unit,
) {
    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.app_name)) }) },
        // Includes the keyboard, so that it does not cover the end of the list.
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            NewNoteRow(onAdd)
            when {
                notes == null -> Unit
                notes.isEmpty() -> Text(stringResource(R.string.no_notes), Modifier.padding(16.dp))
                else -> NoteList(notes, onSetPinned, onDelete)
            }
        }
    }
}

@Composable
private fun NewNoteRow(onAdd: (String) -> Boolean) {
    var text by rememberSaveable { mutableStateOf("") }
    val description = stringResource(R.string.new_note)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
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
private fun NoteList(
    notes: List<Note>,
    onSetPinned: (Note, Boolean) -> Unit,
    onDelete: (Note) -> Unit,
) {
    val listState = rememberLazyListState()

    // The list keeps its position when a note is inserted above it, which would hide the new note.
    val newestId = notes.maxOf { it.id }
    var lastSeenId by rememberSaveable { mutableStateOf(newestId) }
    LaunchedEffect(newestId) {
        if (newestId > lastSeenId) {
            listState.scrollToItem(0)
            // The pinned notes come before the new one, and may fill the screen.
            val layout = listState.layoutInfo
            val shown = layout.visibleItemsInfo.any {
                it.key == newestId && it.offset + it.size <= layout.viewportEndOffset
            }
            if (!shown) listState.scrollToItem(notes.indexOfFirst { it.id == newestId })
        }
        lastSeenId = newestId
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(notes, key = { it.id }) { note ->
            Card(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(note.text, Modifier.weight(1f).padding(16.dp))
                    NoteButton(
                        icon = if (note.pinned) R.drawable.ic_pin_filled else R.drawable.ic_pin_outline,
                        description = stringResource(
                            if (note.pinned) R.string.unpin_note else R.string.pin_note,
                            note.text,
                        ),
                        onClick = { onSetPinned(note, !note.pinned) },
                    )
                    NoteButton(
                        icon = R.drawable.ic_delete,
                        description = stringResource(R.string.delete_note, note.text),
                        onClick = { onDelete(note) },
                    )
                }
            }
        }
    }
}

@Composable
private fun NoteButton(@DrawableRes icon: Int, description: String, onClick: () -> Unit) {
    // Described on the button itself, not on its icon.
    IconButton(onClick, Modifier.semantics { contentDescription = description }) {
        Icon(painterResource(icon), contentDescription = null)
    }
}
