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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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

/** [onAdd] returns whether the text was accepted: the field is emptied only then. */
@Composable
fun NotesScreen(
    state: NotesState,
    onAdd: (String) -> Boolean,
    onToggleOrder: () -> Unit,
    onTogglePinned: (Note) -> Unit,
    onDelete: (Note) -> Unit,
) {
    var hasAdded by remember { mutableStateOf(false) }
    Scaffold { insets ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(insets)
                .consumeWindowInsets(insets)
                .imePadding()
                .padding(horizontal = 16.dp),
        ) {
            NewNote(onAdd = { text -> onAdd(text).also { if (it) hasAdded = true } })
            TextButton(onClick = onToggleOrder, Modifier.align(Alignment.End)) {
                Text(stringResource(state.order.label))
            }
            NoteList(state, showAdded = hasAdded, onTogglePinned, onDelete)
        }
    }
}

@Composable
private fun NewNote(onAdd: (String) -> Boolean) {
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
            maxLines = 4,
        )
        Button(onClick = { if (onAdd(text)) text = "" }) {
            Text(stringResource(R.string.add))
        }
    }
}

@Composable
private fun NoteList(
    state: NotesState,
    showAdded: Boolean,
    onTogglePinned: (Note) -> Unit,
    onDelete: (Note) -> Unit,
) {
    val listState = rememberLazyListState()
    KeepPosition(listState, state, showAdded)

    LazyColumn(Modifier.fillMaxSize(), state = listState) {
        items(state.notes, key = { it.id }) { note ->
            NoteRow(note, onTogglePinned = { onTogglePinned(note) }, onDelete = { onDelete(note) })
            HorizontalDivider()
        }
    }
}

/**
 * By default, the list follows its first visible note when it moves: unpinning it would scroll down to its new place,
 * and a note pinned or added above it would stay out of sight. This keeps the scroll position instead, and brings
 * into view a note the user has just added. A change of order shows the top of the list.
 */
@Composable
private fun KeepPosition(listState: LazyListState, state: NotesState, showAdded: Boolean) {
    val notes = state.notes
    var shownOrder by remember { mutableStateOf(state.order) }
    var newestId by remember { mutableStateOf(0L) }
    DisposableEffect(state) {
        if (state.order != shownOrder) {
            shownOrder = state.order
            listState.requestScrollToItem(0)
            return@DisposableEffect onDispose {}
        }
        val newest = notes.indices.maxByOrNull { notes[it].id }
        if (newest != null && notes[newest].id > newestId) {
            newestId = notes[newest].id
            if (showAdded) {
                // From the top of the list when the note is visible from there, below the pinned ones.
                val visibleFromTop = newest < listState.layoutInfo.visibleItemsInfo.size - 1
                listState.requestScrollToItem(if (visibleFromTop) 0 else newest)
                return@DisposableEffect onDispose {}
            }
        }
        listState.requestScrollToItem(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
        onDispose {}
    }
}

@Composable
private fun NoteRow(note: Note, onTogglePinned: () -> Unit, onDelete: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            note.text,
            Modifier.weight(1f).padding(vertical = 12.dp),
            style = MaterialTheme.typography.bodyLarge,
        )
        IconButton(onClick = onTogglePinned) {
            if (note.pinned) {
                Icon(
                    painterResource(R.drawable.ic_pinned),
                    stringResource(R.string.unpin_note, note.text),
                    tint = MaterialTheme.colorScheme.primary,
                )
            } else {
                Icon(painterResource(R.drawable.ic_pin), stringResource(R.string.pin_note, note.text))
            }
        }
        IconButton(onClick = onDelete) {
            Icon(painterResource(R.drawable.ic_delete), stringResource(R.string.delete_note, note.text))
        }
    }
}

private val SortOrder.label
    get() = when (this) {
        SortOrder.NEWEST -> R.string.sort_newest
        SortOrder.ALPHABETICAL -> R.string.sort_alphabetical
    }
