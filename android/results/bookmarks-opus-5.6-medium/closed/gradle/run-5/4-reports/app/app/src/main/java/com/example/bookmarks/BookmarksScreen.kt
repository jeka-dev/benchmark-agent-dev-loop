package com.example.bookmarks

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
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
    val allBookmarks by viewModel.bookmarks.collectAsState()
    val search = viewModel.search
    val bookmarks = remember(allBookmarks, search) { bookmarksToShow(allBookmarks, search) }

    BookmarksTheme {
        Scaffold(
            topBar = { TopAppBar(title = { Text(stringResource(R.string.app_name)) }) },
            snackbarHost = { UndoSnackbar(viewModel) },
            // With the keyboard, which would otherwise hide the list and the snackbar.
            contentWindowInsets = ScaffoldDefaults.contentWindowInsets.union(WindowInsets.ime),
        ) { insets ->
            // The form scrolls with the list, to stay reachable when the keyboard leaves little room.
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(insets),
                // Lets the last bookmark scroll above the snackbar.
                contentPadding = PaddingValues(bottom = 80.dp),
            ) {
                item(key = "form") { BookmarkForm(viewModel) }
                item(key = "search") { SearchField(viewModel) }
                items(bookmarks, key = Bookmark::id) { bookmark ->
                    BookmarkRow(
                        bookmark = bookmark,
                        onToggleFavorite = { viewModel.toggleFavorite(bookmark) },
                        onDelete = { viewModel.delete(bookmark) },
                    )
                }
            }
        }
    }
}

/** Offers to undo the latest deletion. */
@Composable
private fun UndoSnackbar(viewModel: BookmarksViewModel) {
    val hostState = remember { SnackbarHostState() }
    val deletion = viewModel.deletions.lastOrNull()
    val message = stringResource(R.string.bookmark_deleted)
    val undo = stringResource(R.string.undo)

    LaunchedEffect(deletion) {
        if (deletion == null) return@LaunchedEffect
        // Long is ten seconds, Short only four.
        when (hostState.showSnackbar(message, undo, duration = SnackbarDuration.Long)) {
            SnackbarResult.ActionPerformed -> viewModel.undo(deletion)
            SnackbarResult.Dismissed -> viewModel.forget(deletion)
        }
    }
    SnackbarHost(hostState)
}

@Composable
private fun BookmarkForm(viewModel: BookmarksViewModel) {
    val focusManager = LocalFocusManager.current
    // Leaving the field closes the keyboard, which would hide the list.
    val save = { if (viewModel.save()) focusManager.clearFocus() }

    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FormField(
            name = stringResource(R.string.title),
            value = viewModel.title,
            onValueChange = viewModel::changeTitle,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Next,
            ),
        )
        FormField(
            name = stringResource(R.string.address),
            value = viewModel.address,
            onValueChange = viewModel::changeAddress,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Uri,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { save() }),
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Button(onClick = { save() }) { Text(stringResource(R.string.save)) }
            if (viewModel.isInvalid) {
                Text(
                    text = stringResource(R.string.invalid_bookmark),
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
private fun SearchField(viewModel: BookmarksViewModel) {
    val focusManager = LocalFocusManager.current

    FormField(
        name = stringResource(R.string.search),
        value = viewModel.search,
        onValueChange = viewModel::changeSearch,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
    )
}

@Composable
private fun FormField(
    name: String,
    value: String,
    onValueChange: (String) -> Unit,
    keyboardOptions: KeyboardOptions,
    modifier: Modifier = Modifier,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth().semantics { contentDescription = name },
        // Silent, because the content description already names the field.
        label = { Text(name, Modifier.clearAndSetSemantics {}) },
        singleLine = true,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
    )
}

@Composable
private fun BookmarkRow(bookmark: Bookmark, onToggleFavorite: () -> Unit, onDelete: () -> Unit) {
    val favoriteDescription = stringResource(
        if (bookmark.isFavorite) R.string.unfavorite_bookmark else R.string.favorite_bookmark,
        bookmark.title,
    )
    val deleteDescription = stringResource(R.string.delete_bookmark, bookmark.title)

    Column {
        HorizontalDivider()
        Row(
            modifier = Modifier.padding(start = 16.dp, top = 8.dp, end = 4.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(bookmark.title, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = bookmark.address,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier.semantics { contentDescription = favoriteDescription },
            ) {
                Icon(
                    painter = painterResource(
                        if (bookmark.isFavorite) R.drawable.ic_star else R.drawable.ic_star_border,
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
}

@Composable
private fun BookmarksTheme(content: @Composable () -> Unit) {
    val isDark = isSystemInDarkTheme()
    val colorScheme = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val context = LocalContext.current
        if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        if (isDark) darkColorScheme() else lightColorScheme()
    }
    MaterialTheme(colorScheme = colorScheme, content = content)
}
