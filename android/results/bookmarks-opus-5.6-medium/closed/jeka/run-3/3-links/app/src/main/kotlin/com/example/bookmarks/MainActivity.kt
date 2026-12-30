package com.example.bookmarks

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels

class MainActivity : ComponentActivity() {

    private val viewModel: BookmarksViewModel by viewModels { BookmarksViewModel.Factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // The intent comes again when the activity is recreated, or reopened from the recent apps:
        // what it brings has already been received.
        val fromHistory = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (savedInstanceState == null && !fromHistory) receive(intent)
        setContent { BookmarksScreen(viewModel) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        receive(intent)
    }

    private fun receive(intent: Intent) {
        val draft = when (intent.action) {
            Intent.ACTION_SEND -> draftOfSharedText(
                text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString(),
                subject = intent.getCharSequenceExtra(Intent.EXTRA_SUBJECT)?.toString(),
            )
            Intent.ACTION_VIEW -> intent.data?.let(::draftOfLink)
            else -> null
        }
        draft?.let(viewModel::fill)
    }

    /** The content of a link `bookmarks://add?title=...&url=...`. */
    private fun draftOfLink(link: Uri): Draft? {
        // Another application can name this activity, and send it any link.
        if (!link.isHierarchical) return null
        return Draft(
            title = link.getQueryParameter("title").orEmpty(),
            address = link.getQueryParameter("url").orEmpty(),
        )
    }
}
