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

    private val viewModel: FlashcardsViewModel by viewModels {
        viewModelFactory {
            initializer {
                FlashcardsViewModel((application as FlashcardsApplication).database.cardDao())
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Not when the activity is created again, on a rotation or from the recent apps: the text is already imported.
        val fromHistory = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (savedInstanceState == null && !fromHistory) importSharedText(intent)
        enableEdgeToEdge()
        setContent {
            MaterialTheme(if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
                FlashcardsApp(viewModel)
            }
        }
    }

    /** With the launch mode singleTop, receives the texts shared while this activity is already on top. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        importSharedText(intent)
    }

    private fun importSharedText(intent: Intent) {
        if (intent.action != Intent.ACTION_SEND) return
        // Not getStringExtra, which returns null for a text with styles.
        val text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString().orEmpty()
        viewModel.importText(text)
    }
}
