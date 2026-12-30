package com.example.bookmarks

import android.content.res.Configuration
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun BookmarksScreen(viewModel: BookmarksViewModel) {
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    MaterialTheme(if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
        Surface(Modifier.fillMaxSize()) {
            if (isLandscape) {
                // Side by side, as there is not enough height for the list under the form
                Row(Modifier.safeDrawingPadding()) {
                    BookmarkForm(viewModel, Modifier.weight(1f).verticalScroll(rememberScrollState()))
                    SearchableList(viewModel, Modifier.weight(1f))
                }
            } else {
                Column(Modifier.safeDrawingPadding()) {
                    BookmarkForm(viewModel)
                    HorizontalDivider()
                    SearchableList(viewModel, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun BookmarkForm(viewModel: BookmarksViewModel, modifier: Modifier = Modifier) {
    val focusManager = LocalFocusManager.current
    Column(
        modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Field(stringResource(R.string.title), viewModel.title, { viewModel.title = it }, KeyboardOptions(imeAction = ImeAction.Next))
        Field(
            stringResource(R.string.address), viewModel.address, { viewModel.address = it },
            KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
        )
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Once saved, the keyboard is closed to show the list
            Button(onClick = { if (viewModel.save()) focusManager.clearFocus() }) {
                Text(stringResource(R.string.save))
            }
            if (viewModel.isInvalid) {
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
private fun Field(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    keyboardOptions: KeyboardOptions,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth().semantics { contentDescription = label },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = keyboardOptions,
    )
}

@Composable
private fun SearchableList(viewModel: BookmarksViewModel, modifier: Modifier) {
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    Column(modifier) {
        Field(
            stringResource(R.string.search), viewModel.search, { viewModel.search = it },
            KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
            Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
        Box(Modifier.weight(1f)) {
            bookmarks?.let { BookmarkList(it, viewModel.search, viewModel::toggleFavorite, viewModel::delete) }
        }
        // Under the list, not over it, to leave the last bookmarks reachable
        viewModel.deletions.lastOrNull()?.let { UndoBar(it.bookmark.title, viewModel::undoDeletion) }
    }
}

@Composable
private fun UndoBar(deletedTitle: String, onUndo: () -> Unit) {
    Snackbar(
        Modifier.padding(8.dp).semantics { liveRegion = LiveRegionMode.Polite },
        action = {
            TextButton(onUndo, colors = ButtonDefaults.textButtonColors(contentColor = SnackbarDefaults.actionColor)) {
                Text(stringResource(R.string.undo))
            }
        },
    ) {
        Text(stringResource(R.string.bookmark_deleted, deletedTitle), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun BookmarkList(
    bookmarks: List<Bookmark>,
    search: String,
    onToggleFavorite: (Bookmark) -> Unit,
    onDelete: (Bookmark) -> Unit,
) {
    val shown = remember(bookmarks, search) { bookmarksToShow(bookmarks, search) }
    val listState = rememberLazyListState()
    KeepUsefulPosition(listState, shown, search, newestId = bookmarks.maxOfOrNull { it.id } ?: 0)
    LazyColumn(Modifier.fillMaxSize(), listState) {
        items(shown, key = { it.id }) { bookmark ->
            BookmarkItem(bookmark, { onToggleFavorite(bookmark) }, { onDelete(bookmark) })
        }
    }
}

/**
 * By default, a list follows its first visible item when this one moves: a bookmark added or marked as favorite would be
 * out of sight, above. Instead, the list stays where it is, shows a bookmark just added, and restarts from the top when
 * the search changes.
 */
@Composable
private fun KeepUsefulPosition(listState: LazyListState, shown: List<Bookmark>, search: String, newestId: Long) {
    var lastSearch by rememberSaveable { mutableStateOf(search) }
    var lastNewestId by rememberSaveable { mutableLongStateOf(newestId) }
    // Not a LaunchedEffect: the position must be requested before the new list is measured
    DisposableEffect(shown, search) {
        val first = listState.firstVisibleItemIndex
        val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
        val added = if (newestId > lastNewestId) shown.indexOfFirst { it.id == newestId } else -1
        when {
            search != lastSearch -> listState.requestScrollToItem(0)
            added >= 0 && (added <= first || added >= last) -> listState.requestScrollToItem(added)
            else -> listState.requestScrollToItem(first, listState.firstVisibleItemScrollOffset)
        }
        lastSearch = search
        lastNewestId = maxOf(lastNewestId, newestId)
        onDispose { }
    }
}

@Composable
private fun BookmarkItem(bookmark: Bookmark, onToggleFavorite: () -> Unit, onDelete: () -> Unit) {
    val favoriteDescription = stringResource(
        if (bookmark.isFavorite) R.string.unfavorite_bookmark else R.string.favorite_bookmark, bookmark.title,
    )
    val deleteDescription = stringResource(R.string.delete_bookmark, bookmark.title)
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(bookmark.title, style = MaterialTheme.typography.titleMedium)
            Text(
                bookmark.address,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        IconButton(onToggleFavorite, Modifier.semantics { contentDescription = favoriteDescription }) {
            Icon(
                painterResource(if (bookmark.isFavorite) R.drawable.ic_star else R.drawable.ic_star_outline),
                contentDescription = null,
            )
        }
        IconButton(onDelete, Modifier.semantics { contentDescription = deleteDescription }) {
            Icon(painterResource(R.drawable.ic_delete), contentDescription = null)
        }
    }
}
