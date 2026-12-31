package com.example.bookmarks

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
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
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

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
    Surface(Modifier.fillMaxSize()) {
        Box(Modifier.windowInsetsPadding(WindowInsets.safeDrawing)) {
            Column {
                Form(
                    modifier = Modifier
                        // Rather than flattening the last field, when the keyboard leaves too little height
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    TitleField(viewModel)
                    AddressField(viewModel)
                    SaveButton(viewModel, listState)
                    SearchField(viewModel, listState)
                }
                HorizontalDivider()
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    state = listState,
                    // The last bookmark can be scrolled above the message
                    contentPadding = PaddingValues(bottom = if (viewModel.deleted.isEmpty()) 0.dp else 72.dp),
                ) {
                    items(viewModel.shownBookmarks, key = { it.id }) { bookmark ->
                        BookmarkRow(
                            bookmark = bookmark,
                            onToggleFavorite = {
                                viewModel.toggleFavorite(bookmark)
                                listState.stay()
                            },
                            onDelete = { viewModel.delete(bookmark) },
                        )
                    }
                }
            }
            UndoMessage(viewModel, listState, Modifier.align(Alignment.BottomCenter))
        }
    }
}

/** Shown for a while after a deletion. After several ones, each press brings one back, the last deleted first. */
@Composable
private fun UndoMessage(viewModel: BookmarksViewModel, listState: LazyListState, modifier: Modifier) {
    val deleted = viewModel.deleted
    if (deleted.isEmpty()) return
    val accessibilityManager = LocalAccessibilityManager.current
    LaunchedEffect(deleted) {
        // Longer for the users who asked Android for more time to act
        delay(
            accessibilityManager?.calculateRecommendedTimeoutMillis(UNDO_MILLIS, containsText = true, containsControls = true)
                ?: UNDO_MILLIS,
        )
        viewModel.forgetDeleted()
    }
    Snackbar(
        modifier = modifier.padding(8.dp).semantics { liveRegion = LiveRegionMode.Polite },
        action = {
            TextButton(
                onClick = {
                    val id = viewModel.undo()
                    listState.revealRestored(viewModel.shownBookmarks.indexOfFirst { it.id == id })
                },
                colors = ButtonDefaults.textButtonColors(contentColor = SnackbarDefaults.actionColor),
            ) {
                Text(stringResource(R.string.undo))
            }
        },
    ) {
        Text(pluralStringResource(R.plurals.deleted, deleted.size, deleted.size))
    }
}

private const val UNDO_MILLIS = 10_000L

/** Without this, the list scrolls to follow its first visible bookmark when the order changes. */
private fun LazyListState.stay() = requestScrollToItem(firstVisibleItemIndex, firstVisibleItemScrollOffset)

/** Scrolls to a bookmark just added, from the top of the list when it is visible from there. */
private fun LazyListState.revealAdded(index: Int) {
    if (index < 0) return // hidden by the search
    val visibleFromTop = index < layoutInfo.visibleItemsInfo.size - 1
    requestScrollToItem(if (visibleFromTop) 0 else index)
}

/** Scrolls to a bookmark just brought back, unless its place is already visible. */
private fun LazyListState.revealRestored(index: Int) {
    if (index < 0) return // hidden by the search
    val lastVisible = firstVisibleItemIndex + layoutInfo.visibleItemsInfo.size - 1
    val visible = index in firstVisibleItemIndex..<lastVisible &&
        (index > firstVisibleItemIndex || firstVisibleItemScrollOffset == 0)
    if (visible) stay() else requestScrollToItem(index)
}

/**
 * Lays out the title, the address, the button and the search: one per line, or two on a wide screen, to leave some
 * height to the list and to the keyboard when the phone is in landscape. It is a single layout, rather than one for each
 * case, so that the field in use keeps the focus when the phone turns.
 */
@Composable
private fun Form(modifier: Modifier, content: @Composable () -> Unit) {
    Layout(content, modifier) { measurables, constraints ->
        val (title, address, save, search) = measurables
        val width = constraints.maxWidth
        val gap = 16.dp.roundToPx()
        val lineGap = 4.dp.roundToPx()
        fun Measurable.withWidth(width: Int) = measure(Constraints.fixedWidth(width.coerceAtLeast(0)))

        val button = save.measure(Constraints(maxWidth = width))
        val lines = if (width >= 600.dp.roundToPx()) {
            val half = (width - gap) / 2
            listOf(
                listOf(title.withWidth(half), address.withWidth(half)),
                listOf(button, search.withWidth(width - button.width - gap)),
            )
        } else {
            listOf(listOf(title.withWidth(width)), listOf(address.withWidth(width)), listOf(button), listOf(search.withWidth(width)))
        }
        val heights = lines.map { line -> line.maxOf { it.height } }
        layout(width, heights.sum() + lineGap * (lines.size - 1)) {
            var y = 0
            lines.zip(heights) { line, height ->
                var x = 0
                line.forEach {
                    it.placeRelative(x, y + (height - it.height) / 2)
                    x += it.width + gap
                }
                y += height + lineGap
            }
        }
    }
}

@Composable
private fun SaveButton(viewModel: BookmarksViewModel, listState: LazyListState) {
    Row(
        modifier = Modifier.padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Button(
            onClick = {
                viewModel.save()?.let { listState.revealAdded(viewModel.shownBookmarks.indexOf(it)) }
            },
        ) {
            Text(stringResource(R.string.save))
        }
        if (viewModel.invalid) {
            Text(
                text = stringResource(R.string.invalid_bookmark),
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun SearchField(viewModel: BookmarksViewModel, listState: LazyListState) {
    Field(
        name = stringResource(R.string.search),
        value = viewModel.search,
        onValueChange = {
            viewModel.search = it
            listState.requestScrollToItem(0)
        },
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
    )
}

@Composable
private fun TitleField(viewModel: BookmarksViewModel) {
    Field(
        name = stringResource(R.string.title),
        value = viewModel.title,
        onValueChange = { viewModel.title = it },
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Sentences,
            imeAction = ImeAction.Next,
        ),
    )
}

@Composable
private fun AddressField(viewModel: BookmarksViewModel) {
    Field(
        name = stringResource(R.string.address),
        value = viewModel.address,
        onValueChange = { viewModel.address = it },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
    )
}

@Composable
private fun Field(
    name: String,
    value: String,
    onValueChange: (String) -> Unit,
    keyboardOptions: KeyboardOptions,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = name },
        label = { Text(name) },
        singleLine = true,
        keyboardOptions = keyboardOptions,
    )
}

@Composable
private fun BookmarkRow(bookmark: Bookmark, onToggleFavorite: () -> Unit, onDelete: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, top = 8.dp, end = 4.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(bookmark.title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = bookmark.address,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = onToggleFavorite) {
            Icon(
                painter = painterResource(if (bookmark.favorite) R.drawable.ic_star else R.drawable.ic_star_border),
                contentDescription = stringResource(
                    if (bookmark.favorite) R.string.unfavorite else R.string.favorite,
                    bookmark.title,
                ),
            )
        }
        IconButton(onClick = onDelete) {
            Icon(
                painter = painterResource(R.drawable.ic_delete),
                contentDescription = stringResource(R.string.delete, bookmark.title),
            )
        }
    }
}
