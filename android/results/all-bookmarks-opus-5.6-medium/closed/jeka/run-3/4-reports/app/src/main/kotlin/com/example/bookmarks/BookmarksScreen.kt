package com.example.bookmarks

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookmarksScreen(viewModel: BookmarksViewModel) {
    MaterialTheme(if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
        val snackbars = remember { SnackbarHostState() }
        UndoMessage(viewModel, snackbars)
        Scaffold(
            snackbarHost = { SnackbarHost(snackbars) },
            topBar = { TopAppBar(title = { Text(stringResource(R.string.app_name)) }) },
            contentWindowInsets = WindowInsets.safeDrawing,
        ) { padding ->
            // The form scrolls with the list, so that everything stays reachable on a small screen
            val listState = rememberLazyListState()
            LaunchedEffect(viewModel.showForm) {
                if (viewModel.showForm) {
                    listState.scrollToItem(0)
                    viewModel.showForm = false
                }
            }
            LazyColumn(
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .consumeWindowInsets(padding)
                    .imePadding(),
                state = listState,
            ) {
                item(key = "form") { BookmarkForm(viewModel) }
                item(key = "search") { SearchField(viewModel) }
                items(viewModel.shownBookmarks, key = { it.id }) { bookmark ->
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

/** Restarts when the screen is recreated, and for each deletion. */
@Composable
private fun UndoMessage(viewModel: BookmarksViewModel, snackbars: SnackbarHostState) {
    val message = stringResource(R.string.bookmark_deleted)
    val undo = stringResource(R.string.undo)
    LaunchedEffect(viewModel.deletions) {
        if (viewModel.deletions.isEmpty()) return@LaunchedEffect
        // Long is 10 seconds, Short only 4
        when (snackbars.showSnackbar(message, undo, duration = SnackbarDuration.Long)) {
            SnackbarResult.ActionPerformed -> viewModel.undoDeletion()
            SnackbarResult.Dismissed -> viewModel.forgetDeletions()
        }
    }
}

@Composable
private fun BookmarkForm(viewModel: BookmarksViewModel) {
    val focusManager = LocalFocusManager.current
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FormField(
            name = stringResource(R.string.title),
            value = viewModel.title,
            onValueChange = { viewModel.title = it },
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Next,
            ),
        )
        FormField(
            name = stringResource(R.string.address),
            value = viewModel.address,
            onValueChange = { viewModel.address = it },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Without focus the keyboard hides, and lets the list appear
            Button(onClick = { if (viewModel.save()) focusManager.clearFocus() }) {
                Text(stringResource(R.string.save))
            }
            if (viewModel.invalid) {
                Text(
                    stringResource(R.string.invalid_bookmark),
                    Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
private fun SearchField(viewModel: BookmarksViewModel) {
    FormField(
        name = stringResource(R.string.search),
        value = viewModel.search,
        onValueChange = { viewModel.search = it },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

@Composable
private fun FormField(
    name: String,
    value: String,
    onValueChange: (String) -> Unit,
    keyboardOptions: KeyboardOptions,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth().semantics { contentDescription = name },
        // The content description already says it
        label = { Text(name, Modifier.clearAndSetSemantics { }) },
        singleLine = true,
        keyboardOptions = keyboardOptions,
    )
}

@Composable
private fun BookmarkRow(bookmark: Bookmark, onToggleFavorite: () -> Unit, onDelete: () -> Unit) {
    val favoriteDescription = stringResource(
        if (bookmark.favorite) R.string.unfavorite_bookmark else R.string.favorite_bookmark,
        bookmark.title,
    )
    val deleteDescription = stringResource(R.string.delete_bookmark, bookmark.title)
    Column {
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
            IconButton(onClick = onToggleFavorite, Modifier.semantics { contentDescription = favoriteDescription }) {
                Icon(
                    painterResource(if (bookmark.favorite) R.drawable.ic_star else R.drawable.ic_star_border),
                    contentDescription = null,
                    tint = with(MaterialTheme.colorScheme) { if (bookmark.favorite) primary else onSurfaceVariant },
                )
            }
            IconButton(onClick = onDelete, Modifier.semantics { contentDescription = deleteDescription }) {
                Icon(painterResource(R.drawable.ic_delete), contentDescription = null)
            }
        }
        HorizontalDivider()
    }
}
