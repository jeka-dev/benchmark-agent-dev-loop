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
        // Android gives the same intent again when it recreates the screen, or reopens it from the recent
        // applications: its content was already received.
        val fromHistory = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (savedInstanceState == null && !fromHistory) receive(intent)
        setContent {
            BookmarksTheme { BookmarksScreen(viewModel) }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        receive(intent)
    }

    private fun receive(intent: Intent) {
        val draft = when (intent.action) {
            Intent.ACTION_SEND -> sharedDraft(intent)
            Intent.ACTION_VIEW -> intent.dataString?.let(::draftFromLink)
            else -> null
        }
        draft?.let(viewModel::fill)
    }

    private fun sharedDraft(intent: Intent): Draft {
        // CharSequence, as the text can be a styled one
        val text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
        val subject = intent.getCharSequenceExtra(Intent.EXTRA_SUBJECT)?.toString()
        return draftFromSharedText(text, subject)
    }
}
