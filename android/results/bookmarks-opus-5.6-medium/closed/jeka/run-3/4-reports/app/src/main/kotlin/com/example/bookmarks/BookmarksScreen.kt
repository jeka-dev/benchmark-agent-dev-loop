package com.example.bookmarks

import androidx.annotation.DrawableRes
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookmarksScreen(viewModel: BookmarksViewModel) {
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val search = viewModel.search
    val shown = remember(bookmarks, search) { bookmarksToShow(bookmarks, search) }

    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
        Scaffold(
            topBar = { TopAppBar(title = { Text(stringResource(R.string.app_name)) }) },
            snackbarHost = { UndoSnackbar(viewModel) },
            contentWindowInsets = WindowInsets.safeDrawing,
        ) { padding ->
            // The form scrolls with the list, to stay reachable when the keyboard leaves little room.
            LazyColumn(Modifier.fillMaxSize().padding(padding)) {
                item(key = "form") {
                    BookmarkForm(
                        title = viewModel.title,
                        onTitleChange = { viewModel.title = it },
                        address = viewModel.address,
                        onAddressChange = { viewModel.address = it },
                        invalid = viewModel.invalid,
                        onSave = viewModel::save,
                    )
                }
                item(key = "search") {
                    Field(
                        name = stringResource(R.string.search),
                        value = search,
                        onValueChange = { viewModel.search = it },
                        keyboard = KeyboardOptions(imeAction = ImeAction.Search),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
                items(shown, key = { it.id }) { bookmark ->
                    BookmarkRow(
                        bookmark,
                        onToggleFavorite = { viewModel.toggleFavorite(bookmark) },
                        onDelete = { viewModel.delete(bookmark) },
                    )
                }
            }
        }
    }
}

/** Proposes to undo the last deletion, then the one before, until it has been shown long enough. */
@Composable
private fun UndoSnackbar(viewModel: BookmarksViewModel) {
    val snackbar = remember { SnackbarHostState() }
    val deleted = viewModel.deletions.last
    val message = stringResource(R.string.bookmark_deleted, deleted?.title.orEmpty())
    val undo = stringResource(R.string.undo)
    LaunchedEffect(deleted) {
        if (deleted == null) return@LaunchedEffect
        // Long: ten seconds, or more with the accessibility settings.
        when (snackbar.showSnackbar(message, actionLabel = undo, duration = SnackbarDuration.Long)) {
            SnackbarResult.ActionPerformed -> viewModel.undoLastDeletion()
            SnackbarResult.Dismissed -> viewModel.forgetDeletions()
        }
    }
    SnackbarHost(snackbar)
}

@Composable
private fun BookmarkForm(
    title: String,
    onTitleChange: (String) -> Unit,
    address: String,
    onAddressChange: (String) -> Unit,
    invalid: Boolean,
    onSave: () -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Field(
            name = stringResource(R.string.title),
            value = title,
            onValueChange = onTitleChange,
            keyboard = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Next,
            ),
        )
        Field(
            name = stringResource(R.string.address),
            value = address,
            onValueChange = onAddressChange,
            keyboard = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
        )
        if (invalid) {
            Text(
                stringResource(R.string.invalid_bookmark),
                Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                color = MaterialTheme.colorScheme.error,
            )
        }
        Button(onClick = onSave, modifier = Modifier.align(Alignment.End)) {
            Text(stringResource(R.string.save))
        }
    }
}

@Composable
private fun Field(
    name: String,
    value: String,
    onValueChange: (String) -> Unit,
    keyboard: KeyboardOptions,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth().semantics { contentDescription = name },
        label = { Text(name) },
        singleLine = true,
        keyboardOptions = keyboard,
    )
}

@Composable
private fun BookmarkRow(bookmark: Bookmark, onToggleFavorite: () -> Unit, onDelete: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(bookmark.title, style = MaterialTheme.typography.titleMedium)
            Text(
                bookmark.address,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        RowButton(
            icon = if (bookmark.favorite) R.drawable.ic_favorite else R.drawable.ic_favorite_border,
            description = stringResource(
                if (bookmark.favorite) R.string.unfavorite_bookmark else R.string.favorite_bookmark,
                bookmark.title,
            ),
            onClick = onToggleFavorite,
        )
        RowButton(
            icon = R.drawable.ic_delete,
            description = stringResource(R.string.delete_bookmark, bookmark.title),
            onClick = onDelete,
        )
    }
}

@Composable
private fun RowButton(@DrawableRes icon: Int, description: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.semantics { contentDescription = description }) {
        Icon(painterResource(icon), contentDescription = null)
    }
}
