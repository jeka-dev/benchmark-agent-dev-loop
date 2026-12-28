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
import com.example.notes.data.Note
import com.example.notes.data.SortOrder

/**
 * @param state what to show, or null while it is loading
 * @param onAdd returns whether the text was added, in which case the field is emptied
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotesScreen(
    state: NotesState?,
    onAdd: (String) -> Boolean,
    onTogglePin: (Note) -> Unit,
    onDelete: (Note) -> Unit,
    onSwitchSortOrder: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = { if (state != null) SortButton(state.sortOrder, onSwitchSortOrder) },
            )
        },
        // safeDrawing includes the keyboard, so it does not cover the list.
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            NewNote(onAdd)
            when {
                state == null -> Unit
                state.notes.isEmpty() -> Text(
                    text = stringResource(R.string.no_notes),
                    modifier = Modifier.align(Alignment.CenterHorizontally).padding(32.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                else -> NoteList(state, onTogglePin, onDelete)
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
private fun NewNote(onAdd: (String) -> Boolean) {
    var text by rememberSaveable { mutableStateOf("") }
    val description = stringResource(R.string.new_note)
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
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
    state: NotesState,
    onTogglePin: (Note) -> Unit,
    onDelete: (Note) -> Unit,
) {
    val (notes, sortOrder) = state
    val listState = rememberLazyListState()

    // By default the list follows its first visible note when the order changes. Pinning moves
    // notes, so stay at the same position instead of jumping along with one of them.
    val pinnedIds = notes.filter { it.pinned }.map { it.id }
    DisposableEffect(pinnedIds) {
        listState.requestScrollToItem(
            listState.firstVisibleItemIndex,
            listState.firstVisibleItemScrollOffset,
        )
        onDispose {}
    }

    // The other order starts from its top.
    var lastSortOrder by rememberSaveable { mutableStateOf(sortOrder) }
    DisposableEffect(sortOrder) {
        if (sortOrder != lastSortOrder) listState.requestScrollToItem(0)
        lastSortOrder = sortOrder
        onDispose {}
    }

    // Show a note just added, when it is out of sight.
    val newestId = notes.maxOf { it.id }
    var lastNewestId by rememberSaveable { mutableStateOf(newestId) }
    LaunchedEffect(newestId) {
        if (newestId > lastNewestId) {
            withFrameNanos {} // the list is laid out with the new note
            val layout = listState.layoutInfo
            val isVisible = layout.visibleItemsInfo.any {
                it.key == newestId && it.offset >= 0 && it.offset + it.size <= layout.viewportEndOffset
            }
            if (!isVisible) listState.animateScrollToItem(notes.indexOfFirst { it.id == newestId })
        }
        lastNewestId = newestId
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(notes, key = { it.id }) { note ->
            NoteItem(
                note = note,
                onTogglePin = { onTogglePin(note) },
                onDelete = { onDelete(note) },
                modifier = Modifier.animateItem(),
            )
        }
    }
}

@Composable
private fun NoteItem(
    note: Note,
    onTogglePin: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(start = 16.dp, top = 4.dp, end = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(note.text, Modifier.weight(1f).padding(vertical = 8.dp))
            NoteButton(
                icon = if (note.pinned) R.drawable.ic_pinned else R.drawable.ic_pin,
                description = stringResource(
                    if (note.pinned) R.string.unpin_note else R.string.pin_note,
                    note.text,
                ),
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
    IconButton(
        onClick = onClick,
        modifier = Modifier.semantics { contentDescription = description },
    ) {
        Icon(painterResource(icon), contentDescription = null)
    }
}
