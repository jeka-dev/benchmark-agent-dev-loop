package com.example.notes

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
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

/** [onAdd] returns whether the text was accepted: the field is emptied only in this case. */
@Composable
fun NotesScreen(
    state: NotesState,
    onAdd: (String) -> Boolean,
    onTogglePin: (Note) -> Unit,
    onDelete: (Note) -> Unit,
    onToggleSortOrder: () -> Unit,
) {
    Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { insets ->
        Column(Modifier.fillMaxSize().padding(insets)) {
            NewNoteRow(onAdd)
            TextButton(onToggleSortOrder, Modifier.align(Alignment.End).padding(end = 16.dp)) {
                Text(stringResource(state.sortOrder.label))
            }
            NoteList(state, onTogglePin, onDelete, Modifier.weight(1f))
        }
    }
}

private val SortOrder.label: Int
    @StringRes get() = when (this) {
        SortOrder.NEWEST -> R.string.sort_newest
        SortOrder.ALPHABETICAL -> R.string.sort_alphabetical
    }

@Composable
private fun NewNoteRow(onAdd: (String) -> Boolean) {
    var text by rememberSaveable { mutableStateOf("") }
    val description = stringResource(R.string.new_note)
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, top = 16.dp, end = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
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
private fun NoteList(
    state: NotesState,
    onTogglePin: (Note) -> Unit,
    onDelete: (Note) -> Unit,
    modifier: Modifier = Modifier,
) {
    val notes = state.notes
    val listState = rememberLazyListState()

    // With keys, the list stays on the note that was at the top when others come before it.
    // Someone who is at the top expects to stay there, for example to see the note just pinned.
    SideEffect {
        if (listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0) {
            listState.requestScrollToItem(0)
        }
    }

    // Shows a note just added: from the top of the list, unless too many notes come before.
    val newestId = notes.maxOfOrNull { it.id } ?: 0
    var lastSeenId by rememberSaveable { mutableLongStateOf(0) }
    LaunchedEffect(newestId) {
        if (newestId > lastSeenId) {
            val isFirstLoad = lastSeenId == 0L
            lastSeenId = newestId
            listState.scrollToItem(0)
            val index = notes.indexOfFirst { it.id == newestId }
            val layout = listState.layoutInfo
            val isVisible = layout.visibleItemsInfo.any {
                it.index == index && it.offset + it.size <= layout.viewportEndOffset
            }
            if (!isFirstLoad && !isVisible) listState.scrollToItem(index)
        }
    }

    // Shows the start of the list in the order just chosen.
    var lastSortOrder by rememberSaveable { mutableStateOf(state.sortOrder) }
    LaunchedEffect(state.sortOrder) {
        if (state.sortOrder != lastSortOrder) {
            lastSortOrder = state.sortOrder
            listState.scrollToItem(0)
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        state = listState,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(notes, key = { it.id }) { note ->
            NoteRow(note, onTogglePin = { onTogglePin(note) }, onDelete = { onDelete(note) })
        }
    }
}

@Composable
private fun NoteRow(note: Note, onTogglePin: () -> Unit, onDelete: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(start = 16.dp, top = 4.dp, end = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(note.text, Modifier.weight(1f).padding(vertical = 8.dp))
            NoteButton(
                icon = if (note.pinned) R.drawable.ic_pin_filled else R.drawable.ic_pin_outline,
                description = stringResource(if (note.pinned) R.string.unpin_note else R.string.pin_note, note.text),
                onClick = onTogglePin,
            )
            NoteButton(R.drawable.ic_delete, stringResource(R.string.delete_note, note.text), onDelete)
        }
    }
}

@Composable
private fun NoteButton(@DrawableRes icon: Int, description: String, onClick: () -> Unit) {
    IconButton(onClick, Modifier.semantics { contentDescription = description }) {
        Icon(painterResource(icon), contentDescription = null)
    }
}
