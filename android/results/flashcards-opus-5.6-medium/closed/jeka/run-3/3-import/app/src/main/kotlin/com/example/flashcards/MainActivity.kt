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
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory

class MainActivity : ComponentActivity() {

    private val viewModel: CardsViewModel by viewModels {
        viewModelFactory {
            initializer { CardsViewModel((application as FlashcardsApplication).database.cardDao()) }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Not when the activity is recreated, nor reopened from the recent apps: this text is already imported
        val fromHistory = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (savedInstanceState == null && !fromHistory) importSharedText(intent)
        setContent {
            MaterialTheme(if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
                val cards by viewModel.cards.collectAsStateWithLifecycle()
                val lastImport by viewModel.lastImport.collectAsStateWithLifecycle()
                FlashcardsApp(
                    cards = cards,
                    lastImport = lastImport,
                    onAdd = viewModel::add,
                    onDelete = viewModel::delete,
                    onReviewStarted = viewModel::dismissImport,
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        importSharedText(intent)
    }

    private fun importSharedText(intent: Intent) {
        if (intent.action != Intent.ACTION_SEND) return
        // A CharSequence: the text can have styles
        viewModel.importText(intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString().orEmpty())
    }
}
