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

/** @param onAdd adds the text as a note, and returns whether it was accepted. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotesScreen(
    notes: List<Note>,
    onAdd: (String) -> Boolean,
    onDelete: (Note) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = { TopAppBar(title = { Text(stringResource(R.string.app_name)) }) },
        // Includes the keyboard, so that it never hides the end of the list.
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            NewNote(onAdd, Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
            NoteList(notes, onDelete, Modifier.weight(1f))
        }
    }
}

@Composable
private fun NewNote(onAdd: (String) -> Boolean, modifier: Modifier = Modifier) {
    var text by rememberSaveable { mutableStateOf("") }
    val description = stringResource(R.string.new_note)
    Row(
        modifier = modifier.fillMaxWidth(),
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
private fun NoteList(notes: List<Note>, onDelete: (Note) -> Unit, modifier: Modifier = Modifier) {
    val listState = rememberLazyListState()

    // The list keeps its position relative to the notes on screen, which would leave a note
    // added above them out of sight: scroll to it.
    val newestId = notes.firstOrNull()?.id ?: 0
    var newestIdSeen by rememberSaveable { mutableLongStateOf(newestId) }
    LaunchedEffect(newestId) {
        if (newestId > newestIdSeen) {
            newestIdSeen = newestId
            listState.scrollToItem(0)
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        state = listState,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(notes, key = { it.id }) { note ->
            NoteRow(note, onDelete = { onDelete(note) })
        }
    }
}

@Composable
private fun NoteRow(note: Note, onDelete: () -> Unit) {
    val description = stringResource(R.string.delete_note, note.text)
    Card(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(start = 16.dp, top = 4.dp, end = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(note.text, Modifier.weight(1f))
            IconButton(
                onClick = onDelete,
                modifier = Modifier.semantics { contentDescription = description },
            ) {
                Icon(painterResource(R.drawable.ic_delete), contentDescription = null)
            }
        }
    }
}
