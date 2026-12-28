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

/** [onAdd] returns whether the text was accepted, in which case the field is emptied. */
@Composable
fun NotesScreen(
    state: NotesState,
    onAdd: (String) -> Boolean,
    onSwitchSortOrder: () -> Unit,
    onTogglePin: (Note) -> Unit,
    onDelete: (Note) -> Unit,
) {
    Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { insets ->
        Column(Modifier.fillMaxSize().padding(insets)) {
            NewNoteRow(onAdd)
            SortButton(state.sortOrder, onSwitchSortOrder, Modifier.align(Alignment.End))
            NoteList(state, onTogglePin, onDelete)
        }
    }
}

@Composable
private fun NewNoteRow(onAdd: (String) -> Boolean) {
    var text by rememberSaveable { mutableStateOf("") }
    val description = stringResource(R.string.new_note)
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, top = 16.dp, end = 16.dp),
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
private fun SortButton(sortOrder: SortOrder, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val label = when (sortOrder) {
        SortOrder.NEWEST -> R.string.sort_newest
        SortOrder.ALPHABETICAL -> R.string.sort_alphabetical
    }
    TextButton(onClick, modifier.padding(horizontal = 4.dp)) {
        Text(stringResource(label))
    }
}

@Composable
private fun NoteList(
    state: NotesState,
    onTogglePin: (Note) -> Unit,
    onDelete: (Note) -> Unit,
) {
    val listState = rememberLazyListState()
    var shown by remember { mutableStateOf(state) }
    SideEffect {
        if (state !== shown) {
            if (state.sortOrder != shown.sortOrder) {
                listState.requestScrollToItem(0)
            } else {
                listState.keepPosition(shown.notes, state.notes)
            }
            shown = state
        }
    }
    LazyColumn(Modifier.fillMaxSize(), state = listState) {
        items(state.notes, key = { it.id }) { note ->
            NoteRow(note, onTogglePin = { onTogglePin(note) }, onDelete = { onDelete(note) })
            HorizontalDivider()
        }
    }
}

/**
 * By default the list follows its first visible note when it moves: a note pinned from the top of
 * the list would go out of sight above, and pinning the first visible note would scroll to the top.
 * This keeps the scroll position instead, except to show a note just added out of sight.
 */
private fun LazyListState.keepPosition(old: List<Note>, new: List<Note>) {
    val newest = new.indices.maxByOrNull { new[it].id }
    // An empty old list may only mean that the notes were not loaded yet.
    val added = newest != null && old.isNotEmpty() && new[newest].id > old.maxOf { it.id }
    if (added && !isFullyVisible(newest)) {
        requestScrollToItem(newest)
    } else {
        requestScrollToItem(firstVisibleItemIndex, firstVisibleItemScrollOffset)
    }
}

private fun LazyListState.isFullyVisible(index: Int): Boolean =
    layoutInfo.visibleItemsInfo.any {
        it.index == index &&
            it.offset >= layoutInfo.viewportStartOffset &&
            it.offset + it.size <= layoutInfo.viewportEndOffset
    }

@Composable
private fun NoteRow(note: Note, onTogglePin: () -> Unit, onDelete: () -> Unit) {
    val pinDescription =
        stringResource(if (note.pinned) R.string.unpin_note else R.string.pin_note, note.text)
    val deleteDescription = stringResource(R.string.delete_note, note.text)
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(note.text, Modifier.weight(1f).padding(vertical = 12.dp))
        IconButton(
            onClick = onTogglePin,
            modifier = Modifier.semantics { contentDescription = pinDescription },
        ) {
            Icon(
                painterResource(if (note.pinned) R.drawable.ic_pin_filled else R.drawable.ic_pin_outline),
                contentDescription = null,
                tint = if (note.pinned) MaterialTheme.colorScheme.primary else LocalContentColor.current,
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
