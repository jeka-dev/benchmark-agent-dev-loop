package com.example.notes

import androidx.annotation.DrawableRes
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun NotesTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme(),
        content = content,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotesScreen(viewModel: NotesViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = { state?.let { SortButton(it.sortOrder, onClick = viewModel::switchSortOrder) } },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .imePadding()
        ) {
            NewNote(onAdd = viewModel::add)
            state?.let { NoteList(it, onTogglePinned = viewModel::togglePinned, onDelete = viewModel::delete) }
        }
    }
}

@Composable
private fun SortButton(order: SortOrder, onClick: () -> Unit) {
    val label = when (order) {
        SortOrder.NEWEST -> R.string.sort_newest
        SortOrder.A_TO_Z -> R.string.sort_a_to_z
    }
    TextButton(onClick) { Text(stringResource(label)) }
}

/** [onAdd] returns whether the text has been accepted, in which case the field is emptied. */
@Composable
private fun NewNote(onAdd: (String) -> Boolean) {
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
            placeholder = { Text(stringResource(R.string.new_note_hint)) },
            maxLines = 4,
        )
        Button(onClick = { if (onAdd(text)) text = "" }) {
            Text(stringResource(R.string.add))
        }
    }
}

@Composable
private fun NoteList(state: NotesState, onTogglePinned: (Note) -> Unit, onDelete: (Note) -> Unit) {
    val (notes, sortOrder) = state
    if (notes.isEmpty()) {
        Text(stringResource(R.string.no_notes), Modifier.padding(16.dp))
    }

    val listState = rememberLazyListState()
    var shownSortOrder by rememberSaveable { mutableStateOf(sortOrder) }
    // By default, the list follows its first visible note when notes move: it would leave the top when another note is
    // pinned. Keep the position instead, or go to the top when the order changes. This effect runs before the new notes
    // are laid out.
    DisposableEffect(state) {
        if (sortOrder == shownSortOrder) {
            listState.requestScrollToItem(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
        } else {
            listState.requestScrollToItem(0)
        }
        shownSortOrder = sortOrder
        onDispose {}
    }

    // Show the note just added: from the top of the list, unless it is further than the first screen.
    val newestId = notes.maxOfOrNull { it.id } ?: 0
    var shownNewestId by rememberSaveable { mutableStateOf(newestId) }
    LaunchedEffect(newestId) {
        if (newestId > shownNewestId) {
            listState.scrollToItem(0)
            if (!listState.isFullyVisible(newestId)) {
                listState.scrollToItem(notes.indexOfFirst { it.id == newestId })
            }
        }
        shownNewestId = newestId
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(notes, key = { it.id }) { note ->
            NoteItem(note, onTogglePinned = { onTogglePinned(note) }, onDelete = { onDelete(note) })
        }
    }
}

private fun LazyListState.isFullyVisible(key: Any) = layoutInfo.visibleItemsInfo.any {
    it.key == key && it.offset + it.size <= layoutInfo.viewportEndOffset
}

@Composable
private fun NoteItem(note: Note, onTogglePinned: () -> Unit, onDelete: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(start = 16.dp, top = 4.dp, end = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(note.text, Modifier.weight(1f))
            NoteButton(
                icon = if (note.pinned) R.drawable.ic_pinned else R.drawable.ic_pin,
                description = stringResource(if (note.pinned) R.string.unpin_note else R.string.pin_note, note.text),
                onClick = onTogglePinned,
            )
            NoteButton(R.drawable.ic_delete, stringResource(R.string.delete_note, note.text), onDelete)
        }
    }
}

@Composable
private fun NoteButton(@DrawableRes icon: Int, description: String, onClick: () -> Unit) {
    IconButton(onClick, Modifier.semantics { contentDescription = description }) {
        Icon(painterResource(icon), contentDescription = null)
    }
}
