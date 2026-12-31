package com.example.bookmarks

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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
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
    val shown = remember(bookmarks, viewModel.search) { bookmarksToShow(bookmarks, viewModel.search) }
    val focusManager = LocalFocusManager.current
    val listState = rememberLazyListState()

    LaunchedEffect(viewModel.receivedCount) {
        if (viewModel.receivedCount > 0) listState.scrollToItem(0)
    }

    // Each deletion shows Undo again, for its whole duration
    val snackbarState = remember { SnackbarHostState() }
    val deletedMessage = stringResource(R.string.bookmark_deleted)
    val undo = stringResource(R.string.undo)
    LaunchedEffect(viewModel.deleted) {
        if (viewModel.deleted.isEmpty()) return@LaunchedEffect
        // Long lasts 10 seconds, and Short only 4
        when (snackbarState.showSnackbar(deletedMessage, undo, duration = SnackbarDuration.Long)) {
            SnackbarResult.ActionPerformed -> viewModel.undoDelete()
            SnackbarResult.Dismissed -> viewModel.forgetDeleted()
        }
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.app_name)) }) },
        // Above the keyboard, which may be open for a search
        snackbarHost = { SnackbarHost(snackbarState, Modifier.imePadding()) },
    ) { padding ->
        // The form scrolls with the list, to stay usable on a low screen with the keyboard open
        LazyColumn(
            state = listState,
            // Lets the last bookmark scroll above the snackbar
            contentPadding = PaddingValues(bottom = 80.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .imePadding(),
        ) {
            item(key = "form") {
                BookmarkForm(
                    title = viewModel.title,
                    onTitleChange = { viewModel.title = it },
                    address = viewModel.address,
                    onAddressChange = { viewModel.address = it },
                    isInvalid = viewModel.isInvalid,
                    // Without focus, the keyboard closes and lets the list appear
                    onSave = { if (viewModel.save()) focusManager.clearFocus() },
                )
            }
            item(key = "search") {
                FormField(
                    name = stringResource(R.string.search),
                    value = viewModel.search,
                    onValueChange = { viewModel.search = it },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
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

@Composable
private fun BookmarkForm(
    title: String,
    onTitleChange: (String) -> Unit,
    address: String,
    onAddressChange: (String) -> Unit,
    isInvalid: Boolean,
    onSave: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FormField(
            name = stringResource(R.string.title),
            value = title,
            onValueChange = onTitleChange,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Next,
            ),
        )
        FormField(
            name = stringResource(R.string.address),
            value = address,
            onValueChange = onAddressChange,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Uri,
                imeAction = ImeAction.Done,
            ),
        )
        if (isInvalid) {
            Text(stringResource(R.string.invalid_bookmark), color = MaterialTheme.colorScheme.error)
        }
        Button(onClick = onSave, modifier = Modifier.align(Alignment.End)) {
            Text(stringResource(R.string.save))
        }
    }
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
        // The content description already says the name
        label = { Text(name, Modifier.clearAndSetSemantics { }) },
        singleLine = true,
        keyboardOptions = keyboardOptions,
        modifier = modifier.fillMaxWidth().semantics { contentDescription = name },
    )
}

@Composable
private fun BookmarkRow(bookmark: Bookmark, onToggleFavorite: () -> Unit, onDelete: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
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
        val favoriteDescription = stringResource(
            if (bookmark.isFavorite) R.string.unfavorite_bookmark else R.string.favorite_bookmark,
            bookmark.title,
        )
        IconButton(
            onClick = onToggleFavorite,
            modifier = Modifier.semantics { contentDescription = favoriteDescription },
        ) {
            Icon(
                painterResource(if (bookmark.isFavorite) R.drawable.ic_favorite else R.drawable.ic_not_favorite),
                contentDescription = null,
            )
        }
        val description = stringResource(R.string.delete_bookmark, bookmark.title)
        IconButton(onClick = onDelete, modifier = Modifier.semantics { contentDescription = description }) {
            Icon(painterResource(R.drawable.ic_delete), contentDescription = null)
        }
    }
    HorizontalDivider()
}
