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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.LiveRegionMode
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
    val listState = rememberLazyListState()
    ShowNewBookmark(newestId = bookmarks.maxOfOrNull { it.id } ?: 0, visible, listState)
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
        // safeDrawing includes the keyboard, so that the end of the list stays reachable when it is open.
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { if (viewModel.canUndo) UndoBar(onUndo = viewModel::undo) },
        ) { padding ->
            Column(
                modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Field(
                    label = stringResource(R.string.title),
                    value = viewModel.title,
                    onValueChange = { viewModel.title = it },
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Next,
                    ),
                )
                Field(
                    label = stringResource(R.string.address),
                    value = viewModel.address,
                    onValueChange = { viewModel.address = it },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Button(onClick = viewModel::save) { Text(stringResource(R.string.save)) }
                    if (viewModel.invalid) {
                        Text(stringResource(R.string.invalid_bookmark), color = MaterialTheme.colorScheme.error)
                    }
                }
                Field(
                    label = stringResource(R.string.search),
                    value = viewModel.search,
                    onValueChange = {
                        viewModel.search = it
                        listState.requestScrollToItem(0)
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                )
                // No key: the list keeps its position, instead of following a bookmark that becomes a favorite.
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    state = listState,
                    // The end of the list can be scrolled above the undo bar.
                    contentPadding = PaddingValues(bottom = if (viewModel.canUndo) 72.dp else 0.dp),
                ) {
                    items(visible) { bookmark ->
                        BookmarkRow(
                            bookmark,
                            onToggleFavorite = { viewModel.toggleFavorite(bookmark) },
                            onDelete = { viewModel.delete(bookmark) },
                        )
                        HorizontalDivider()
                    }
                }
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
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = keyboardOptions,
    )
}

/** Scrolls to a bookmark just saved, if it is out of sight: it can be below many favorites. */
@Composable
private fun ShowNewBookmark(newestId: Long, visible: List<Bookmark>, listState: LazyListState) {
    var shownId by rememberSaveable { mutableLongStateOf(0) }
    LaunchedEffect(newestId) {
        if (newestId <= shownId) return@LaunchedEffect
        val isFirstLoad = shownId == 0L
        shownId = newestId
        val index = visible.indexOfFirst { it.id == newestId }
        if (isFirstLoad || index < 0) return@LaunchedEffect
        withFrameNanos {} // The layout has now the new bookmark.
        val layout = listState.layoutInfo
        val isInSight = layout.visibleItemsInfo.any {
            it.index == index && it.offset >= layout.viewportStartOffset && it.offset + it.size <= layout.viewportEndOffset
        }
        if (!isInSight) listState.scrollToItem(index)
    }
}

@Composable
private fun UndoBar(onUndo: () -> Unit) {
    Snackbar(
        modifier = Modifier.padding(12.dp).semantics { liveRegion = LiveRegionMode.Polite },
        action = {
            TextButton(
                onClick = onUndo,
                colors = ButtonDefaults.textButtonColors(contentColor = SnackbarDefaults.actionColor),
            ) { Text(stringResource(R.string.undo)) }
        },
    ) { Text(stringResource(R.string.bookmark_deleted)) }
}

@Composable
private fun BookmarkRow(bookmark: Bookmark, onToggleFavorite: () -> Unit, onDelete: () -> Unit) {
    Row(modifier = Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(bookmark.title, style = MaterialTheme.typography.titleMedium)
            Text(bookmark.address, style = MaterialTheme.typography.bodyMedium)
        }
        if (bookmark.favorite) {
            ActionButton(R.drawable.ic_star, stringResource(R.string.unfavorite_bookmark, bookmark.title), onToggleFavorite)
        } else {
            ActionButton(R.drawable.ic_star_outline, stringResource(R.string.favorite_bookmark, bookmark.title), onToggleFavorite)
        }
        ActionButton(R.drawable.ic_delete, stringResource(R.string.delete_bookmark, bookmark.title), onDelete)
    }
}

@Composable
private fun ActionButton(@DrawableRes icon: Int, description: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.semantics { contentDescription = description }) {
        Icon(painterResource(icon), contentDescription = null)
    }
}
