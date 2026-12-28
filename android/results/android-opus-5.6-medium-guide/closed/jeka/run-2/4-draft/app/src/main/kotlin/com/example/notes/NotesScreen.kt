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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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

/**
 * [state] is null while loading.
 * [onAdd] returns true when the text was accepted, and the field can be emptied.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotesScreen(
    state: NotesState?,
    onToggleSortOrder: () -> Unit,
    onAdd: (String) -> Boolean,
    onTogglePin: (Note) -> Unit,
    onDelete: (Note) -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = { if (state != null) SortButton(state.sortOrder, onToggleSortOrder) },
            )
        },
        contentWindowInsets = WindowInsets.safeDrawing, // includes the keyboard
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            NewNote(onAdd)
            if (state != null) NoteList(state.notes, state.sortOrder, onTogglePin, onDelete)
        }
    }
}

@Composable
private fun SortButton(sortOrder: SortOrder, onToggle: () -> Unit) {
    val label = when (sortOrder) {
        SortOrder.NEWEST -> R.string.sort_newest
        SortOrder.ALPHABETICAL -> R.string.sort_alphabetical
    }
    TextButton(onToggle) { Text(stringResource(label)) }
}

@Composable
private fun NewNote(onAdd: (String) -> Boolean) {
    var text by rememberSaveable { mutableStateOf("") }
    val description = stringResource(R.string.new_note)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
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
private fun NoteList(
    notes: List<Note>,
    sortOrder: SortOrder,
    onTogglePin: (Note) -> Unit,
    onDelete: (Note) -> Unit,
) {
    val listState = rememberLazyListState()

    // The list keeps its position when an item is inserted above: show the note just added,
    // wherever its place is.
    val newestId = notes.maxOfOrNull { it.id } ?: 0
    var newestShownId by rememberSaveable { mutableLongStateOf(newestId) }
    LaunchedEffect(newestId) {
        if (newestId > newestShownId) {
            newestShownId = newestId
            listState.scrollToItem(0)
            if (!listState.isFullyVisible(newestId)) {
                listState.scrollToItem(notes.indexOfFirst { it.id == newestId })
            }
        }
    }

    // For the same reason, go back to the top when the order changes.
    var shownOrder by rememberSaveable { mutableStateOf(sortOrder) }
    LaunchedEffect(sortOrder) {
        if (sortOrder != shownOrder) {
            shownOrder = sortOrder
            listState.scrollToItem(0)
        }
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(notes, key = { it.id }) { note ->
            NoteItem(note, { onTogglePin(note) }, { onDelete(note) }, Modifier.animateItem())
        }
    }
}

private fun LazyListState.isFullyVisible(key: Any): Boolean {
    val item = layoutInfo.visibleItemsInfo.find { it.key == key } ?: return false
    return item.offset + item.size <= layoutInfo.viewportEndOffset
}

@Composable
private fun NoteItem(
    note: Note,
    onTogglePin: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pinDescription = stringResource(if (note.pinned) R.string.unpin_note else R.string.pin_note, note.text)
    val deleteDescription = stringResource(R.string.delete_note, note.text)
    Card(modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(start = 16.dp, top = 4.dp, end = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(note.text, Modifier.weight(1f).padding(vertical = 8.dp))
            IconButton(onTogglePin, Modifier.semantics { contentDescription = pinDescription }) {
                Icon(
                    painterResource(if (note.pinned) R.drawable.ic_pin_filled else R.drawable.ic_pin_outline),
                    contentDescription = null,
                )
            }
            IconButton(onDelete, Modifier.semantics { contentDescription = deleteDescription }) {
                Icon(painterResource(R.drawable.ic_delete), contentDescription = null)
            }
        }
    }
}
