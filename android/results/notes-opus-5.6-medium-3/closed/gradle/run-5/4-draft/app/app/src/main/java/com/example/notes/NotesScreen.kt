package com.example.notes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.first

@Composable
fun NotesScreen(viewModel: NotesViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    NotesScreen(
        uiState = uiState,
        onAdd = viewModel::add,
        onDelete = viewModel::delete,
        onTogglePinned = viewModel::togglePinned,
        onSwitchSortOrder = viewModel::switchSortOrder,
    )
}

/**
 * @param uiState what to show, or null while it is loading
 * @param onAdd returns whether the text was accepted, in which case the field is emptied
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotesScreen(
    uiState: NotesUiState?,
    onAdd: (String) -> Boolean,
    onDelete: (Note) -> Unit,
    onTogglePinned: (Note) -> Unit,
    onSwitchSortOrder: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = {
                    if (uiState != null) SortButton(uiState.sortOrder, onSwitchSortOrder)
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .imePadding(),
        ) {
            NewNoteRow(onAdd)
            when {
                uiState == null -> Unit
                uiState.notes.isEmpty() -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                    Text(
                        stringResource(R.string.no_notes),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                // With another order, start again from the top of the list.
                else -> key(uiState.sortOrder) {
                    NoteList(uiState.notes, onDelete, onTogglePinned)
                }
            }
        }
    }
}

@Composable
private fun SortButton(sortOrder: SortOrder, onClick: () -> Unit) {
    val label = when (sortOrder) {
        SortOrder.NEWEST -> R.string.sort_newest
        SortOrder.A_TO_Z -> R.string.sort_a_to_z
    }
    TextButton(onClick) { Text(stringResource(label)) }
}

@Composable
private fun NewNoteRow(onAdd: (String) -> Boolean) {
    var draft by rememberSaveable { mutableStateOf("") }
    val description = stringResource(R.string.new_note)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = draft,
            onValueChange = { draft = it },
            modifier = Modifier
                .weight(1f)
                .semantics { contentDescription = description },
            placeholder = { Text(stringResource(R.string.new_note_hint)) },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            maxLines = 4,
        )
        Button(onClick = { if (onAdd(draft)) draft = "" }) {
            Text(stringResource(R.string.add))
        }
    }
}

@Composable
private fun NoteList(
    notes: List<Note>,
    onDelete: (Note) -> Unit,
    onTogglePinned: (Note) -> Unit,
) {
    val listState = rememberLazyListState()

    // The list keeps its position by key, which would leave a note that comes first (just added or
    // pinned) hidden above the top. When the list is at the top, make it stay there.
    SideEffect {
        if (listState.firstVisibleItemIndex == 0) {
            listState.requestScrollToItem(0, listState.firstVisibleItemScrollOffset)
        }
    }

    // Show a note that was just added: from the top of the list, unless too many notes precede it.
    val newestId = notes.maxOf { it.id }
    var lastNewestId by remember { mutableLongStateOf(newestId) }
    LaunchedEffect(newestId) {
        val added = newestId > lastNewestId
        lastNewestId = newestId
        if (added) {
            listState.scrollToItem(0)
            val layout = snapshotFlow { listState.layoutInfo }.first { it.totalItemsCount == notes.size }
            val item = layout.visibleItemsInfo.find { it.key == newestId }
            if (item == null || item.offset + item.size > layout.viewportEndOffset) {
                listState.scrollToItem(notes.indexOfFirst { it.id == newestId })
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(notes, key = Note::id) { note ->
            NoteItem(
                note,
                onDelete = { onDelete(note) },
                onTogglePinned = { onTogglePinned(note) },
            )
        }
    }
}

@Composable
private fun NoteItem(note: Note, onDelete: () -> Unit, onTogglePinned: () -> Unit) {
    val deleteDescription = stringResource(R.string.delete_note, note.text)
    val pinDescription =
        stringResource(if (note.pinned) R.string.unpin_note else R.string.pin_note, note.text)
    Card(Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(start = 16.dp, top = 4.dp, end = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                note.text,
                Modifier
                    .weight(1f)
                    .padding(vertical = 8.dp),
            )
            IconButton(
                onClick = onTogglePinned,
                modifier = Modifier.semantics { contentDescription = pinDescription },
            ) {
                Icon(
                    painterResource(if (note.pinned) R.drawable.ic_pin_filled else R.drawable.ic_pin_outline),
                    contentDescription = null,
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
}
