package com.example.notes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotesScreen(
    sortedNotes: SortedNotes?,
    onSwitchSortOrder: () -> Unit,
    onAdd: (String) -> Unit,
    onTogglePinned: (Note) -> Unit,
    onDelete: (Note) -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = { sortedNotes?.let { SortButton(it.order, onSwitchSortOrder) } },
            )
        },
    ) { innerPadding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding()
                .padding(horizontal = 16.dp),
        ) {
            NewNoteRow(onAdd)
            sortedNotes?.let { NoteList(it, onTogglePinned, onDelete) }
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
private fun NewNoteRow(onAdd: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val description = stringResource(R.string.new_note)
    Row(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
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
private fun NoteList(sortedNotes: SortedNotes, onTogglePinned: (Note) -> Unit, onDelete: (Note) -> Unit) {
    val (order, notes) = sortedNotes
    val listState = rememberLazyListState()

    // By default the list follows its first visible note when it moves: keep the position instead, so that
    // pinning a note neither scrolls away with it, nor hides it above the top. When the order changes, go back to the top.
    var lastOrder by rememberSaveable { mutableStateOf(order) }
    DisposableEffect(sortedNotes) {
        if (order != lastOrder) {
            lastOrder = order
            listState.requestScrollToItem(0)
        } else {
            listState.requestScrollToItem(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
        }
        onDispose { }
    }

    // Show the note just added: from the top of the list when it fits, as it may come after others.
    val newestId = notes.maxOfOrNull { it.id } ?: 0
    var lastSeenId by rememberSaveable { mutableLongStateOf(0) }
    LaunchedEffect(newestId) {
        if (newestId > lastSeenId) {
            lastSeenId = newestId
            listState.scrollToItem(0)
            val layout = listState.layoutInfo
            val visible = layout.visibleItemsInfo.any {
                it.key == newestId && it.offset + it.size <= layout.viewportEndOffset
            }
            if (!visible) {
                listState.scrollToItem(notes.indexOfFirst { it.id == newestId })
            }
        }
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        state = listState,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(notes, key = { it.id }) { note ->
            NoteCard(note, onTogglePinned = { onTogglePinned(note) }, onDelete = { onDelete(note) })
        }
    }
}

@Composable
private fun NoteCard(note: Note, onTogglePinned: () -> Unit, onDelete: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(start = 16.dp, top = 4.dp, end = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(note.text, Modifier.weight(1f))
            IconButton(onClick = onTogglePinned) {
                Icon(
                    painterResource(if (note.pinned) R.drawable.ic_pin_filled else R.drawable.ic_pin),
                    contentDescription =
                        stringResource(if (note.pinned) R.string.unpin_note else R.string.pin_note, note.text),
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    painterResource(R.drawable.ic_delete),
                    contentDescription = stringResource(R.string.delete_note, note.text),
                )
            }
        }
    }
}
