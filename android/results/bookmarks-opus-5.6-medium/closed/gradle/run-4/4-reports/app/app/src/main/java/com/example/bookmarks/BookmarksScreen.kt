package com.example.bookmarks

import android.os.Build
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalContext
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

private const val UNDO_MILLIS = 10_000L

@Composable
fun BookmarksTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val colors = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        dark -> darkColorScheme()
        else -> lightColorScheme()
    }
    MaterialTheme(colorScheme = colors, content = content)
}

@Composable
fun BookmarksScreen(viewModel: BookmarksViewModel) {
    val listState = rememberLazyListState()
    // On a wide and short screen, such as a phone in landscape, side by side fields leave room to the list.
    val isWide = LocalWindowInfo.current.containerDpSize.width >= 600.dp

    Surface(Modifier.fillMaxSize()) {
        Box(Modifier.safeDrawingPadding()) {
            Column {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        maxItemsInEachRow = if (isWide) 2 else 1,
                    ) {
                        FormField(
                            description = stringResource(R.string.title),
                            value = viewModel.title,
                            onValueChange = viewModel::changeTitle,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Sentences,
                                imeAction = ImeAction.Next,
                            ),
                            modifier = Modifier.weight(1f),
                        )
                        FormField(
                            description = stringResource(R.string.address),
                            value = viewModel.address,
                            onValueChange = viewModel::changeAddress,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Uri,
                                imeAction = ImeAction.Done,
                            ),
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Button(
                            onClick = {
                                viewModel.save()?.let { saved ->
                                    listState.requestScrollToShow(viewModel.shownBookmarks.indexOf(saved))
                                }
                            },
                        ) {
                            Text(stringResource(R.string.save))
                        }
                        if (viewModel.isInvalid) {
                            Text(
                                text = stringResource(R.string.invalid_bookmark),
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                            )
                        }
                    }
                }
                HorizontalDivider()
                FormField(
                    description = stringResource(R.string.search),
                    value = viewModel.search,
                    onValueChange = {
                        viewModel.changeSearch(it)
                        listState.requestScrollToItem(0)
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    state = listState,
                    // Lets the last bookmarks scroll out from under the undo bar.
                    contentPadding = PaddingValues(bottom = if (viewModel.deletions.isEmpty()) 0.dp else 88.dp),
                ) {
                    items(viewModel.shownBookmarks, key = Bookmark::id) { bookmark ->
                        BookmarkRow(
                            bookmark = bookmark,
                            onToggleFavorite = {
                                viewModel.toggleFavorite(bookmark)
                                // The list would otherwise follow the bookmark to its new place.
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
            UndoBar(
                deletions = viewModel.deletions,
                onUndo = {
                    viewModel.undoDeletion()?.let { restored ->
                        listState.requestScrollToReveal(viewModel.shownBookmarks.indexOf(restored))
                    }
                },
                onTimeout = viewModel::forgetDeletions,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

/** Offers to undo the latest deletion, then the one before, until no deletion or undo happens for a while. */
@Composable
private fun UndoBar(
    deletions: List<Deletion>,
    onUndo: () -> Unit,
    onTimeout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val latest = deletions.lastOrNull() ?: return
    val accessibilityManager = LocalAccessibilityManager.current
    LaunchedEffect(deletions) {
        // Longer for the users who asked the system for more time to act.
        delay(
            accessibilityManager?.calculateRecommendedTimeoutMillis(
                UNDO_MILLIS,
                containsText = true,
                containsControls = true,
            ) ?: UNDO_MILLIS,
        )
        onTimeout()
    }
    Snackbar(
        modifier = modifier.padding(12.dp),
        action = {
            TextButton(
                onClick = onUndo,
                colors = ButtonDefaults.textButtonColors(contentColor = SnackbarDefaults.actionColor),
            ) {
                Text(stringResource(R.string.undo))
            }
        },
    ) {
        Text(
            text = stringResource(R.string.bookmark_deleted, latest.bookmark.title),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}

/** Leaves the list where it is when the item just inserted at [index] is in view, or goes to it. */
private fun LazyListState.requestScrollToReveal(index: Int) {
    val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
    if (index == -1 || index in firstVisibleItemIndex..lastVisible) {
        // The list would otherwise stay on the item it shows first, and hide one inserted before it.
        requestScrollToItem(firstVisibleItemIndex, firstVisibleItemScrollOffset)
    } else {
        requestScrollToItem(index)
    }
}

/**
 * Goes back to the top of the list, or to the item at [index] when it is too far to be seen from there.
 * A negative [index] stands for an item that is not in the list.
 */
private fun LazyListState.requestScrollToShow(index: Int) {
    val isSeenFromTop = index < layoutInfo.visibleItemsInfo.size - 1
    requestScrollToItem(if (isSeenFromTop) 0 else index.coerceAtLeast(0))
}

@Composable
private fun FormField(
    description: String,
    value: String,
    onValueChange: (String) -> Unit,
    keyboardOptions: KeyboardOptions,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        // The label repeats the content description: only the latter is announced.
        label = { Text(description, Modifier.clearAndSetSemantics {}) },
        singleLine = true,
        keyboardOptions = keyboardOptions,
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = description },
    )
}

@Composable
private fun BookmarkRow(bookmark: Bookmark, onToggleFavorite: () -> Unit, onDelete: () -> Unit) {
    val favoriteDescription = stringResource(
        if (bookmark.isFavorite) R.string.unfavorite_bookmark else R.string.favorite_bookmark,
        bookmark.title,
    )
    val deleteDescription = stringResource(R.string.delete_bookmark, bookmark.title)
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
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(
            onClick = onToggleFavorite,
            modifier = Modifier.semantics { contentDescription = favoriteDescription },
        ) {
            Icon(
                painter = painterResource(
                    if (bookmark.isFavorite) R.drawable.ic_star else R.drawable.ic_star_outline,
                ),
                contentDescription = null,
            )
        }
        IconButton(
            onClick = onDelete,
            modifier = Modifier.semantics { contentDescription = deleteDescription },
        ) {
            Icon(painterResource(R.drawable.ic_delete), contentDescription = null)
        }
    }
}
