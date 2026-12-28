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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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

@Composable
fun NotesScreen(
    sortedNotes: SortedNotes?,
    onAdd: (String) -> Unit,
    onSwitchSortOrder: () -> Unit,
    onTogglePinned: (Note) -> Unit,
    onDelete: (Note) -> Unit,
) {
    // safeDrawing includes the keyboard, so that it never hides the end of the list
    Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { insets ->
        Column(Modifier.fillMaxSize().padding(insets).padding(horizontal = 16.dp)) {
            NewNote(onAdd)
            if (sortedNotes != null) {
                TextButton(onClick = onSwitchSortOrder, Modifier.align(Alignment.End)) {
                    Text(stringResource(sortedNotes.order.label))
                }
                NoteList(sortedNotes, onTogglePinned, onDelete)
            }
        }
    }
}

@Composable
private fun NewNote(onAdd: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val description = stringResource(R.string.new_note)
    Row(
        Modifier.fillMaxWidth().padding(vertical = 16.dp),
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
        Button(
            onClick = {
                if (text.isNotBlank()) {
                    onAdd(text)
                    text = ""
                }
            },
        ) {
            Text(stringResource(R.string.add))
        }
    }
}

@Composable
private fun NoteList(sortedNotes: SortedNotes, onTogglePinned: (Note) -> Unit, onDelete: (Note) -> Unit) {
    val listState = rememberLazyListState()
    KeepChangesVisible(sortedNotes, listState)
    LazyColumn(Modifier.fillMaxSize(), state = listState) {
        items(sortedNotes.notes, key = Note::id) { note ->
            NoteRow(note, onTogglePinned, onDelete)
            HorizontalDivider()
        }
    }
}

@Composable
private fun NoteRow(note: Note, onTogglePinned: (Note) -> Unit, onDelete: (Note) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(note.text, Modifier.weight(1f).padding(vertical = 12.dp))
        IconButton(onClick = { onTogglePinned(note) }) {
            Icon(
                painterResource(if (note.pinned) R.drawable.ic_pin_filled else R.drawable.ic_pin_outline),
                contentDescription = stringResource(
                    if (note.pinned) R.string.unpin_note else R.string.pin_note,
                    note.text,
                ),
                tint = if (note.pinned) MaterialTheme.colorScheme.primary else LocalContentColor.current,
            )
        }
        IconButton(onClick = { onDelete(note) }) {
            Icon(
                painterResource(R.drawable.ic_delete),
                contentDescription = stringResource(R.string.delete_note, note.text),
            )
        }
    }
}

private val SortOrder.label: Int
    get() = when (this) {
        SortOrder.NEWEST -> R.string.sort_newest
        SortOrder.ALPHABETICAL -> R.string.sort_alphabetical
    }

/** Keyed items keep the scroll position: a note inserted or moved above the first visible one would be hidden. */
@Composable
private fun KeepChangesVisible(sortedNotes: SortedNotes, listState: LazyListState) {
    val (notes, order) = sortedNotes

    // A list showing its top still shows it after a change, and another order is shown from its top.
    // Done before the layout, which follows the keys
    var shownOrder by rememberSaveable { mutableStateOf(order) }
    DisposableEffect(sortedNotes) {
        val atTop = listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
        if (atTop || shownOrder != order) listState.requestScrollToItem(0)
        shownOrder = order
        onDispose { }
    }

    // A note just added is shown, wherever it is in the list
    val newestId = notes.maxOfOrNull(Note::id)
    var shownNewestId by rememberSaveable { mutableStateOf<Long?>(null) }
    LaunchedEffect(newestId) {
        if (newestId == null) return@LaunchedEffect
        val previous = shownNewestId
        shownNewestId = newestId
        if (previous != null && newestId > previous) {
            val layout = snapshotFlow { listState.layoutInfo }.first { it.totalItemsCount == notes.size }
            val fullyVisible = layout.visibleItemsInfo.any {
                it.key == newestId && it.offset >= 0 && it.offset + it.size <= layout.viewportEndOffset
            }
            if (!fullyVisible) listState.scrollToItem(notes.indexOfFirst { it.id == newestId })
        }
    }
}
