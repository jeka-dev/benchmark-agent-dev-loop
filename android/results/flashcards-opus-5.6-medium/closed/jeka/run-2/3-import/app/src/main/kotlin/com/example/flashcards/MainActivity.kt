package com.example.flashcards

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory

class MainActivity : ComponentActivity() {

    private val viewModel: CardsViewModel by viewModels {
        viewModelFactory {
            initializer { CardsViewModel(CardDatabase.get(applicationContext).cardDao()) }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // The same intent comes back when the activity is recreated, or reopened from the recent applications.
        val fromHistory = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (savedInstanceState == null && !fromHistory) importSharedText(intent)
        setContent {
            MaterialTheme(if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
                FlashcardsApp(viewModel)
            }
        }
    }

    /** A text is shared while the application is already open. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        importSharedText(intent)
    }

    private fun importSharedText(intent: Intent) {
        if (intent.action != Intent.ACTION_SEND) return
        viewModel.importCards(intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString().orEmpty())
    }
}
