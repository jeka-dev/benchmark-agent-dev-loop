package com.example.notes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** Shows the notes once loaded, when [state] is not null.
 *
 * [onAdd] returns whether the text was accepted: the field is then emptied.
 */
@Composable
fun NotesScreen(
    state: NotesState?,
    onAdd: (String) -> Boolean,
    onSwitchSortOrder: () -> Unit,
    onTogglePin: (Note) -> Unit,
    onDelete: (Note) -> Unit,
) {
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.safeDrawingPadding().padding(horizontal = 16.dp)) {
            NewNote(onAdd)
            if (state != null) {
                TextButton(onSwitchSortOrder, Modifier.align(Alignment.End)) {
                    Text(stringResource(state.sortOrder.label))
                }
                NoteList(state, onTogglePin, onDelete, Modifier.weight(1f))
            }
        }
    }
}

private val SortOrder.label: Int
    get() = when (this) {
        SortOrder.NEWEST -> R.string.sort_newest
        SortOrder.ALPHABETICAL -> R.string.sort_alphabetical
    }

@Composable
private fun NewNote(onAdd: (String) -> Boolean) {
    var text by rememberSaveable { mutableStateOf("") }
    val description = stringResource(R.string.new_note)
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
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
private fun NoteList(
    state: NotesState,
    onTogglePin: (Note) -> Unit,
    onDelete: (Note) -> Unit,
    modifier: Modifier,
) {
    val notes = state.notes
    val listState = rememberLazyListState()

    // By default, the list follows its first visible note when the order changes: pinning or unpinning
    // would scroll it. Keep the position instead, or show the start when the user changes the sort order.
    val ids = notes.map { it.id }
    var shownIds by remember { mutableStateOf(ids) }
    var shownSortOrder by remember { mutableStateOf(state.sortOrder) }
    SideEffect {
        if (state.sortOrder != shownSortOrder) {
            listState.requestScrollToItem(0)
        } else if (ids != shownIds) {
            listState.requestScrollToItem(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
        }
        shownIds = ids
        shownSortOrder = state.sortOrder
    }

    // Show a note just added, which can be out of the screen: its place depends on the pins and on the sort order.
    var newestId by rememberSaveable { mutableLongStateOf(0) }
    val lastId = notes.maxOfOrNull { it.id } ?: 0
    LaunchedEffect(lastId) {
        if (lastId > newestId) {
            val isAddition = newestId != 0L
            newestId = lastId
            if (isAddition) {
                withFrameNanos {} // the new list is laid out
                if (!listState.isFullyVisible(lastId)) {
                    listState.scrollToItem(notes.indexOfFirst { it.id == lastId })
                }
            }
        }
    }

    LazyColumn(modifier.fillMaxWidth(), listState) {
        items(notes, key = { it.id }) { note ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(note.text, Modifier.weight(1f).padding(vertical = 12.dp))
                IconButton(onClick = { onTogglePin(note) }) {
                    Icon(
                        painterResource(if (note.pinned) R.drawable.ic_pin_filled else R.drawable.ic_pin_outline),
                        contentDescription = stringResource(
                            if (note.pinned) R.string.unpin_note else R.string.pin_note,
                            note.text,
                        ),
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

private fun LazyListState.isFullyVisible(key: Any): Boolean {
    val item = layoutInfo.visibleItemsInfo.find { it.key == key } ?: return false
    return item.offset >= layoutInfo.viewportStartOffset && item.offset + item.size <= layoutInfo.viewportEndOffset
}
