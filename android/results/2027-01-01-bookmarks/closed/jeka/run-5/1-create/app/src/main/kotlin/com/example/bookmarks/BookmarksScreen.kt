package com.example.bookmarks

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun BookmarksScreen(viewModel: BookmarksViewModel) {
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
        // safeDrawing includes the keyboard, so that the end of the list stays reachable when it is open.
        Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { padding ->
            Column(
                modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Field(
                    label = stringResource(R.string.title),
                    value = viewModel.title,
                    onValueChange = { viewModel.title = it },
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Next,
                    ),
                )
                Field(
                    label = stringResource(R.string.address),
                    value = viewModel.address,
                    onValueChange = { viewModel.address = it },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Button(onClick = viewModel::save) { Text(stringResource(R.string.save)) }
                    if (viewModel.invalid) {
                        Text(stringResource(R.string.invalid_bookmark), color = MaterialTheme.colorScheme.error)
                    }
                }
                BookmarkList(bookmarks, onDelete = viewModel::delete, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun Field(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    keyboardOptions: KeyboardOptions,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = keyboardOptions,
    )
}

@Composable
private fun BookmarkList(bookmarks: List<Bookmark>, onDelete: (Bookmark) -> Unit, modifier: Modifier) {
    val listState = rememberLazyListState()
    val newestId = bookmarks.firstOrNull()?.id ?: 0
    var shownId by rememberSaveable { mutableLongStateOf(0) }
    // The list keeps its position when an item is added above: go up to show the new bookmark.
    LaunchedEffect(newestId) {
        if (newestId > shownId) {
            if (shownId != 0L) listState.scrollToItem(0)
            shownId = newestId
        }
    }
    LazyColumn(modifier = modifier.fillMaxWidth(), state = listState) {
        items(bookmarks, key = { it.id }) { bookmark ->
            BookmarkRow(bookmark, onDelete = { onDelete(bookmark) })
            HorizontalDivider()
        }
    }
}

@Composable
private fun BookmarkRow(bookmark: Bookmark, onDelete: () -> Unit) {
    val deleteDescription = stringResource(R.string.delete_bookmark, bookmark.title)
    Row(modifier = Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(bookmark.title, style = MaterialTheme.typography.titleMedium)
            Text(bookmark.address, style = MaterialTheme.typography.bodyMedium)
        }
        IconButton(onClick = onDelete, modifier = Modifier.semantics { contentDescription = deleteDescription }) {
            Icon(painterResource(R.drawable.ic_delete), contentDescription = null)
        }
    }
}
