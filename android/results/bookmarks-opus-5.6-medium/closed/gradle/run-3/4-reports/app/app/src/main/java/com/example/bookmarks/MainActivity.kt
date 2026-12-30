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
        // The intent comes again when the activity is recreated, or reopened from the recent
        // applications: its content has already been received.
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
            // Read as CharSequence, since the text shared may be a styled one.
            Intent.ACTION_SEND -> viewModel.receiveText(
                subject = intent.getCharSequenceExtra(Intent.EXTRA_SUBJECT)?.toString(),
                text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString(),
            )
            Intent.ACTION_VIEW -> {
                // An explicit intent may hold any link, whatever the intent filter.
                val link = intent.data?.takeIf { it.scheme == "bookmarks" && it.host == "add" } ?: return
                viewModel.receiveLink(
                    title = link.getQueryParameter("title"),
                    url = link.getQueryParameter("url"),
                )
            }
        }
    }
}
