package com.example.bookmarks

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun BookmarksScreen(viewModel: BookmarksViewModel) {
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val visible = remember(bookmarks, viewModel.search) { visibleBookmarks(bookmarks, viewModel.search) }
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
        Surface(Modifier.fillMaxSize()) {
            // The form scrolls with the list, to stay reachable on a small screen with the keyboard open
            Column(Modifier.windowInsetsPadding(WindowInsets.safeDrawing)) {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    state = viewModel.listState,
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item(key = "form") { BookmarkForm(viewModel) }
                    item(key = "search") { SearchField(viewModel) }
                    items(visible, key = { it.id }) { bookmark ->
                        BookmarkRow(
                            bookmark,
                            onToggleFavorite = { viewModel.toggleFavorite(bookmark) },
                            onDelete = { viewModel.delete(bookmark) },
                        )
                    }
                }
                // Below the list rather than over it, to hide no bookmark
                if (viewModel.canUndo) UndoBar(onUndo = viewModel::undo)
            }
        }
    }
}

@Composable
private fun UndoBar(onUndo: () -> Unit) {
    Snackbar(
        modifier = Modifier.padding(8.dp).semantics { liveRegion = LiveRegionMode.Polite },
        action = {
            TextButton(
                onClick = onUndo,
                colors = ButtonDefaults.textButtonColors(contentColor = SnackbarDefaults.actionColor),
            ) {
                Text(stringResource(R.string.undo))
            }
        },
    ) {
        Text(stringResource(R.string.bookmark_deleted))
    }
}

@Composable
private fun BookmarkForm(viewModel: BookmarksViewModel) {
    val focusManager = LocalFocusManager.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Field(
            name = stringResource(R.string.title),
            value = viewModel.title,
            onValueChange = { viewModel.title = it },
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Next,
            ),
        )
        Field(
            name = stringResource(R.string.address),
            value = viewModel.address,
            onValueChange = { viewModel.address = it },
            keyboardOptions = KeyboardOptions(
                autoCorrectEnabled = false,
                keyboardType = KeyboardType.Uri,
                imeAction = ImeAction.Done,
            ),
        )
        if (viewModel.isInvalid) {
            Text(stringResource(R.string.invalid_bookmark), color = MaterialTheme.colorScheme.error)
        }
        // Without focus, the keyboard closes and shows the list
        Button(onClick = { if (viewModel.save()) focusManager.clearFocus() }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.save))
        }
    }
}

@Composable
private fun SearchField(viewModel: BookmarksViewModel) {
    Field(
        name = stringResource(R.string.search),
        value = viewModel.search,
        onValueChange = { viewModel.search = it },
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
    )
}

@Composable
private fun Field(
    name: String,
    value: String,
    onValueChange: (String) -> Unit,
    keyboardOptions: KeyboardOptions,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = name },
        label = { Text(name) },
        singleLine = true,
        keyboardOptions = keyboardOptions,
    )
}

@Composable
private fun BookmarkRow(bookmark: Bookmark, onToggleFavorite: () -> Unit, onDelete: () -> Unit) {
    val favoriteDescription =
        stringResource(if (bookmark.favorite) R.string.unfavorite else R.string.favorite, bookmark.title)
    val deleteDescription = stringResource(R.string.delete, bookmark.title)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(bookmark.title, style = MaterialTheme.typography.titleMedium)
            Text(
                bookmark.address,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        IconButton(
            onClick = onToggleFavorite,
            modifier = Modifier.semantics { contentDescription = favoriteDescription },
        ) {
            Icon(
                painterResource(if (bookmark.favorite) R.drawable.ic_star else R.drawable.ic_star_outline),
                contentDescription = null,
            )
        }
        IconButton(onClick = onDelete, modifier = Modifier.semantics { contentDescription = deleteDescription }) {
            Icon(painterResource(R.drawable.ic_delete), contentDescription = null)
        }
    }
}
