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
        // A recreated activity, or one reopened from the recent applications, gets its former intent again
        val isFormerIntent = savedInstanceState != null ||
            intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (!isFormerIntent) receive(intent)
        setContent {
            BookmarksTheme { BookmarksScreen(viewModel) }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        receive(intent)
    }

    private fun receive(intent: Intent) {
        val draft = when (intent.action) {
            Intent.ACTION_SEND -> draftOfSharedText(
                text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString(),
                subject = intent.getCharSequenceExtra(Intent.EXTRA_SUBJECT)?.toString(),
            )
            Intent.ACTION_VIEW -> intent.data?.takeIf(::isAddLink)?.let {
                draftOfLink(title = it.getQueryParameter("title"), url = it.getQueryParameter("url"))
            }
            else -> null
        }
        if (draft != null) viewModel.receive(draft)
    }

    /** An application that names this activity can send any link, whatever the intent filter. */
    private fun isAddLink(uri: Uri): Boolean =
        uri.isHierarchical && uri.scheme == "bookmarks" && uri.host.equals("add", ignoreCase = true)
}
