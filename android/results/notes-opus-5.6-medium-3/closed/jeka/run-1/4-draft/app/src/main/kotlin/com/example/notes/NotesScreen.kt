package com.example.notes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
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
import androidx.compose.runtime.DisposableEffect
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

/** [onAdd] returns whether the text has been accepted: the field is then emptied. */
@Composable
fun NotesScreen(
    state: NotesState,
    onAdd: (String) -> Boolean,
    onSwitchSortOrder: () -> Unit,
    onTogglePin: (Note) -> Unit,
    onDelete: (Note) -> Unit,
) {
    Scaffold { insets ->
        Column(
            Modifier.fillMaxSize().padding(insets).consumeWindowInsets(insets).imePadding(),
        ) {
            NewNote(onAdd)
            SortButton(state.sortOrder, onSwitchSortOrder, Modifier.align(Alignment.End).padding(horizontal = 16.dp))
            NoteList(state, onTogglePin, onDelete)
        }
    }
}

@Composable
private fun NewNote(onAdd: (String) -> Boolean) {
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
            maxLines = 4,
        )
        Button(onClick = { if (onAdd(text)) text = "" }) {
            Text(stringResource(R.string.add))
        }
    }
}

@Composable
private fun SortButton(order: SortOrder, onClick: () -> Unit, modifier: Modifier) {
    val label = when (order) {
        SortOrder.NEWEST -> R.string.sort_newest
        SortOrder.ALPHABETICAL -> R.string.sort_alphabetical
    }
    TextButton(onClick, modifier) { Text(stringResource(label)) }
}

@Composable
private fun NoteList(state: NotesState, onTogglePin: (Note) -> Unit, onDelete: (Note) -> Unit) {
    val (notes, sortOrder) = state
    val listState = rememberLazyListState()

    // By default the list follows the first note on screen when it moves, which would hide a note pinned above it,
    // or scroll away with a note that is unpinned. Stay at the same position instead.
    DisposableEffect(notes) {
        listState.requestScrollToItem(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
        onDispose {}
    }

    // Show a note that has just been added: from the top of the list if possible, else at its place.
    val newestId = notes.maxOfOrNull { it.id } ?: 0
    var lastNewestId by remember { mutableStateOf(newestId) }
    LaunchedEffect(newestId) {
        val added = lastNewestId != 0L && newestId > lastNewestId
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

    // Another order is another list: show it from its beginning.
    var lastSortOrder by remember { mutableStateOf(sortOrder) }
    LaunchedEffect(sortOrder) {
        if (sortOrder != lastSortOrder) listState.scrollToItem(0)
        lastSortOrder = sortOrder
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(notes, key = { it.id }) { note -> NoteItem(note, onTogglePin, onDelete) }
    }
}

@Composable
private fun NoteItem(note: Note, onTogglePin: (Note) -> Unit, onDelete: (Note) -> Unit) {
    val pinDescription = stringResource(if (note.pinned) R.string.unpin_note else R.string.pin_note, note.text)
    val deleteDescription = stringResource(R.string.delete_note, note.text)
    Card(Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(start = 16.dp, top = 4.dp, end = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(note.text, Modifier.weight(1f))
            IconButton(
                onClick = { onTogglePin(note) },
                modifier = Modifier.semantics { contentDescription = pinDescription },
            ) {
                Icon(
                    painterResource(if (note.pinned) R.drawable.ic_pinned else R.drawable.ic_pin),
                    contentDescription = null,
                )
            }
            IconButton(
                onClick = { onDelete(note) },
                modifier = Modifier.semantics { contentDescription = deleteDescription },
            ) {
                Icon(painterResource(R.drawable.ic_delete), contentDescription = null)
            }
        }
    }
}
