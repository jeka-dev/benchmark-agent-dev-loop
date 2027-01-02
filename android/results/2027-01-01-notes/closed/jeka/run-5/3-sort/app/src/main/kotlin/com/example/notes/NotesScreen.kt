package com.example.notes

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun NotesApp(viewModel: NotesViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    MaterialTheme(if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
        NotesScreen(
            state,
            onAdd = viewModel::add,
            onSwitchSortOrder = viewModel::switchSortOrder,
            onSetPinned = viewModel::setPinned,
            onDelete = viewModel::delete,
        )
    }
}

/**
 * [state] is null while loading. [onAdd] returns true when the text has been accepted, which empties the field.
 */
@Composable
fun NotesScreen(
    state: NotesUiState?,
    onAdd: (String) -> Boolean,
    onSwitchSortOrder: () -> Unit,
    onSetPinned: (Note, Boolean) -> Unit,
    onDelete: (Note) -> Unit,
) {
    // safeDrawing includes the keyboard
    Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .padding(horizontal = 16.dp),
        ) {
            NewNote(onAdd)
            if (state != null) {
                SortButton(state.sortOrder, onSwitchSortOrder, Modifier.align(Alignment.End))
                NoteList(state.notes, state.sortOrder, onSetPinned, onDelete)
            }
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
private fun SortButton(sortOrder: SortOrder, onClick: () -> Unit, modifier: Modifier = Modifier) {
    TextButton(onClick, modifier) {
        Text(
            stringResource(
                when (sortOrder) {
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
    onSetPinned: (Note, Boolean) -> Unit,
    onDelete: (Note) -> Unit,
) {
    val listState = rememberLazyListState()

    // By default, the list keeps its position on the item that was the first visible one. At the top, stay
    // at the top instead: a note that has just been pinned would be hidden above.
    // When the order changes, go back to the top.
    var displayedOrder by rememberSaveable { mutableStateOf(sortOrder) }
    SideEffect {
        if (sortOrder != displayedOrder) {
            displayedOrder = sortOrder
            listState.requestScrollToItem(0)
        } else if (listState.firstVisibleItemIndex == 0) {
            listState.requestScrollToItem(0, listState.firstVisibleItemScrollOffset)
        }
    }

    // Shows a note that has just been added, wherever the order puts it.
    val newestId = notes.maxOfOrNull { it.id } ?: 0
    var lastSeenId by rememberSaveable { mutableLongStateOf(newestId) }
    LaunchedEffect(newestId) {
        if (newestId <= lastSeenId) return@LaunchedEffect
        lastSeenId = newestId
        withFrameNanos { } // the new note is laid out from the next frame
        if (!listState.isFullyVisible(newestId)) {
            listState.scrollToItem(notes.indexOfFirst { it.id == newestId })
        }
    }

    LazyColumn(Modifier.fillMaxSize(), state = listState) {
        items(notes, key = { it.id }) { note ->
            Row(
                Modifier.fillMaxWidth().padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(note.text, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                IconButton(onClick = { onSetPinned(note, !note.pinned) }) {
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

private fun LazyListState.isFullyVisible(key: Any): Boolean = layoutInfo.visibleItemsInfo.any {
    it.key == key &&
        it.offset >= layoutInfo.viewportStartOffset &&
        it.offset + it.size <= layoutInfo.viewportEndOffset
}
