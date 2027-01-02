package com.example.bookmarks

import androidx.annotation.DrawableRes
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalWindowInfo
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
    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.app_name)) }) },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .imePadding()
        ) {
            BookmarkForm(viewModel)
            BookmarkField(
                name = stringResource(R.string.search),
                value = viewModel.search,
                onValueChange = { viewModel.search = it },
                keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Done),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
            )
            bookmarks?.let {
                BookmarkList(
                    bookmarks = it,
                    search = viewModel.search,
                    onToggleFavorite = viewModel::toggleFavorite,
                    onDelete = viewModel::delete,
                    modifier = Modifier.weight(1f),
                )
            }
            // Below the list, not over it: no bookmark is hidden, and the list doesn't move under the finger
            if (viewModel.canUndoDeletion) UndoBar(onUndo = viewModel::undoDeletion)
        }
    }
}

@Composable
private fun UndoBar(onUndo: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.inverseSurface) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.bookmark_deleted),
                Modifier
                    .weight(1f)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
            TextButton(
                onClick = onUndo,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.inversePrimary),
            ) {
                Text(stringResource(R.string.undo))
            }
        }
    }
}

@Composable
private fun BookmarkForm(viewModel: BookmarksViewModel) {
    val focusManager = LocalFocusManager.current
    val titleField = @Composable { modifier: Modifier ->
        BookmarkField(
            name = stringResource(R.string.title),
            value = viewModel.title,
            onValueChange = { viewModel.title = it },
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Next,
            ),
            modifier = modifier,
        )
    }
    val addressField = @Composable { modifier: Modifier ->
        BookmarkField(
            name = stringResource(R.string.address),
            value = viewModel.address,
            onValueChange = { viewModel.address = it },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
            modifier = modifier,
        )
    }
    val saveButton = @Composable {
        Button(onClick = { if (viewModel.save()) focusManager.clearFocus() }) {
            Text(stringResource(R.string.save))
        }
        if (viewModel.isInvalid) {
            Text(stringResource(R.string.invalid_bookmark), color = MaterialTheme.colorScheme.error)
        }
    }

    val modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
    if (LocalWindowInfo.current.containerDpSize.width >= 600.dp) {
        // On a single line, to leave some height to the list on a phone in landscape
        FormRow(modifier) {
            titleField(Modifier.weight(1f))
            addressField(Modifier.weight(1f))
            saveButton()
        }
    } else {
        Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            titleField(Modifier.fillMaxWidth())
            addressField(Modifier.fillMaxWidth())
            FormRow { saveButton() }
        }
    }
}

@Composable
private fun FormRow(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        content = content,
    )
}

@Composable
private fun BookmarkField(
    name: String,
    value: String,
    onValueChange: (String) -> Unit,
    keyboardOptions: KeyboardOptions,
    modifier: Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.semantics { contentDescription = name },
        // The content description already tells the name to the screen readers
        label = { Text(name, Modifier.clearAndSetSemantics {}) },
        singleLine = true,
        keyboardOptions = keyboardOptions,
    )
}

@Composable
private fun BookmarkList(
    bookmarks: List<Bookmark>,
    search: String,
    onToggleFavorite: (Bookmark) -> Unit,
    onDelete: (Bookmark) -> Unit,
    modifier: Modifier,
) {
    val shown = remember(bookmarks, search) { bookmarks.toShow(search) }
    val listState = rememberLazyListState()

    // Makes a new bookmark visible: it may be out of the screen, below the favorites
    val newestId = bookmarks.maxOfOrNull { it.id } ?: 0
    var lastNewestId by rememberSaveable { mutableStateOf(newestId) }
    LaunchedEffect(newestId) {
        if (newestId > lastNewestId) {
            lastNewestId = newestId
            val index = shown.indexOfFirst { it.id == newestId }
            if (index >= 0 && !listState.isFullyVisible(index)) listState.scrollToItem(index)
        }
    }

    // Another search gives another list: show its start
    var lastSearch by rememberSaveable { mutableStateOf(search) }
    LaunchedEffect(search) {
        if (search != lastSearch) {
            lastSearch = search
            listState.scrollToItem(0)
        }
    }

    LazyColumn(modifier.fillMaxWidth(), listState) {
        // No keys: with them, the list would scroll to follow a bookmark that moves when its favorite button is pressed
        items(shown) { bookmark ->
            BookmarkRow(
                bookmark,
                onToggleFavorite = { onToggleFavorite(bookmark) },
                onDelete = { onDelete(bookmark) },
            )
            HorizontalDivider()
        }
    }
}

private fun LazyListState.isFullyVisible(index: Int): Boolean =
    layoutInfo.visibleItemsInfo.any {
        it.index == index &&
            it.offset >= layoutInfo.viewportStartOffset &&
            it.offset + it.size <= layoutInfo.viewportEndOffset
    }

@Composable
private fun BookmarkRow(bookmark: Bookmark, onToggleFavorite: () -> Unit, onDelete: () -> Unit) {
    Row(
        Modifier.padding(start = 16.dp, top = 8.dp, end = 4.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(bookmark.title, style = MaterialTheme.typography.bodyLarge)
            Text(
                bookmark.address,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        BookmarkButton(
            icon = if (bookmark.favorite) R.drawable.ic_star else R.drawable.ic_star_outline,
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
    IconButton(onClick, Modifier.semantics { contentDescription = description }) {
        Icon(painterResource(icon), contentDescription = null)
    }
}
