package com.example.bookmarks

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels

class MainActivity : ComponentActivity() {

    private val viewModel: BookmarksViewModel by viewModels { BookmarksViewModel.Factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // The intent comes again when the screen is re-created, or reopened from the recent applications.
        // Its content has then already been received.
        val isFromHistory = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (savedInstanceState == null && !isFromHistory) {
            receiveDraft(intent)
        }
        setContent {
            BookmarksTheme {
                BookmarksScreen(viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        receiveDraft(intent)
    }

    /** Fills the fields with the shared text, or with the link, that opens the screen. */
    private fun receiveDraft(intent: Intent) {
        val link = intent.data
        when {
            intent.action == Intent.ACTION_SEND -> viewModel.propose(
                draftFromSharedText(
                    text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString(),
                    subject = intent.getCharSequenceExtra(Intent.EXTRA_SUBJECT)?.toString(),
                )
            )
            intent.action == Intent.ACTION_VIEW && link?.scheme == "bookmarks" && link.host == "add" ->
                viewModel.propose(draftFromLink(link.toString()))
        }
    }
}
