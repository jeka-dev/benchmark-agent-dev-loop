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
        if (intent.action == Intent.ACTION_SEND) {
            viewModel.receive(
                subject = intent.getCharSequenceExtra(Intent.EXTRA_SUBJECT)?.toString(),
                text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString(),
            )
        }
    }
}
