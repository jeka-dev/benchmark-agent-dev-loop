package com.example.notes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/**
 * The single screen of the application.
 *
 * @param state what to show, or null while it is loading
 * @param onAdd adds a note, and returns whether the text was accepted
 */
@Composable
fun NotesScreen(
    state: NotesState?,
    onAdd: (String) -> Boolean,
    onSwitchSortOrder: () -> Unit,
    onTogglePin: (Note) -> Unit,
    onDelete: (Note) -> Unit,
) {
    Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            NewNote(onAdd)
            if (state == null) return@Column
            SortButton(state.sortOrder, onSwitchSortOrder, Modifier.align(Alignment.End))
            if (state.notes.isEmpty()) {
                Box(Modifier.fillMaxSize(), Alignment.Center) {
                    Text(stringResource(R.string.no_notes))
                }
            } else {
                NoteList(state.notes, state.sortOrder, onTogglePin, onDelete)
            }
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
            placeholder = { Text(stringResource(R.string.new_note_hint)) },
            maxLines = 4,
        )
        Button(onClick = { if (onAdd(text)) text = "" }) {
            Text(stringResource(R.string.add))
        }
    }
}

@Composable
private fun SortButton(order: SortOrder, onClick: () -> Unit, modifier: Modifier) {
    TextButton(onClick, modifier.padding(end = 8.dp)) {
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
private fun NoteList(
    notes: List<Note>,
    sortOrder: SortOrder,
    onTogglePin: (Note) -> Unit,
    onDelete: (Note) -> Unit,
) {
    val listState = rememberLazyListState()

    // By default the list follows its first visible item when it moves. When a note is pinned or
    // unpinned, stay at the same place instead: at the top, a note just pinned is then visible.
    // When the order changes, show the list from its start.
    val pinnedIds = notes.filter { it.pinned }.map { it.id }
    val shownPinnedIds = remember { mutableStateOf(pinnedIds) }
    val shownOrder = remember { mutableStateOf(sortOrder) }
    SideEffect {
        if (sortOrder != shownOrder.value) {
            listState.requestScrollToItem(0)
        } else if (pinnedIds != shownPinnedIds.value) {
            listState.requestScrollToItem(
                listState.firstVisibleItemIndex,
                listState.firstVisibleItemScrollOffset,
            )
        }
        shownOrder.value = sortOrder
        shownPinnedIds.value = pinnedIds
    }

    // Reveal a note just added: from the top of the list if possible, else where it is.
    val newestId = notes.maxOf { it.id }
    var lastNewestId by rememberSaveable { mutableLongStateOf(newestId) }
    LaunchedEffect(newestId) {
        if (newestId > lastNewestId) {
            listState.scrollToItem(0)
            val layout = listState.layoutInfo
            val visible = layout.visibleItemsInfo.any {
                it.key == newestId && it.offset + it.size <= layout.viewportEndOffset
            }
            if (!visible) listState.scrollToItem(notes.indexOfFirst { it.id == newestId })
        }
        lastNewestId = newestId
    }

    LazyColumn(Modifier.fillMaxSize(), listState) {
        items(notes, key = { it.id }) { note ->
            NoteRow(note, onTogglePin = { onTogglePin(note) }, onDelete = { onDelete(note) })
            HorizontalDivider()
        }
    }
}

@Composable
private fun NoteRow(note: Note, onTogglePin: () -> Unit, onDelete: () -> Unit) {
    val pinDescription =
        stringResource(if (note.pinned) R.string.unpin_note else R.string.pin_note, note.text)
    val deleteDescription = stringResource(R.string.delete_note, note.text)
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(note.text, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        IconButton(onTogglePin, Modifier.semantics { contentDescription = pinDescription }) {
            Icon(
                painterResource(if (note.pinned) R.drawable.ic_pinned else R.drawable.ic_pin),
                contentDescription = null,
                tint = if (note.pinned) MaterialTheme.colorScheme.primary else LocalContentColor.current,
            )
        }
        IconButton(onDelete, Modifier.semantics { contentDescription = deleteDescription }) {
            Icon(painterResource(R.drawable.ic_delete), contentDescription = null)
        }
    }
}
