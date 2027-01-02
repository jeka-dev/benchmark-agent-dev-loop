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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
 * @param state null until it is loaded.
 * @param onAdd returns true if the text is added, so the field must be emptied.
 */
@Composable
fun NotesScreen(
    state: NotesState?,
    onAdd: (String) -> Boolean,
    onSwitchOrder: () -> Unit,
    onTogglePin: (Note) -> Unit,
    onDelete: (Note) -> Unit,
) {
    Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { insets ->
        Column(Modifier.fillMaxSize().padding(insets).padding(horizontal = 16.dp)) {
            NewNote(onAdd)
            if (state != null) {
                OrderButton(state.order, onSwitchOrder, Modifier.align(Alignment.End))
                NoteList(state, onTogglePin, onDelete)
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
            modifier = Modifier.weight(1f).semantics { contentDescription = description },
            maxLines = 4,
        )
        Button(onClick = { if (onAdd(text)) text = "" }) {
            Text(stringResource(R.string.add))
        }
    }
}

@Composable
private fun OrderButton(order: NoteOrder, onSwitch: () -> Unit, modifier: Modifier) {
    TextButton(onClick = onSwitch, modifier = modifier) {
        Text(
            stringResource(
                when (order) {
                    NoteOrder.NEWEST -> R.string.sort_newest
                    NoteOrder.ALPHABETICAL -> R.string.sort_alphabetical
                },
            ),
        )
    }
}

@Composable
private fun NoteList(state: NotesState, onTogglePin: (Note) -> Unit, onDelete: (Note) -> Unit) {
    val (notes, order) = state
    val listState = rememberLazyListState()

    // By default the list follows its first visible note when it moves. Stay at the same place instead:
    // a note pinned at the top is visible, and unpinning the first one does not scroll down with it.
    // When the order changes, go back to the top.
    var lastOrder by rememberSaveable { mutableStateOf(order) }
    DisposableEffect(state) {
        if (order == lastOrder) {
            listState.requestScrollToItem(
                listState.firstVisibleItemIndex,
                listState.firstVisibleItemScrollOffset,
            )
        } else {
            listState.requestScrollToItem(0)
            lastOrder = order
        }
        onDispose {}
    }

    // Show the note just added: from the top of the list, unless too many notes are above it.
    val newestId = notes.maxOfOrNull { it.id } ?: 0
    var lastNewestId by rememberSaveable { mutableLongStateOf(Long.MAX_VALUE) }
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

    LazyColumn(Modifier.fillMaxSize(), listState) {
        items(notes, key = { it.id }) { note ->
            NoteRow(note, onTogglePin = { onTogglePin(note) }, onDelete = { onDelete(note) })
            HorizontalDivider()
        }
    }
}

@Composable
private fun NoteRow(note: Note, onTogglePin: () -> Unit, onDelete: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(note.text, Modifier.weight(1f).padding(vertical = 12.dp))
        IconButton(onClick = onTogglePin) {
            Icon(
                painter = painterResource(if (note.pinned) R.drawable.ic_pinned else R.drawable.ic_pin),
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
