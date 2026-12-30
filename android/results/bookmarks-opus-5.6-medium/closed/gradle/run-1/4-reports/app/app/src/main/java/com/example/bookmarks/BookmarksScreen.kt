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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun BookmarksTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme(),
        content = content,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookmarksScreen(viewModel: BookmarksViewModel) {
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val search = viewModel.search
    val shownBookmarks = remember(bookmarks, search) { bookmarksToShow(bookmarks, search) }
    val listState = rememberLazyListState()

    LaunchedEffect(viewModel, listState) {
        viewModel.filledFields.collect { listState.scrollToItem(0) }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    UndoSnackbar(
        hostState = snackbarHostState,
        deletions = viewModel.deletions,
        onUndo = {
            listState.stayInPlace()
            viewModel.undoDeletion()
        },
        onTimeout = viewModel::forgetDeletions,
    )

    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.app_name)) }) },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        // Includes the keyboard, which would hide the end of the list and the snackbar.
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { padding ->
        // The form scrolls with the list, so that everything stays reachable on a low screen, with
        // the keyboard open.
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding),
            state = listState,
            // Lets the last bookmarks scroll above the snackbar.
            contentPadding = PaddingValues(bottom = 72.dp),
        ) {
            item(key = "form") { BookmarkForm(viewModel) }
            item(key = "search") { SearchField(viewModel) }
            items(shownBookmarks, key = { it.id }) { bookmark ->
                BookmarkRow(
                    bookmark = bookmark,
                    onToggleFavorite = {
                        listState.stayInPlace()
                        viewModel.toggleFavorite(bookmark)
                    },
                    onDelete = { viewModel.delete(bookmark) },
                )
            }
        }
    }
}

/** Keeps the position when the list changes, instead of following the first visible bookmark. */
private fun LazyListState.stayInPlace() =
    requestScrollToItem(firstVisibleItemIndex, firstVisibleItemScrollOffset)

/** Offers to undo the latest of [deletions]. Each change of the deletions starts the time again. */
@Composable
private fun UndoSnackbar(
    hostState: SnackbarHostState,
    deletions: List<Deletion>,
    onUndo: () -> Unit,
    onTimeout: () -> Unit,
) {
    val message = stringResource(R.string.bookmark_deleted)
    val undo = stringResource(R.string.undo)

    LaunchedEffect(deletions) {
        if (deletions.isEmpty()) return@LaunchedEffect
        // Long is 10 seconds: Short, 4 seconds, would not be enough.
        when (hostState.showSnackbar(message, undo, duration = SnackbarDuration.Long)) {
            SnackbarResult.ActionPerformed -> onUndo()
            SnackbarResult.Dismissed -> onTimeout()
        }
    }
}

@Composable
private fun BookmarkForm(viewModel: BookmarksViewModel) {
    val focusManager = LocalFocusManager.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        BookmarkField(
            value = viewModel.title,
            onValueChange = { viewModel.title = it },
            name = stringResource(R.string.title),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Next,
            ),
        )
        BookmarkField(
            value = viewModel.address,
            onValueChange = { viewModel.address = it },
            name = stringResource(R.string.address),
            keyboardOptions = KeyboardOptions(
                autoCorrectEnabled = false,
                keyboardType = KeyboardType.Uri,
                imeAction = ImeAction.Done,
            ),
        )
        if (viewModel.isInvalid) {
            Text(
                text = stringResource(R.string.invalid_bookmark),
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                color = MaterialTheme.colorScheme.error,
            )
        }
        Button(
            // Without focus the keyboard closes, and the list shows the new bookmark.
            onClick = { if (viewModel.save()) focusManager.clearFocus() },
            modifier = Modifier.align(Alignment.End),
        ) {
            Text(stringResource(R.string.save))
        }
    }
}

@Composable
private fun SearchField(viewModel: BookmarksViewModel) {
    val focusManager = LocalFocusManager.current

    BookmarkField(
        value = viewModel.search,
        onValueChange = { viewModel.search = it },
        name = stringResource(R.string.search),
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        keyboardOptions = KeyboardOptions(
            autoCorrectEnabled = false,
            imeAction = ImeAction.Search,
        ),
        // The list is already filtered: only the keyboard has to go.
        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
    )
}

@Composable
private fun BookmarkField(
    value: String,
    onValueChange: (String) -> Unit,
    name: String,
    keyboardOptions: KeyboardOptions,
    modifier: Modifier = Modifier,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = name },
        // The content description already names the field: the label would repeat it.
        label = { Text(name, Modifier.clearAndSetSemantics {}) },
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        singleLine = true,
    )
}

@Composable
private fun BookmarkRow(
    bookmark: Bookmark,
    onToggleFavorite: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(bookmark.title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = bookmark.address,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        RowButton(
            icon = if (bookmark.isFavorite) R.drawable.ic_star else R.drawable.ic_star_border,
            description = stringResource(
                if (bookmark.isFavorite) R.string.unfavorite_bookmark else R.string.favorite_bookmark,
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
    IconButton(
        onClick = onClick,
        modifier = Modifier.semantics { contentDescription = description },
    ) {
        Icon(painterResource(icon), contentDescription = null)
    }
}
