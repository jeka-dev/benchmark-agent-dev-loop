package com.example.bookmarks

import androidx.annotation.DrawableRes
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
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
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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

@Composable
fun BookmarksTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme(),
        content = content,
    )
}

@Composable
fun BookmarksScreen(viewModel: BookmarksViewModel) {
    val listState = rememberLazyListState()
    LaunchedEffect(viewModel.receivedCount) {
        // Shows the fields another application has just filled.
        if (viewModel.receivedCount > 0) listState.scrollToItem(0)
    }

    val snackbarHostState = remember { SnackbarHostState() }
    val deletedMessage = stringResource(R.string.bookmark_deleted)
    val undoLabel = stringResource(R.string.undo)
    // Starts again after each deletion or undo, and when the screen is turned.
    LaunchedEffect(viewModel.deletions) {
        if (viewModel.deletions.isEmpty()) return@LaunchedEffect
        // Long is 10 seconds. Short, 4 seconds, would not leave the 5 seconds promised.
        when (snackbarHostState.showSnackbar(deletedMessage, undoLabel, duration = SnackbarDuration.Long)) {
            SnackbarResult.ActionPerformed -> viewModel.undoLastDeletion()
            SnackbarResult.Dismissed -> viewModel.forgetDeletions()
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { insets ->
        // The form scrolls with the list, to stay reachable on a small height with the keyboard open.
        LazyColumn(
            state = listState,
            // Lets the last bookmark scroll above the snackbar.
            contentPadding = PaddingValues(bottom = 80.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(insets)
                .consumeWindowInsets(insets)
                .imePadding(),
        ) {
            item(key = "form") {
                BookmarkForm(viewModel, Modifier.padding(16.dp))
            }
            item(key = "search") {
                BookmarkField(
                    label = stringResource(R.string.search),
                    value = viewModel.search,
                    onValueChange = { viewModel.search = it },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                )
            }
            items(viewModel.shownBookmarks, key = { it.id }) { bookmark ->
                BookmarkRow(
                    bookmark = bookmark,
                    onToggleFavorite = {
                        // Stays at the same place, instead of following the bookmark which moves.
                        listState.requestScrollToItem(
                            listState.firstVisibleItemIndex,
                            listState.firstVisibleItemScrollOffset,
                        )
                        viewModel.toggleFavorite(bookmark)
                    },
                    onDelete = { viewModel.delete(bookmark) },
                )
            }
        }
    }
}

@Composable
private fun BookmarkForm(viewModel: BookmarksViewModel, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        BookmarkField(
            label = stringResource(R.string.title),
            value = viewModel.title,
            onValueChange = { viewModel.title = it },
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Next,
            ),
        )
        BookmarkField(
            label = stringResource(R.string.address),
            value = viewModel.address,
            onValueChange = { viewModel.address = it },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Uri,
                imeAction = ImeAction.Done,
            ),
        )
        if (viewModel.invalid) {
            Text(
                text = stringResource(R.string.invalid_bookmark),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        Button(onClick = viewModel::save, modifier = Modifier.align(Alignment.End)) {
            Text(stringResource(R.string.save))
        }
    }
}

@Composable
private fun BookmarkField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    keyboardOptions: KeyboardOptions,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = keyboardOptions,
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = label },
    )
}

@Composable
private fun BookmarkRow(bookmark: Bookmark, onToggleFavorite: () -> Unit, onDelete: () -> Unit) {
    Row(
        modifier = Modifier.padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(bookmark.title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = bookmark.address,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        BookmarkButton(
            icon = if (bookmark.favorite) R.drawable.ic_star else R.drawable.ic_star_border,
            description = stringResource(
                if (bookmark.favorite) R.string.unfavorite_bookmark else R.string.favorite_bookmark,
                bookmark.title,
            ),
            onClick = onToggleFavorite,
        )
        BookmarkButton(
            icon = R.drawable.ic_delete,
            description = stringResource(R.string.delete_bookmark, bookmark.title),
            onClick = onDelete,
        )
    }
}

@Composable
private fun BookmarkButton(@DrawableRes icon: Int, description: String, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.semantics { contentDescription = description },
    ) {
        Icon(painterResource(icon), contentDescription = null)
    }
}
