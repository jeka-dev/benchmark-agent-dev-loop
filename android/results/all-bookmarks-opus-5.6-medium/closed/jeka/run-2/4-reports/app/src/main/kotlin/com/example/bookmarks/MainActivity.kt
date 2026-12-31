package com.example.bookmarks

import android.content.Intent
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
        // Otherwise the screen is re-created, and the fields keep what the user did since the text was shared
        if (savedInstanceState == null) receive(intent)
        setContent { BookmarksScreen(viewModel) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        receive(intent)
    }

    private fun receive(intent: Intent) {
        // The recent apps screen sends the last intent again
        val fromHistory = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (fromHistory) return
        when (intent.action) {
            Intent.ACTION_SEND -> viewModel.receiveText(
                subject = intent.getCharSequenceExtra(Intent.EXTRA_SUBJECT)?.toString(),
                text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString(),
            )
            Intent.ACTION_VIEW -> intent.data?.takeIf { it.scheme == "bookmarks" && it.host == "add" }?.let {
                viewModel.receiveLink(title = it.getQueryParameter("title"), url = it.getQueryParameter("url"))
            }
        }
    }
}
