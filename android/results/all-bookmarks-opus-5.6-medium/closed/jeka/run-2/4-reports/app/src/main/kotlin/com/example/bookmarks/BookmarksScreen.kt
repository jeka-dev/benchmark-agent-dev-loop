package com.example.bookmarks

import androidx.annotation.DrawableRes
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalAccessibilityManager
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay

private const val UNDO_MILLIS = 10_000L

@Composable
fun BookmarksScreen(viewModel: BookmarksViewModel) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
        Scaffold(
            snackbarHost = { UndoBar(viewModel) },
            contentWindowInsets = WindowInsets.safeDrawing,
        ) { insets ->
            Column(Modifier.fillMaxSize().padding(insets).padding(horizontal = 16.dp)) {
                BookmarkForm(viewModel)
                SearchField(viewModel)
                BookmarkList(viewModel, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun UndoBar(viewModel: BookmarksViewModel) {
    val deleted = viewModel.deleted
    val last = deleted.lastOrNull() ?: return

    // Starts again at each deletion. Longer for those who asked Android for more time to act
    val accessibility = LocalAccessibilityManager.current
    LaunchedEffect(deleted) {
        delay(
            accessibility?.calculateRecommendedTimeoutMillis(UNDO_MILLIS, containsText = true, containsControls = true)
                ?: UNDO_MILLIS
        )
        viewModel.forgetDeleted()
    }

    Snackbar(
        modifier = Modifier.padding(12.dp).semantics { liveRegion = LiveRegionMode.Polite },
        action = {
            TextButton(onClick = viewModel::undoDelete) {
                Text(stringResource(R.string.undo), color = SnackbarDefaults.actionContentColor)
            }
        },
    ) {
        Text(
            stringResource(R.string.deleted, last.bookmark.title),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun BookmarkForm(viewModel: BookmarksViewModel) {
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
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
    )
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Button(onClick = viewModel::save) { Text(stringResource(R.string.save)) }
        if (viewModel.invalid) {
            Text(stringResource(R.string.invalid_bookmark), color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun SearchField(viewModel: BookmarksViewModel) {
    val focusManager = LocalFocusManager.current
    Field(
        name = stringResource(R.string.search),
        value = viewModel.search,
        onValueChange = { viewModel.search = it },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        // Hides the keyboard, which covers a part of the results
        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
    )
}

@Composable
private fun Field(
    name: String,
    value: String,
    onValueChange: (String) -> Unit,
    keyboardOptions: KeyboardOptions,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = name },
        label = { Text(name) },
        singleLine = true,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
    )
}

@Composable
private fun BookmarkList(viewModel: BookmarksViewModel, modifier: Modifier) {
    val all by viewModel.bookmarks.collectAsStateWithLifecycle()
    val search = viewModel.search
    val shown = remember(all, search) { bookmarksToShow(all, search) }
    val listState = rememberLazyListState()

    // Shows the results from the first one
    var lastSearch by rememberSaveable { mutableStateOf(search) }
    LaunchedEffect(search) {
        if (search != lastSearch) {
            lastSearch = search
            listState.scrollToItem(0)
        }
    }

    // Shows the bookmark just saved, which can be below many favorites
    val justSavedId = viewModel.justSavedId
    LaunchedEffect(justSavedId, all) {
        if (justSavedId == null || all.none { it.id == justSavedId }) return@LaunchedEffect
        val index = shown.indexOfFirst { it.id == justSavedId }
        if (index >= 0 && listState.layoutInfo.visibleItemsInfo.none { it.index == index }) {
            listState.scrollToItem(index)
        }
        viewModel.justSavedIsShown()
    }

    // No key: the list would follow the first visible bookmark when it moves to, or from, the favorites
    // The last bookmarks can be scrolled above the undo bar
    val bottom = if (viewModel.deleted.isEmpty()) 0.dp else 80.dp
    LazyColumn(modifier.fillMaxWidth(), state = listState, contentPadding = PaddingValues(bottom = bottom)) {
        items(shown) { bookmark ->
            BookmarkRow(
                bookmark,
                onToggleFavorite = { viewModel.toggleFavorite(bookmark) },
                onDelete = { viewModel.delete(bookmark) },
            )
            HorizontalDivider()
        }
    }
}

@Composable
private fun BookmarkRow(bookmark: Bookmark, onToggleFavorite: () -> Unit, onDelete: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(bookmark.title, style = MaterialTheme.typography.titleMedium)
            Text(
                bookmark.address,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        RowButton(
            icon = if (bookmark.favorite) R.drawable.ic_star else R.drawable.ic_star_outline,
            description = stringResource(
                if (bookmark.favorite) R.string.unfavorite else R.string.favorite,
                bookmark.title,
            ),
            onClick = onToggleFavorite,
        )
        RowButton(
            icon = R.drawable.ic_delete,
            description = stringResource(R.string.delete, bookmark.title),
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
