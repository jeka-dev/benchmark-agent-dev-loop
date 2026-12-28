package com.example.notes

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp

/**
 * @param state null while it is being read: the notes and their order are not shown yet
 * @param onAdd adds the text as a note, and returns whether it was accepted
 */
@Composable
fun NotesScreen(
    state: NotesState?,
    onAdd: (String) -> Boolean,
    onToggleSortOrder: () -> Unit,
    onTogglePinned: (Note) -> Unit,
    onDelete: (Note) -> Unit,
) {
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.safeDrawingPadding()) {
            NewNoteRow(onAdd)
            if (state != null) {
                SortButton(state.sortOrder, onToggleSortOrder, Modifier.align(Alignment.End))
                NoteList(state, onTogglePinned, onDelete)
            }
        }
    }
}

@Composable
private fun NewNoteRow(onAdd: (String) -> Boolean) {
    var text by rememberSaveable { mutableStateOf("") }
    val description = stringResource(R.string.new_note)
    Row(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.weight(1f).semantics { contentDescription = description },
            // The hint is only visual: otherwise it would be read as the content of the field.
            placeholder = {
                Text(stringResource(R.string.new_note_hint), Modifier.clearAndSetSemantics {})
            },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            maxLines = 4,
        )
        Button(onClick = { if (onAdd(text)) text = "" }) {
            Text(stringResource(R.string.add))
        }
    }
}

@Composable
private fun SortButton(sortOrder: SortOrder, onClick: () -> Unit, modifier: Modifier) {
    val label = when (sortOrder) {
        SortOrder.NEWEST -> R.string.sort_newest
        SortOrder.A_TO_Z -> R.string.sort_a_to_z
    }
    TextButton(onClick, modifier.padding(horizontal = 16.dp)) {
        Text(stringResource(label))
    }
}

@Composable
private fun NoteList(
    state: NotesState,
    onTogglePinned: (Note) -> Unit,
    onDelete: (Note) -> Unit,
) {
    val (notes, sortOrder) = state
    val listState = rememberLazyListState()

    // With keys, the list stays on the item it was showing, wherever it moves. A list that is at its
    // top must rather stay there: otherwise, a note that gets pinned would leave the screen. Another
    // order is shown from its top.
    var shownOrder by remember { mutableStateOf(sortOrder) }
    DisposableEffect(state) {
        val atTop = listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
        if (atTop || sortOrder != shownOrder) listState.requestScrollToItem(0)
        shownOrder = sortOrder
        onDispose {}
    }

    // Shows a new note, which may be anywhere in the list. The id is saved, so that a rotation is
    // not taken for a new note.
    val newestId = notes.maxOfOrNull { it.id } ?: 0
    var newestSeenId by rememberSaveable { mutableLongStateOf(0L) }
    LaunchedEffect(newestId) {
        if (newestId > newestSeenId) {
            if (newestSeenId != 0L) listState.showItem(notes.indexOfFirst { it.id == newestId })
            newestSeenId = newestId
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(notes, key = { it.id }) { note ->
            NoteItem(
                note = note,
                onTogglePinned = { onTogglePinned(note) },
                onDelete = { onDelete(note) },
            )
        }
    }
}

/** Shows the top of the list when the item is entirely visible from there, else the item first. */
private suspend fun LazyListState.showItem(index: Int) {
    scrollToItem(0)
    val item = layoutInfo.visibleItemsInfo.find { it.index == index }
    if (item == null || item.offset + item.size > layoutInfo.viewportEndOffset) scrollToItem(index)
}

@Composable
private fun NoteItem(note: Note, onTogglePinned: () -> Unit, onDelete: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(start = 16.dp, top = 4.dp, end = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(note.text, Modifier.weight(1f).padding(vertical = 8.dp))
            NoteButton(
                icon = if (note.pinned) R.drawable.ic_pin_filled else R.drawable.ic_pin_outlined,
                description = stringResource(
                    if (note.pinned) R.string.unpin_note else R.string.pin_note,
                    note.text,
                ),
                onClick = onTogglePinned,
            )
            NoteButton(
                icon = R.drawable.ic_delete,
                description = stringResource(R.string.delete_note, note.text),
                onClick = onDelete,
            )
        }
    }
}

@Composable
private fun NoteButton(@DrawableRes icon: Int, description: String, onClick: () -> Unit) {
    IconButton(onClick, Modifier.semantics { contentDescription = description }) {
        Icon(painterResource(icon), contentDescription = null)
    }
}
