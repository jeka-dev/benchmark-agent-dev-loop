package com.example.notes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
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
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp

@Composable
fun NotesScreen(
    sortedNotes: SortedNotes,
    onAdd: (String) -> Unit,
    onSwitchSortOrder: () -> Unit,
    onSetPinned: (Note, Boolean) -> Unit,
    onDelete: (Note) -> Unit,
) {
    Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { insets ->
        Column(Modifier.fillMaxSize().padding(insets)) {
            NewNote(onAdd)
            SortButton(sortedNotes.order, onSwitchSortOrder, Modifier.align(Alignment.End).padding(horizontal = 16.dp))
            NoteList(sortedNotes, onSetPinned, onDelete, Modifier.weight(1f))
        }
    }
}

@Composable
private fun NewNote(onAdd: (String) -> Unit) {
    // With the position of the cursor, so that typing continues at the same place once the screen is restored
    var draft by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) }
    val description = stringResource(R.string.new_note)
    Row(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = draft,
            onValueChange = { draft = it },
            modifier = Modifier.weight(1f).semantics { contentDescription = description },
            placeholder = { Text(stringResource(R.string.new_note_placeholder)) },
            maxLines = 4,
        )
        Button(
            onClick = {
                if (draft.text.isNotBlank()) {
                    onAdd(draft.text)
                    draft = TextFieldValue()
                }
            },
        ) {
            Text(stringResource(R.string.add))
        }
    }
}

@Composable
private fun SortButton(order: SortOrder, onClick: () -> Unit, modifier: Modifier = Modifier) {
    TextButton(onClick, modifier) {
        Text(
            stringResource(
                when (order) {
                    SortOrder.NEWEST -> R.string.sort_newest
                    SortOrder.A_Z -> R.string.sort_a_z
                },
            ),
        )
    }
}

@Composable
private fun NoteList(
    sortedNotes: SortedNotes,
    onSetPinned: (Note, Boolean) -> Unit,
    onDelete: (Note) -> Unit,
    modifier: Modifier = Modifier,
) {
    val notes = sortedNotes.notes
    val listState = rememberLazyListState()

    // The list keeps its position on the item it shows first. At the top, stay there instead: otherwise, a note that
    // is pinned or added would go above the visible part. Another order is shown from its top.
    var shown by remember { mutableStateOf(sortedNotes) }
    SideEffect {
        if (sortedNotes != shown) {
            val orderChanged = sortedNotes.order != shown.order
            shown = sortedNotes
            if (orderChanged) {
                listState.requestScrollToItem(0)
            } else if (listState.firstVisibleItemIndex == 0) {
                listState.requestScrollToItem(0, listState.firstVisibleItemScrollOffset)
            }
        }
    }

    // Shows an added note: from the top of the list if possible, or else at its position.
    val newestId = notes.maxOfOrNull { it.id } ?: 0
    var lastNewestId by rememberSaveable { mutableLongStateOf(Long.MAX_VALUE) }
    LaunchedEffect(newestId) {
        if (newestId > lastNewestId) {
            listState.scrollToItem(0)
            if (!listState.showsEntirely(newestId)) {
                listState.scrollToItem(notes.indexOfFirst { it.id == newestId })
            }
        }
        if (newestId != 0L) {
            lastNewestId = newestId
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        state = listState,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(notes, key = { it.id }) { note ->
            NoteItem(
                note = note,
                onTogglePinned = { onSetPinned(note, !note.pinned) },
                onDelete = { onDelete(note) },
            )
        }
    }
}

private fun LazyListState.showsEntirely(key: Any): Boolean =
    layoutInfo.visibleItemsInfo.any { it.key == key && it.offset + it.size <= layoutInfo.viewportEndOffset }

@Composable
private fun NoteItem(note: Note, onTogglePinned: () -> Unit, onDelete: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(note.text, Modifier.weight(1f).padding(16.dp))
            IconButton(onClick = onTogglePinned) {
                Icon(
                    painter = painterResource(if (note.pinned) R.drawable.ic_pinned else R.drawable.ic_pin),
                    contentDescription =
                        stringResource(if (note.pinned) R.string.unpin_note else R.string.pin_note, note.text),
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    painter = painterResource(R.drawable.ic_delete),
                    contentDescription = stringResource(R.string.delete_note, note.text),
                )
            }
        }
    }
}
