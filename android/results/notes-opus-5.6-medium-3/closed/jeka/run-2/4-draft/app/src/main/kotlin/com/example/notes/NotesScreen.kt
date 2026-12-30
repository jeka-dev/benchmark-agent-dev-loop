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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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

/**
 * @param state what to show, or null while it is loading
 * @param onAdd returns whether the text has been accepted, in which case the field is emptied
 */
@Composable
fun NotesScreen(
    state: NotesState?,
    onAdd: (String) -> Boolean,
    onSwitchSortOrder: () -> Unit,
    onTogglePinned: (Note) -> Unit,
    onDelete: (Note) -> Unit,
) {
    Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { insets ->
        Column(Modifier.fillMaxSize().padding(insets)) {
            NewNote(onAdd)
            if (state != null) {
                SortButton(state.sortOrder, onSwitchSortOrder)
                if (state.notes.isEmpty()) {
                    Text(stringResource(R.string.no_notes), Modifier.padding(16.dp))
                } else {
                    NoteList(state, onTogglePinned, onDelete)
                }
            }
        }
    }
}

@Composable
private fun NewNote(onAdd: (String) -> Boolean) {
    var text by rememberSaveable { mutableStateOf("") }
    val description = stringResource(R.string.new_note)
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, top = 16.dp, end = 16.dp),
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
private fun SortButton(order: SortOrder, onClick: () -> Unit) {
    TextButton(onClick, Modifier.padding(horizontal = 16.dp)) {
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
private fun NoteList(state: NotesState, onTogglePinned: (Note) -> Unit, onDelete: (Note) -> Unit) {
    val (notes, sortOrder) = state
    val listState = rememberLazyListState()
    // By default, the list follows its first visible note when the order changes. At the top, stay
    // there instead, otherwise a note that comes first, as a pinned one, would be hidden above.
    remember(notes) {
        Snapshot.withoutReadObservation {
            if (listState.firstVisibleItemIndex == 0) {
                listState.requestScrollToItem(0, listState.firstVisibleItemScrollOffset)
            }
        }
    }
    var lastSortOrder by rememberSaveable { mutableStateOf(sortOrder) }
    LaunchedEffect(sortOrder) {
        val changed = sortOrder != lastSortOrder
        lastSortOrder = sortOrder
        if (changed) listState.scrollToItem(0)
    }
    val newestId = notes.maxOf { it.id }
    var lastNewestId by rememberSaveable { mutableStateOf(newestId) }
    LaunchedEffect(newestId) {
        val added = newestId > lastNewestId
        lastNewestId = newestId
        if (added) {
            withFrameNanos {} // the list is now laid out with the added note
            if (!listState.isFullyVisible(newestId)) {
                listState.animateScrollToItem(notes.indexOfFirst { it.id == newestId })
            }
        }
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(notes, key = { it.id }) { note ->
            NoteItem(note, onTogglePinned = { onTogglePinned(note) }, onDelete = { onDelete(note) })
        }
    }
}

private fun LazyListState.isFullyVisible(key: Any): Boolean = layoutInfo.visibleItemsInfo.any {
    it.key == key && it.offset >= 0 && it.offset + it.size <= layoutInfo.viewportEndOffset
}

@Composable
private fun NoteItem(note: Note, onTogglePinned: () -> Unit, onDelete: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(note.text, Modifier.weight(1f).padding(16.dp))
            IconButton(onClick = onTogglePinned) {
                Icon(
                    painterResource(if (note.pinned) R.drawable.ic_pin_filled else R.drawable.ic_pin_outlined),
                    contentDescription = stringResource(
                        if (note.pinned) R.string.unpin_note else R.string.pin_note,
                        note.text,
                    ),
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    painterResource(R.drawable.ic_delete),
                    contentDescription = stringResource(R.string.delete_note, note.text),
                )
            }
        }
    }
}
