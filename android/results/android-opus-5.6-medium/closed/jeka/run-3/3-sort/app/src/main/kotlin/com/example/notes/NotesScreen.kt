package com.example.notes

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import com.example.notes.data.Note
import com.example.notes.data.SortOrder

/**
 * @param state the notes and their order, or `null` while they are loading.
 * @param onAdd adds the text as a note, and returns whether it was accepted.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotesScreen(
    state: NotesUiState?,
    onAdd: (String) -> Boolean,
    onTogglePin: (Note) -> Unit,
    onSwitchSortOrder: () -> Unit,
    onDelete: (Note) -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = { if (state != null) SortButton(state.sortOrder, onSwitchSortOrder) },
            )
        },
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { insets ->
        Column(
            modifier = Modifier.fillMaxSize().padding(insets).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            NewNoteRow(onAdd)
            when {
                state == null -> Unit
                state.notes.isEmpty() -> Text(
                    text = stringResource(R.string.no_notes),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                else -> NoteList(state.notes, state.sortOrder, onTogglePin, onDelete)
            }
        }
    }
}

@Composable
private fun SortButton(sortOrder: SortOrder, onClick: () -> Unit) {
    val label = when (sortOrder) {
        SortOrder.NEWEST -> R.string.sort_newest
        SortOrder.ALPHABETICAL -> R.string.sort_alphabetical
    }
    TextButton(onClick = onClick) { Text(stringResource(label)) }
}

@Composable
private fun NewNoteRow(onAdd: (String) -> Boolean) {
    var text by rememberSaveable { mutableStateOf("") }
    val description = stringResource(R.string.new_note)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            placeholder = { Text(stringResource(R.string.new_note_placeholder)) },
            maxLines = 4,
            modifier = Modifier.weight(1f).semantics { contentDescription = description },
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
    val newestId = notes.maxOf { it.id }
    var lastNewestId by rememberSaveable { mutableStateOf(newestId) }

    var lastSortOrder by remember { mutableStateOf(sortOrder) }

    // By default the list follows its first visible note when it moves. Instead, keep the position when a note is
    // (un)pinned, and go back to the top when the order changes.
    val pinnedIds = notes.filter { it.pinned }.map { it.id }
    DisposableEffect(pinnedIds, sortOrder) {
        if (sortOrder == lastSortOrder) {
            listState.requestScrollToItem(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
        } else {
            listState.requestScrollToItem(0)
            lastSortOrder = sortOrder
        }
        onDispose { }
    }

    // Reveal a new note: from the top of the list if possible, else where the order puts it.
    LaunchedEffect(newestId) {
        if (newestId > lastNewestId) {
            listState.scrollToItem(0)
            val layout = listState.layoutInfo
            val fullyVisible = layout.visibleItemsInfo.any {
                it.key == newestId && it.offset + it.size <= layout.viewportEndOffset
            }
            if (!fullyVisible) listState.scrollToItem(notes.indexOfFirst { it.id == newestId })
        }
        lastNewestId = newestId
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(notes, key = { it.id }) { note ->
            NoteCard(note, onTogglePin = { onTogglePin(note) }, onDelete = { onDelete(note) })
        }
    }
}

@Composable
private fun NoteCard(note: Note, onTogglePin: () -> Unit, onDelete: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(start = 16.dp, top = 4.dp, end = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = note.text, modifier = Modifier.weight(1f))
            NoteButton(
                icon = if (note.pinned) R.drawable.ic_pin_filled else R.drawable.ic_pin_outlined,
                description = stringResource(if (note.pinned) R.string.unpin_note else R.string.pin_note, note.text),
                onClick = onTogglePin,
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
    IconButton(onClick = onClick, modifier = Modifier.semantics { contentDescription = description }) {
        Icon(painterResource(icon), contentDescription = null)
    }
}
