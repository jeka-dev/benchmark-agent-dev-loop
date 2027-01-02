package com.example.bookmarks

import androidx.annotation.DrawableRes
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
    val shown = remember(bookmarks, viewModel.search) { bookmarksToShow(bookmarks, viewModel.search) }
    MaterialTheme(if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
        Surface(Modifier.fillMaxSize()) {
            // The form scrolls with the list, to remain reachable in landscape with the keyboard open
            Box(Modifier.windowInsetsPadding(WindowInsets.safeDrawing)) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    // At the bottom, room for the message that follows a deletion
                    contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 80.dp),
                ) {
                    item(key = "form") { BookmarkForm(viewModel) }
                    items(shown, key = { it.id }) { bookmark ->
                        BookmarkRow(
                            bookmark = bookmark,
                            onToggleFavorite = { viewModel.toggleFavorite(bookmark) },
                            onDelete = { viewModel.delete(bookmark) },
                        )
                    }
                }
                UndoMessage(viewModel, Modifier.align(Alignment.BottomCenter))
            }
        }
    }
}

/** Shown for 10 seconds after the last deletion. Undo brings back the last one, then the one before, and so on. */
@Composable
private fun UndoMessage(viewModel: BookmarksViewModel, modifier: Modifier) {
    val host = remember { SnackbarHostState() }
    val message = stringResource(R.string.bookmark_deleted)
    val undo = stringResource(R.string.undo)
    LaunchedEffect(viewModel.deletions) {
        if (viewModel.deletions.isNotEmpty()) {
            when (host.showSnackbar(message, actionLabel = undo, duration = SnackbarDuration.Long)) {
                SnackbarResult.ActionPerformed -> viewModel.undoLastDeletion()
                SnackbarResult.Dismissed -> viewModel.forgetDeletions()
            }
        }
    }
    SnackbarHost(host, modifier)
}

@Composable
private fun BookmarkForm(viewModel: BookmarksViewModel) {
    Column(
        modifier = Modifier.padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Field(
            name = stringResource(R.string.title),
            value = viewModel.title,
            onValueChange = viewModel::changeTitle,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Next,
            ),
        )
        Field(
            name = stringResource(R.string.address),
            value = viewModel.address,
            onValueChange = viewModel::changeAddress,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
        )
        if (viewModel.invalid) {
            Text(
                text = stringResource(R.string.invalid_bookmark),
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                color = MaterialTheme.colorScheme.error,
            )
        }
        Button(onClick = viewModel::save, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.save))
        }
        Field(
            name = stringResource(R.string.search),
            value = viewModel.search,
            onValueChange = viewModel::changeSearch,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        )
    }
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
    Column {
        HorizontalDivider()
        Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(bookmark.title, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = bookmark.address,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            RowButton(
                description = stringResource(
                    if (bookmark.favorite) R.string.unfavorite_bookmark else R.string.favorite_bookmark,
                    bookmark.title,
                ),
                icon = if (bookmark.favorite) R.drawable.ic_favorite else R.drawable.ic_not_favorite,
                onClick = onToggleFavorite,
            )
            RowButton(
                description = stringResource(R.string.delete_bookmark, bookmark.title),
                icon = R.drawable.ic_delete,
                onClick = onDelete,
            )
        }
    }
}

@Composable
private fun RowButton(description: String, @DrawableRes icon: Int, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.semantics { contentDescription = description }) {
        Icon(painterResource(icon), contentDescription = null)
    }
}
