package com.example.bookmarks

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import kotlinx.coroutines.delay

private const val UNDO_MILLIS = 10_000L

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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookmarksScreen(viewModel: BookmarksViewModel) {
    val listState = rememberLazyListState()
    LaunchedEffect(viewModel.filledCount) {
        if (viewModel.filledCount > 0) listState.scrollToItem(0)
    }

    // Otherwise the list would follow the bookmark which is the first one on the screen,
    // when this one moves, or when another one comes back just above it.
    fun keepScrollPosition() = listState.requestScrollToItem(
        listState.firstVisibleItemIndex,
        listState.firstVisibleItemScrollOffset,
    )

    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.app_name)) }) },
        snackbarHost = {
            UndoBar(
                deletions = viewModel.deletions,
                onUndo = {
                    keepScrollPosition()
                    viewModel.undoDeletion()
                },
                onTimeout = viewModel::forgetDeletions,
            )
        },
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { padding ->
        // The form scrolls with the list, which leaves room for both on a short screen.
        LazyColumn(
            state = listState,
            contentPadding = padding,
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "form") {
                BookmarkForm(viewModel)
            }
            item(key = "search") {
                SearchField(viewModel)
            }
            items(viewModel.shownBookmarks, key = { it.id }) { bookmark ->
                HorizontalDivider()
                BookmarkRow(
                    bookmark = bookmark,
                    onToggleFavorite = {
                        keepScrollPosition()
                        viewModel.toggleFavorite(bookmark)
                    },
                    onDelete = { viewModel.delete(bookmark) },
                )
            }
            if (viewModel.deletions.isNotEmpty()) {
                // Lets the last bookmarks be scrolled above the bar.
                item(key = "undo") {
                    Spacer(Modifier.height(80.dp))
                }
            }
        }
    }
}

/** Proposes to undo the last of the [deletions], for a while. */
@Composable
private fun UndoBar(deletions: List<Deletion>, onUndo: () -> Unit, onTimeout: () -> Unit) {
    val last = deletions.lastOrNull() ?: return
    val accessibilityManager = LocalAccessibilityManager.current
    LaunchedEffect(deletions) {
        // Longer for the users who asked the system for more time to act.
        delay(
            accessibilityManager?.calculateRecommendedTimeoutMillis(
                originalTimeoutMillis = UNDO_MILLIS,
                containsText = true,
                containsControls = true,
            ) ?: UNDO_MILLIS
        )
        onTimeout()
    }
    Snackbar(
        action = {
            TextButton(
                onClick = onUndo,
                colors = ButtonDefaults.textButtonColors(contentColor = SnackbarDefaults.actionColor),
            ) {
                Text(stringResource(R.string.undo))
            }
        },
        modifier = Modifier
            .padding(12.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Text(
            text = stringResource(R.string.deleted_bookmark, last.bookmark.title),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun BookmarkForm(viewModel: BookmarksViewModel) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(16.dp),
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
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Uri,
                imeAction = ImeAction.Done,
            ),
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(onClick = viewModel::save) {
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
}

@Composable
private fun SearchField(viewModel: BookmarksViewModel) {
    FormField(
        name = stringResource(R.string.search),
        value = viewModel.search,
        onValueChange = { viewModel.search = it },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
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
        label = { Text(name) },
        singleLine = true,
        keyboardOptions = keyboardOptions,
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = name },
    )
}

@Composable
private fun BookmarkRow(
    bookmark: Bookmark,
    onToggleFavorite: () -> Unit,
    onDelete: () -> Unit,
) {
    val favoriteDescription = stringResource(
        if (bookmark.isFavorite) R.string.unfavorite_bookmark else R.string.favorite_bookmark,
        bookmark.title,
    )
    val deleteDescription = stringResource(R.string.delete_bookmark, bookmark.title)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(start = 16.dp, top = 8.dp, end = 4.dp, bottom = 8.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(bookmark.title, style = MaterialTheme.typography.bodyLarge)
            Text(
                bookmark.address,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(
            onClick = onToggleFavorite,
            modifier = Modifier.semantics { contentDescription = favoriteDescription },
        ) {
            Icon(
                painterResource(
                    if (bookmark.isFavorite) R.drawable.ic_star else R.drawable.ic_star_outline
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
