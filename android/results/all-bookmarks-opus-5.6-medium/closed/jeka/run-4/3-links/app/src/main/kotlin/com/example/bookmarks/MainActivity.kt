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
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // A recreated activity, or one reopened from the recent applications, has already received its content.
        val isFromHistory = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (savedInstanceState == null && !isFromHistory) receiveContent(intent)
        setContent {
            BookmarksTheme { BookmarksScreen(viewModel) }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        receiveContent(intent)
    }

    private fun receiveContent(intent: Intent) {
        when (intent.action) {
            Intent.ACTION_SEND -> viewModel.receive(
                title = intent.getCharSequenceExtra(Intent.EXTRA_SUBJECT)?.toString(),
                address = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.let { firstWebAddress(it.toString()) },
            )
            Intent.ACTION_VIEW -> {
                val link = intent.data ?: return
                if (link.scheme != "bookmarks" || link.host != "add") return
                viewModel.receive(
                    title = link.getQueryParameter("title"),
                    address = link.getQueryParameter("url"),
                )
            }
        }
    }
}
