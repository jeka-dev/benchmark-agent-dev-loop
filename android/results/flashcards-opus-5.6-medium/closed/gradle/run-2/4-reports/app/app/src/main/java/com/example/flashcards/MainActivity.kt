package com.example.flashcards

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme

class MainActivity : ComponentActivity() {

    private lateinit var state: FlashcardsState

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        state = FlashcardsState(DeckStore(this), savedInstanceState)

        // Android gives the same intent again when it restores the activity, or when the user
        // reopens it from the recent applications: its text is already imported.
        val fromHistory = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (savedInstanceState == null && !fromHistory) importSharedText(intent)

        enableEdgeToEdge()
        setContent {
            MaterialTheme(if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
                FlashcardsApp(state)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        importSharedText(intent)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        state.saveTo(outState)
    }

    private fun importSharedText(intent: Intent) {
        if (intent.action != Intent.ACTION_SEND) return
        // A CharSequence, as some applications share a text with styles.
        state.import(intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString().orEmpty())
    }
}
