package com.example.notes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
    notes: List<Note>,
    onAdd: (String) -> Unit,
    onSetPinned: (Note, Boolean) -> Unit,
    onDelete: (Note) -> Unit,
) {
    Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { insets ->
        Column(Modifier.fillMaxSize().padding(insets)) {
            NewNote(onAdd)
            NoteList(notes, onSetPinned, onDelete)
        }
    }
}

@Composable
private fun NewNote(onAdd: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val description = stringResource(R.string.new_note)
    Row(
        Modifier.fillMaxWidth().padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.weight(1f).semantics { contentDescription = description },
            maxLines = 4,
        )
        Button(onClick = {
            if (text.isNotBlank()) {
                onAdd(text)
                text = ""
            }
        }) {
            Text(stringResource(R.string.add))
        }
    }
}

@Composable
private fun NoteList(notes: List<Note>, onSetPinned: (Note, Boolean) -> Unit, onDelete: (Note) -> Unit) {
    val listState = rememberLazyListState()
    KeepPosition(notes, listState)
    LazyColumn(Modifier.fillMaxSize(), listState) {
        items(notes, key = { it.id }) { note ->
            NoteRow(note, onSetPinned = { onSetPinned(note, it) }, onDelete = { onDelete(note) })
            HorizontalDivider()
        }
    }
}

/**
 * Keeps the list at the same position when the notes change, or scrolls to the note just added when it is not visible.
 * By default, the list follows its first visible note instead, which hides a note added or pinned above it.
 */
@Composable
private fun KeepPosition(notes: List<Note>, listState: LazyListState) {
    val newestId = notes.maxOfOrNull { it.id } ?: 0
    var shownId by rememberSaveable { mutableLongStateOf(0) }
    var shownNotes by remember { mutableStateOf(notes) }
    // Runs before the layout of the new notes
    SideEffect {
        if (notes != shownNotes) {
            val first = listState.firstVisibleItemIndex
            val newest = notes.indexOfFirst { it.id == newestId }
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            if (shownId != 0L && newestId > shownId && newest !in first until lastVisible) {
                listState.requestScrollToItem(newest)
            } else {
                listState.requestScrollToItem(first, listState.firstVisibleItemScrollOffset)
            }
            shownNotes = notes
        }
        if (newestId > shownId) shownId = newestId
    }
}

@Composable
private fun NoteRow(note: Note, onSetPinned: (Boolean) -> Unit, onDelete: () -> Unit) {
    val pinDescription = stringResource(if (note.pinned) R.string.unpin_note else R.string.pin_note, note.text)
    val deleteDescription = stringResource(R.string.delete_note, note.text)
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            note.text,
            Modifier.weight(1f).padding(vertical = 12.dp),
            style = MaterialTheme.typography.bodyLarge,
        )
        IconButton({ onSetPinned(!note.pinned) }, Modifier.semantics { contentDescription = pinDescription }) {
            Icon(
                painterResource(if (note.pinned) R.drawable.ic_pinned else R.drawable.ic_pin),
                contentDescription = null,
                tint = if (note.pinned) MaterialTheme.colorScheme.primary else LocalContentColor.current,
            )
        }
        IconButton(onDelete, Modifier.semantics { contentDescription = deleteDescription }) {
            Icon(painterResource(R.drawable.ic_delete), contentDescription = null)
        }
    }
}
