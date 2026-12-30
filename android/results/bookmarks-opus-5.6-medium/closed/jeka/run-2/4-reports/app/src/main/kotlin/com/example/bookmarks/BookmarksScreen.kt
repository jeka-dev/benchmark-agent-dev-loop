package com.example.bookmarks

import android.os.Build
import androidx.annotation.DrawableRes
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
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
import androidx.compose.ui.unit.dp

@Composable
fun BookmarksTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val context = LocalContext.current
    val colors = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> darkColorScheme()
        else -> lightColorScheme()
    }
    MaterialTheme(colorScheme = colors, content = content)
}

@Composable
fun BookmarksScreen(viewModel: BookmarksViewModel) {
    val listState = rememberLazyListState()
    val focusManager = LocalFocusManager.current

    Surface(Modifier.fillMaxSize()) {
        Box(Modifier.safeDrawingPadding()) {
            Column {
                BookmarkForm(
                    viewModel = viewModel,
                    onSave = {
                        val id = viewModel.save()
                        if (id != null) {
                            // Closes the keyboard and shows the new bookmark, unless the search excludes it.
                            focusManager.clearFocus()
                            val index = viewModel.shownBookmarks.indexOfFirst { it.id == id }
                            if (index >= 0) listState.requestScrollToItem(index)
                        }
                    },
                )
                HorizontalDivider()
                InputField(
                    name = stringResource(R.string.search),
                    value = viewModel.search,
                    onValueChange = {
                        viewModel.search = it
                        listState.requestScrollToItem(0)
                    },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                )
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    state = listState,
                    // Lets the last bookmark scroll above the undo bar.
                    contentPadding = PaddingValues(bottom = if (viewModel.canUndo) 72.dp else 0.dp),
                ) {
                    items(viewModel.shownBookmarks, key = { it.id }) { bookmark ->
                        BookmarkRow(
                            bookmark,
                            onToggleFavorite = {
                                viewModel.toggleFavorite(bookmark)
                                // Without this, the list would scroll to follow its first visible bookmark.
                                listState.requestScrollToItem(
                                    listState.firstVisibleItemIndex,
                                    listState.firstVisibleItemScrollOffset,
                                )
                            },
                            onDelete = { viewModel.delete(bookmark) },
                        )
                    }
                }
            }
            if (viewModel.canUndo) {
                UndoBar(
                    onUndo = {
                        val id = viewModel.undoDelete()
                        listState.requestScrollToShow(viewModel.shownBookmarks.indexOfFirst { it.id == id })
                    },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }
    }
}

/** Scrolls to the item that was just inserted at this index, unless it appears between those already visible. */
private fun LazyListState.requestScrollToShow(index: Int) {
    val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
    if (index >= 0 && (index <= firstVisibleItemIndex || index > lastVisible)) requestScrollToItem(index)
}

@Composable
private fun UndoBar(onUndo: () -> Unit, modifier: Modifier) {
    Snackbar(
        modifier = modifier.padding(8.dp).semantics { liveRegion = LiveRegionMode.Polite },
        action = {
            TextButton(onUndo, colors = ButtonDefaults.textButtonColors(contentColor = SnackbarDefaults.actionColor)) {
                Text(stringResource(R.string.undo))
            }
        },
    ) {
        Text(stringResource(R.string.bookmark_deleted))
    }
}

@Composable
private fun BookmarkForm(viewModel: BookmarksViewModel, onSave: () -> Unit) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Side by side when there is room, to leave some height to the list in landscape.
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val fieldModifier = Modifier.weight(1f).widthIn(min = 280.dp)
            InputField(
                name = stringResource(R.string.title),
                value = viewModel.title,
                onValueChange = { viewModel.title = it },
                modifier = fieldModifier,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Next,
                ),
            )
            InputField(
                name = stringResource(R.string.address),
                value = viewModel.address,
                onValueChange = { viewModel.address = it },
                modifier = fieldModifier,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
            )
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(onClick = onSave) {
                Text(stringResource(R.string.save))
            }
            if (viewModel.invalid) {
                Text(stringResource(R.string.invalid_bookmark), color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun InputField(
    name: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier,
    keyboardOptions: KeyboardOptions,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.semantics { contentDescription = name },
        label = { Text(name) },
        singleLine = true,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
    )
}

@Composable
private fun BookmarkRow(bookmark: Bookmark, onToggleFavorite: () -> Unit, onDelete: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, top = 8.dp, end = 4.dp, bottom = 8.dp),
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
                if (bookmark.favorite) R.string.unfavorite else R.string.favorite,
                bookmark.title,
            ),
            onClick = onToggleFavorite,
        )
        RowButton(R.drawable.ic_delete, stringResource(R.string.delete, bookmark.title), onDelete)
    }
}

@Composable
private fun RowButton(@DrawableRes icon: Int, description: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.semantics { contentDescription = description }) {
        Icon(painterResource(icon), contentDescription = null)
    }
}
