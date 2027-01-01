package com.example.bookmarks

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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookmarksScreen(
    title: String,
    onTitleChange: (String) -> Unit,
    address: String,
    onAddressChange: (String) -> Unit,
    invalid: Boolean,
    onSave: () -> Unit,
    search: String,
    onSearchChange: (String) -> Unit,
    bookmarks: List<Bookmark>,
    onToggleFavorite: (Bookmark) -> Unit,
    onDelete: (Bookmark) -> Unit,
) {
    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.app_name)) }) },
    ) { insets ->
        // The form scrolls with the list, to stay usable on a low screen with the keyboard open.
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(insets)
                .consumeWindowInsets(insets)
                .imePadding(),
        ) {
            item(key = "form") {
                BookmarkForm(title, onTitleChange, address, onAddressChange, invalid, onSave)
            }
            item(key = "search") {
                BookmarkField(
                    label = stringResource(R.string.search),
                    value = search,
                    onValueChange = onSearchChange,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                )
            }
            items(bookmarks, key = { it.id }) { bookmark ->
                BookmarkRow(
                    bookmark = bookmark,
                    onToggleFavorite = { onToggleFavorite(bookmark) },
                    onDelete = { onDelete(bookmark) },
                )
            }
        }
    }
}

@Composable
private fun BookmarkForm(
    title: String,
    onTitleChange: (String) -> Unit,
    address: String,
    onAddressChange: (String) -> Unit,
    invalid: Boolean,
    onSave: () -> Unit,
) {
    Column(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        BookmarkField(
            label = stringResource(R.string.title),
            value = title,
            onValueChange = onTitleChange,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Next,
            ),
        )
        BookmarkField(
            label = stringResource(R.string.address),
            value = address,
            onValueChange = onAddressChange,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Uri,
                imeAction = ImeAction.Done,
            ),
        )
        if (invalid) {
            Text(
                text = stringResource(R.string.invalid_bookmark),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        Button(onClick = onSave, modifier = Modifier.align(Alignment.End)) {
            Text(stringResource(R.string.save))
        }
    }
}

@Composable
private fun BookmarkField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    keyboardOptions: KeyboardOptions,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = keyboardOptions,
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = label },
    )
}

@Composable
private fun BookmarkRow(bookmark: Bookmark, onToggleFavorite: () -> Unit, onDelete: () -> Unit) {
    val favoriteDescription = stringResource(
        if (bookmark.favorite) R.string.unfavorite_bookmark else R.string.favorite_bookmark,
        bookmark.title,
    )
    val deleteDescription = stringResource(R.string.delete_bookmark, bookmark.title)
    Column {
        HorizontalDivider()
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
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
            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier.semantics { contentDescription = favoriteDescription },
            ) {
                Icon(
                    painter = painterResource(
                        if (bookmark.favorite) R.drawable.ic_star else R.drawable.ic_star_outline,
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
