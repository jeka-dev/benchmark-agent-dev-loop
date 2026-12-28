package com.example.notes

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
fun NotesTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme(),
        content = content,
    )
}

@Composable
fun NotesScreen(
    notes: List<Note>,
    draft: String,
    onDraftChange: (String) -> Unit,
    onAdd: () -> Unit,
    onTogglePinned: (Note) -> Unit,
    onDelete: (Note) -> Unit,
) {
    Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { insets ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(insets)
                .padding(horizontal = 16.dp),
        ) {
            NewNoteRow(draft, onDraftChange, onAdd)
            NoteList(notes, onTogglePinned, onDelete, Modifier.weight(1f))
        }
    }
}

@Composable
private fun NewNoteRow(draft: String, onDraftChange: (String) -> Unit, onAdd: () -> Unit) {
    val fieldDescription = stringResource(R.string.new_note)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = draft,
            onValueChange = onDraftChange,
            modifier = Modifier
                .weight(1f)
                .semantics { contentDescription = fieldDescription },
            maxLines = 4,
        )
        Button(onClick = onAdd) {
            Text(stringResource(R.string.add))
        }
    }
}

@Composable
private fun NoteList(
    notes: List<Note>,
    onTogglePinned: (Note) -> Unit,
    onDelete: (Note) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()

    // With keyed items the list stays anchored on the note that was on top, which can leave a note
    // just added out of sight. Show it, with the pinned notes above it when they fit.
    var newestSeen by rememberSaveable { mutableLongStateOf(0L) }
    val newest = notes.maxOfOrNull(Note::id) ?: 0L
    LaunchedEffect(newest) {
        if (newest > newestSeen) {
            if (newestSeen != 0L) {
                listState.scrollToItem(0)
                if (!listState.isFullyVisible(newest)) {
                    listState.scrollToItem(notes.indexOfFirst { it.id == newest })
                }
            }
            newestSeen = newest
        }
    }

    LazyColumn(modifier.fillMaxWidth(), state = listState) {
        items(notes, key = Note::id) { note ->
            NoteRow(
                note = note,
                onTogglePinned = { onTogglePinned(note) },
                onDelete = { onDelete(note) },
            )
            HorizontalDivider()
        }
    }
}

private fun LazyListState.isFullyVisible(key: Any): Boolean {
    val item = layoutInfo.visibleItemsInfo.find { it.key == key } ?: return false
    return item.offset + item.size <= layoutInfo.viewportEndOffset
}

@Composable
private fun NoteRow(note: Note, onTogglePinned: () -> Unit, onDelete: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = note.text,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
        )
        IconButton(onClick = onTogglePinned) {
            Icon(
                painter = painterResource(if (note.pinned) R.drawable.ic_pin_filled else R.drawable.ic_pin),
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
