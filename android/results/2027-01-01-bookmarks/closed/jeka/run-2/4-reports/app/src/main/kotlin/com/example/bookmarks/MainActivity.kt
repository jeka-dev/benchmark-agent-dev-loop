package com.example.bookmarks

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle

class MainActivity : ComponentActivity() {

    private val viewModel: BookmarksViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // A restored screen, or one reopened from the recent applications, gets again an intent already handled.
        val fromHistory = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (savedInstanceState == null && !fromHistory) receiveDraft(intent)

        setContent {
            MaterialTheme(if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
                val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
                BookmarksScreen(
                    title = viewModel.title,
                    onTitleChange = { viewModel.title = it },
                    address = viewModel.address,
                    onAddressChange = { viewModel.address = it },
                    invalid = viewModel.invalid,
                    onSave = viewModel::save,
                    search = viewModel.search,
                    onSearchChange = { viewModel.search = it },
                    bookmarks = remember(bookmarks, viewModel.search) {
                        bookmarksToShow(bookmarks, viewModel.search)
                    },
                    onToggleFavorite = viewModel::toggleFavorite,
                    onDelete = viewModel::delete,
                    deletions = viewModel.deletions,
                    onUndo = viewModel::undo,
                    onUndoExpired = viewModel::forget,
                    fieldsToShow = viewModel.fieldsToShow,
                    onFieldsShown = viewModel::fieldsShown,
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        receiveDraft(intent)
    }

    private fun receiveDraft(intent: Intent) {
        val draft = when (intent.action) {
            Intent.ACTION_SEND -> draftFromSharedText(
                text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString(),
                subject = intent.getCharSequenceExtra(Intent.EXTRA_SUBJECT)?.toString(),
            )
            Intent.ACTION_VIEW -> intent.data?.let(::draftFromLink)
            else -> null
        }
        draft?.let(viewModel::propose)
    }

    /** The content of a link `bookmarks://add?title=...&url=...`, or `null` for another link. */
    private fun draftFromLink(link: Uri): BookmarkDraft? {
        if (link.scheme != "bookmarks" || link.host != "add") return null
        return BookmarkDraft(
            title = link.getQueryParameter("title").orEmpty(),
            address = link.getQueryParameter("url").orEmpty(),
        )
    }
}
