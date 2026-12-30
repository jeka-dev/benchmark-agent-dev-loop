package com.example.notes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.first

/**
 * @param notes the notes in the order of display, or null while they are loading
 * @param onAdd adds a note, and returns whether the text was accepted
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotesScreen(
    notes: List<Note>?,
    onAdd: (String) -> Boolean,
    onDelete: (Note) -> Unit,
    onSetPinned: (Note, Boolean) -> Unit,
) {
    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.app_name)) }) },
        // Includes the keyboard, so that it doesn't cover the end of the list.
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            NewNote(onAdd)
            when {
                notes == null -> Unit
                notes.isEmpty() -> NoNotes()
                else -> NoteList(notes, onDelete, onSetPinned)
            }
        }
    }
}

@Composable
private fun NewNote(onAdd: (String) -> Boolean) {
    var text by rememberSaveable { mutableStateOf("") }
    val description = stringResource(R.string.new_note)
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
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
private fun NoNotes() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
            text = stringResource(R.string.no_notes),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun NoteList(
    notes: List<Note>,
    onDelete: (Note) -> Unit,
    onSetPinned: (Note, Boolean) -> Unit,
) {
    val listState = rememberLazyListState()

    // By default the list follows its first visible note: it would jump away when that note is
    // pinned, or hide a note pinned above it. Stay at the same place instead.
    DisposableEffect(notes.filter { it.pinned }.map { it.id }) {
        listState.requestScrollToItem(
            listState.firstVisibleItemIndex,
            listState.firstVisibleItemScrollOffset,
        )
        onDispose {}
    }

    // Show the note just added, which can be above or below the visible part of the list.
    val newestId = notes.maxOf { it.id }
    var shownNewestId by rememberSaveable { mutableLongStateOf(newestId) }
    LaunchedEffect(newestId) {
        val added = newestId > shownNewestId
        shownNewestId = newestId
        if (added) {
            val layout = snapshotFlow { listState.layoutInfo }.first { it.totalItemsCount == notes.size }
            val fullyVisible = layout.visibleItemsInfo.any {
                it.key == newestId &&
                    it.offset >= 0 && it.offset + it.size <= layout.viewportEndOffset
            }
            if (!fullyVisible) listState.animateScrollToItem(notes.indexOfFirst { it.id == newestId })
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(notes, key = { it.id }) { note ->
            NoteItem(
                note = note,
                onDelete = { onDelete(note) },
                onTogglePin = { onSetPinned(note, !note.pinned) },
                modifier = Modifier.animateItem(),
            )
        }
    }
}

@Composable
private fun NoteItem(
    note: Note,
    onDelete: () -> Unit,
    onTogglePin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pinDescription =
        stringResource(if (note.pinned) R.string.unpin_note else R.string.pin_note, note.text)
    val deleteDescription = stringResource(R.string.delete_note, note.text)
    Card(modifier.fillMaxWidth()) {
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
                    painterResource(if (note.pinned) R.drawable.ic_unpin else R.drawable.ic_pin),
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
