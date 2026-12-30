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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle

class MainActivity : ComponentActivity() {

    private val app get() = application as FlashcardsApplication

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Otherwise the activity is recreated, after a rotation for instance: its intent is already handled
        if (savedInstanceState == null) {
            app.clearImportedCount()
            importSharedText(intent)
        }
        setContent {
            val cardFlow = remember { app.database.cardDao().observeAll() }
            val cards by cardFlow.collectAsStateWithLifecycle(initialValue = null)
            val importedCount by app.importedCount.collectAsStateWithLifecycle()
            MaterialTheme(if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
                FlashcardsApp(
                    cards = cards,
                    importedCount = importedCount,
                    onAdd = app::addCard,
                    onDelete = app::deleteCard,
                    onImportSeen = app::clearImportedCount,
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
        // Reopened from the recent apps: Android gives again the intent of the former share
        if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
        // Not getStringExtra, which ignores the texts with styles
        app.importCards(intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString().orEmpty())
    }
}
