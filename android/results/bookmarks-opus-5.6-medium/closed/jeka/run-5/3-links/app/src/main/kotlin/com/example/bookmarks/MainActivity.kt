package com.example.bookmarks

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels

class MainActivity : ComponentActivity() {

    private val viewModel: BookmarksViewModel by viewModels { BookmarksViewModel.Factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Android gives the same intent again when it recreates the activity, or reopens it from the recent apps
        val isFirstTime = savedInstanceState == null &&
            intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0
        if (isFirstTime) receive(intent)
        setContent { BookmarksScreen(viewModel) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        receive(intent)
    }

    private fun receive(intent: Intent) {
        draftOf(intent)?.let(viewModel::receive)
    }

    private fun draftOf(intent: Intent): Draft? = when (intent.action) {
        Intent.ACTION_SEND -> draftOfSharedText(
            text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString(),
            subject = intent.getCharSequenceExtra(Intent.EXTRA_SUBJECT)?.toString(),
        )
        Intent.ACTION_VIEW -> draftOfLink(intent.data?.encodedQuery)
        else -> null
    }
}
