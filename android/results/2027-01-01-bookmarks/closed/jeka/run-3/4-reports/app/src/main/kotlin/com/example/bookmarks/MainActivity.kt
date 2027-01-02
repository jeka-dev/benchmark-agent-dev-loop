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
        // Not when the screen is recreated, nor reopened from the recent applications: it was already received
        val fromHistory = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (savedInstanceState == null && !fromHistory) {
            receive(intent)
        }
        setContent { BookmarksScreen(viewModel) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        receive(intent)
    }

    private fun receive(intent: Intent) {
        when (intent.action) {
            Intent.ACTION_SEND -> viewModel.receiveText(
                subject = intent.getCharSequenceExtra(Intent.EXTRA_SUBJECT)?.toString(),
                text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString(),
            )
            Intent.ACTION_VIEW -> intent.data?.let(::receiveLink)
        }
    }

    /** A link `bookmarks://add?title=...&url=...`. */
    private fun receiveLink(link: Uri) {
        if (link.isHierarchical && link.scheme == "bookmarks" && link.host == "add") {
            viewModel.fill(
                title = link.getQueryParameter("title").orEmpty(),
                address = link.getQueryParameter("url").orEmpty(),
            )
        }
    }
}
