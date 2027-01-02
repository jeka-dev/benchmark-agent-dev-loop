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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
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

/** @param sortedNotes the notes to show, or null when they are not loaded yet. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotesScreen(
    sortedNotes: SortedNotes?,
    onAdd: (String) -> Unit,
    onSwitchSortOrder: () -> Unit,
    onTogglePin: (Note) -> Unit,
    onDelete: (Note) -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = { if (sortedNotes != null) SortButton(sortedNotes.order, onSwitchSortOrder) },
            )
        },
        // Includes the keyboard, so that it does not hide the end of the list
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            NewNote(onAdd)
            if (sortedNotes != null) NoteList(sortedNotes, onTogglePin, onDelete)
        }
    }
}

@Composable
private fun SortButton(order: SortOrder, onClick: () -> Unit) {
    TextButton(onClick) {
        Text(
            stringResource(
                when (order) {
                    SortOrder.NEWEST -> R.string.sort_newest
                    SortOrder.ALPHABETICAL -> R.string.sort_alphabetical
                },
            ),
        )
    }
}

@Composable
private fun NewNote(onAdd: (String) -> Unit) {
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
private fun NoteList(sortedNotes: SortedNotes, onTogglePin: (Note) -> Unit, onDelete: (Note) -> Unit) {
    val (order, notes) = sortedNotes
    val listState = rememberLazyListState()

    // By default, the list follows its first visible note when this one moves, as when it is unpinned.
    // Stay at the same position instead.
    SideEffect {
        if (!listState.isScrollInProgress) {
            listState.requestScrollToItem(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
        }
    }

    // Another order is another list: show its start
    var lastOrder by rememberSaveable { mutableStateOf(order) }
    LaunchedEffect(order) {
        val changed = order != lastOrder
        lastOrder = order
        if (changed) listState.scrollToItem(0)
    }

    // Show a note just added, with the pinned ones above it if there is enough room
    val newestId = notes.maxOfOrNull { it.id } ?: 0
    var lastNewestId by rememberSaveable { mutableStateOf(newestId) }
    LaunchedEffect(newestId) {
        val added = newestId > lastNewestId
        lastNewestId = newestId
        if (added) {
            listState.scrollToItem(0)
            val layout = listState.layoutInfo
            val visible = layout.visibleItemsInfo.any {
                it.key == newestId && it.offset + it.size <= layout.viewportEndOffset
            }
            if (!visible) listState.animateScrollToItem(notes.indexOfFirst { it.id == newestId })
        }
    }

    LazyColumn(Modifier.fillMaxSize(), state = listState) {
        items(notes, key = { it.id }) { note ->
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(note.text, Modifier.weight(1f).padding(vertical = 12.dp))
                IconButton(onClick = { onTogglePin(note) }) {
                    Icon(
                        painterResource(if (note.pinned) R.drawable.ic_pin_filled else R.drawable.ic_pin),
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
            HorizontalDivider()
        }
    }
}
