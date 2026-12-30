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
        // The intent comes again after a rotation, or from the recent applications: the fields were already filled.
        val fromHistory = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (savedInstanceState == null && !fromHistory) fillFields(intent)
        setContent {
            BookmarksTheme {
                BookmarksScreen(viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        fillFields(intent)
    }

    private fun fillFields(intent: Intent) {
        when (intent.action) {
            Intent.ACTION_SEND -> viewModel.fill(
                title = intent.getCharSequenceExtra(Intent.EXTRA_SUBJECT)?.toString(),
                address = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.let { findAddress(it.toString()) },
            )
            Intent.ACTION_VIEW -> {
                val link = intent.data?.takeIf { it.isHierarchical } ?: return
                viewModel.fill(title = link.getQueryParameter("title"), address = link.getQueryParameter("url"))
            }
        }
    }
}
