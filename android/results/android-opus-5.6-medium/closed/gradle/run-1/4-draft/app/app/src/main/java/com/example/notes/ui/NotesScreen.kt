package com.example.notes.ui

import androidx.annotation.DrawableRes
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
import androidx.compose.foundation.lazy.LazyListState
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
import com.example.notes.R
import com.example.notes.data.Note
import com.example.notes.data.SortOrder
import kotlinx.coroutines.flow.first

@Composable
fun NotesScreen(viewModel: NotesViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    NotesScreen(
        state = state,
        onSwitchSortOrder = viewModel::switchSortOrder,
        onAdd = viewModel::add,
        onTogglePinned = viewModel::togglePinned,
        onDelete = viewModel::delete,
    )
}

/**
 * @param state what to show, or null while it is loading
 * @param onAdd returns whether the text was accepted, in which case the field is emptied
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotesScreen(
    state: NotesUiState?,
    onSwitchSortOrder: () -> Unit,
    onAdd: (String) -> Boolean,
    onTogglePinned: (Note) -> Unit,
    onDelete: (Note) -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = { if (state != null) SortButton(state.sortOrder, onSwitchSortOrder) },
            )
        },
    ) { innerPadding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding(),
        ) {
            NewNoteRow(onAdd)
            when {
                state == null -> Unit
                state.notes.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.no_notes), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                else -> NoteList(state.notes, state.sortOrder, onTogglePinned, onDelete)
            }
        }
    }
}

@Composable
private fun SortButton(sortOrder: SortOrder, onClick: () -> Unit) {
    TextButton(onClick = onClick) {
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

/** By default the list would follow its first visible note to its place in the new order. */
@Composable
private fun ShowTopWhenSorting(sortOrder: SortOrder, listState: LazyListState) {
    var previous by remember { mutableStateOf(sortOrder) }
    SideEffect {
        if (sortOrder != previous) {
            previous = sortOrder
            listState.requestScrollToItem(0)
        }
    }
}

@Composable
private fun NewNoteRow(onAdd: (String) -> Boolean) {
    var text by rememberSaveable { mutableStateOf("") }
    val description = stringResource(R.string.new_note)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier
                .weight(1f)
                .semantics { contentDescription = description },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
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
    onTogglePinned: (Note) -> Unit,
    onDelete: (Note) -> Unit,
) {
    val listState = rememberLazyListState()
    KeepPositionWhenPinning(notes, listState)
    ShowTopWhenSorting(sortOrder, listState)
    ShowNewNote(notes, listState)

    LazyColumn(
        Modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(notes, key = { it.id }) { note ->
            NoteItem(
                note,
                onTogglePinned = { onTogglePinned(note) },
                onDelete = { onDelete(note) },
                Modifier.animateItem(),
            )
        }
    }
}

/** By default the list follows its first visible note, and would jump away with it when it is pinned or unpinned. */
@Composable
private fun KeepPositionWhenPinning(notes: List<Note>, listState: LazyListState) {
    val previous = remember { mutableMapOf<Long, Boolean>() }
    SideEffect {
        if (notes.any { note -> previous[note.id]?.let { it != note.pinned } == true }) {
            listState.requestScrollToItem(
                listState.firstVisibleItemIndex,
                listState.firstVisibleItemScrollOffset,
            )
        }
        previous.clear()
        notes.associateTo(previous) { it.id to it.pinned }
    }
}

/** Scrolls to a note which was just added, when it is out of the screen. */
@Composable
private fun ShowNewNote(notes: List<Note>, listState: LazyListState) {
    val newestId = notes.maxOf { it.id }
    var lastNewestId by rememberSaveable { mutableLongStateOf(newestId) }
    LaunchedEffect(newestId) {
        val isNew = newestId > lastNewestId
        lastNewestId = newestId
        if (isNew) {
            // Wait until the list is laid out with the note.
            snapshotFlow { listState.layoutInfo }.first { it.totalItemsCount == notes.size }
            val layout = listState.layoutInfo
            val fullyVisible = layout.visibleItemsInfo.any {
                it.key == newestId && it.offset >= 0 && it.offset + it.size <= layout.viewportEndOffset
            }
            if (!fullyVisible) listState.scrollToItem(notes.indexOfFirst { it.id == newestId })
        }
    }
}

@Composable
private fun NoteItem(
    note: Note,
    onTogglePinned: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                note.text,
                Modifier
                    .weight(1f)
                    .padding(start = 16.dp, top = 12.dp, bottom = 12.dp),
            )
            NoteButton(
                icon = if (note.pinned) R.drawable.ic_pin_filled else R.drawable.ic_pin_outlined,
                description = stringResource(if (note.pinned) R.string.unpin_note else R.string.pin_note, note.text),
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
    IconButton(onClick = onClick, modifier = Modifier.semantics { contentDescription = description }) {
        Icon(painterResource(icon), contentDescription = null)
    }
}
