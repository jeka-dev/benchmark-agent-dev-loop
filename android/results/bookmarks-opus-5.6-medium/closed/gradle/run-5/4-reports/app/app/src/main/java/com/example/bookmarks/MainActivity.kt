package com.example.bookmarks

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels

class MainActivity : ComponentActivity() {
    private val viewModel by viewModels<BookmarksViewModel> { BookmarksViewModel.Factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // The intent is delivered again when the activity is recreated, or reopened from the
        // recent applications: what was received must not come back over what was done since.
        val isFromHistory = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (savedInstanceState == null && !isFromHistory) receive(intent)
        setContent { BookmarksScreen(viewModel) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        receive(intent)
    }

    private fun receive(intent: Intent) {
        when (intent.action) {
            Intent.ACTION_SEND -> {
                val text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT) ?: ""
                val subject = intent.getCharSequenceExtra(Intent.EXTRA_SUBJECT)
                viewModel.fill(subject?.toString(), firstWebAddress(text.toString()))
            }

            Intent.ACTION_VIEW -> {
                // Only a hierarchical link, one with "://", can be asked for its parameters.
                val link = intent.data?.takeIf { it.isHierarchical } ?: return
                viewModel.fill(link.getQueryParameter("title"), link.getQueryParameter("url"))
            }
        }
    }
}
