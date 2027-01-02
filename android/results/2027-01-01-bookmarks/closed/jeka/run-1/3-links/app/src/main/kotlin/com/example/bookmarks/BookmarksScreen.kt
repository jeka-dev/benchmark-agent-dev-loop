package com.example.bookmarks

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookmarksScreen(viewModel: BookmarksViewModel) {
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val shown = remember(bookmarks, viewModel.search) { bookmarks.shownFor(viewModel.search) }
    val listState = rememberLazyListState()

    LaunchedEffect(viewModel.receivedCount) {
        if (viewModel.receivedCount > 0) listState.scrollToItem(0)
    }

    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
        Scaffold(topBar = { TopAppBar(title = { Text(stringResource(R.string.app_name)) }) }) { padding ->
            // The form scrolls with the list: it stays reachable in landscape, with the keyboard open
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding(),
            ) {
                item(key = "form") { BookmarkForm(viewModel) }
                item(key = "search") {
                    Field(
                        name = stringResource(R.string.search),
                        value = viewModel.search,
                        onValueChange = { viewModel.search = it },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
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
}

@Composable
private fun BookmarkForm(viewModel: BookmarksViewModel) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Button(onClick = viewModel::save) { Text(stringResource(R.string.save)) }
            if (viewModel.invalid) {
                Text(stringResource(R.string.invalid_bookmark), color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun Field(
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
        modifier = modifier.fillMaxWidth().semantics { contentDescription = name },
    )
}

@Composable
private fun BookmarkRow(bookmark: Bookmark, onToggleFavorite: () -> Unit, onDelete: () -> Unit) {
    val deleteDescription = stringResource(R.string.delete, bookmark.title)
    val favoriteDescription =
        stringResource(if (bookmark.favorite) R.string.unfavorite else R.string.favorite, bookmark.title)
    HorizontalDivider()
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
        IconButton(
            onClick = onToggleFavorite,
            modifier = Modifier.semantics { contentDescription = favoriteDescription },
        ) {
            Icon(
                painterResource(if (bookmark.favorite) R.drawable.ic_star else R.drawable.ic_star_border),
                contentDescription = null,
            )
        }
        IconButton(onClick = onDelete, modifier = Modifier.semantics { contentDescription = deleteDescription }) {
            Icon(painterResource(R.drawable.ic_delete), contentDescription = null)
        }
    }
}
