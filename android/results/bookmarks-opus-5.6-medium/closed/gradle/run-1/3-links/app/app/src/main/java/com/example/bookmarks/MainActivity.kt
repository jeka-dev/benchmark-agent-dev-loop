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
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // What was already received must not come back when the screen is recreated or reopened from
        // the recent applications.
        val fromHistory = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (savedInstanceState == null && !fromHistory) receive(intent)
        setContent {
            BookmarksTheme {
                BookmarksScreen(viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        receive(intent)
    }

    private fun receive(intent: Intent) {
        when (intent.action) {
            Intent.ACTION_SEND -> receiveSharedText(intent)
            Intent.ACTION_VIEW -> intent.data?.let(::receiveLink)
        }
    }

    private fun receiveSharedText(intent: Intent) {
        // Read as CharSequence: the text may be styled.
        val text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
        viewModel.fill(
            title = intent.getCharSequenceExtra(Intent.EXTRA_SUBJECT)?.toString(),
            address = text?.let(::firstWebAddress),
        )
    }

    /** Receives `bookmarks://add?title=...&url=...`. */
    private fun receiveLink(link: Uri) {
        // An explicit intent doesn't go through the intent filter: it may hold any other link.
        if (link.scheme != "bookmarks" || link.host != "add") return
        viewModel.fill(
            title = link.getQueryParameter("title"),
            address = link.getQueryParameter("url"),
        )
    }
}
