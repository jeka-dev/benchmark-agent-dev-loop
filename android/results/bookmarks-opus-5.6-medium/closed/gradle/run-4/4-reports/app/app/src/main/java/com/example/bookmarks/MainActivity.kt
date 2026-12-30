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
        // A recreated activity, or one reopened from the recent apps, gets its old intent again:
        // what it holds was already received.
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
        setIntent(intent)
        receive(intent)
    }

    private fun receive(intent: Intent) {
        when (intent.action) {
            Intent.ACTION_SEND -> receiveSharedText(intent)
            Intent.ACTION_VIEW -> intent.data?.let(::receiveLink)
        }
    }

    private fun receiveSharedText(intent: Intent) {
        // Read as CharSequence: the text can be a styled one.
        val text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString().orEmpty()
        viewModel.fillForm(
            title = intent.getCharSequenceExtra(Intent.EXTRA_SUBJECT)?.toString(),
            address = findFirstAddress(text),
        )
    }

    /** Receives a link `bookmarks://add?title=...&url=...`. */
    private fun receiveLink(link: Uri) {
        // An explicit intent does not go through the intent filter: it can hold any other link.
        val isAdd = link.scheme.equals("bookmarks", ignoreCase = true) &&
            link.host.equals("add", ignoreCase = true)
        if (!isAdd) return
        viewModel.fillForm(
            title = link.getQueryParameter("title"),
            address = link.getQueryParameter("url"),
        )
    }
}
