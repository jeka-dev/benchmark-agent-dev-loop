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
        // The intent is still there when the activity is recreated, or reopened from the recent apps: receive it once.
        val isReopened = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (savedInstanceState == null && !isReopened) receive(intent)
        setContent { BookmarksTheme { BookmarksScreen(viewModel) } }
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
        // Not getStringExtra, which ignores the styled texts.
        val text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT) ?: return
        viewModel.receive(
            receivedTitle = intent.getCharSequenceExtra(Intent.EXTRA_SUBJECT)?.toString().orEmpty(),
            receivedAddress = findFirstAddress(text.toString()).orEmpty(),
        )
    }

    /** Receives bookmarks://add?title=...&url=... */
    private fun receiveLink(link: Uri) {
        // An explicit intent can bring any link, whatever the intent filter.
        if (link.scheme != "bookmarks" || link.host != "add") return
        viewModel.receive(
            receivedTitle = link.getQueryParameter("title").orEmpty(),
            receivedAddress = link.getQueryParameter("url").orEmpty(),
        )
    }
}
