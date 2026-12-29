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
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.example.notes.data.Note
import com.example.notes.data.SortOrder

/**
 * [state] is null while it is loaded.
 *
 * [onAdd] returns whether the text was accepted; the field is then emptied.
 */
@Composable
fun NotesScreen(
    state: NotesState?,
    onAdd: (String) -> Boolean,
    onSwitchSortOrder: () -> Unit,
    onSetPinned: (Note, Boolean) -> Unit,
    onDelete: (Note) -> Unit,
) {
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.safeDrawingPadding()) {
            NewNote(onAdd)
            if (state != null) {
                SortButton(state.sortOrder, onSwitchSortOrder)
                NoteList(state, onSetPinned, onDelete, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun NewNote(onAdd: (String) -> Boolean) {
    // With the cursor: after a restoration, the typing goes on from where it was.
    var field by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue())
    }
    val description = stringResource(R.string.new_note)

    Row(
        modifier = Modifier.padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = field,
            onValueChange = { field = it },
            modifier = Modifier
                .weight(1f)
                .semantics { contentDescription = description },
            maxLines = 4,
        )
        Button(onClick = { if (onAdd(field.text)) field = TextFieldValue() }) {
            Text(stringResource(R.string.add))
        }
    }
}

@Composable
private fun SortButton(order: SortOrder, onClick: () -> Unit) {
    val label = when (order) {
        SortOrder.NEWEST -> R.string.sort_newest
        SortOrder.ALPHABETICAL -> R.string.sort_alphabetical
    }
    TextButton(onClick, Modifier.padding(horizontal = 4.dp)) {
        Text(stringResource(label))
    }
}

@Composable
private fun NoteList(
    state: NotesState,
    onSetPinned: (Note, Boolean) -> Unit,
    onDelete: (Note) -> Unit,
    modifier: Modifier = Modifier,
) {
    val notes = state.notes
    val listState = rememberLazyListState()

    // By default the list follows its first visible note when the order changes: a note pinned or
    // added above it would be hidden. Keep the position in the list instead.
    SideEffect {
        listState.requestScrollToItem(
            listState.firstVisibleItemIndex,
            listState.firstVisibleItemScrollOffset,
        )
    }

    // Show each new note, from the top of the list unless it is too far below. The notes which are
    // there at the start are not new: the list then starts at the top.
    val newestId = notes.maxOfOrNull { it.id } ?: 0
    var lastSeenId by rememberSaveable { mutableLongStateOf(newestId) }
    LaunchedEffect(newestId) {
        if (newestId > lastSeenId) {
            lastSeenId = newestId
            listState.scrollToItem(0)
            if (!listState.isFullyVisible(newestId)) {
                listState.scrollToItem(notes.indexOfFirst { it.id == newestId })
            }
        }
    }

    // Go back to the top when the order is changed.
    var lastSortOrder by rememberSaveable { mutableStateOf(state.sortOrder) }
    LaunchedEffect(state.sortOrder) {
        if (state.sortOrder != lastSortOrder) {
            lastSortOrder = state.sortOrder
            listState.scrollToItem(0)
        }
    }

    LazyColumn(modifier.fillMaxWidth(), listState) {
        items(notes, key = { it.id }) { note ->
            NoteRow(
                note = note,
                onSetPinned = { pinned -> onSetPinned(note, pinned) },
                onDelete = { onDelete(note) },
            )
            HorizontalDivider()
        }
    }
}

private fun LazyListState.isFullyVisible(key: Any): Boolean {
    val item = layoutInfo.visibleItemsInfo.find { it.key == key } ?: return false
    return item.offset + item.size <= layoutInfo.viewportEndOffset
}

@Composable
private fun NoteRow(note: Note, onSetPinned: (Boolean) -> Unit, onDelete: () -> Unit) {
    val pinDescription =
        stringResource(if (note.pinned) R.string.unpin_note else R.string.pin_note, note.text)
    val deleteDescription = stringResource(R.string.delete_note, note.text)

    Row(
        modifier = Modifier.padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = note.text,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
        )
        IconButton(
            onClick = { onSetPinned(!note.pinned) },
            modifier = Modifier.semantics { contentDescription = pinDescription },
        ) {
            Icon(
                painterResource(if (note.pinned) R.drawable.ic_pin_filled else R.drawable.ic_pin),
                contentDescription = null,
                tint = if (note.pinned) MaterialTheme.colorScheme.primary else LocalContentColor.current,
            )
        }
        IconButton(
            onClick = onDelete,
            modifier = Modifier.semantics { contentDescription = deleteDescription },
        ) {
            Icon(painterResource(R.drawable.ic_delete), contentDescription = null)
        }
    }
}
