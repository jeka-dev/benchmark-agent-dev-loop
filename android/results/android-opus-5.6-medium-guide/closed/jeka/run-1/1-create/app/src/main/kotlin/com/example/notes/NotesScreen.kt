package com.example.notes

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun NotesApp(viewModel: NotesViewModel) {
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
        Surface(Modifier.fillMaxSize()) {
            NotesScreen(notes, onAdd = viewModel::add, onDelete = viewModel::delete)
        }
    }
}

/** @param onAdd returns true when the text has been accepted, so the field can be emptied. */
@Composable
fun NotesScreen(notes: List<Note>, onAdd: (String) -> Boolean, onDelete: (Note) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    Column(
        modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val fieldDescription = stringResource(R.string.new_note)
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                maxLines = 4,
                modifier = Modifier.weight(1f).semantics { contentDescription = fieldDescription },
            )
            Button(onClick = { if (onAdd(text)) text = "" }) {
                Text(stringResource(R.string.add))
            }
        }
        NoteList(notes, onDelete, Modifier.weight(1f))
    }
}

@Composable
private fun NoteList(notes: List<Note>, onDelete: (Note) -> Unit, modifier: Modifier = Modifier) {
    val listState = rememberLazyListState()
    val newestId = notes.firstOrNull()?.id ?: 0
    var knownNewestId by remember { mutableStateOf(newestId) }
    // Keyed items keep the scroll position, which would leave a note just added hidden above the list.
    LaunchedEffect(newestId) {
        if (newestId > knownNewestId) listState.scrollToItem(0)
        knownNewestId = newestId
    }
    LazyColumn(modifier.fillMaxWidth(), state = listState) {
        items(notes, key = { it.id }) { note ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(note.text, Modifier.weight(1f).padding(vertical = 12.dp))
                IconButton(onClick = { onDelete(note) }) {
                    Icon(
                        painter = painterResource(R.drawable.ic_delete),
                        contentDescription = stringResource(R.string.delete_note, note.text),
                    )
                }
            }
            HorizontalDivider()
        }
    }
}
