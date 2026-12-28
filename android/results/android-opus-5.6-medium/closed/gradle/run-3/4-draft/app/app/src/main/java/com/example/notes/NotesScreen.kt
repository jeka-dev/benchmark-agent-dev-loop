package com.example.notes

import androidx.annotation.DrawableRes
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
import androidx.compose.foundation.lazy.LazyListLayoutInfo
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
import androidx.compose.runtime.DisposableEffect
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

/** @param onAdd adds the text as a note, and returns whether it was accepted. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotesScreen(
    notes: List<Note>,
    sortOrder: SortOrder,
    onSwitchSortOrder: () -> Unit,
    onAdd: (String) -> Boolean,
    onSetPinned: (Note, Boolean) -> Unit,
    onDelete: (Note) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = { SortButton(sortOrder, onSwitchSortOrder) },
            )
        },
        // Includes the keyboard, so that it never hides the end of the list.
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            NewNote(onAdd, Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
            NoteList(notes, sortOrder, onSetPinned, onDelete, Modifier.weight(1f))
        }
    }
}

@Composable
private fun SortButton(sortOrder: SortOrder, onClick: () -> Unit) {
    val label = when (sortOrder) {
        SortOrder.NEWEST -> R.string.sort_newest
        SortOrder.ALPHABETICAL -> R.string.sort_alphabetical
    }
    TextButton(onClick = onClick) {
        Text(stringResource(label))
    }
}

@Composable
private fun NewNote(onAdd: (String) -> Boolean, modifier: Modifier = Modifier) {
    var text by rememberSaveable { mutableStateOf("") }
    val description = stringResource(R.string.new_note)
    Row(
        modifier = modifier.fillMaxWidth(),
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
    onSetPinned: (Note, Boolean) -> Unit,
    onDelete: (Note) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()

    // By default the list follows its first visible note when that note moves, which would hide a
    // note pinned above it, or jump to where it goes when it is unpinned: stay in place instead.
    DisposableEffect(notes) {
        listState.requestScrollToItem(
            listState.firstVisibleItemIndex,
            listState.firstVisibleItemScrollOffset,
        )
        onDispose {}
    }

    // Another order is read from its start.
    var sortOrderSeen by rememberSaveable { mutableStateOf(sortOrder) }
    LaunchedEffect(sortOrder) {
        if (sortOrder != sortOrderSeen) {
            sortOrderSeen = sortOrder
            listState.scrollToItem(0)
        }
    }

    // Show a note that was just added, along with the start of the list if both fit.
    val newestId = notes.maxOfOrNull { it.id } ?: 0
    var newestIdSeen by rememberSaveable { mutableLongStateOf(newestId) }
    LaunchedEffect(newestId) {
        if (newestId > newestIdSeen) {
            // Notes that fill an empty list are the stored ones, being loaded.
            val loading = newestIdSeen == 0L
            newestIdSeen = newestId
            if (loading) return@LaunchedEffect
            listState.scrollToItem(0)
            if (!listState.layoutInfo.showsWhole(newestId)) {
                listState.scrollToItem(notes.indexOfFirst { it.id == newestId })
            }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        state = listState,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(notes, key = { it.id }) { note ->
            NoteRow(
                note = note,
                onTogglePinned = { onSetPinned(note, !note.pinned) },
                onDelete = { onDelete(note) },
            )
        }
    }
}

private fun LazyListLayoutInfo.showsWhole(key: Any): Boolean = visibleItemsInfo.any {
    it.key == key && it.offset >= 0 && it.offset + it.size <= viewportEndOffset
}

@Composable
private fun NoteRow(note: Note, onTogglePinned: () -> Unit, onDelete: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(start = 16.dp, top = 4.dp, end = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(note.text, Modifier.weight(1f))
            NoteButton(
                icon = if (note.pinned) R.drawable.ic_pinned else R.drawable.ic_pin,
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
    IconButton(
        onClick = onClick,
        modifier = Modifier.semantics { contentDescription = description },
    ) {
        Icon(painterResource(icon), contentDescription = null)
    }
}
