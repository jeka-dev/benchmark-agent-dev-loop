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
        // A recreated activity, or one reopened from the recent apps, gets again an intent already handled
        val fromHistory = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (savedInstanceState == null && !fromHistory) receive(intent)
        setContent { BookmarksScreen(viewModel) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        receive(intent)
    }

    private fun receive(intent: Intent) {
        val draft = when (intent.action) {
            Intent.ACTION_SEND -> sharedDraft(
                text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString(),
                subject = intent.getCharSequenceExtra(Intent.EXTRA_SUBJECT)?.toString(),
            )
            Intent.ACTION_VIEW -> intent.data?.let(::linkDraft)
            else -> null
        }
        draft?.let(viewModel::receive)
    }

    /** The draft of a link `bookmarks://add?title=...&url=...` */
    private fun linkDraft(link: Uri): Draft? {
        if (link.scheme != "bookmarks" || link.host != "add") return null
        return Draft(
            title = link.getQueryParameter("title").orEmpty(),
            address = link.getQueryParameter("url").orEmpty(),
        )
    }
}
