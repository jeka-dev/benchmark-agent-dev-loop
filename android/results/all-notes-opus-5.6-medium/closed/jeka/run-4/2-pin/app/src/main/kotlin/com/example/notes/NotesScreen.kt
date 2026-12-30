package com.example.notes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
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

/**
 * @param notes the notes to show, in this order, or null while they are loading
 * @param onAdd adds a note, and returns false if the text is refused
 */
@Composable
fun NotesScreen(
    notes: List<Note>?,
    onAdd: (String) -> Boolean,
    onSetPinned: (Note, Boolean) -> Unit,
    onDelete: (Note) -> Unit,
) {
    Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp)) {
            NewNote(onAdd)
            when {
                notes == null -> Unit
                notes.isEmpty() -> Text(
                    text = stringResource(R.string.no_notes),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 32.dp),
                )
                else -> NoteList(notes, onSetPinned, onDelete)
            }
        }
    }
}

@Composable
private fun NewNote(onAdd: (String) -> Boolean) {
    var text by rememberSaveable { mutableStateOf("") }
    val description = stringResource(R.string.new_note)
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            placeholder = { Text(stringResource(R.string.new_note_hint)) },
            maxLines = 4,
            modifier = Modifier.weight(1f).semantics { contentDescription = description },
        )
        Button(onClick = { if (onAdd(text)) text = "" }) {
            Text(stringResource(R.string.add))
        }
    }
}

@Composable
private fun NoteList(notes: List<Note>, onSetPinned: (Note, Boolean) -> Unit, onDelete: (Note) -> Unit) {
    val listState = rememberLazyListState()

    // By default the list follows its first visible note when the notes move: pinning a note would hide it above,
    // and unpinning the first one would scroll down with it. Stay at the same place instead.
    DisposableEffect(notes) {
        listState.requestScrollToItem(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
        onDispose { }
    }

    // Show the added note, from the top of the list if it is visible from there.
    val newestId = notes.maxOf { it.id }
    var lastNewestId by rememberSaveable { mutableLongStateOf(newestId) }
    LaunchedEffect(newestId) {
        val added = newestId > lastNewestId
        lastNewestId = newestId
        if (added) {
            listState.scrollToItem(0)
            val layout = listState.layoutInfo
            val visible = layout.visibleItemsInfo.any {
                it.key == newestId && it.offset + it.size <= layout.viewportEndOffset
            }
            if (!visible) listState.scrollToItem(notes.indexOfFirst { it.id == newestId })
        }
    }

    LazyColumn(Modifier.fillMaxSize(), state = listState) {
        items(notes, key = { it.id }) { note ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(note.text, Modifier.weight(1f).padding(vertical = 12.dp))
                IconButton(onClick = { onSetPinned(note, !note.pinned) }) {
                    Icon(
                        painter = painterResource(if (note.pinned) R.drawable.ic_pinned else R.drawable.ic_pin),
                        contentDescription = stringResource(
                            if (note.pinned) R.string.unpin_note else R.string.pin_note,
                            note.text,
                        ),
                        tint = if (note.pinned) MaterialTheme.colorScheme.primary else LocalContentColor.current,
                    )
                }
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
