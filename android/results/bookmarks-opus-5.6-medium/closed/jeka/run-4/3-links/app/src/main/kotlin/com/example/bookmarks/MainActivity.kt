package com.example.bookmarks

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels

class MainActivity : ComponentActivity() {

    private val viewModel by viewModels<BookmarksViewModel>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // When the screen is restored, or reopened from the recent applications, the text or the link was already received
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
        when (intent.action) {
            Intent.ACTION_SEND -> viewModel.fill(
                title = intent.getCharSequenceExtra(Intent.EXTRA_SUBJECT)?.toString(),
                address = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.let { firstAddress(it.toString()) },
            )
            Intent.ACTION_VIEW -> {
                // An opaque URI, as `bookmarks:add`, has no parameters
                val link = intent.data?.takeIf { it.isHierarchical } ?: return
                viewModel.fill(title = link.getQueryParameter("title"), address = link.getQueryParameter("url"))
            }
        }
    }
}
