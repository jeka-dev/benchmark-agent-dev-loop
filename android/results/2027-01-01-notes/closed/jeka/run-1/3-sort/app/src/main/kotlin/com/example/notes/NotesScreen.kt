package com.example.notes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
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

@Composable
fun NotesScreen(
    sortedNotes: SortedNotes?,
    onSwitchSortOrder: () -> Unit,
    onAdd: (String) -> Unit,
    onTogglePin: (Note) -> Unit,
    onDelete: (Note) -> Unit,
) {
    Scaffold { insets ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(insets)
                .consumeWindowInsets(insets)
                .imePadding()
        ) {
            NewNote(onAdd)
            if (sortedNotes != null) {
                SortButton(sortedNotes.order, onSwitchSortOrder)
                NoteList(sortedNotes, onTogglePin, onDelete)
            }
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
            placeholder = { Text(stringResource(R.string.new_note_hint)) },
            maxLines = 4,
        )
        Button(
            onClick = {
                if (text.isNotBlank()) {
                    onAdd(text)
                    text = ""
                }
            }
        ) {
            Text(stringResource(R.string.add))
        }
    }
}

@Composable
private fun SortButton(order: SortOrder, onClick: () -> Unit) {
    TextButton(onClick, Modifier.padding(horizontal = 4.dp)) {
        Text(
            stringResource(
                when (order) {
                    SortOrder.NEWEST -> R.string.sort_newest
                    SortOrder.ALPHABETICAL -> R.string.sort_alphabetical
                }
            )
        )
    }
}

@Composable
private fun NoteList(sortedNotes: SortedNotes, onTogglePin: (Note) -> Unit, onDelete: (Note) -> Unit) {
    val (notes, order) = sortedNotes
    val listState = rememberLazyListState()
    // By default, the list follows its first visible note when this one moves. At the top, stay
    // there instead: a note just pinned is visible, and unpinning the first one doesn't scroll.
    // A new order is shown from its start.
    var shownOrder by remember { mutableStateOf(order) }
    SideEffect {
        val atTop = listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
        if (atTop || order != shownOrder) {
            listState.requestScrollToItem(0)
            shownOrder = order
        }
    }
    // Show the note just added, which can be below many pinned ones.
    val newestId = notes.maxOfOrNull { it.id }
    var shownId by rememberSaveable { mutableStateOf<Long?>(null) }
    LaunchedEffect(newestId) {
        val previous = shownId
        if (newestId != null) {
            if (previous != null && newestId > previous) {
                listState.scrollToItem(0)
                if (!listState.showsFully(newestId)) {
                    listState.scrollToItem(notes.indexOfFirst { it.id == newestId })
                }
            }
            shownId = newestId
        }
    }
    LazyColumn(Modifier.fillMaxSize(), listState) {
        items(notes, key = { it.id }) { note ->
            NoteRow(note, onTogglePin, onDelete)
            HorizontalDivider()
        }
    }
}

private fun LazyListState.showsFully(id: Long): Boolean {
    val item = layoutInfo.visibleItemsInfo.find { it.key == id } ?: return false
    return item.offset + item.size <= layoutInfo.viewportEndOffset
}

@Composable
private fun NoteRow(note: Note, onTogglePin: (Note) -> Unit, onDelete: (Note) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(note.text, Modifier.weight(1f).padding(vertical = 12.dp))
        IconButton(onClick = { onTogglePin(note) }) {
            Icon(
                painterResource(if (note.pinned) R.drawable.ic_pin_filled else R.drawable.ic_pin_outline),
                contentDescription = stringResource(
                    if (note.pinned) R.string.unpin_note else R.string.pin_note,
                    note.text,
                ),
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
