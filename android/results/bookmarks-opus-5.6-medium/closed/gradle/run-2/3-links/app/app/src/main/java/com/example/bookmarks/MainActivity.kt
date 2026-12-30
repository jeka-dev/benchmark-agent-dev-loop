package com.example.bookmarks

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels

class MainActivity : ComponentActivity() {

    private val viewModel: BookmarksViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // The intent comes again when the activity is recreated, or reopened from the
        // recent applications: its content has already been received then.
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
        // Both may be styled texts, which getStringExtra would ignore.
        val text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString().orEmpty()
        val subject = intent.getCharSequenceExtra(Intent.EXTRA_SUBJECT)?.toString().orEmpty()
        viewModel.fill(title = subject, address = firstWebAddress(text).orEmpty())
    }

    /** Receives `bookmarks://add?title=...&url=...`. */
    private fun receiveLink(link: Uri) {
        // An intent which names this activity may hold anything, whatever the manifest says.
        if (link.scheme != "bookmarks" || link.host != "add") return
        viewModel.fill(
            title = link.getQueryParameter("title").orEmpty(),
            address = link.getQueryParameter("url").orEmpty(),
        )
    }
}
